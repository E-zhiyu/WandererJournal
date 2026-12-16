package com.wanderer.journal.data.save.db.entities.composite.union

import androidx.room.Embedded
import com.wanderer.journal.data.save.db.entities.DiaryEntity

class DiaryContentUnionModel(
    @Embedded
    val diary: DiaryEntity,
    val paragraphFragment: String,
    val charCount: Int,
)