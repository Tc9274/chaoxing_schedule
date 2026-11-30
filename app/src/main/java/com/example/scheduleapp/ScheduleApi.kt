package com.example.scheduleapp

import org.json.JSONArray
import org.json.JSONObject
import java.io.IOException

/** 一节课 */
data class Lesson(
    val course: String,
    val dayOfWeek: Int,        // 1=周一 … 7=周日
    val weekday: String,
    val beginSection: Int,     // 起始节次
    val length: Int,           // 节数
    val sections: String,      // 如 "1-2节"
    val time: String,          // 如 "08:40-10:05"
    val location: String,
    val teacher: String,
    val weeks: String,
    val date: String
)

/** 学段 / 课程表整体 */
data class ScheduleData(
    val uuid: String,
    val schoolYear: String,
    val semester: String,
    val currentWeek: Int,
    val maxWeek: Int,
    val campus: String,
    val lessonCount: Int,
    val sectionTimes: List<Pair<Int, String>>, // (节次, "起-止")
    val lessons: List<Lesson>
)

/** 课程唯一标识（星期|开始节次|课名），主界面/小组件/重叠判定共用。 */
fun lessonKeyOf(l: Lesson): String = "${l.dayOfWeek}|${l.beginSection}|${l.course}"

/**
 * 课表 JSON 解析：把本地缓存的"整学期/单周"JSON 转成 [ScheduleData]。
 * 数据来自正方教务接口（JwxtApi），字段结构与旧超星版保持同构。
 */
object ScheduleApi {

    private val WEEKDAYS = arrayOf("周一", "周二", "周三", "周四", "周五", "周六", "周日")
    /** 把接口返回的 JSON 解析为 ScheduleData。 */
    fun parse(raw: String): ScheduleData {
        val root = JSONObject(raw)
        if (root.optInt("result") != 1) throw IOException("接口返回异常")
        val data = root.getJSONObject("data")
        val curriculum = data.optJSONObject("curriculum") ?: JSONObject()

        val uuid = curriculum.optString("uuid")
        val schoolYear = curriculum.optString("schoolYear")
        val semester = curriculum.optString("semester")
        val currentWeek = curriculum.optInt("realCurrentWeek", curriculum.optInt("currentWeek", 0))
        val maxWeek = curriculum.optInt("maxWeek", 0)

        // 校区时间配置：取课程所在校区（滨海），否则取第一个
        var campus = ""
        var timeConfig: JSONArray? = null
        val cfgArr = curriculum.optJSONArray("campusLessonTimeConfigArray")
        if (cfgArr != null && cfgArr.length() > 0) {
            for (i in 0 until cfgArr.length()) {
                val cfg = cfgArr.getJSONObject(i)
                val name = cfg.optString("name", "")
                if (name.contains("滨海")) {
                    campus = name
                    timeConfig = cfg.optJSONArray("timeConfig")
                    break
                }
            }
            if (timeConfig == null) {
                val first = cfgArr.getJSONObject(0)
                campus = first.optString("name", "")
                timeConfig = first.optJSONArray("timeConfig")
            }
        }

        val sectionTimes = mutableListOf<Pair<Int, String>>()
        if (timeConfig != null) {
            for (i in 0 until timeConfig.length()) {
                sectionTimes.add(Pair(i + 1, timeConfig.getString(i)))
            }
        }

        val lessons = mutableListOf<Lesson>()
        val arr = data.optJSONArray("lessonArray")
        if (arr != null) {
            for (i in 0 until arr.length()) {
                val le = arr.getJSONObject(i)
                val name = le.optString("name", "")
                if (name.isEmpty()) continue
                val begin = le.optInt("beginNumber", 1)
                val length = le.optInt("length", 1)
                val end = begin + length - 1
                val day = le.optInt("dayOfWeek", 0)

                val startTime = sectionTimes.firstOrNull { it.first == begin }?.second ?: ""
                val endTime = sectionTimes.firstOrNull { it.first == end }?.second ?: ""
                val startHm = if (startTime.contains("-")) startTime.substringBefore("-") else ""
                val endHm = if (endTime.contains("-")) endTime.substringAfter("-") else ""
                val time = if (startHm.isNotEmpty() && endHm.isNotEmpty()) "$startHm-$endHm" else ""

                lessons.add(Lesson(
                    course = name,
                    dayOfWeek = day,
                    weekday = if (day in 1..7) WEEKDAYS[day - 1] else "",
                    beginSection = begin,
                    length = length,
                    sections = if (length == 1) "$begin" else "${begin}-${end}节",
                    time = time,
                    location = le.optString("location", ""),
                    teacher = le.optString("teacherName", ""),
                    weeks = le.optString("weeks", ""),
                    date = le.optString("day", "")
                ))
            }
        }

        // 按 星期 → 起始节 排序
        lessons.sortWith(compareBy({ it.dayOfWeek }, { it.beginSection }))

        return ScheduleData(
            uuid = uuid, schoolYear = schoolYear, semester = semester,
            currentWeek = currentWeek, maxWeek = maxWeek, campus = campus,
            lessonCount = lessons.size, sectionTimes = sectionTimes,
            lessons = lessons
        )
    }
}
