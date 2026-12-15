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
     * 通过段落编号删除媒体记录。
     *
     * @param paragraphId 需要删除媒体记录的段落编号
     */
    @Query("DELETE FROM medias WHERE parentParagraphId = :paragraphId")
    fun deleteMediaByParagraphId(paragraphId: Long)

    /**
     * 通过段落 ID 获取其绑定的媒体数据。
     *
     * @param paragraphId 段落 ID
     * @return 媒体实体列表
     */
    @Query("SELECT * FROM medias WHERE parentParagraphId = :paragraphId")
    fun getMediaByParagraphId(paragraphId: Long): List<MediaEntity>

    /**
     * 通过日记编号获取媒体文件的 [Uri]
     *
     * @param id 日记编号
     * @return 该日记下所有段落的媒体文件的 [Uri]
     */
    @Query(
        "SELECT fileUri FROM medias WHERE parentParagraphId IN (" +
                "   SELECT parentParagraphId FROM paragraphs WHERE parentDiaryId = :id" +
                ")"
    )
    fun getMediaUriByDiaryId(id: Long): List<Uri>

    /**
     * 通过段落编号获取媒体文件的 [Uri]
     *
     * @param ids 段落编号
     * @return 段落编号对应的段落所包含的媒体文件的 [Uri]
     */
    @Query("SELECT fileUri FROM medias WHERE parentParagraphId IN (:ids)")
    fun getMediaUriByParagraphId(ids: List<Long>): List<Uri>

    /**
     * 获取数据库中所有媒体文件
     */
    @Query("SELECT * FROM medias WHERE fileUri IS NOT NULL")
    fun getAllMediaIdAndFileUris(): List<MediaEntity>
}
