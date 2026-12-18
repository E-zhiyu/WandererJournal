package com.wanderer.journal.data.save.db.daos

import android.content.ContentResolver
import android.content.Context
import androidx.core.net.toUri
import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphStatistics
import com.wanderer.journal.auxiliary.enums.DirectoryPaths
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.LocationEntity
import com.wanderer.journal.data.save.db.entities.MediaEntity
import com.wanderer.journal.data.save.db.entities.ParagraphEntity
import com.wanderer.journal.data.save.db.entities.composite.union.ParagraphUnionModel
import com.wanderer.journal.helpers.file.copyFile
import com.wanderer.journal.helpers.file.deleteFile
import com.wanderer.journal.ui.pages.paragraph.ParagraphAttachment
import io.reactivex.rxjava3.core.Flowable
import io.reactivex.rxjava3.core.Single
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime

@Dao
interface ParagraphDao {
    /**
     * 获取段落总数。
     *
     * @return 段落总数
     */
    @Query("SELECT COUNT(*) FROM paragraphs")
    fun getParagraphCountFlow(): Flow<Int>

    /**
     * 读取所有段落，并在数据库内容发生变化时自动重新发射。
     *
     * @param show 是否显示被隐藏（隐私类别为「从列表中隐藏」）的段落
     * @return 段落列表，包含情绪标签、媒体与位置等关联数据
     */
    @Transaction
    @Query(
        """
        SELECT p.* FROM paragraphs AS p
        INNER JOIN diaries AS d ON p.parentDiaryId = d.diaryId
        WHERE (:show OR p.privacyType != 2)
        ORDER BY d.diaryDate, COALESCE(p.createTime, 0), p.paragraphId
        """
    )
    fun getAllParagraphFlow(show: Boolean): Flow<List<ParagraphUnionModel>>

    /**
     * 查询某个日期段内的段落数量。
     *
     * @param start 起始日期（包含）
     * @param end 结束日期（不包含）
     * @return 该时间段内的段落数量
     */
    @Query(
        """
        SELECT COUNT(*) FROM paragraphs AS p
        INNER JOIN diaries AS d ON p.parentDiaryId = d.diaryId
        WHERE d.diaryDate >= :start AND d.diaryDate < :end
        """
    )
    fun getParagraphCountByDateRange(start: LocalDate, end: LocalDate): Int

    /**
     * 使用 RawQuery 动态计算匹配搜索的段落位置。
     *
     * @param query 支持响应式更新的 SupportSQLiteQuery
     * @return 包含所有匹配位置的列表，支持 Flowable 响应式
     */
    @RawQuery(observedEntities = [ParagraphEntity::class, DiaryEntity::class])
    fun getSearchMatchedParagraphIdsRawFlow(query: SupportSQLiteQuery): Flow<List<Long>>

    /**
     * 获取某段时间的平均日记长度。
     *
     * @param start 起始时间（包含）
     * @param end 结束时间（不包含）
     * @return 该时间段内的平均日记长度
     */
    @Query(
        """
        SELECT COALESCE(AVG(length), 0) FROM (
        SELECT TOTAL(LENGTH(p.content)) AS length
        FROM paragraphs AS p
        INNER JOIN diaries AS d ON p.parentDiaryId = d.diaryId
        WHERE d.diaryDate + COALESCE(p.createTime, 0) >= :start
          AND d.diaryDate + COALESCE(p.createTime, 0) < :end
        GROUP BY p.parentDiaryId
        )
        """
    )
    fun getAverageDiaryLengthSingleInTimeRange(
        start: LocalDateTime,
        end: LocalDateTime,
    ): Single<Int>

