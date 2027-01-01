package com.wanderer.journal.auxiliary.classes

import android.text.format.DateFormat
import java.time.format.DateTimeFormatter
import java.time.format.DecimalStyle
import java.time.format.FormatStyle
import java.util.Locale

/** 仅用于界面和分享图。日期顺序与数字由应用语言决定，时制跟随设备。 */
class DisplayDateTimeFormats(private val locale: Locale, val is24Hour: Boolean) {
    private val digits = DecimalStyle.of(locale)

    private fun dateFormat(style: FormatStyle): DateTimeFormatter =
        DateTimeFormatter.ofLocalizedDate(style).withLocale(locale).withDecimalStyle(digits)

    val date = dateFormat(FormatStyle.MEDIUM)
    val dateWithWeek = dateFormat(FormatStyle.FULL)
    val weekday: DateTimeFormatter = DateTimeFormatter.ofPattern("EEEE", locale)
    val time: DateTimeFormatter = DateTimeFormatter.ofPattern(
        DateFormat.getBestDateTimePattern(locale, if (is24Hour) "Hm" else "hm"),
        locale
    ).withDecimalStyle(digits)
}
