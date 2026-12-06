package com.wanderer.journal.auxiliary.classes

/**
 * 日记长度统计
 *
 * @property max 最大长度
 * @property avg 平均长度
 */
data class DiaryLength(
    val max: Int,
    val avg: Int,
)