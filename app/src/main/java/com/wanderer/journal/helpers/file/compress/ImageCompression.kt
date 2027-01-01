package com.wanderer.journal.helpers.file.compress

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Matrix
import android.os.Build
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale
import androidx.exifinterface.media.ExifInterface
import com.wanderer.journal.R
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.io.File
import java.io.IOException

internal data class CompressionOptions(
    val scalePercent: Int = 100,
    val quality: Int = 80,
    val jpegBackground: Int = Color.WHITE
)

internal data class CompressionPreview(
    val originalBytes: Long,
    val targetBytes: Long,
    val format: ImageFormat,
    val width: Int,
    val height: Int,
    val losesExif: Boolean,
    val outputName: String
) {
    val isSmaller get() = targetBytes in 1 until originalBytes
    fun canReplace(allowExifLoss: Boolean) = isSmaller && (!losesExif || allowExifLoss)
}

internal data class CompressionComparison(
    val original: ImageFormat,
    val hasTransparency: Boolean,
    val hasHdr: Boolean,
    val sizeLimited: Boolean,
    val previews: Map<ImageFormat, CompressionPreview> = emptyMap(),
    val errors: Map<ImageFormat, Int> = emptyMap()
)

// Bitmap.compress 无法在编码中途取消。一次解码、依次编码，松开锁后再等待用户确认。
private val encoderLock = Mutex()

internal suspend fun prepareCompression(
    source: File,
    candidates: Map<ImageFormat, File>,
    options: CompressionOptions,
    onProgress: suspend (CompressionComparison) -> Unit
): CompressionComparison = encoderLock.withLock {
    require(options.quality in 1..100 && options.scalePercent in 1..100)
    currentCoroutineContext().ensureActive()
    val bounds = readBounds(source)
    val original = ImageFormat.entries.firstOrNull { it.mime == bounds.outMimeType }
        ?: throw CompressionException(R.string.media_compress_error_unsupported_format)
    val metadata = readMetadata(source, original)
    val orientation = try {
        val exif = ExifInterface(source)
        Orientation(exif.rotationDegrees, exif.isFlipped)
    } catch (_: IOException) {
        Orientation(0, false)
    }
    val size = compressionSize(bounds.outWidth, bounds.outHeight, options.scalePercent)
    val limited = size.width + 0.5 < bounds.outWidth * (options.scalePercent / 100.0) ||
        size.height + 0.5 < bounds.outHeight * (options.scalePercent / 100.0)
    val decodeOptions = BitmapFactory.Options().apply { inSampleSize = size.sampleSize }
    val decoded = BitmapFactory.decodeFile(source.path, decodeOptions)
        ?: throw CompressionException(R.string.media_compress_error_decode)
    try {
        currentCoroutineContext().ensureActive()
        val gainmap = Build.VERSION.SDK_INT >= 34 && decoded.hasGainmap()
        // JPEG 的原始增益图及其 XMP、MPF 由 writeJpeg 迁移，避免二次有损编码。
        if (Build.VERSION.SDK_INT >= 34 && gainmap) decoded.gainmap = null
        val scaled = decoded.scale(size.width, size.height, filter = true)
        if (scaled !== decoded) decoded.recycle()
        try {
            val transparent = scaled.hasTransparentPixels()
            var result = CompressionComparison(original, transparent, gainmap || metadata.hdr, limited)
            onProgress(result)
            val encoded = File.createTempFile(".pixels-", ".tmp", candidates.getValue(original).parentFile)
            try {
                for (format in listOf(original) + (ImageFormat.entries - original)) {
                    currentCoroutineContext().ensureActive()
                    result = try {
                        val preview = scaled.encodePreview(
                            source, encoded, candidates.getValue(format), metadata, format,
                            options, result, orientation
                        )
                        result.copy(previews = result.previews + (format to preview))
                    } catch (e: IOException) {
                        result.copy(errors = result.errors + (format to e.compressionErrorRes()))
                    }
                    onProgress(result)
                }
            } finally {
                encoded.delete()
            }
            result
        } finally {
            if (scaled !== decoded) scaled.recycle()
        }
    } finally {
        if (!decoded.isRecycled) decoded.recycle()
    }
}

