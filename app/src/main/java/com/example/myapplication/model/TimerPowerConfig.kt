package com.example.myapplication.model

/**
 * 定时开关机配置数据类
 */
data class TimerPowerConfig(
    val id: Int,
    val hour: Int,
    val minute: Int,
    val daysOfWeek: Int,
    val enabled: Boolean,
    val label: String
) {
    /**
     * 是否启用了重复
     */
    fun isRepeatSet(): Boolean = daysOfWeek != 0

    /**
     * 获取重复的星期描述
     */
    fun getRepeatDaysDescription(): String {
        if (daysOfWeek == 0) return "不重复"
        if (daysOfWeek == EVERY_DAY) return "每天"
        if (daysOfWeek == WEEKDAYS) return "工作日"
        if (daysOfWeek == WEEKENDS) return "周末"

        val days = mutableListOf<String>()
        if (daysOfWeek and MONDAY != 0) days.add("一")
        if (daysOfWeek and TUESDAY != 0) days.add("二")
        if (daysOfWeek and WEDNESDAY != 0) days.add("三")
        if (daysOfWeek and THURSDAY != 0) days.add("四")
        if (daysOfWeek and FRIDAY != 0) days.add("五")
        if (daysOfWeek and SATURDAY != 0) days.add("六")
        if (daysOfWeek and SUNDAY != 0) days.add("日")
        return "周${days.joinToString(",")}"
    }

    companion object {
        // 星期几的位掩码常量
        const val MONDAY = 0x01    // 1 - 周一
        const val TUESDAY = 0x02   // 2 - 周二
        const val WEDNESDAY = 0x04 // 4 - 周三
        const val THURSDAY = 0x08  // 8 - 周四
        const val FRIDAY = 0x10    // 16 - 周五
        const val SATURDAY = 0x20  // 32 - 周六
        const val SUNDAY = 0x40    // 64 - 周日

        // 常用组合
        const val NO_REPEAT = 0x00       // 0 - 不重复
        const val WEEKDAYS = 0x1F        // 31 - 周一到周五
        const val WEEKENDS = 0x60        // 96 - 周六周日
        const val EVERY_DAY = 0x7F       // 127 - 每天
    }
}
