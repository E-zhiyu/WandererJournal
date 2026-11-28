package com.wanderer.journal.auxiliary.classes.file

import java.time.LocalDateTime

/**
 * 媒体文件详细信息
 *
 * @param dateTime    创建日期（或最后编辑日期）
 * @param size        文件大小，单位 B
 * @param width       像素宽度
 * @param height      像素高度
 * @param fileName    文件名称
 * @param device      拍摄设备
 * @param aperture    光圈大小
 * @param shutter     快门速度
 * @param iso         ISO 值
 * @param focalLength 焦距
 * @param isFlashUsed 是否使用闪光灯
 * @param latitude    纬度
 * @param longitude   经度
 */
data class MediaDetail(
    val dateTime: LocalDateTime? = null,
    val size: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    val fileName: String? = null,
    val device: String? = null,
    val aperture: Double = 0.0,
    val shutter: Double = 0.0,
    val iso: Int = 0,
    val focalLength: Double = 0.0,
    val isFlashUsed: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null
)