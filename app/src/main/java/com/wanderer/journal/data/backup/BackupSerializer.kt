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
import java.time.ZoneOffset

/**
 * [Uri] 的序列化器
 *
 * 实现 [Uri] 和 [String] 的相互转换
 */
class UriSerializer : KSerializer<Uri?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("Uri", PrimitiveKind.STRING)

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: Uri?) {
        if (value == null) encoder.encodeNull()
        else encoder.encodeString(value.toString())
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun deserialize(decoder: Decoder): Uri? {
        return if (decoder.decodeNotNullMark()) decoder.decodeString().toUri()
        else decoder.decodeNull()
    }
}

/**
 * [LocalDate] 的序列化器。
 *
 * 实现 [LocalDate] 与 [Long] 毫秒级时间戳的互相转换
 */
object LocalDateMillisSerializer : KSerializer<LocalDate?> {
    override val descriptor: SerialDescriptor =
        PrimitiveSerialDescriptor("LocalDate", PrimitiveKind.LONG)

    @OptIn(ExperimentalSerializationApi::class)
    override fun serialize(encoder: Encoder, value: LocalDate?) {
        if (value == null) {
            encoder.encodeNull()
        } else {
            val millis = value.atStartOfDay(ZoneOffset.UTC)
                .toInstant()
                .toEpochMilli()
            encoder.encodeLong(millis)
        }
    }

    @OptIn(ExperimentalSerializationApi::class)
    override fun deserialize(decoder: Decoder): LocalDate? {
        return if (decoder.decodeNotNullMark()) {
            val millis = decoder.decodeLong()
            Instant.ofEpochMilli(millis)
                .atZone(ZoneOffset.UTC)
                .toLocalDate()
        } else {
            decoder.decodeNull()
        }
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