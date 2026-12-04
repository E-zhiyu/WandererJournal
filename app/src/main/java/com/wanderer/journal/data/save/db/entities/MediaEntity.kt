package com.wanderer.journal.data.save.db.entities

import android.net.Uri
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import com.wanderer.journal.data.backup.UriSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import java.util.Objects

/**
 * 媒体文件实体类。
 *
 * @property mediaId 自增主键
 * @property fileUri 媒体文件的 Uri
 * @property parentParagraphId 所属的段落的编号
 */
@Serializable
@JsonIgnoreUnknownKeys
@Entity(
    tableName = "medias",
    foreignKeys = [
        ForeignKey(
            entity = ParagraphEntity::class,
            parentColumns = ["paragraphId"],
            childColumns = ["parentParagraphId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("parentParagraphId"),
        Index("mediaId"),
    ],
)
data class MediaEntity(
    @PrimaryKey(autoGenerate = true)
    val mediaId: Long = 0,
    @Serializable(with = UriSerializer::class)
    val fileUri: Uri,
    val parentParagraphId: Long,
) {
    /**
     * 获取与 Uri 相关的哈希值作为适配器多选的 ID，由于不含主键，因此还适用于临时媒体文件阶段。
     *
     * @return [fileUri] 的 [Uri.hashCode] 得到的哈希值
     */
    fun getItemId(): Long = fileUri.hashCode().toLong()

    /**
     * 仅比较媒体文件的 [Uri]，与主键、所属段落无关。
     */
    override fun equals(other: Any?): Boolean {
        return !(other == null || javaClass != other.javaClass) && Objects.equals(
            fileUri,
            (other as MediaEntity).fileUri
        )
    }

    override fun hashCode(): Int = Objects.hashCode(fileUri)
}
