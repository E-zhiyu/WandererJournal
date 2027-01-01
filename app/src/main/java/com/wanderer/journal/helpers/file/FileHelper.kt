package com.wanderer.journal.helpers.file

import android.content.ActivityNotFoundException
import android.content.ClipData
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.enums.DirectoryPaths
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.BufferedReader
import java.io.BufferedWriter
import java.io.File
import java.io.FileOutputStream
import java.io.FileReader
import java.io.FileWriter
import java.time.LocalDateTime
import java.util.Locale

private const val BACKUP_FILE_NAME = "Wanderer Journal Backup"

// ==================== 文件名 / 扩展名 ====================

/**
 * 获取文件扩展名
 */
fun getFileExtension(fileName: String): String? {
    val lastDotIndex = fileName.lastIndexOf('.')
    return if (lastDotIndex > 0 && lastDotIndex < fileName.length - 1) {
        fileName.substring(lastDotIndex + 1)
    } else null
}

/**
 * 生成备份文件名称
 */
fun generateBackupFileName(): String = String.format(
    Locale.getDefault(),
    "%s_%s.zip",
    BACKUP_FILE_NAME,
    LocalDateTime.now().format(CustomDateTimeFormatter.Backup)
)

/**
 * 通过 [Uri] 获取某个文件的 mineType
 *
 * @param context 上下文
 * @param uri 需要获取 mineType 的文件的 [Uri]，支持 file 和 content 两种类型
 */
fun detectMimeType(context: Context, uri: Uri): String {
    return when (uri.scheme) {
        ContentResolver.SCHEME_CONTENT ->
            context.contentResolver.getType(uri)

        ContentResolver.SCHEME_FILE ->
            MimeTypeMap.getSingleton().getMimeTypeFromExtension(
                MimeTypeMap.getFileExtensionFromUrl(uri.toString()).lowercase()
            )

        else -> null
    } ?: "*/*"
}

// ==================== 分享 ====================

/** 分享单个文件，文件检查和 FileProvider 的路径解析在后台完成。 */
suspend fun shareFile(context: Context, targetFile: File?, intentType: String) {
    val chooser = withContext(Dispatchers.IO) {
        createFileShareChooser(context, targetFile, intentType)
    }
    withContext(Dispatchers.Main.immediate) {
        try {
            context.startActivity(chooser)
        } catch (e: ActivityNotFoundException) {
            throw IllegalStateException(context.getString(R.string.share_error_no_app), e)
        }
    }
}

internal fun createFileShareChooser(context: Context, targetFile: File?, intentType: String): Intent {
    if (targetFile == null || !targetFile.isFile) {
        throw RuntimeException(context.getString(R.string.share_error_file_missing))
    }

    val contentUri = FileProvider.getUriForFile(
        context,
        context.packageName + ".fileprovider",
        targetFile
    )

    val shareIntent = Intent(Intent.ACTION_SEND).apply {
        type = intentType
        putExtra(Intent.EXTRA_STREAM, contentUri)
        // createChooser 只从 ClipData 或 data 传递 URI 授权。预览面板也需要读取原图。
        clipData = ClipData.newUri(context.contentResolver, targetFile.name, contentUri)
        addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
    }
    return Intent.createChooser(shareIntent, targetFile.name)
}

// ==================== 删除 / 移动 / 复制 ====================

/**
 * 删除文件
 */
suspend fun deleteFile(uri: Uri, context: Context) = withContext(Dispatchers.IO) {
    when (uri.scheme) {
        ContentResolver.SCHEME_FILE -> {
            // 绝对路径的 file:// 协议临时文件
            val path = uri.path ?: return@withContext
            val file = File(path)
            if (file.exists()) {
                file.delete()
            }
        }

        ContentResolver.SCHEME_CONTENT -> {
            // FileProvider 生成的 content:// 协议临时文件
            try {
                context.contentResolver.delete(uri, null, null)
            } catch (_: UnsupportedOperationException) {
                // 部分文件提供方不支持删除。
            }
        }
    }
}

/**
 * 复制文件
 *
 * @param buffer 缓冲区，用于复制多个文件时共享，减小内存压力
 * @return 复制成功则返回复制成功的文件，失败则返回 null
 */
suspend fun copyFile(
    context: Context,
    uri: Uri,
    targetDir: File?,
    buffer: ByteArray? = null
): File? = withContext(Dispatchers.IO) {
    if (targetDir == null || !targetDir.exists()) {
        return@withContext null
    }

    // 获取或生成文件名
    var fileName: String? = null
    val documentFile = DocumentFile.fromSingleUri(context, uri)
    if (documentFile?.exists() == true) {
        fileName = documentFile.name
    }
    if (fileName == null) {
        fileName = "copied_media_${System.currentTimeMillis()}.jpg"
    }

    // 同名媒体也要独立保存，不能覆盖其他段落的文件。
    val input = context.contentResolver.openInputStream(uri) ?: return@withContext null
    input.use { inputStream ->
        val requested = File(targetDir, File(fileName).name)
        val targetFile = if (requested.createNewFile()) {
            requested
        } else {
            val suffix = requested.extension.takeIf { it.isNotEmpty() }?.let { ".$it" }.orEmpty()
            File.createTempFile("media_", suffix, targetDir)
        }

        try {
            FileOutputStream(targetFile).use { outputStream ->
                val buf = buffer ?: ByteArray(1024 * 32)
                while (true) {
                    val read = inputStream.read(buf)
                    if (read < 0) break
                    outputStream.write(buf, 0, read)
                }
            }
            targetFile
        } catch (e: Exception) {
            targetFile.delete()
            throw e
        }
    }
}

