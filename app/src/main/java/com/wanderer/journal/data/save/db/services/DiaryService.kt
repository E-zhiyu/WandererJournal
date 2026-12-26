package com.wanderer.journal.data.save.db.services

import android.content.Context
import androidx.annotation.WorkerThread
import androidx.room.withTransaction
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import java.time.LocalDate
import java.time.LocalDateTime

/**
 * 日记日期修改结果
 *
 * @property Changed 成功修改
 * @property Unchanged 用户取消修改
 * @property Stale 因数据库中的数据不一致导致的取消修改
 * @property Conflict 修改日期时产生冲突
 */
internal sealed interface DiaryDateChange {
    data object Changed : DiaryDateChange
    data object Unchanged : DiaryDateChange
    data object Stale : DiaryDateChange
    data class Conflict(val source: DiaryEntity, val target: DiaryEntity) : DiaryDateChange
}

internal class DiaryService(
    context: Context,
    private val db: DiaryDb = DiaryDb.getInstance(context),
) {
    private val appContext = context.applicationContext
    private val dao = db.diaryDao()

    fun diaries() = dao.getAllDiariesFlow()

    fun count() = dao.getDiaryCountFlow()

    fun earliestDate() = dao.getEarliestDiaryDateFlow()

    fun lengths() = dao.getAllDiaryLengthFlow()

    fun averageLength(start: LocalDateTime, end: LocalDateTime) =
        dao.getAverageDiaryLengthFlow(start, end)

    /**
     * 获取指定日期的日记编号，若指定日期无日记则创建并返回新创建日记的编号
     *
     * 在保存段落的事务中调用，段落写入失败时新建的日记也会回滚。
     */
    @WorkerThread
    fun getOrCreateId(date: LocalDate): Long =
        dao.getDiaryIdByDate(date) ?: dao.insertDiary(DiaryEntity(diaryDate = date))

    /**
     * 修改日记日期
     *
     * 目标日期已被占用时只返回冲突信息，等待用户确认。
     *
     * @param diary 需要修改日期的日记
     * @param targetDate 需要修改到的日期
     * @return 日期修改结果
     */
    suspend fun changeDate(diary: DiaryEntity, targetDate: LocalDate): DiaryDateChange =
        db.withTransaction {
            if (diary.diaryDate == targetDate) return@withTransaction DiaryDateChange.Unchanged
            if (!isCurrent(diary)) return@withTransaction DiaryDateChange.Stale

            val targetId = dao.getDiaryIdByDate(targetDate)
            if (targetId != null) {
                return@withTransaction DiaryDateChange.Conflict(
                    diary,
                    DiaryEntity(targetId, targetDate)
                )
            }
            dao.updateDiary(diary.copy(diaryDate = targetDate))
            DiaryDateChange.Changed
        }

    /**
     * 修改日记日期时产生日期冲突，提示用户是否进行合并
     *
     * 确认期间任一日记被删除或改期时取消合并，防止操作同日期的新日记。
     *
     * @param conflict 包含原日记和目标日期日记的对象
     */
    suspend fun merge(conflict: DiaryDateChange.Conflict): Boolean = db.withTransaction {
        val source = conflict.source
        val target = conflict.target
        if (source.diaryId == target.diaryId || !isCurrent(source) || !isCurrent(target)) {
            return@withTransaction false
        }
        // 先转移所有段落再删除空日记，避免外键级联删除段落、媒体、位置和情绪标签。
        dao.moveParagraphs(source.diaryId, target.diaryId)
        dao.deleteDiary(source)
        true
    }

    /**
     * 判断数据库中同日期的日记编号是否与本身的编号相等，若不相等则表明数据不一致，取消日记合并
     */
    private fun isCurrent(diary: DiaryEntity) =
        dao.getDiaryIdByDate(diary.diaryDate) == diary.diaryId

    /**
     * 删除日记
     */
    suspend fun delete(diary: DiaryEntity) {
        val files = db.withTransaction {
            val uris = db.mediaDao().getMediaUriByDiaryId(diary.diaryId)
            dao.deleteDiary(diary)
            uris
        }
        db.mediaDao().deleteUnreferencedFiles(appContext, files)
    }
}
