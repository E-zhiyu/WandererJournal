package com.wanderer.journal.data.save.db.entities.composite.union

import androidx.room.Embedded
import com.wanderer.journal.data.save.db.entities.LifeNoteEntity

data class LifeNoteWithCountUnionModel(
    @Embedded val note: LifeNoteEntity,
    val modificationCount: Int,
)
