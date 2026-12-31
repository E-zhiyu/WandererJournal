package com.wanderer.journal.auxiliary.classes

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter
import java.time.format.FormatStyle

// 圆角相关静态值
object Radius {
    // 圆角大小值
    val XLarge = 32.dp
    val Large = 20.dp
    val Medium = 16.dp
    val Small = 4.dp

    // 列表项圆角样式
    val Top =
        RoundedCornerShape(topStart = Large, topEnd = Large, bottomStart = Small, bottomEnd = Small)
    val Single =
        RoundedCornerShape(topStart = Large, topEnd = Large, bottomStart = Large, bottomEnd = Large)

    // 列表项圆角数组
    val TopArray = arrayOf(Large, Large, Small, Small)
    val MiddleArray = arrayOf(Small, Small, Small, Small)
    val BottomArray = arrayOf(Small, Small, Large, Large)
    val SingleArray = arrayOf(Large, Large, Large, Large)

    // FAB 圆角数组
    val FabArray = arrayOf(Medium, Medium, Medium, Medium)
}

// 边距相关静态值
object Interval {
    val ChipPadding = 2.dp      // Chip 的外边距
    val AdjacentPadding = 1.dp  // 相邻卡片的间距
    val TextButtonIconPadding = 8.dp  // 按钮中图标与文本的间距
    val TipTextIconPadding = 4.dp   // 提示文本的图标与文本间距
    val ListEdgeContentPadding = 4.dp // 列表组件顶部和底部的内容内边距
    val DividerPadding = 8.dp   // 分隔线的外边距
    val DefaultPadding = 16.dp  // 默认的组件间距
    val SidePadding = 16.dp     // 默认的横向屏幕安全边距
}

// 大小
object Size {
    // 图标大小
    val bodySmallIcon = 16.dp   // 对应 bodySmall 字号的图标大小
}

// 时间 Formatter
object CustomDateTimeFormatter {
    val Backup: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyyMMdd(HHmmss)")
    val Time: DateTimeFormatter = DateTimeFormatter.ofPattern("HH:mm")

    @JvmField
    val LocalDate: DateTimeFormatter = DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM)
    val DateWithWeek: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd EEEE")

    @JvmField
    val DateTime: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy-MM-dd HH:mm")
    val DateTimeSecond: DateTimeFormatter = DateTimeFormatter.ofPattern("yyyy:MM:dd HH:mm:ss")
    val DateTimeMediaDetail: DateTimeFormatter =
        DateTimeFormatter.ofPattern("yyyy-MM-dd\nEEEE\tHH:mm")
}
