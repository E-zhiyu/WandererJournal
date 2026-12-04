package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.wanderer.journal.data.backup.LocalDateTimeMillisSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import java.time.LocalDateTime

/**
 * 人生笔记的历史记录实体类。
 *
 * @property historyId 自增主键
 * @property noteId 人生笔记编号
 * @property insight 洞见
 * @property elaboration 阐述
 * @property updateDateTime 更新时间
 */
@Serializable
@JsonIgnoreUnknownKeys
@Entity(
    tableName = "lifeNoteHistories",
    foreignKeys = [
        ForeignKey(
            entity = LifeNoteEntity::class,
            parentColumns = ["noteId"],
            childColumns = ["noteId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["historyId"]),
        Index(value = ["noteId"]),
        Index(value = ["updateDateTime"]),
    ],
)
data class LifeNoteHistoryEntity(
    @PrimaryKey(autoGenerate = true)
    var historyId: Long = 0,
    var noteId: Long,
    var insight: String?,
    var elaboration: String?,
    @Serializable(with = LocalDateTimeMillisSerializer::class)
    var updateDateTime: LocalDateTime?,
)
