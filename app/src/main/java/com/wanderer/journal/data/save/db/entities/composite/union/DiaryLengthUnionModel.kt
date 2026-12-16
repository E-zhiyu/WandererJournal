package com.wanderer.journal.data.save.db.entities.composite.union

import java.time.LocalDate

data class DiaryLengthUnionModel(
    val diaryDate: LocalDate,
    val diaryLength: Int,
)