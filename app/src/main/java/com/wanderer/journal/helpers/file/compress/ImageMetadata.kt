package com.wanderer.journal.helpers.file.compress

import com.wanderer.journal.R
import java.io.File
import java.io.RandomAccessFile

internal enum class ImageFormat { JPEG, PNG, WEBP }

internal data class FilePart(val offset: Long, val length: Long) {
    val end get() = offset + length
}

internal fun checkImage(condition: Boolean) {
    if (!condition) throw CompressionException(R.string.media_compress_error_image_structure)
}

/**
 * 只替换图像数据。EXIF 可能包含未知的 IFD、MakerNote、缩略图和相对偏移，
 * 因此按原始字节复制整个区段，写完后再与源文件核对。
 */
internal fun restoreImageMetadata(
    source: File,
    encoded: File,
    target: File,
    format: ImageFormat,
    width: Int,
    height: Int
) {
    RandomAccessFile(source, "r").use { original ->
        RandomAccessFile(encoded, "r").use { pixels ->
            RandomAccessFile(target, "rw").use { output ->
                output.setLength(0)
                val writer = ImageWriter(original, pixels, output)
                when (format) {
                    ImageFormat.JPEG -> writer.writeJpeg()
                    ImageFormat.PNG -> writer.writePng()
                    ImageFormat.WEBP -> writer.writeWebp(width, height)
                }
                writer.verifyMetadata()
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

    fun copyMetadata(part: FilePart) {
        copies += part to output.filePointer
        copy(original, part)
    }

    fun copyPixels(part: FilePart) = copy(pixels, part)

    private fun copy(input: RandomAccessFile, part: FilePart) {
        checkImage(part.offset >= 0 && part.length >= 0 && part.end <= input.length())
        input.seek(part.offset)
        var remaining = part.length
        while (remaining > 0) {
            val count = minOf(remaining, buffer.size.toLong()).toInt()
            input.readFully(buffer, 0, count)
            output.write(buffer, 0, count)
            remaining -= count
        }
    }

    fun verifyMetadata() {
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
                    throw CompressionException(R.string.media_compress_error_metadata)
                }
                remaining -= count
            }
        }
    }
}

private data class Chunk(val name: String, val part: FilePart)

private fun RandomAccessFile.fourCC() = String(ByteArray(4).also { readFully(it) }, Charsets.US_ASCII)

private fun RandomAccessFile.chunks(webp: Boolean): List<Chunk> {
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
        val name: String
        val size: Long
        if (webp) {
            name = fourCC()
            val length = readUIntLE()
            size = 8 + length + length % 2
        } else {
            val length = readInt()
            checkImage(length >= 0)
            name = fourCC()
            size = 12L + length
        }
        checkImage(start + size <= end && chunks.size < 100_000)
        if (name == "acTL" || name == "ANIM" || name == "ANMF") {
            throw CompressionException(R.string.media_compress_error_animated)
        }
        chunks += Chunk(name, FilePart(start, size))
        seek(start + size)
    }
    if (!webp) checkImage(chunks.firstOrNull()?.name == "IHDR" && chunks.last().name == "IEND")
    return chunks
}

private const val PNG_SIGNATURE = -8552249625308161526L // 89 50 4E 47 0D 0A 1A 0A
private val pngMetadata = setOf("eXIf", "iTXt", "tEXt", "zTXt", "pHYs", "tIME")

private fun ImageWriter.writePng() {
    val chunks = original.chunks(webp = false)
    original.seek(24) // IHDR 位深
    if (original.readUnsignedByte() > 8 || chunks.any { it.name == "cICP" }) {
        throw CompressionException(R.string.media_compress_error_png_color)
    }
    val encoded = pixels.chunks(webp = false)
    output.writeLong(PNG_SIGNATURE)
    var inserted = false
    for ((name, part) in encoded) {
        if (name == "IDAT" && !inserted) {
            // 包含 CRC 和旧式文本 EXIF，避免重新序列化。
            chunks.filter { it.name in pngMetadata }.forEach { copyMetadata(it.part) }
            inserted = true
        }
        if (name !in pngMetadata) copyPixels(part)
    }
    checkImage(inserted)
}

private fun RandomAccessFile.readUIntLE() = Integer.reverseBytes(readInt()).toLong() and 0xffffffffL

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

private fun ImageWriter.writeWebp(width: Int, height: Int) {
    val metadata = original.chunks(webp = true).filter { it.name == "EXIF" || it.name == "XMP " }
    val encoded = pixels.chunks(webp = true)
    checkImage(encoded.any { it.name == "VP8 " || it.name == "VP8L" })
    if (metadata.isEmpty()) {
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
    if (metadata.any { it.name == "EXIF" }) flags = flags or 0x08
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
    output.seek(4)
    output.writeUIntLE(output.length() - 8)
}
