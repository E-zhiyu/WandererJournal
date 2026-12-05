package com.wanderer.journal.auxiliary.classes.file

import android.net.Uri

/**
 * 媒体文件信息
 *
 * @property uri              文件 Uri
 * @property size             文件大小，单位 B
 * @property name             文件名
 * @property createdTimeStamp 创建时间的时间戳
 */
data class MediaFileInfo(
    val uri: Uri,
    val size: Long,
    val name: String,
    val createdTimeStamp: Long,
)