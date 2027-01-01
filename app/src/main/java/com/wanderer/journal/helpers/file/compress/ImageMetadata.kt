package com.wanderer.journal.helpers.file.compress

import com.wanderer.journal.R
import java.io.File
import java.io.RandomAccessFile
import java.util.zip.CRC32

internal data class FilePart(val offset: Long, val length: Long) {
    val end get() = offset + length
}

internal fun checkImage(condition: Boolean) {
    if (!condition) throw CompressionException(R.string.media_compress_error_image_structure)
}

/**
 * 同格式沿用原始区段。跨格式直接迁移 TIFF 内容，包括未知标签、缩略图及 MakerNote。
 * 返回 false 仅表示 EXIF 不能完整迁移，结构损坏、动图、读写错误均直接中止。
 */
internal fun restoreImageMetadata(
    source: File,
    encoded: File,
    target: File,
    metadata: SourceMetadata,
    format: ImageFormat,
    width: Int,
    height: Int
): Boolean {
    val converting = metadata.format != format
    val exif = metadata.exif.takeIf { converting }
    // JPEG 的段长包含两字节长度及六字节 Exif 前缀。
    if (converting && metadata.incompatibleExif) return false
    if (format == ImageFormat.JPEG && exif != null && exif.length > 65527) return false

    RandomAccessFile(source, "r").use { original ->
        RandomAccessFile(encoded, "r").use { pixels ->
            RandomAccessFile(target, "rw").use { output ->
                output.setLength(0)
                val writer = ImageWriter(original, pixels, output)
                when (format) {
                    ImageFormat.JPEG -> if (metadata.jpeg != null) {
                        writer.writeJpeg(metadata.jpeg)
                    } else {
                        writer.writeNewJpeg(exif)
                    }
                    ImageFormat.PNG -> writer.writePng(metadata, exif)
                    ImageFormat.WEBP -> writer.writeWebp(metadata, exif, width, height)
                }
                return writer.verifyMetadata(metadata.exif)
            }
        }
    }
}

internal class ImageWriter(
    val original: RandomAccessFile,
    val pixels: RandomAccessFile,
    val output: RandomAccessFile
) {
    private val copies = mutableListOf<Pair<FilePart, Long>>()
    private val buffer = ByteArray(64 * 1024)

    fun copyMetadata(part: FilePart, crc: CRC32? = null) {
        copies += part to output.filePointer
        copy(original, part, crc)
    }

    fun copyPixels(part: FilePart) = copy(pixels, part)

    private fun copy(input: RandomAccessFile, part: FilePart, crc: CRC32? = null) {
        checkImage(part.offset >= 0 && part.length >= 0 && part.end <= input.length())
        input.seek(part.offset)
        var remaining = part.length
        while (remaining > 0) {
            val count = minOf(remaining, buffer.size.toLong()).toInt()
            input.readFully(buffer, 0, count)
            crc?.update(buffer, 0, count)
            output.write(buffer, 0, count)
            remaining -= count
        }
    }

    fun verifyMetadata(exif: FilePart?): Boolean {
        val actual = buffer.copyOf()
        for ([part, position] in copies) {
            original.seek(part.offset)
            output.seek(position)
            var remaining = part.length
            while (remaining > 0) {
                val count = minOf(remaining, buffer.size.toLong()).toInt()
                original.readFully(buffer, 0, count)
                output.readFully(actual, 0, count)
                if (!buffer.contentEquals(actual)) {
                    // 只有 EXIF 可以经明确授权舍弃，其他区段校验失败仍须中止。
                    if (exif != null && part.offset <= exif.offset && exif.end <= part.end) return false
                    throw CompressionException(R.string.media_compress_error_metadata)
                }
                remaining -= count
            }
        }
        return true
    }
}

