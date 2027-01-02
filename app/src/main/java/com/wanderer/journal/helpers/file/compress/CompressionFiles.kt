package com.wanderer.journal.helpers.file.compress

import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.helpers.file.MediaFileChangedException
import com.wanderer.journal.helpers.file.installMediaFile
import com.wanderer.journal.helpers.file.updateMediaReferences
import java.io.File
import java.nio.file.FileAlreadyExistsException
import java.nio.file.Files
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
    if (preview.originalBytes != before.size() || !preview.isSmaller) {
        throw CompressionException(R.string.media_compress_error_file_changed)
    }
    Files.setLastModifiedTime(candidate.toPath(), before.lastModifiedTime())
    return try {
        installMediaFile(
            source, before, candidate, preview.targetBytes, preview.format.outputFile(source),
            database::updateMediaReferences,
        )
    } catch (e: FileAlreadyExistsException) {
        throw CompressionException(R.string.media_compress_error_conflict, e)
    } catch (e: MediaFileChangedException) {
        throw CompressionException(R.string.media_compress_error_file_changed, e)
    }
}
