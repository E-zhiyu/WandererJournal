package com.wanderer.journal.data.save.db.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.composite.union.DiaryContentUnionModel
import com.wanderer.journal.data.save.db.entities.composite.union.DiaryLengthUnionModel
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalDateTime

@Dao
interface DiaryDao {
    /**
     * 获取日记数量。
     *
     * @return 日记总数，支持响应式更新
     */
    @Query("SELECT COUNT(*) FROM diaries")
    fun getDiaryCountFlow(): Flow<Int>

    /**
     * 获取最早的日记日期。
     *
     * @return 最早的日记日期，支持响应式更新
     */
    @Query("SELECT diaryDate FROM diaries ORDER BY diaryDate LIMIT 1")
    fun getEarliestDiaryDateFlow(): Flow<LocalDate?>

    /**
     * 获取所有日记，并附带日记段落片段和日记长度数据。
     *
     * @return 由 [DiaryContentUnionModel] 组成的列表，支持响应式更新
     */
    @Query(
        """
        SELECT d.*,
        CASE
          WHEN (SELECT privacyType FROM paragraphs
                WHERE parentDiaryId = d.diaryId ORDER BY createTime LIMIT 1) = 2
          THEN '<该段落的内容受保护>'
          ELSE IFNULL((SELECT SUBSTR(content, 1, 30) FROM paragraphs
                       WHERE parentDiaryId = d.diaryId ORDER BY createTime LIMIT 1), '<无日记内容>')
        END as paragraphFragment,
        (SELECT SUM(LENGTH(content)) FROM paragraphs
         WHERE parentDiaryId = d.diaryId) as charCount
        FROM diaries d
        ORDER BY diaryDate DESC
        """
    )
    fun getAllDiariesFlow(): Flow<List<DiaryContentUnionModel>>

    /**
     * 获取所有日记的字符数量数据，按日期升序排列，支持响应式更新。
     *
     * @return 每篇日记的日期与字符数量
     */
    @Query(
        """
        SELECT diaryDate AS diaryDate,
        COALESCE((SELECT SUM(LENGTH(content)) FROM paragraphs WHERE parentDiaryId = diaryId), 0) AS diaryLength
        FROM diaries
        ORDER BY diaryDate
        """
    )
    fun getAllDiaryLengthFlow(): Flow<List<DiaryLengthUnionModel>>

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
    fun getAverageDiaryLengthFlow(
        start: LocalDateTime,
        end: LocalDateTime,
    ): Flow<Int>

    /**
     * 插入一条日记。
     *
     * @param diary 新日记内容
     * @return 日记编号
     */
    @Insert
    fun insertDiary(diary: DiaryEntity): Long

    /**
     * 查询目标日期的日记编号。
     *
     * @param date 日记的日期
     * @return 日记编号，未查询到返回 null
     */
    @Query("SELECT diaryId FROM diaries WHERE diaryDate == :date")
    fun getDiaryIdByDate(date: LocalDate): Long?

    /** 合并日记时只调整段落的归属，保留原有编号及其关联数据。 */
    @Query("UPDATE paragraphs SET parentDiaryId = :targetId WHERE parentDiaryId = :sourceId")
    fun moveParagraphs(sourceId: Long, targetId: Long)

    /**
     * 删除日记。
     *
     * @param diary 待删除的日记实例
     */
    @Delete
    fun deleteDiary(diary: DiaryEntity)

    /**
     * 更新日记日期。
     *
     * @param diary 更新了日期的日记
     */
    @Update
    fun updateDiary(diary: DiaryEntity)
}
