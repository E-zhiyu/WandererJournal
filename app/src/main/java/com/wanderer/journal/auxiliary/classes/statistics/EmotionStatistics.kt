package com.wanderer.journal.auxiliary.classes.statistics

import com.wanderer.journal.auxiliary.enums.types.EmotionType

/**
 * 某一种情绪类型下的标签使用总次数。
 *
 * @param type 情绪类型
 * @param count 使用总次数
 */
data class EmotionTypeCount(
    val type: EmotionType,
    val count: Int,
)

/**
 * 情绪标签统计卡片的数据。
 *
 * @param commonTags 常用情绪标签（按使用次数降序，最多 5 个）
 * @param typeCounts 各情绪类型下的标签使用总次数
 * @param paragraphStatistics 段落与情绪标签映射表的统计数据
 */
data class EmotionStatistics(
    val commonTags: List<EmotionTagUsage>,
    val typeCounts: List<EmotionTypeCount>,
    val paragraphStatistics: ParagraphEmotionTagStatistics,
)
