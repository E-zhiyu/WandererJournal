package com.wanderer.journal.helpers.file.compress

import kotlin.math.roundToInt
import kotlin.math.sqrt

internal data class CompressionSize(val width: Int, val height: Int, val sampleSize: Int)

/** 比例作用于宽高，编码质量不影响尺寸。保留长边、总像素及解码峰值限制。 */
internal fun compressionSize(
    width: Int,
    height: Int,
    scalePercent: Int,
    heapBytes: Long = Runtime.getRuntime().maxMemory()
): CompressionSize {
    require(width > 0 && height > 0 && scalePercent in 1..100)
    val pixels = width.toDouble() * height
    val maxPixels = minOf(8_000_000.0, heapBytes / 32.0)
    val limit = minOf(1.0, 4096.0 / maxOf(width, height), sqrt(maxPixels / pixels))
    val scale = minOf(limit, scalePercent / 100.0)

    // 先按 2 的幂采样，再精确缩放。保留原图和目标位图同时存在时的内存余量。
    var sample = 1
    while (sample * 2.0 * scale <= 1 || pixels / sample / sample > maxPixels * 2) {
        sample *= 2
    }
    val finalScale = minOf(scale, 1.0 / sample)
    return CompressionSize(
        width = (width * finalScale).roundToInt().coerceAtLeast(1),
        height = (height * finalScale).roundToInt().coerceAtLeast(1),
        sampleSize = sample
    )
}
