package com.wanderer.journal.helpers.file.compress

import android.net.Uri
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.DiaryDb
import java.io.File
import java.io.IOException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.BasicFileAttributes

/** 返回原文件是否已被替换或移除。新文件和引用已保存但旧文件未能删除时返回 false。 */
internal fun installCompression(
    source: File,
    before: BasicFileAttributes,
    candidate: File,
    preview: CompressionPreview,
    database: DiaryDb,
    allowExifLoss: Boolean = false
): Boolean {
    if (preview.losesExif && !allowExifLoss) {
        throw CompressionException(R.string.media_compress_error_metadata)
    }
    val target = preview.format.outputFile(source)
    fun matchesOriginal(): Boolean {
        val current = Files.readAttributes(source.toPath(), BasicFileAttributes::class.java)
        return before.size() == current.size() && before.lastModifiedTime() == current.lastModifiedTime() &&
            before.fileKey() == current.fileKey()
    }

    fun checkOriginal() {
        if (!matchesOriginal() || candidate.length() != preview.targetBytes ||
            preview.originalBytes != before.size() || !preview.isSmaller
        ) throw CompressionException(R.string.media_compress_error_file_changed)
    }

    checkOriginal()
    Files.setLastModifiedTime(candidate.toPath(), before.lastModifiedTime())
    if (source == target) {
        Files.move(candidate.toPath(), source.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        return true
    }

    // 先独占新文件名，保证原子移动不会覆盖其他图片。Room 提交成功前保留原文件。
    if (!target.createNewFile()) throw CompressionException(R.string.media_compress_error_conflict)
    var committed = false
    try {
        database.runInTransaction {
            val dao = database.mediaDao()
            // 与媒体列表保持一致，备份恢复前的 URI 可能包含旧目录。
            val uris = dao.getAllMediaIdAndFileUris().map { it.fileUri }.distinct()
            if (uris.any { it.lastPathSegment == target.name }) {
                throw CompressionException(R.string.media_compress_error_conflict)
            }
            checkOriginal()
            Files.move(candidate.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
            val newUri = Uri.fromFile(target)
            for (uri in uris) {
                if (uri.lastPathSegment == source.name) dao.replaceFileUri(uri, newUri)
            }
        }
        committed = true
    } finally {
        if (!committed) target.delete()
    }
    // 数据库事务与文件系统无法一起提交，异常退出时宁可保留两份也不要产生失效引用。
    return try {
        matchesOriginal() && source.delete()
    } catch (_: IOException) {
        !source.exists()
    } catch (_: SecurityException) {
        false
    }
}
