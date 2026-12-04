package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/**
 * 情绪标签与段落关系实体类。
 *
 * @property paragraphId 段落 ID
 * @property emotionId 情绪标签 ID
 * @property degree 情绪的程度指数
 */
@Serializable
@JsonIgnoreUnknownKeys
@Entity(
    tableName = "emotionParagraphCrossRef",
    primaryKeys = ["paragraphId", "emotionId"],
    foreignKeys = [
        ForeignKey(
            entity = ParagraphEntity::class,
            parentColumns = ["paragraphId"],
            childColumns = ["paragraphId"],
            onDelete = ForeignKey.CASCADE,
        ),
        ForeignKey(
            entity = EmotionTagEntity::class,
            parentColumns = ["emotionId"],
            childColumns = ["emotionId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("paragraphId"),
        Index("emotionId"),
        Index("degree"),
    ],
)
data class EmotionParagraphRefEntity(
    var paragraphId: Long,
    var emotionId: Long,
    var degree: Int,
)
