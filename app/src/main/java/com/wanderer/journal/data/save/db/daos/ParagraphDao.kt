package com.wanderer.journal.data.save.db.daos

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.RawQuery
import androidx.room.Transaction
import androidx.room.Update
import androidx.sqlite.db.SupportSQLiteQuery
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphStatistics
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.LocationEntity
import com.wanderer.journal.data.save.db.entities.MediaEntity
import com.wanderer.journal.data.save.db.entities.ParagraphEntity
import com.wanderer.journal.data.save.db.entities.composite.union.ParagraphUnionModel
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate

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
    suspend fun getParagraphCountByDateRange(start: LocalDate, end: LocalDate): Int

    /**
     * 使用 RawQuery 动态计算匹配搜索的段落位置。
     *
     * @param query 支持响应式更新的 SupportSQLiteQuery
     * @return 按段落显示顺序排列的匹配编号，关联数据发生变化时自动更新
     */
    @RawQuery(
        observedEntities = [
            ParagraphEntity::class, DiaryEntity::class, EmotionParagraphRefEntity::class,
            MediaEntity::class, LocationEntity::class,
        ]
    )
    fun getSearchMatchedParagraphIdsRawFlow(query: SupportSQLiteQuery): Flow<List<Long>>

    /**
     * 插入一条日记段落。
     *
     * @param paragraph 日记段落实例
     * @return 插入的日记段落自动分配的编号
     */
    @Insert
    fun insertParagraph(paragraph: ParagraphEntity): Long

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
     * 更新段落，返回受影响的行数。
     *
     * @param paragraph 更新后的段落实体
     */
    @Update
    fun updateParagraph(paragraph: ParagraphEntity): Int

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
        (SELECT COUNT(*) FROM paragraphs WHERE createTime IS NULL OR createTime = 0) AS timeUnknownCount
        """
    )
    fun getParagraphStatisticsFlow(): Flow<ParagraphStatistics>
}
