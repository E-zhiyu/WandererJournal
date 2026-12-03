package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDate

/**
 * 日记实体类。
 *
 * 注意：属性顺序与数据库中的列顺序一致，调整顺序会改变 Room 生成的建表语句与
 * identityHash，导致已安装应用的数据库校验失败，因此不要随意调整。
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
