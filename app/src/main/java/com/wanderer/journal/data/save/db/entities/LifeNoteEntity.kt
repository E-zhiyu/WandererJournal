package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.wanderer.journal.data.backup.LocalDateTimeMillisSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import java.time.LocalDateTime

/**
 * 人生笔记实体类。
 *
 * @property noteId 主键
 * @property insight 洞见
 * @property elaboration 阐述
 * @property dateTime 更新时间
 */
@Serializable
@JsonIgnoreUnknownKeys
@Entity(
    tableName = "lifeNotes",
    indices = [
        Index(value = ["noteId"]),
        Index(value = ["insight"]),
        Index(value = ["elaboration"]),
        Index(value = ["dateTime"]),
    ],
)
data class LifeNoteEntity(
    @PrimaryKey(autoGenerate = true)
    var noteId: Long = 0,
    var insight: String?,
    var elaboration: String?,
    @Serializable(with = LocalDateTimeMillisSerializer::class)
    var dateTime: LocalDateTime?,
)
