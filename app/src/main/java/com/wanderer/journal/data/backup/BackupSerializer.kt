package com.wanderer.journal.data.backup

import android.net.Uri
import androidx.core.net.toUri
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.KSerializer
import kotlinx.serialization.descriptors.PrimitiveKind
import kotlinx.serialization.descriptors.PrimitiveSerialDescriptor
import kotlinx.serialization.descriptors.SerialDescriptor
import kotlinx.serialization.encoding.Decoder
import kotlinx.serialization.encoding.Encoder
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

/**
 * [Uri] 的序列化器
 *
 * 实现 [Uri] 和 [String] 的相互转换
 */
class UriSerializer : KSerializer<Uri> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Uri", PrimitiveKind.STRING)

    override fun serialize(encoder: Encoder, value: Uri) {
        encoder.encodeString(value.toString())
    }

    override fun deserialize(decoder: Decoder): Uri {
        return decoder.decodeString().toUri()
    }
}

/**
 * [LocalDate] 的序列化器。
 *
 * 实现 [LocalDate] 与 [Long] 毫秒级时间戳的互相转换
 */
object LocalDateMillisSerializer : KSerializer<LocalDate> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.LONG)

    override fun serialize(encoder: Encoder, value: LocalDate) {
        val millis = value.atStartOfDay(ZoneOffset.UTC)
            .toInstant()
            .toEpochMilli()
        encoder.encodeLong(millis)
    }

    override fun deserialize(decoder: Decoder): LocalDate {
        val millis = decoder.decodeLong()
        return Instant.ofEpochMilli(millis)
            .atZone(ZoneOffset.UTC)
            .toLocalDate()
    }
}

/**
 * [LocalDateTime] 的序列化器。
 *
 * 实现 [LocalDateTime] 与 [Long] 毫秒级时间戳的互相转换
 */
object LocalDateTimeMillisSerializer : KSerializer<LocalDateTime?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDateTime", PrimitiveKind.LONG)

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: LocalDateTime?) {
        if (value == null) {
            encoder.encodeNull()
        } else {
            val millis = value
                .toInstant(ZoneOffset.UTC)
                .toEpochMilli()
            encoder.encodeLong(millis)
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun deserialize(decoder: Decoder): LocalDateTime? {
        return if (decoder.decodeNotNullMark()) {
            val millis = decoder.decodeLong()
            LocalDateTime.ofInstant(Instant.ofEpochMilli(millis), ZoneOffset.UTC)
        } else {
            decoder.decodeNull()
        }
    }
}

/**
 * [LocalTime] 的序列化器。
 *
 * 实现 [LocalTime] 与当日毫秒偏移量（0 ~ 86399999）的互相转换。
 *
 * 段落的日期部分由所属日记的 `diaryDate` 提供，因此这里只保存时刻。
 * 反序列化时对越界的毫秒数按当日取模处理，以便读取旧版本备份文件中
 * 保存的完整时间戳。
 */
object LocalTimeMillisSerializer : KSerializer<LocalTime?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalTime", PrimitiveKind.INT)

    /**
     * 一天的毫秒数。
     *
     * 有符号 32 位整型的最大值远大于该值，因此当日毫秒偏移量统一用 [Int] 表示。
     */
    private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: LocalTime?) {
        if (value == null) {
            encoder.encodeNull()
        } else {
            encoder.encodeInt((value.toNanoOfDay() / 1_000_000).toInt())
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun deserialize(decoder: Decoder): LocalTime? {
        return if (decoder.decodeNotNullMark()) {
            // 旧版本备份文件中保存的是完整时间戳，其值超出 [Int] 范围，
            // 因此这里按 [Long] 读取后再折算为当日偏移量，保证旧备份仍可导入。
            val millisOfDay = Math.floorMod(decoder.decodeLong(), MILLIS_PER_DAY.toLong())
            LocalTime.ofNanoOfDay(millisOfDay * 1_000_000)
        } else {
            decoder.decodeNull()
        }
    }
}