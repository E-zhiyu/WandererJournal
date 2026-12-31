package com.wanderer.journal.helpers.file.compress

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.os.Build
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import com.wanderer.journal.R
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException

internal data class CompressionPreview(
    val originalBytes: Long,
    val targetBytes: Long,
    val format: ImageFormat,
    val width: Int,
    val height: Int
) {
    val isSmaller get() = targetBytes in 1 until originalBytes
}

// Bitmap.compress 无法在编码中途取消，防止拖动滑动条时旧任务与新任务同时持有大图。
private val encoderLock = Mutex()

internal suspend fun prepareCompression(
    source: File,
    candidate: File,
    quality: Int
): CompressionPreview = encoderLock.withLock {
    currentCoroutineContext().ensureActive()
    val bounds = readBounds(source)
    val format = when (bounds.outMimeType) {
        "image/jpeg" -> ImageFormat.JPEG
        "image/png" -> ImageFormat.PNG
        "image/webp" -> ImageFormat.WEBP
        else -> throw CompressionException(R.string.media_compress_error_unsupported_format)
    }
    val size = compressionSize(bounds.outWidth, bounds.outHeight, quality)
    val encoded = File.createTempFile(".pixels-", ".tmp", source.parentFile)
    try {
        val hadGainmap = encode(source, encoded, format, quality, size)
        currentCoroutineContext().ensureActive()
        restoreImageMetadata(source, encoded, candidate, format, size.width, size.height)
        currentCoroutineContext().ensureActive()
        val result = readBounds(candidate)
        if (result.outMimeType != bounds.outMimeType ||
            result.outWidth != size.width || result.outHeight != size.height
        ) {
            throw CompressionException(R.string.media_compress_error_invalid_output)
        }
        verifyDecode(candidate, size, hadGainmap)
        val rotation = try {
            ExifInterface(candidate).rotationDegrees
        } catch (_: IOException) {
            0
        }
        val swap = rotation == 90 || rotation == 270
        CompressionPreview(
            originalBytes = source.length(),
            targetBytes = candidate.length(),
            format = format,
            width = if (swap) size.height else size.width,
            height = if (swap) size.width else size.height
        )
    } catch (e: OutOfMemoryError) {
        throw CompressionException(R.string.media_compress_error_out_of_memory, e)
    } finally {
        encoded.delete()
    }
}

private fun readBounds(file: File): BitmapFactory.Options {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    BitmapFactory.decodeFile(file.path, options)
    if (options.outWidth <= 0 || options.outHeight <= 0) {
        throw CompressionException(R.string.media_compress_error_read_bounds)
    }
    return options
}

@Suppress("DEPRECATION")
private fun ImageFormat.encoder() = when (this) {
    ImageFormat.JPEG -> Bitmap.CompressFormat.JPEG
    ImageFormat.PNG -> Bitmap.CompressFormat.PNG
    ImageFormat.WEBP -> if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
        Bitmap.CompressFormat.WEBP_LOSSY
    } else {
        Bitmap.CompressFormat.WEBP
    }
}

private suspend fun encode(
    source: File,
    encoded: File,
    format: ImageFormat,
    quality: Int,
    size: CompressionSize
): Boolean {
    val options = BitmapFactory.Options().apply { inSampleSize = size.sampleSize }
    val decoded = BitmapFactory.decodeFile(source.path, options)
        ?: throw CompressionException(R.string.media_compress_error_decode)
    try {
        currentCoroutineContext().ensureActive()
        // 只重编码主图。原始增益图及其 XMP、MPF 由 writeJpeg 完整迁移，避免二次有损编码。
        val hasGainmap = Build.VERSION.SDK_INT >= 34 && decoded.hasGainmap()
        if (Build.VERSION.SDK_INT >= 34 && hasGainmap) decoded.gainmap = null
        val scaled = decoded.scale(size.width, size.height, filter = true)
        try {
            currentCoroutineContext().ensureActive()
            encoded.outputStream().buffered().use { stream ->
                if (!scaled.compress(format.encoder(), quality, stream)) {
                    throw CompressionException(R.string.media_compress_error_encode)
                }
            }
        } finally {
            if (scaled !== decoded) scaled.recycle()
        }
        return hasGainmap
    } finally {
        decoded.recycle()
    }
}

private fun verifyDecode(file: File, size: CompressionSize, hadGainmap: Boolean) {
    val options = BitmapFactory.Options().apply {
        // 部分解码器会在降采样时忽略增益图。HDR 结果用原尺寸验证。
        if (!hadGainmap) {
            inSampleSize = Integer.highestOneBit(maxOf(size.width, size.height) / 512).coerceAtLeast(1)
        }
    }
    val decoded = BitmapFactory.decodeFile(file.path, options)
        ?: throw CompressionException(R.string.media_compress_error_decode_output)
    try {
        if (Build.VERSION.SDK_INT >= 34 && hadGainmap && !decoded.hasGainmap()) {
            throw CompressionException(R.string.media_compress_error_gainmap)
        }
    } finally {
        decoded.recycle()
    }
}
