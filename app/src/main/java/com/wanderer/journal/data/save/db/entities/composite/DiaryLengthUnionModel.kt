package com.wanderer.journal.data.save.db.entities.composite

import java.time.LocalDate

data class DiaryLengthUnionModel(
    val diaryDate: LocalDate,
    val diaryLength: Int,
)