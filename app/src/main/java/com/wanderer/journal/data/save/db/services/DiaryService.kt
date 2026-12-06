package com.wanderer.journal.data.save.db.services

import android.content.Context
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.composite.union.DiaryLengthUnionModel
import com.wanderer.journal.helpers.file.deleteFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.temporal.ChronoUnit

object DiaryService {
    /**
     * 通过日期获取日记编号，没有则创建日记
     *
     * @param date    日记日期
     * @param context 上下文
     * @return 日记编号
     */
    suspend fun getOrCreateDiaryIdByDate(date: LocalDate, context: Context): Long? =
        withContext(Dispatchers.IO) {
            DiaryDb.getInstance(context).diaryDao().getOrCreateDiaryIdByDate(date)
        }

    /**
     * 删除日记并删除该日记中段落的媒体文件
     *
     * @param diary   待删除的日记对象
     * @param context 上下文
     */
    suspend fun deleteDiaryAndParagraphMedias(diary: DiaryEntity?, context: Context) =
        withContext(Dispatchers.IO) {
            diary ?: return@withContext

            val db = DiaryDb.getInstance(context)
            val diaryDao = db.diaryDao()
            val mediaDao = db.mediaDao()

            // 删除媒体文件
            val mediaUriList = mediaDao.getMediaUriByDiaryId(diary.diaryId)
            for (uri in mediaUriList) {
                deleteFile(uri, context)
            }

            // 删除数据库中的记录
            diaryDao.deleteDiary(diary)
        }

    /**
     * 获取记忆像素数据
     *
     * @param start 起始日期（包含）
     * @param end   截止日期（包含）
     * @return 一个 [Flow]，包含能够直接提交给适配器的数据模型列表
     */
    suspend fun getMemeryPixelData(
        start: LocalDate,
        end: LocalDate,
        db: DiaryDb,
    ): Flow<List<DiaryLengthUnionModel?>> = withContext(Dispatchers.IO) {
        val diaryDao = db.diaryDao()
        diaryDao.getDiaryLengthFlow(start, end)
            .map { withDiaryModelList ->
                // 将数据放到哈希表中
                val dateMap = withDiaryModelList.associate { it.diaryDate to it.diaryLength }

                val resultList = mutableListOf<DiaryLengthUnionModel?>()

                // 填充头部 null 对象，使开始日期对齐（例如：星期一对齐到下标为 0）
                val dayOfWeekValue = start.dayOfWeek.value
                val nullCount = dayOfWeekValue - 1
                repeat(nullCount) {
                    resultList.add(null)
                }

                // 遍历哈希表填充没有记日记的天
                val dateDiff = ChronoUnit.DAYS.between(start, end)
                for (i in 0..dateDiff) {
                    val date = start.plusDays(i)
                    val paragraphCount = dateMap[date]
                    resultList.add(DiaryLengthUnionModel(date, paragraphCount ?: 0))
                }

                resultList
            }
    }
}