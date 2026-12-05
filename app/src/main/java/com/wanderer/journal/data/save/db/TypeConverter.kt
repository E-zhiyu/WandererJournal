package com.wanderer.journal.data.save.db

import android.net.Uri
import androidx.core.net.toUri
import androidx.room.TypeConverter
import java.time.Instant
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneOffset

object TypeConverter {
    /**
     * 一天的毫秒数。
     *
     * 有符号 32 位整型的最大值远大于该值，因此当日毫秒偏移量统一用 [Int] 表示。
     */
    private const val MILLIS_PER_DAY = 24 * 60 * 60 * 1000
    /**
     * 将 [Uri] 转换为字符串。
     *
     * @param uri 需要转换为字符串的 [Uri] 对象
     * @return 由 [Uri] 对象转换得到的字符串；入参为 null 时返回 null
     */
    @TypeConverter
    fun fromUri(uri: Uri?): String? = uri?.toString()

    /**
     * 将字符串转换为 [Uri] 对象。
     *
     * @param uriStr 需要转换为 [Uri] 的字符串
     * @return 转换得到的 [Uri] 对象；入参为 null 时返回 null
     */
    @TypeConverter
    fun toUri(uriStr: String?): Uri? = uriStr?.toUri()

    /**
     * 将 [LocalDateTime] 类型转换为 [Long] 时间戳类型。
     *
     * @param dateTime 需要转换的 [LocalDateTime] 对象
     * @return UTC 时区的毫秒级时间戳；入参为 null 时返回 null
     */
    @TypeConverter
    @JvmStatic
    fun fromLocalDateTime(dateTime: LocalDateTime?): Long? =
        dateTime?.toInstant(ZoneOffset.UTC)?.toEpochMilli()

    /**
     * 将 UTC 时间戳转换为 [LocalDateTime] 类型。
     *
     * @param timestamp UTC 毫秒级时间戳
     * @return 转换后的 [LocalDateTime] 对象；入参为 null 时返回 null
     */
    @TypeConverter
    @JvmStatic
    fun toLocalDateTime(timestamp: Long?): LocalDateTime? =
        timestamp?.let { LocalDateTime.ofInstant(Instant.ofEpochMilli(it), ZoneOffset.UTC) }

    /**
     * 将 [LocalDate] 类型转换为时间戳。
     *
     * @param date 需要转换为时间戳的 [LocalDate] 对象
     * @return 转换后的 UTC 毫秒级时间戳；入参为 null 时返回 null
     */
    @TypeConverter
    @JvmStatic
    fun fromLocalDate(date: LocalDate?): Long? =
        date?.atStartOfDay()?.toInstant(ZoneOffset.UTC)?.toEpochMilli()

    /**
     * 将 UTC 时间戳转换为 [LocalDate] 类型。
     *
     * @param timestamp 需要转换的 UTC 毫秒级时间戳
     * @return 转换后的 [LocalDate] 对象；入参为 null 时返回 null
     */
    @TypeConverter
    @JvmStatic
    fun toLocalDate(timestamp: Long?): LocalDate? =
        timestamp?.let { Instant.ofEpochMilli(it).atZone(ZoneOffset.UTC).toLocalDate() }

    /**
     * 将 [LocalTime] 类型转换为当日的毫秒偏移量。
     *
     * 段落只保存时刻，日期部分由所属日记的 `diaryDate` 提供，
     * 两者相加即可还原出段落的完整时间戳。
     *
     * @param time 需要转换的 [LocalTime] 对象
     * @return 当日零时起的毫秒偏移量（0 ~ 86399999）；入参为 null 时返回 null
     */
    @TypeConverter
    @JvmStatic
    fun fromLocalTime(time: LocalTime?): Int? =
        time?.let { (it.toNanoOfDay() / 1_000_000).toInt() }

    /**
     * 将当日的毫秒偏移量转换为 [LocalTime] 类型。
     *
     * @param millisOfDay 当日零时起的毫秒偏移量
     * @return 转换后的 [LocalTime] 对象；入参为 null 时返回 null
     */
    @TypeConverter
    @JvmStatic
    fun toLocalTime(millisOfDay: Int?): LocalTime? =
        millisOfDay?.let {
            // 兼容异常数据：越界的毫秒数按当日取模处理，避免转换时抛出异常
            LocalTime.ofNanoOfDay(Math.floorMod(it, MILLIS_PER_DAY).toLong() * 1_000_000)
        }
}