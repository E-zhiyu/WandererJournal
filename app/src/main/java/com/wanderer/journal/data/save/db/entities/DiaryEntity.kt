package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.wanderer.journal.data.backup.LocalDateMillisSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import java.time.LocalDate

/**
 * 日记实体类。
 *
 * @property diaryId 自增主键
 * @property diaryDate 日记的日期
 */
@Serializable
@JsonIgnoreUnknownKeys
@Entity(
    tableName = "diaries",
    indices = [Index(value = ["diaryDate"], unique = true)],
)
data class DiaryEntity(
    @PrimaryKey(autoGenerate = true)
    var diaryId: Long = 0,
    @Serializable(with = LocalDateMillisSerializer::class)
    var diaryDate: LocalDate?,
)
