package com.example.scheduleapp

import android.content.SharedPreferences

/**
 * 课程默认色的统一分配入口。
 *
 * 规则：
 * 1. 用户手动给某门课选过颜色（courseColor_<课程名> > 0）→ 直接用；
 * 2. 没选过 → 从浅色池里挑一个当前没被别的课占用的颜色，并立刻写回 SharedPreferences。
 *
 * 这样主界面、设置页预览、桌面小组件取到的是同一套颜色，不会因为"绘制顺序不同"而变来变去。
 */
object CourseColors {

    /** 浅色池（与主界面历史配色保持一致，白字可读）。 */
    val PALETTE = intArrayOf(
        0xFFEF9A9A.toInt(), 0xFFFFCC80.toInt(), 0xFFD7CCC8.toInt(), 0xFFA5D6A7.toInt(),
        0xFF80CBC4.toInt(), 0xFF90CAF9.toInt(), 0xFF9FA8DA.toInt(), 0xFFCE93D8.toInt(),
        0xFFF48FB1.toInt(), 0xFFBCAAA4.toInt()
    )

    /** 取课程颜色：已保存则用保存值，否则分配一个空闲色并持久化。 */
    fun assign(prefs: SharedPreferences, course: String): Int {
        if (course.isBlank()) return PALETTE[0]
        val saved = prefs.getInt("courseColor_$course", 0)
        if (saved != 0) return saved

        val used = HashSet<Int>()
        for ((k, v) in prefs.all) {
            if (k.startsWith("courseColor_") && v is Int && v != 0) used.add(v)
        }
        val free = PALETTE.filter { it !in used }
        val pool = if (free.isNotEmpty()) free else PALETTE.toList()
        val color = pool[Math.floorMod(course.hashCode(), pool.size)]
        prefs.edit().putInt("courseColor_$course", color).apply()
        return color
    }
}
