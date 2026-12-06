package com.wanderer.journal.auxiliary.enums.settings

enum class AuthOpportunity(
    private val second: Int,
    val title: String,
) {
    EVERY_TIME(second = 0, title = "每次"),
    SECOND_10(second = 10, title = "间隔10秒"),
    SECOND_30(second = 30, title = "间隔30秒"),
    SECOND_60(second = 60, title = "间隔60秒");

    /**
     * 获取间隔时间
     *
     * @return 间隔时间时间戳（毫秒）
     */
    val timeMilli: Long
        get() = second * 1000L
}