    /**
     * 插入一条日记段落。
     *
     * @param paragraph 日记段落实例
     * @return 插入的日记段落自动分配的编号
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertParagraph(paragraph: ParagraphEntity): Long

    /**
     * 添加段落
     *
     * @param content 段落文本内容
     * @param attachment 段落附属数据
     * @param context 上下文
     */
    @Transaction
    suspend fun addParagraph(
        content: String,
        attachment: ParagraphAttachment,
        context: Context,
        diaryDao: DiaryDao,
        mediaDao: MediaDao,
        emotionTagDao: EmotionTagDao
    ): Long {
        // 获取日记编号
        val diaryId = diaryDao.getDiaryIdByDate(attachment.date)
            ?: diaryDao.insertDiary(DiaryEntity(diaryDate = attachment.date))

        // 写入段落内容
        val paragraphEntity = ParagraphEntity(
            parentDiaryId = diaryId,
            content = content.trim(),
            createTime = attachment.time ?: LocalTime.now(),
            privacyType = attachment.privacyType
        )
        val paragraphId = insertParagraph(paragraphEntity)

        // 写入情绪标签数据
        val emotionRefList = attachment.emotions.map { (key, value) ->
            EmotionParagraphRefEntity(paragraphId, key, value)
        }
        emotionTagDao.insertEmotionTagRef(emotionRefList)

        // 添加位置信息
        attachment.location?.let {
            insertLocation(
                LocationEntity(
                    paragraphId = paragraphId,
                    latitude = it.second.latitude,
                    longitude = it.second.longitude,
                    altitude = if (it.second.hasAltitude()) it.second.altitude else null,
                    isFineLocation = it.first,
                    provider = it.second.provider
                )
            )
        }

        // 复制文件到私有目录
        val copiedUris = attachment.mediaUris
            .filter { it.scheme == ContentResolver.SCHEME_CONTENT }
            .mapNotNull { copyFile(context, it, DirectoryPaths.MEDIA.getDir(context))?.toUri() }

        // 添加媒体与段落的映射
        val mediaList = copiedUris.map {
            MediaEntity(fileUri = it, parentParagraphId = paragraphId)
        }
        mediaDao.insertMedia(mediaList)

        return paragraphId
    }

    /**
     * 修改段落
     *
     * @param paragraphId 修改的段落编号
     * @param content 段落文本内容
     * @param attachment 段落附属数据
     * @param context 上下文
     */
    @Transaction
    suspend fun modifyParagraph(
        paragraphId: Long,
        content: String,
        attachment: ParagraphAttachment,
        context: Context,
        diaryDao: DiaryDao,
        mediaDao: MediaDao,
        emotionTagDao: EmotionTagDao
    ) {
        // 获取日记编号
        val diaryId = diaryDao.getDiaryIdByDate(attachment.date)
            ?: diaryDao.insertDiary(DiaryEntity(diaryDate = attachment.date))

        // 写入段落数据
        val paragraphEntity = ParagraphEntity(
            paragraphId = paragraphId,
            parentDiaryId = diaryId,
            content = content.trim(),
            createTime = attachment.time ?: LocalTime.now(),
            privacyType = attachment.privacyType
        )
        updateParagraph(paragraphEntity)

        // 写入情绪标签
        emotionTagDao.deleteEmotionTagRefByParagraphId(paragraphId)
        val emotionRefList = attachment.emotions.map { (key, value) ->
            EmotionParagraphRefEntity(paragraphId, key, value)
        }
        emotionTagDao.insertEmotionTagRef(emotionRefList)

        // 写入位置信息
        deleteLocationByParagraphId(paragraphId)
        attachment.location?.let {
            insertLocation(
                LocationEntity(
                    paragraphId = paragraphId,
                    latitude = it.second.latitude,
                    longitude = it.second.longitude,
                    altitude = if (it.second.hasAltitude()) it.second.altitude else null,
                    isFineLocation = it.first,
                    provider = it.second.provider
                )
            )
        }

        // 获取已有的媒体，计算出需要删除的媒体 Uri
        val existedMediaUris = getMediaByParagraphId(paragraphId)
        val deleteMedias = existedMediaUris
            .filter { !attachment.mediaUris.contains(it.fileUri) }

        // 将 content 类型的 Uri 复制到私有目录
        val copiedUris = attachment.mediaUris
            .filter { it.scheme == ContentResolver.SCHEME_CONTENT }
            .mapNotNull { copyFile(context, it, DirectoryPaths.MEDIA.getDir(context))?.toUri() }

        // 写入媒体信息
        mediaDao.deleteMediaById(deleteMedias.map { it.mediaId })
        val newMediaList = copiedUris.map {
            MediaEntity(fileUri = it, parentParagraphId = paragraphId)
        }
        mediaDao.insertMedia(newMediaList)

        // 删除未关联的媒体文件
        for ([_, fileUri] in deleteMedias) {
            deleteFile(fileUri, context)
        }
    }

