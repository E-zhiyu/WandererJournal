package com.wanderer.journal.helpers.text

import java.text.DecimalFormat

// 文件大小单位符号
private val FILE_SIZE_CHAR = arrayOf("", "K", "M", "G", "T")

/**
 * 将单位为 B 的文件大小简写为字符串。
 *
 * 该函数从原先的 Java 工具类 `TextHelper.shortenFileSize` 迁移而来，
 * 便于 Compose 界面直接以 Kotlin 顶层函数的方式调用，避免继续依赖 Java 静态方法。
 *
 * @param fileSize 要转换的文件大小（B）
 * @return 简写后的字符串
 */
fun shortenFileSize(fileSize: Long): String {
    val absValue = kotlin.math.abs(fileSize).toDouble()
    val divisor = 1000

    var index = 0
    var scaledValue = absValue

    while (scaledValue >= divisor && index < FILE_SIZE_CHAR.size - 1) {
        scaledValue /= divisor
        index++
    }

    // 有后缀：使用普通格式（# 表示可选，不强制显示小数）
    val pattern = "#0." + "#".repeat(1)
    val formatted = DecimalFormat(pattern).format(scaledValue)

    return formatted + FILE_SIZE_CHAR[index]
}
