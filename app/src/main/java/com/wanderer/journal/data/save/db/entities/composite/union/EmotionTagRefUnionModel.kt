package com.wanderer.journal.data.save.db.entities.composite.union

import androidx.room.Embedded
import androidx.room.Relation
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity
import com.wanderer.journal.helpers.text.toRoman
import java.util.Locale

class EmotionTagRefUnionModel(
    @Embedded
    val ref: EmotionParagraphRefEntity,

    @Relation(
        parentColumn = "emotionId",
        entityColumn = "emotionId",
    )
    val emotionTag: EmotionTagEntity,
) {
    /**
     * 生成显示文本（名称 + 罗马数字）
     *
     * @return 显示文本
     */
    fun generateDisplayText(): String {
        val name = emotionTag.name
        val degree = ref.degree
        return String.format(
            Locale.getDefault(),
            "%s %s",
            name,
            degree.toRoman()
        )
    }
}