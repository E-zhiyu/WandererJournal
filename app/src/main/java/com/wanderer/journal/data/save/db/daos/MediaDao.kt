package com.wanderer.journal.data.save.db.daos

import android.net.Uri
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import com.wanderer.journal.data.save.db.entities.MediaEntity

@Dao
interface MediaDao {
    /**
     * 插入媒体。
     *
     * @param mediaEntityList 新媒体实例列表
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertMedia(mediaEntityList: List<MediaEntity>)

    /**
     * 通过媒体编号删除媒体记录
     *
     * @param id 待删除的媒体记录的编号
     */
    @Query("DELETE FROM medias WHERE mediaId = :id")
    fun deleteMediaById(id: Long)

    /**
     * 通过媒体编号删除媒体记录
     *
     * @param ids 待删除的媒体记录的编号
     */
    @Query("DELETE FROM medias WHERE mediaId IN (:ids)")
    fun deleteMediaById(ids : List<Long>)

    /**
     * 通过日记编号获取媒体文件的 [Uri]
     *
     * @param id 日记编号
     * @return 该日记下所有段落的媒体文件的 [Uri]
     */
    @Query(
        "SELECT DISTINCT m.fileUri FROM medias m " +
                "JOIN paragraphs p ON p.paragraphId = m.parentParagraphId WHERE p.parentDiaryId = :id"
    )
    fun getMediaUriByDiaryId(id: Long): List<Uri>

    /**
     * 通过段落编号获取媒体文件的 [Uri]
     *
     * @param ids 段落编号
     * @return 段落编号对应的段落所包含的媒体文件的 [Uri]
     */
    @Query("SELECT fileUri FROM medias WHERE parentParagraphId IN (:ids)")
    fun getMediaUriByParagraphId(ids: Set<Long>): List<Uri>

    /** 查找删除关联记录后仍被其他段落使用的文件。 */
    @Query("SELECT DISTINCT fileUri FROM medias WHERE fileUri IN (:uris)")
    fun getReferencedUris(uris: List<Uri>): List<Uri>

    /** 同一文件可能被多个段落共享，转换格式时一并更新。 */
    @Query("UPDATE medias SET fileUri = :newUri WHERE fileUri = :oldUri")
    fun replaceFileUri(oldUri: Uri, newUri: Uri)

    /**
     * 获取数据库中所有媒体文件
     */
    @Query("SELECT * FROM medias WHERE fileUri IS NOT NULL")
    fun getAllMediaIdAndFileUris(): List<MediaEntity>
}
