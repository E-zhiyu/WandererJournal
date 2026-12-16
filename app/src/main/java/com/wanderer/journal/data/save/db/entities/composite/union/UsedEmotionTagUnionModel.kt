package com.wanderer.journal.data.save.db.entities.composite.union

import androidx.room.Embedded
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity

class UsedEmotionTagUnionModel(
    @Embedded
    val emotionTag: EmotionTagEntity,
    val useCount: Int,
)