    /**
     * 获取指定日记的日期。
     *
     * @param diaryId 日记 ID
     * @return 该日记的日期；日记不存在时返回 null
     */
    @Query("SELECT diaryDate FROM diaries WHERE diaryId = :diaryId")
    fun getDiaryDateByDiaryId(diaryId: Long): LocalDate?

    /**
     * 获取指定段落所属日记的日期。
     *
     * @param paragraphId 段落 ID
     * @return 该段落所属日记的日期；段落不存在时返回 null
     */
    @Query(
        """
        SELECT d.diaryDate FROM paragraphs AS p
        INNER JOIN diaries AS d ON p.parentDiaryId = d.diaryId
        WHERE p.paragraphId = :paragraphId
        """
    )
    fun getDiaryDateByParagraphId(paragraphId: Long): LocalDate?

    /**
     * 插入位置信息。
     *
     * @param location 位置信息实体
     */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    fun insertLocation(location: LocationEntity)

    /**
     * 单线程更新段落。
     *
     * @param paragraph 更新后的段落实体
     */
    @Update
    fun updateParagraph(paragraph: ParagraphEntity)

    /**
     * 通过段落编号获取媒体文件数据。
     *
     * @param paragraphId 段落编号
     * @return 该段落的所有媒体文件数据
     */
    @Query("SELECT * FROM medias WHERE parentParagraphId = :paragraphId")
    fun getMediaByParagraphId(paragraphId: Long): List<MediaEntity>

    /**
     * 通过段落编号删除位置。
     *
     * @param paragraphId 段落编号
     */
    @Query("DELETE FROM locations WHERE paragraphId = :paragraphId")
    fun deleteLocationByParagraphId(paragraphId: Long)

    /**
     * 通过段落编号删除段落
     *
     * @param ids 段落编号
     */
    @Query("DELETE FROM paragraphs WHERE paragraphId IN (:ids)")
    fun deleteParagraphById(ids: Set<Long>)

    /**
     * 获取段落总结数据。
     *
     * `createTime` 保存的是当日毫秒偏移量，可直接用于时段划分。
     *
     * @return 段落总结数据，包括段落长度和时间的总结数据
     */
    @Query(
        """
        SELECT
        (SELECT MAX(LENGTH(content)) FROM paragraphs) AS maxLength,
        (SELECT MIN(LENGTH(content)) FROM paragraphs) AS minLength,
        (SELECT AVG(LENGTH(content)) FROM paragraphs) AS avgLength,
        (SELECT COUNT(*) FROM paragraphs) AS totalCount,
        (SELECT COUNT(*) FROM paragraphs WHERE createTime >= 3600000 AND createTime < 18000000) AS weeHoursCount,
        (SELECT COUNT(*) FROM paragraphs WHERE createTime >= 18000000 AND createTime < 39600000) AS forenoonCount,
        (SELECT COUNT(*) FROM paragraphs WHERE createTime >= 39600000 AND createTime < 50400000) AS noonCount,
        (SELECT COUNT(*) FROM paragraphs WHERE createTime >= 50400000 AND createTime < 64800000) AS afternoonCount,
        (SELECT COUNT(*) FROM paragraphs WHERE createTime >= 64800000 AND createTime < 82800000) AS nightCount,
        (SELECT COUNT(*) FROM paragraphs WHERE createTime >= 82800000 OR (createTime > 0 AND createTime < 3600000)) AS midnightCount,
        (SELECT COUNT(*) FROM paragraphs WHERE createTime IS NULL) AS timeUnknownCount
        """
    )
    fun getParagraphStatisticsFlowable(): Flowable<ParagraphStatistics>
}
