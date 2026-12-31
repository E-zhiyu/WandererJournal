package com.wanderer.journal.helpers.file.compress

import com.wanderer.journal.R
import java.io.RandomAccessFile
import java.nio.ByteBuffer
import java.nio.ByteOrder

private data class Jpeg(
    val metadata: List<FilePart>,
    val end: Long
)

/**
 * 解析主图，跳过熵编码数据中的 FF 00 和重启标记。渐进式 JPEG 可以有多个扫描段。
 * 不能简单搜索第一个 FF D9，EXIF 缩略图本身就可能是 JPEG。
 */
private fun RandomAccessFile.readJpeg(): Jpeg {
    seek(0)
    checkImage(readUnsignedShort() == 0xffd8)
    val metadata = mutableListOf<FilePart>()
    val buffer = ByteArray(64 * 1024)
    val length = length()
    var scanned = false
    while (true) {
        checkImage(readUnsignedByte() == 0xff)
        var marker = readUnsignedByte()
        while (marker == 0xff) marker = readUnsignedByte()
        if (marker == 0xd9) {
            checkImage(scanned)
            return Jpeg(metadata, filePointer)
        }
        val offset = filePointer - 2
        val size = readUnsignedShort()
        checkImage(size >= 2 && offset + 2 + size <= length)
        if (marker in 0xe0..0xef || marker == 0xfe) {
            checkImage(metadata.size < 16384)
            metadata += FilePart(offset, size + 2L)
        }
        seek(offset + size + 2)
        if (marker == 0xda) {
            scanned = true
            skipScan(buffer)
        }
    }
}

private fun RandomAccessFile.skipScan(buffer: ByteArray) {
    var afterFF = false
    while (true) {
        val count = read(buffer)
        checkImage(count > 0)
        for (i in 0 until count) {
            val next = buffer[i].toInt() and 0xff
            if (afterFF && next != 0 && next !in 0xd0..0xd7 && next != 0xff) {
                seek(filePointer - count + i - 1)
                return
            }
            afterFF = next == 0xff
        }
    }
}

/**
 * 使用新主图的编码段，保留原图的 APP/COM 段以及主图 EOI 后的全部内容。
 * Ultra HDR 的增益图可与主图分辨率不同，保持原画幅比例便可复用原增益图。
 */
internal fun ImageWriter.writeJpeg() {
    val source = original.readJpeg()
    val encoded = pixels.readJpeg()
    val newEnd = encoded.end - encoded.metadata.sumOf { it.length } + source.metadata.sumOf { it.length }
    output.writeShort(0xffd8)
    for (part in source.metadata) {
        original.seek(part.offset)
        val isMpf = part.length >= 8 && original.readInt().ushr(16) == 0xffe2 &&
            original.readInt() == 0x4d504600 // APP2 "MPF\0"
        if (isMpf) {
            val segment = ByteArray(part.length.toInt())
            original.seek(part.offset)
            original.readFully(segment)
            relocateMpf(segment, part.offset, output.filePointer, source.end, newEnd, original.length())
            output.write(segment)
        } else {
            copyMetadata(part)
        }
    }

    var start = 2L
    for (part in encoded.metadata) {
        copyPixels(FilePart(start, part.offset - start))
        start = part.end
    }
    copyPixels(FilePart(start, encoded.end - start))
    checkImage(output.filePointer == newEnd)
    if (source.end < original.length()) {
        copyMetadata(FilePart(source.end, original.length() - source.end))
    }
}

// MPF 的图像偏移相对本段 TIFF 头，主图大小和后续图像的偏移需要随新主图调整。
// 这里修改的是独立的 APP2 索引，绝不重写 EXIF APP1。
private fun relocateMpf(
    segment: ByteArray,
    oldStart: Long,
    newStart: Long,
    oldEnd: Long,
    newEnd: Long,
    fileSize: Long
) {
    val tiff = ByteBuffer.wrap(segment, 8, segment.size - 8).slice()
    checkImage(tiff.limit() >= 8)
    when (tiff.getShort(0).toInt()) {
        0x4949 -> tiff.order(ByteOrder.LITTLE_ENDIAN)
        0x4d4d -> tiff.order(ByteOrder.BIG_ENDIAN)
        else -> checkImage(false)
    }
    checkImage(tiff.getShort(2).toInt() == 42)
    val ifd = tiff.getInt(4)
    checkImage(ifd in 8..tiff.limit() - 2)
    val count = tiff.getShort(ifd).toInt() and 0xffff
    checkImage(ifd + 2 + 12 * count <= tiff.limit())
    val tag = (0 until count).map { ifd + 2 + 12 * it }
        .firstOrNull { (tiff.getShort(it).toInt() and 0xffff) == 0xb002 }
        ?: throw CompressionException(R.string.media_compress_error_mpf_index)
    val size = tiff.getInt(tag + 4)
    val entries = tiff.getInt(tag + 8)
    checkImage(size >= 16 && size % 16 == 0 && entries in 8..tiff.limit() - size)
    checkImage(newEnd <= 0xffffffffL)
    tiff.putInt(entries + 4, newEnd.toInt())
    for (i in 1 until size / 16) {
        val entry = entries + 16 * i
        val length = tiff.getInt(entry + 4).toLong() and 0xffffffffL
        val relative = tiff.getInt(entry + 8).toLong() and 0xffffffffL
        val absolute = oldStart + 8 + relative
        checkImage(absolute >= oldEnd && absolute + length <= fileSize)
        val adjusted = absolute - oldEnd + newEnd - newStart - 8
        checkImage(adjusted in 1..0xffffffffL)
        tiff.putInt(entry + 8, adjusted.toInt())
    }
}