private suspend fun Bitmap.hasTransparentPixels(): Boolean {
    if (!hasAlpha()) return false
    val row = IntArray(width)
    for (y in 0 until height) {
        currentCoroutineContext().ensureActive()
        getPixels(row, 0, width, 0, y, width, 1)
        if (row.any { it ushr 24 != 255 }) return true
    }
    return false
}

private data class Orientation(val rotation: Int, val flipped: Boolean)

private suspend fun Bitmap.encodePreview(
    source: File,
    encoded: File,
    candidate: File,
    metadata: SourceMetadata,
    format: ImageFormat,
    options: CompressionOptions,
    comparison: CompressionComparison,
    orientation: Orientation
): CompressionPreview {
    val target = format.outputFile(source)
    if (source != target && target.exists()) {
        throw CompressionException(R.string.media_compress_error_conflict)
    }
    val pixels = if (comparison.hasTransparency && format == ImageFormat.JPEG) {
        createBitmap(width, height).also {
            val canvas = Canvas(it)
            canvas.drawColor(options.jpegBackground or Color.BLACK)
            canvas.drawBitmap(this, 0f, 0f, null)
        }
    } else this
    val rotation = orientation.rotation
    val swap = rotation == 90 || rotation == 270
    val displayWidth = if (swap) height else width
    val displayHeight = if (swap) width else height
    val preserved: Boolean
    try {
        pixels.encode(encoded, format, options.quality)
        currentCoroutineContext().ensureActive()
        preserved = restoreImageMetadata(source, encoded, candidate, metadata, format, width, height)
        if (!preserved) {
            // 缺少方向标签时，把镜像和旋转写入像素。该候选文件需用户明确同意才能提交。
            if (rotation != 0 || orientation.flipped) {
                val matrix = Matrix().apply {
                    if (orientation.flipped) postScale(-1f, 1f)
                    postRotate(rotation.toFloat())
                }
                val upright = Bitmap.createBitmap(pixels, 0, 0, width, height, matrix, true)
                try {
                    upright.encode(candidate, format, options.quality)
                } finally {
                    if (upright !== pixels) upright.recycle()
                }
            } else {
                encoded.inputStream().use { input -> candidate.outputStream().use { input.copyTo(it) } }
            }
        }
    } finally {
        if (pixels !== this) pixels.recycle()
    }
    currentCoroutineContext().ensureActive()
    val result = readBounds(candidate)
    val expectedWidth = if (preserved) width else displayWidth
    val expectedHeight = if (preserved) height else displayHeight
    if (result.outMimeType != format.mime || result.outWidth != expectedWidth || result.outHeight != expectedHeight) {
        throw CompressionException(R.string.media_compress_error_invalid_output)
    }
    verifyDecode(candidate, maxOf(width, height), comparison.hasHdr && format == ImageFormat.JPEG)
    return CompressionPreview(
        source.length(), candidate.length(), format, displayWidth, displayHeight, !preserved, target.name
    )
}

private fun Bitmap.encode(file: File, format: ImageFormat, quality: Int) {
    file.outputStream().buffered().use { stream ->
        if (!compress(format.encoder(), if (format == ImageFormat.PNG) 100 else quality, stream)) {
            throw CompressionException(R.string.media_compress_error_encode)
        }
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

private fun verifyDecode(file: File, longEdge: Int, hadGainmap: Boolean) {
    val options = BitmapFactory.Options().apply {
        // 部分解码器会在降采样时忽略增益图。HDR 结果用原尺寸验证。
        if (!hadGainmap) {
            inSampleSize = Integer.highestOneBit(longEdge / 512).coerceAtLeast(1)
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
