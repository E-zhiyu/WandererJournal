package com.wanderer.journal.data.save.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.wanderer.journal.data.backup.LocalDateTimeMillisSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import java.time.LocalDateTime

/**
 * 段落实体类。
 *
 * @property paragraphId 自增主键
 * @property parentDiaryId 所属的日记的编号
 * @property content 段落内容
 * @property createTime 写下该段落的具体时间
 * @property privacyType 隐私种类
 */
@Serializable
@JsonIgnoreUnknownKeys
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
    @Serializable(with = LocalDateTimeMillisSerializer::class)
    var createTime: LocalDateTime?,
    @ColumnInfo(defaultValue = "0")
    var privacyType: Int = 0,
)
