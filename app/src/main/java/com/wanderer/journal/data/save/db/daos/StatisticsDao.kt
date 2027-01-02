package com.wanderer.journal.data.save.db.daos

import androidx.room.Dao
import androidx.room.Query
import kotlinx.coroutines.flow.Flow
import java.time.LocalDate
import java.time.LocalTime

/** 不读取正文、附件路径或坐标。每个段落有零到多个标签。 */
data class StatisticsRow(
    val date: LocalDate,
    val paragraphId: Long,
    val length: Int,
    val time: LocalTime? = null,
    val attachments: Int = 0,
    val located: Boolean = false,
    val emotionId: Long? = null,
    val name: String? = null,
    val type: Int? = null,
    val degree: Int? = null,
)

@Dao
interface StatisticsDao {
    // 先归并媒体，再连接标签。单次查询保证标签和日记使用相同的可见范围和数据版本。
    @Query(
        """
        SELECT d.diaryDate AS date, p.paragraphId, LENGTH(p.content) AS length,
               p.createTime AS time, COALESCE(m.total, 0) AS attachments,
               l.paragraphId IS NOT NULL AS located, e.emotionId, e.name, e.type, r.degree
        FROM diaries d
        JOIN paragraphs p ON p.parentDiaryId = d.diaryId
        LEFT JOIN (SELECT parentParagraphId, COUNT(*) AS total FROM medias GROUP BY parentParagraphId) m
            ON m.parentParagraphId = p.paragraphId
        LEFT JOIN locations l ON l.paragraphId = p.paragraphId
        LEFT JOIN emotionParagraphCrossRef r ON r.paragraphId = p.paragraphId
        LEFT JOIN emotionTags e ON e.emotionId = r.emotionId
        WHERE (:includePrivate OR p.privacyType = 0) AND d.diaryDate <= :today
        ORDER BY d.diaryDate, p.paragraphId, e.emotionId
        """
    )
    fun observeRows(today: LocalDate, includePrivate: Boolean): Flow<List<StatisticsRow>>

    @Query(
        """
        SELECT EXISTS(SELECT 1 FROM diaries d JOIN paragraphs p ON p.parentDiaryId = d.diaryId
            WHERE d.diaryDate = :date AND (:includePrivate OR p.privacyType = 0)
            AND LENGTH(p.content) > 0)
        """
    )
    suspend fun hasEntry(date: LocalDate, includePrivate: Boolean): Boolean
}
