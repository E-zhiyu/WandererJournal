package com.wanderer.journal.data.save.db.entities.composite

import androidx.room.Embedded
import androidx.room.Relation
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity

class EmotionTagRefUnionModel(
    @Embedded
    val ref: EmotionParagraphRefEntity,

    @Relation(
        parentColumn = "emotionId",
        entityColumn = "emotionId",
    )
    val emotionTag: EmotionTagEntity,
)
