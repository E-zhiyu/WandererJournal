package com.wanderer.journal.helpers.file.compress

import com.wanderer.journal.R
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.CRC32

internal enum class ImageFormat(val mime: String, val extension: String) {
    JPEG("image/jpeg", "jpg"), PNG("image/png", "png"), WEBP("image/webp", "webp");

    fun outputFile(source: File): File {
        val ext = source.extension.lowercase()
        if (ext == extension || this == JPEG && ext == "jpeg") return source
        return source.resolveSibling("${source.nameWithoutExtension}.$extension")
    }
}

internal data class Chunk(val name: String, val part: FilePart) {
    val payload get() = part.offset + 8
}

/** exif 指向原始 TIFF 字节。跨容器只更换外层封装，不按已知标签重建 EXIF。 */
internal data class SourceMetadata(
    val format: ImageFormat,
    val jpeg: Jpeg?,
    val chunks: List<Chunk>,
    val exif: FilePart?,
    val incompatibleExif: Boolean,
    val hdr: Boolean
)

internal const val PNG_SIGNATURE = -8552249625308161526L
internal val exifPrefix = "Exif\u0000\u0000".toByteArray(Charsets.US_ASCII)

private fun RandomAccessFile.bytesAt(start: Long, size: Int): ByteArray {
    seek(start)
    return ByteArray(size).also { readFully(it) }
}

internal fun readMetadata(source: File, format: ImageFormat): SourceMetadata =
    RandomAccessFile(source, "r").use { file ->
        val jpeg = if (format == ImageFormat.JPEG) file.readJpeg() else null
        val chunks = if (jpeg == null) file.chunks(format == ImageFormat.WEBP) else emptyList()
        val exif = mutableListOf<FilePart>()
        var incompatible = false
        var hdr = false
        jpeg?.metadata?.forEach { part ->
            file.seek(part.offset)
            val marker = file.readUnsignedShort()
            if (marker != 0xffe1 && marker != 0xffe2) return@forEach
            val start = part.offset + 4
            val size = (part.length - 4).toInt()
            val prefix = file.bytesAt(start, minOf(size, 6))
            if (marker == 0xffe1 && prefix.contentEquals(exifPrefix)) {
                exif += FilePart(start + 6, part.length - 10)
            } else if (!hdr) {
                // 部分系统在采样解码时不返回增益图，额外检查 Ultra HDR 的 XMP 和 ISO 标记。
                val header = String(file.bytesAt(start, size), Charsets.ISO_8859_1)
                hdr = "http://ns.adobe.com/hdr-gain-map/1.0/" in header ||
                    "urn:iso:std:iso:ts:21496:-1" in header
            }
        }
        for (chunk in chunks) {
            when (chunk.name) {
                "eXIf", "EXIF" -> {
                    val length = if (format == ImageFormat.PNG) chunk.part.length - 12 else {
                        file.seek(chunk.part.offset + 4)
                        file.readUIntLE()
                    }
                    val prefix = if (length >= 6 && file.bytesAt(chunk.payload, 6).contentEquals(exifPrefix)) 6 else 0
                    exif += FilePart(chunk.payload + prefix, length - prefix)
                }
                "iTXt", "tEXt", "zTXt" -> {
                    val name = String(file.bytesAt(chunk.payload, minOf(80L, chunk.part.length - 12).toInt()), Charsets.ISO_8859_1)
                    if (name.startsWith("Raw profile type exif", ignoreCase = true)) incompatible = true
                }
            }
        }
        // 单个目标 EXIF 区段无法可靠表示分片、重复或非标准文本中存放的 EXIF。
        val tiff = exif.singleOrNull()
        if (tiff != null) {
            file.seek(tiff.offset)
            if (tiff.length < 8 || file.readInt() !in setOf(0x49492a00, 0x4d4d002a)) incompatible = true
        }
        SourceMetadata(format, jpeg, chunks, tiff, incompatible || exif.size > 1, hdr)
    }

internal fun RandomAccessFile.readUIntLE() = Integer.reverseBytes(readInt()).toLong() and 0xffffffffL

private fun RandomAccessFile.fourCC() = String(ByteArray(4).also { readFully(it) }, Charsets.US_ASCII)

private fun rejectAnimation(): Nothing = throw CompressionException(R.string.media_compress_error_animated)

internal fun RandomAccessFile.chunks(webp: Boolean): List<Chunk> {
    seek(0)
    val end = length()
    if (webp) {
        checkImage(fourCC() == "RIFF" && readUIntLE() + 8 == end && fourCC() == "WEBP")
    } else {
        checkImage(readLong() == PNG_SIGNATURE)
    }
    val chunks = mutableListOf<Chunk>()
    while (filePointer < end) {
        val start = filePointer
        checkImage(end - start >= 8 && chunks.size < 100_000)
        val chunk = if (webp) {
            val name = fourCC()
            val size = readUIntLE()
            checkImage(start + 8 + size + size % 2 <= end)
            if (name == "ANIM" || name == "ANMF" ||
                name == "VP8X" && size > 0 && readUnsignedByte() and 2 != 0
            ) rejectAnimation()
            Chunk(name, FilePart(start, 8 + size + size % 2))
        } else {
            val size = readInt()
            checkImage(size >= 0 && start + 12L + size <= end)
            Chunk(fourCC(), FilePart(start, 12L + size))
        }
        chunks += chunk
        seek(chunk.part.end)
        // IEND 后可能有厂商附加数据，不能再按 PNG 块解析。
        if (!webp && chunk.name == "IEND") break
    }
    if (!webp) validatePng(chunks)
    return chunks
}

private fun RandomAccessFile.validatePng(chunks: List<Chunk>) {
    val header = chunks.firstOrNull()
    checkImage(header?.name == "IHDR" && header.part.length == 25L)
    checkImage(chunks.last().name == "IEND" && chunks.last().part.length == 12L)
    checkImage(chunks.count { it.name == "IHDR" } == 1)
    val firstData = chunks.indexOfFirst { it.name == "IDAT" }
    checkImage(firstData > 0)
    val animation = chunks.filter { it.name == "acTL" }
    val frames = chunks.filter { it.name == "fcTL" }
    if (chunks.any { it.name == "fdAT" } || frames.size > 1) rejectAnimation()
    if (animation.isNotEmpty() || frames.isNotEmpty()) {
        val control = animation.singleOrNull() ?: rejectAnimation()
        val frame = frames.singleOrNull() ?: rejectAnimation()
        // 仅允许默认图就是唯一帧的 APNG，不能把独立封面当成动画内容。
        checkImage(control.part.length == 20L && frame.part.length == 38L)
        if (control.payload >= frame.payload || frame.payload >= chunks[firstData].payload) rejectAnimation()
        for (chunk in listOf(control, frame)) {
            val crc = CRC32().apply { update(bytesAt(chunk.part.offset + 4, chunk.part.length.toInt() - 8)) }
            checkImage(crc.value.toInt() == readInt())
        }
        seek(control.payload)
        if (readInt() != 1) rejectAnimation()
        seek(chunks.first().payload)
        val width = readInt()
        val height = readInt()
        seek(frame.payload)
        checkImage(readInt() == 0 && readInt() == width && readInt() == height && readLong() == 0L)
        skipBytes(4)
        checkImage(readUnsignedByte() <= 2 && readUnsignedByte() <= 1)
    }
    seek(24)
    if (readUnsignedByte() > 8 || chunks.any { it.name == "cICP" }) {
        throw CompressionException(R.string.media_compress_error_png_color)
    }
}
