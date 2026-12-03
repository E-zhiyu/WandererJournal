package com.wanderer.journal.data.save.db.entities

import android.net.Uri
import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import java.util.Objects

/**
 * 媒体文件实体类。
 *
 * 注意：属性顺序与数据库中的列顺序一致，调整顺序会改变 Room 生成的建表语句与
 * identityHash，导致已安装应用的数据库校验失败，因此不要随意调整。
 *
 * @property mediaId 自增主键
 * @property fileUri 媒体文件的 Uri
 * @property parentParagraphId 所属的段落的编号
 */
@Entity(
    tableName = "medias",
    foreignKeys = [
        ForeignKey(
            entity = ParagraphEntity::class,
            parentColumns = ["paragraphId"],      // 参照的列名
            childColumns = ["parentParagraphId"], // 子列名
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index("parentParagraphId"),
        Index("mediaId"),
    ],
)
class MediaEntity(
    @PrimaryKey(autoGenerate = true)
    var mediaId: Long = 0,
    var fileUri: Uri?,
    var parentParagraphId: Long,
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
        if (other == null || javaClass != other.javaClass) return false
        return Objects.equals(fileUri, (other as MediaEntity).fileUri)
    }

    override fun hashCode(): Int = Objects.hashCode(fileUri)
}
