package com.wanderer.journal.auxiliary.classes.statistics

/**
 * 段落统计数据
 *
 * @property maxLength        最大长度
 * @property minLength        最小长度
 * @property avgLength        平均长度
 * @property totalCount       总数量
 * @property weeHoursCount    凌晨段落数量（1:00~5:00）
 * @property forenoonCount    上午段落数量（5:00~11:00）
 * @property noonCount        中午段落数量（11:00~14:00）
 * @property afternoonCount   下午段落数量（14:00~18:00）
 * @property nightCount       晚上段落数量（18:00~23:00）
 * @property midnightCount    半夜段落数量（23:00~1:00）
 * @property timeUnknownCount 时间未知的段落数量（为 null）
 */
data class ParagraphStatistics(
    val maxLength: Int,
    val minLength: Int,
    val avgLength: Int,
    val totalCount: Int,
    val weeHoursCount: Int,
    val forenoonCount: Int,
    val noonCount: Int,
    val afternoonCount: Int,
    val nightCount: Int,
    val midnightCount: Int,
    val timeUnknownCount: Int,
)