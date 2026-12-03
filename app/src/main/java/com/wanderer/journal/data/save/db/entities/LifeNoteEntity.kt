package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDateTime

/**
 * 人生笔记实体类。
 *
 * 注意：属性顺序与数据库中的列顺序一致，调整顺序会改变 Room 生成的建表语句与
 * identityHash，导致已安装应用的数据库校验失败，因此不要随意调整。
 *
 * @property noteId 主键
 * @property insight 洞见
 * @property elaboration 阐述
 * @property dateTime 更新时间
 */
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
    var dateTime: LocalDateTime?,
)
