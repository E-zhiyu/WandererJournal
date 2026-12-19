package com.wanderer.journal.data.save.db.services

import android.content.Context
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.helpers.file.deleteFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DiaryService {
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
}