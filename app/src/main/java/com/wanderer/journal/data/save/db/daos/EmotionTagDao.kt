package com.wanderer.journal.data.save.db.daos

import androidx.room.Dao
import androidx.room.Delete
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphEmotionTagStatistics
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity
import com.wanderer.journal.data.save.db.entities.composite.union.UsedEmotionTagUnionModel
import kotlinx.coroutines.flow.Flow

@Dao
interface EmotionTagDao {
    @Insert
    suspend fun insertEmotionTag(emotionTag: EmotionTagEntity): Long

    @Update
    suspend fun updateEmotionTag(emotionTag: EmotionTagEntity): Int

    @Delete
    suspend fun deleteEmotionTag(emotionTag: EmotionTagEntity)

    @Query("SELECT * FROM emotionTags WHERE emotionId = :id")
    suspend fun getEmotionTagById(id: Long): EmotionTagEntity?

    @Query("SELECT COUNT(*) FROM emotionTags")
    fun getEmotionTagCountFlow(): Flow<Int>

    @Query("SELECT * FROM emotionTags ORDER BY type, emotionId")
    fun getEmotionTagFlow(): Flow<List<EmotionTagEntity>>

    /** 匹配名称或备注，使用次数按引用该标签的段落数统计。 */
    @Query(
        """
        SELECT e.*,
               (SELECT COUNT(*) FROM emotionParagraphCrossRef ref WHERE ref.emotionId = e.emotionId) AS useCount
        FROM emotionTags e
        WHERE :safeKeyword = ''
           OR e.name LIKE '%' || :safeKeyword || '%' ESCAPE '/'
           OR e.description LIKE '%' || :safeKeyword || '%' ESCAPE '/'
        ORDER BY e.type, e.emotionId
        """
    )
    fun getTagsWithUseCount(safeKeyword: String): Flow<List<UsedEmotionTagUnionModel>>

    /** 统计页只需要实际使用过的标签。 */
    @Query(
        """
        SELECT e.*, COUNT(*) AS useCount
        FROM emotionTags e
        JOIN emotionParagraphCrossRef ref ON ref.emotionId = e.emotionId
        GROUP BY e.emotionId
        ORDER BY useCount DESC, e.emotionId
        """
    )
    fun getUsedEmotionTagFlow(): Flow<List<UsedEmotionTagUnionModel>>

    @Query("DELETE FROM emotionParagraphCrossRef WHERE paragraphId = :paragraphId")
    suspend fun deleteEmotionTagRefByParagraphId(paragraphId: Long)

    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertEmotionTagRef(refList: List<EmotionParagraphRefEntity>)

    /**
     * 获取一个段落与情绪标签映射表的统计数据。
     */
    @Query(
        "WITH perParagraph AS (" +
            "    SELECT" +
            "        paragraphId," +
            "        COUNT(*)     AS tagCountInParagraph," +
            "        SUM(degree)  AS degreeSumInParagraph" +
            "    FROM emotionParagraphCrossRef" +
            "    GROUP BY paragraphId" +
            ")," +
            "avgCalc AS (" +
            "    SELECT AVG(degreeSumInParagraph) AS avgDegree FROM perParagraph" +
            ")" +
            "SELECT" +
            "    MAX(tagCountInParagraph) AS maxTagCountInOneParagraph," +
            "    AVG(tagCountInParagraph) AS avgTagCountInOneParagraph," +
            "    MAX(degreeSumInParagraph) AS maxEmotionDegreeInOneParagraph," +
            "    AVG(degreeSumInParagraph) AS avgEmotionDegreeInOneParagraph," +
            "    (SELECT COUNT(*) FROM perParagraph, avgCalc" +
            "     WHERE degreeSumInParagraph > avgCalc.avgDegree)" +
            "        AS strongEmotionDegreeParagraphCount " +
            "FROM perParagraph;"
    )
    fun getParagraphEmotionTagStatisticsFlow(): Flow<ParagraphEmotionTagStatistics>
}
