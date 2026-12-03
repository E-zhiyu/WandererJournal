package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * 日记实体类。
 *
 * @property diaryId 自增主键
 * @property diaryDate 日记的日期
 */
@Entity(
    tableName = "diaries",
    indices = [Index(value = ["diaryDate"], unique = true)],
)
data class DiaryEntity(
    @PrimaryKey(autoGenerate = true)
    var diaryId: Long = 0,
    var diaryDate: LocalDate?,
)
