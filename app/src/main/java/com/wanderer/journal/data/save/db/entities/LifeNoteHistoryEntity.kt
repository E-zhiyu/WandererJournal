package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDateTime

/**
 * 人生笔记的历史记录实体类。
 *
 * 注意：属性顺序与数据库中的列顺序一致，调整顺序会改变 Room 生成的建表语句与
 * identityHash，导致已安装应用的数据库校验失败，因此不要随意调整。
 *
 * @property historyId 自增主键
 * @property noteId 人生笔记编号
 * @property insight 洞见
 * @property elaboration 阐述
 * @property updateDateTime 更新时间
 */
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
    var updateDateTime: LocalDateTime?,
)
