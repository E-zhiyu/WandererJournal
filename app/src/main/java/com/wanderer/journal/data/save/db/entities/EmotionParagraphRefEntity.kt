package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index

/**
 * 情绪标签与段落关系实体类。
 *
 * 注意：属性顺序与数据库中的列顺序一致，调整顺序会改变 Room 生成的建表语句与
 * identityHash，导致已安装应用的数据库校验失败，因此不要随意调整。
 *
 * @property paragraphId 段落 ID
 * @property emotionId 情绪标签 ID
 * @property degree 情绪的程度指数
 */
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
