package com.wanderer.journal.data.save.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.time.LocalDateTime

/**
 * 段落实体类。
 *
 * 注意：属性顺序与数据库中的列顺序一致，调整顺序会改变 Room 生成的建表语句与
 * identityHash，导致已安装应用的数据库校验失败，因此不要随意调整。
 *
 * @property paragraphId 自增主键
 * @property parentDiaryId 所属的日记的编号
 * @property content 段落内容
 * @property createTime 写下该段落的具体时间
 * @property privacyType 隐私种类
 */
@Entity(
    tableName = "paragraphs",
    foreignKeys = [
        ForeignKey(
            entity = DiaryEntity::class,
            parentColumns = ["diaryId"],
            childColumns = ["parentDiaryId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("parentDiaryId"),
        Index("createTime"),
        Index("paragraphId"),
        Index("privacyType"),
    ],
)
data class ParagraphEntity @JvmOverloads constructor(
    @PrimaryKey(autoGenerate = true)
    var paragraphId: Long = 0,
    var parentDiaryId: Long,
    var content: String?,
    var createTime: LocalDateTime?,
    @ColumnInfo(defaultValue = "0")
    var privacyType: Int = 0,
)
