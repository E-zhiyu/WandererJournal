package com.wanderer.journal.helpers.file

import android.content.Context
import android.net.Uri
import android.webkit.MimeTypeMap
import androidx.core.net.toFile
import com.wanderer.journal.auxiliary.enums.DirectoryPaths
import com.wanderer.journal.data.save.db.DiaryDb
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
import java.nio.file.StandardCopyOption.ATOMIC_MOVE
import java.nio.file.StandardCopyOption.REPLACE_EXISTING
import java.nio.file.attribute.BasicFileAttributes

internal class MediaFileChangedException : IOException()

/** 按系统显示名保存。选图器未提供可识别的图片扩展名时，补上 MIME 对应的扩展名。 */
private suspend fun selectedImageName(context: Context, uri: Uri): String {
    val name = getFileNameByUri(context, uri)?.let { File(it).name }
        ?.takeUnless { it.isBlank() || it == "." || it == ".." }
        ?: "IMG_${System.currentTimeMillis()}"
    val types = MimeTypeMap.getSingleton()
    val extension = getFileExtension(name)?.lowercase()
    if (types.getMimeTypeFromExtension(extension)?.startsWith("image/") == true) return name

    val mime = context.contentResolver.getType(uri)?.takeIf { it.startsWith("image/") }
    val suffix = types.getExtensionFromMimeType(mime) ?: throw IOException()
    return "$name.$suffix"
}

/** 与原图同名时允许原位替换，其他文件及暂时缺失文件的日记引用都不能占用。 */
internal fun replacementTarget(source: File, name: String, reserved: Set<String>): File {
    require(name == File(name).name && name != "." && name != ".." && name.isNotBlank())
    val requested = source.resolveSibling(name)
    if (requested == source) return source

    var target = requested
    var index = 1
    while (target.exists() || target.name in reserved) {
        target = source.resolveSibling("${requested.nameWithoutExtension} (${index++}).${requested.extension}")
    }
    return target
}

/**
 * 预览和保存共用同一份原始字节。临时文件和媒体目录在同一存储区，避免跨卷移动。
 * 取消确认会取消协程并删除候选文件。返回值表示原文件是否已移除。
 */
internal suspend fun replaceMedia(
    context: Context,
    original: Uri,
    selected: Uri,
    database: DiaryDb,
    awaitConfirmation: suspend (preview: Uri, outputName: String) -> Unit,
): Boolean = withContext(Dispatchers.IO) {
    val source = original.toFile()
    val directory = checkNotNull(DirectoryPaths.MEDIA.getDir(context))
    require(source.canonicalFile.parentFile == directory.canonicalFile)
    val before = Files.readAttributes(source.toPath(), BasicFileAttributes::class.java)
    val name = selectedImageName(context, selected)
    val reserved = database.mediaDao().getAllMediaIdAndFileUris()
        .mapNotNullTo(mutableSetOf()) { it.fileUri.lastPathSegment }
    val target = replacementTarget(source, name, reserved)
    val staging = checkNotNull(DirectoryPaths.COMPRESS_TEMP.getDir(context))
    val candidate = File.createTempFile(".replace-", ".tmp", staging)
    try {
        val bytes = checkNotNull(context.contentResolver.openInputStream(selected)).use { input ->
            candidate.outputStream().use { output -> input.copyTo(output) }
        }
        if (bytes == 0L) throw IOException()
        ensureActive()
        awaitConfirmation(Uri.fromFile(candidate), target.name)
        ensureActive()
        withContext(NonCancellable) {
            installMediaFile(source, before, candidate, bytes, target, database::updateMediaReferences)
        }
    } finally {
        candidate.delete()
    }
}

/** 按文件名更新引用，兼容备份恢复前的旧路径。已被其他段落占用的名称不能合并。 */
internal fun DiaryDb.updateMediaReferences(source: File, target: File) {
    runInTransaction {
        val dao = mediaDao()
        val uris = dao.getAllMediaIdAndFileUris().map { it.fileUri }.distinct()
        if (source != target && uris.any { it.lastPathSegment == target.name }) {
            throw FileAlreadyExistsException(target.path)
        }
        val newUri = Uri.fromFile(target)
        for (uri in uris) {
            if (uri.lastPathSegment == source.name && uri != newUri) dao.replaceFileUri(uri, newUri)
        }
    }
}

/** 压缩和替换共用提交逻辑。文件操作在 Room 事务之外，事务失败时仍可恢复。 */
internal fun installMediaFile(
    source: File,
    before: BasicFileAttributes,
    candidate: File,
    expectedBytes: Long,
    target: File,
    updateReferences: (File, File) -> Unit,
): Boolean {
    fun matchesOriginal(): Boolean {
        val current = Files.readAttributes(source.toPath(), BasicFileAttributes::class.java)
        return before.size() == current.size() && before.lastModifiedTime() == current.lastModifiedTime() &&
            before.fileKey() == current.fileKey()
    }

    fun verifyFiles() {
        if (!matchesOriginal() || candidate.length() != expectedBytes) throw MediaFileChangedException()
    }

    verifyFiles()
    if (source == target) {
        // 同名时引用一直指向同一路径，先修正可能存在的旧目录，再原子覆盖。
        updateReferences(source, target)
        verifyFiles()
        Files.move(candidate.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        return true
    }

    // 先独占新文件名，避免覆盖预览期间新增的其他图片。事务提交前保留原图。
    if (!target.createNewFile()) throw FileAlreadyExistsException(target.path)
    var committed = false
    try {
        Files.move(candidate.toPath(), target.toPath(), ATOMIC_MOVE, REPLACE_EXISTING)
        updateReferences(source, target)
        committed = true
    } finally {
        if (!committed) target.delete()
    }
    // 数据库已指向新文件，原文件若在此期间又发生变化则保留。
    return try {
        matchesOriginal() && source.delete()
    } catch (_: IOException) {
        !source.exists()
    } catch (_: SecurityException) {
        false
    }
}
