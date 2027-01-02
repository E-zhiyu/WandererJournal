package com.wanderer.journal.auxiliary.classes.statistics

import com.wanderer.journal.data.save.db.entities.composite.DiaryLengthUnionModel
import java.time.LocalDate

/** 年份按降序排列。days 开头用 null 补齐到周一，focusWeek 为初次展示的周列。 */
data class MemoryPixels(
    val years: List<Int>,
    val selectedYear: Int,
    val days: List<DiaryLengthUnionModel?>,
    val averageLength: Int,
    val focusWeek: Int,
    val today: LocalDate,
)
