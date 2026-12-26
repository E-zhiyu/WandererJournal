package com.wanderer.journal.data.save.db.services

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import android.util.Log
import com.wanderer.journal.auxiliary.enums.DirectoryPaths
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import com.wanderer.journal.data.save.db.daos.MediaDao
import com.wanderer.journal.helpers.file.deleteFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import java.io.File

/** 给旧版 SQLite 的 999 个绑定参数上限留出余量。 */
internal const val SQL_BATCH_SIZE = 900

/** 在数据库事务结束后清理私有媒体，仍被其他段落引用的文件必须保留。 */
internal suspend fun MediaDao.deleteUnreferencedFiles(context: Context, uris: List<Uri>) {
    if (uris.isEmpty()) return
    withContext(NonCancellable + Dispatchers.IO) {
        try {
            val directory = DirectoryPaths.MEDIA.getDir(context)?.canonicalFile ?: return@withContext
            for (batch in uris.distinct().chunked(SQL_BATCH_SIZE)) {
                val retained = getReferencedUris(batch).toSet()
                for (uri in batch) {
                    if (uri in retained || uri.scheme != ContentResolver.SCHEME_FILE) continue
                    val file = File(uri.path ?: continue)
                    if (file.canonicalFile.parentFile == directory) deleteFile(uri, context)
                }
            }
        } catch (e: Exception) {
            // 记录已提交，文件清理失败不应导致调用方重复发送段落。
            Log.e(LogTags.FILE_HELPER.n(), "清理未引用的媒体文件失败", e)
        }
    }
}