private fun ImageWriter.writeNewJpeg(exif: FilePart?) {
    checkImage(pixels.readUnsignedShort() == 0xffd8)
    output.writeShort(0xffd8)
    if (exif != null) {
        output.writeShort(0xffe1)
        output.writeShort(exif.length.toInt() + 8)
        output.write(exifPrefix)
        copyMetadata(exif)
    }
    copyPixels(FilePart(2, pixels.length() - 2))
}

private val pngMetadata = setOf("eXIf", "iTXt", "tEXt", "zTXt", "pHYs", "tIME")

private fun ImageWriter.writePng(source: SourceMetadata, exif: FilePart?) {
    val encoded = pixels.chunks(webp = false)
    output.writeLong(PNG_SIGNATURE)
    var inserted = false
    for ((name, part) in encoded) {
        if (name == "IDAT" && !inserted) {
            if (source.format == ImageFormat.PNG) {
                source.chunks.filter { it.name in pngMetadata }.forEach { copyMetadata(it.part) }
            } else if (exif != null) {
                checkImage(exif.length <= Int.MAX_VALUE)
                val type = "eXIf".toByteArray(Charsets.US_ASCII)
                val crc = CRC32().apply { update(type) }
                output.writeInt(exif.length.toInt())
                output.write(type)
                copyMetadata(exif, crc)
                output.writeInt(crc.value.toInt())
            }
            inserted = true
        }
        if (name !in pngMetadata) copyPixels(part)
    }
    checkImage(inserted)
    if (source.format == ImageFormat.PNG) {
        val end = source.chunks.last().part.end
        if (end < original.length()) copyMetadata(FilePart(end, original.length() - end))
    }
}

private fun RandomAccessFile.writeUIntLE(value: Long) {
    checkImage(value in 0..0xffffffffL)
    writeInt(Integer.reverseBytes(value.toInt()))
}

private fun RandomAccessFile.write24(value: Int) {
    checkImage(value in 0..0xffffff)
    writeByte(value)
    writeByte(value ushr 8)
    writeByte(value ushr 16)
}

private fun ImageWriter.writeWebp(source: SourceMetadata, exif: FilePart?, width: Int, height: Int) {
    val metadata = if (source.format == ImageFormat.WEBP) {
        source.chunks.filter { it.name == "EXIF" || it.name == "XMP " }
    } else emptyList()
    val encoded = pixels.chunks(webp = true)
    checkImage(encoded.any { it.name == "VP8 " || it.name == "VP8L" })
    if (metadata.isEmpty() && exif == null) {
        copyPixels(FilePart(0, pixels.length()))
        return
    }

    // 简单 WebP 加入 EXIF 后也需要扩展头。透明度、ICC 标志取自新编码的图像。
    var flags = 0
    encoded.firstOrNull { it.name == "VP8X" }?.let {
        pixels.seek(it.part.offset + 8)
        flags = pixels.readUnsignedByte() and 0x30
    }
    encoded.firstOrNull { it.name == "VP8L" }?.let {
        pixels.seek(it.part.offset + 12)
        flags = flags or (pixels.readUnsignedByte() and 0x10)
    }
    if (exif != null || metadata.any { it.name == "EXIF" }) flags = flags or 0x08
    if (metadata.any { it.name == "XMP " }) flags = flags or 0x04
    output.writeBytes("RIFF")
    output.writeInt(0)
    output.writeBytes("WEBPVP8X")
    output.writeUIntLE(10)
    output.writeUIntLE(flags.toLong())
    output.write24(width - 1)
    output.write24(height - 1)
    for ((name, part) in encoded) {
        if (name != "VP8X" && name != "EXIF" && name != "XMP ") {
            copyPixels(part)
        }
    }
    metadata.forEach { copyMetadata(it.part) }
    if (exif != null) {
        output.writeBytes("EXIF")
        output.writeUIntLE(exif.length)
        copyMetadata(exif)
        if (exif.length % 2 != 0L) output.writeByte(0)
    }
    output.seek(4)
    output.writeUIntLE(output.length() - 8)
}
