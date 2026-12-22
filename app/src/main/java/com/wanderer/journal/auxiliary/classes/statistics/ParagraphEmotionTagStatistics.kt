package com.wanderer.journal.auxiliary.classes.statistics

/**
 * 段落情绪标签统计数据
 *
 * @property maxTagCountInOneParagraph       单个段落中同时出现的最多标签数量
 * @property avgTagCountInOneParagraph        同一段落中同时出现的平均标签数量
 * @property maxEmotionDegreeInOneParagraph   单个段落情绪标签等级之和的最大值
 * @property avgEmotionDegreeInOneParagraph   段落情绪标签等级之和的平均值
 * @property strongEmotionDegreeParagraphCount 情绪标签等级之和超过平均数的段落数量
 */
data class ParagraphEmotionTagStatistics(
    val maxTagCountInOneParagraph: Int,
    val avgTagCountInOneParagraph: Double,
    val maxEmotionDegreeInOneParagraph: Int,
    val avgEmotionDegreeInOneParagraph: Double,
    val strongEmotionDegreeParagraphCount: Int,
)