// ==================== 读取 ====================

/**
 * 通过 Uri 获取文件大小，单位为 B
 */
suspend fun getFileSizeByUri(context: Context?, uri: Uri?): Long = withContext(Dispatchers.IO) {
    if (context == null || uri == null) return@withContext -1L

    when (uri.scheme) {
        ContentResolver.SCHEME_CONTENT -> {
            context.contentResolver.query(
                uri, arrayOf(OpenableColumns.SIZE), null, null, null
            )?.use { cursor ->
                if (cursor.moveToFirst()) {
                    val sizeIndex = cursor.getColumnIndex(OpenableColumns.SIZE)
                    if (sizeIndex != -1 && !cursor.isNull(sizeIndex)) {
                        return@withContext cursor.getLong(sizeIndex)
                    }
                }
            }
            -1L
        }

        ContentResolver.SCHEME_FILE -> {
            val file = uri.path?.let { File(it) }
            if (file?.exists() == true) file.length() else -1L
        }

        else -> -1L
    }
}

/**
 * 通过 Uri 获取文件名
 */
suspend fun getFileNameByUri(context: Context?, uri: Uri?): String? =
    withContext(Dispatchers.IO) {
        if (context == null || uri == null) return@withContext null

        when (uri.scheme) {
            ContentResolver.SCHEME_CONTENT -> {
                context.contentResolver.query(
                    uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (index != -1 && !cursor.isNull(index)) {
                            return@withContext cursor.getString(index)
                        }
                    }
                }
                null
            }

            ContentResolver.SCHEME_FILE -> {
                val path = uri.path ?: return@withContext null
                val lastSlashIndex = path.lastIndexOf('/')
                if (lastSlashIndex != -1) path.substring(lastSlashIndex + 1) else path
            }

            else -> null
        }
    }

/**
 * 根据 Uri 获取文件最后修改时间的时间戳
 */
suspend fun getLastModifyTimeByUri(context: Context?, uri: Uri?): Long =
    withContext(Dispatchers.IO) {
        if (context == null || uri == null) return@withContext -1L

        when (uri.scheme) {
            ContentResolver.SCHEME_CONTENT -> {
                context.contentResolver.query(
                    uri,
                    arrayOf(DocumentsContract.Document.COLUMN_LAST_MODIFIED),
                    null, null, null
                )?.use { cursor ->
                    if (cursor.moveToFirst()) {
                        val index = cursor.getColumnIndex(
                            DocumentsContract.Document.COLUMN_LAST_MODIFIED
                        )
                        if (index != -1 && !cursor.isNull(index)) {
                            return@withContext cursor.getLong(index)
                        }
                    }
                }
                -1L
            }

            ContentResolver.SCHEME_FILE -> {
                val file = uri.path?.let { File(it) }
                if (file?.exists() == true) file.lastModified() else -1L
            }

            else -> -1L
        }
    }

/**
 * 读取文本文件内容（File 版本）
 */
suspend fun readContent(file: File): String = withContext(Dispatchers.IO) {
    val content = StringBuilder()
    BufferedReader(FileReader(file)).use { reader ->
        var line: String?
        while (reader.readLine().also { line = it } != null) {
            content.append(line)
        }
    }
    content.toString()
}

// ==================== 写入 ====================

/**
 * 将字符串写入到临时数据文件中
 */
suspend fun writeContentToTempDataFile(context: Context, fileName: String, content: String) =
    withContext(Dispatchers.IO) {
        val tempDataDir = DirectoryPaths.DATA_TEMP.getDir(context)
        tempDataDir?.let { createFileAndWrite(it, fileName, content) }
    }

/**
 * 创建文件并写入指定的字符串
 */
suspend fun createFileAndWrite(dir: File, fileName: String, content: String) = withContext(
    Dispatchers.IO
) {
    val targetFile = File(dir, fileName)
    BufferedWriter(FileWriter(targetFile)).use { writer ->
        writer.write(content)
    }
}

// ==================== 目录清理 ====================

suspend fun clearTempDataDir(context: Context) {
    clearDir(DirectoryPaths.DATA_TEMP.getDir(context))
}

suspend fun clearMediaDir(context: Context) {
    clearDir(DirectoryPaths.MEDIA.getDir(context))
}

suspend fun clearMediaTempDir(context: Context) {
    clearDir(DirectoryPaths.MEDIA_TEMP.getDir(context))
}

/**
 * 清理某个目录
 */
suspend fun clearDir(dir: File?) = withContext(Dispatchers.IO) {
    if (dir == null || !dir.isDirectory || !dir.exists()) {
        return@withContext
    }

    val files = dir.listFiles() ?: return@withContext
    for (file in files) {
        file.delete()
    }
}
