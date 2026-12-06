package com.wanderer.journal.auxiliary.enums.settings

enum class BackupFrequency(
    val title: String,
    val intervalMillis: Long,
) {
    MIN_15(title = "每15分钟", intervalMillis = 1000 * 60 * 15),
    DAY(title = "每天", intervalMillis = 24L * 60 * 60 * 1000),
    WEEK(title = "每星期", intervalMillis = 24L * 60 * 60 * 1000 * 7),
    MONTH(title = "每个月", intervalMillis = 24L * 60 * 60 * 1000 * 7 * 30);
}