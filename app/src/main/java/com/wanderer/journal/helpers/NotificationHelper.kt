package com.wanderer.journal.helpers

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat

enum class ChannelInfo(
    val id: String,
    private val channelBuilder: (ChannelInfo) -> NotificationChannel,
) {
    DIARY_ALARM(
        id = "diary_alarm_channel",
        channelBuilder = { info ->
            NotificationChannel(
                info.id,
                "日记提醒",
                NotificationManager.IMPORTANCE_HIGH,
            ).apply {
                enableLights(true)                    // 灯光
                description = "忘记记日记时发送提醒通知"  // 描述

                // 声音
                val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
                val audioAttributes = AudioAttributes.Builder()
                    .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                    .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                    .build()
                setSound(defaultSoundUri, audioAttributes)
            }
        },
    ),
    BACKUP_AND_RESTORE(
        id = "backup_channel",
        channelBuilder = { info ->
            NotificationChannel(
                info.id,
                "备份与恢复",
                NotificationManager.IMPORTANCE_DEFAULT,
            ).apply {
                description = "进行数据备份与恢复操作时的通知"
            }
        },
    );

    /**
     * 获取通知渠道实例
     *
     * @return 通知渠道实例
     */
    fun getNotificationChannel(): NotificationChannel = channelBuilder(this)
}

object NotificationHelper {
    /**
     * 创建通知渠道
     *
     * @param context 上下文
     */
    fun createNotificationChannels(context: Context) {
        val notificationManager =
            context.getSystemService(NotificationManager::class.java) ?: return
        ChannelInfo.entries.forEach { info ->
            notificationManager.createNotificationChannel(info.getNotificationChannel())
        }
    }

    /**
     * 发送通知
     *
     * @param notificationId 该通知的唯一标识符，如果有相同标识符的通知，则会直接覆盖更新。
     *                       可以使用 ChannelInfo 等枚举常数作为标识符
     * @param builder        已经设置好的通知构建器
     * @param context        上下文
     */
    fun sendNotification(
        notificationId: Int,
        builder: NotificationCompat.Builder,
        context: Context
    ) {
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) == PackageManager.PERMISSION_GRANTED
        ) {
            NotificationManagerCompat.from(context).notify(notificationId, builder.build())
        }
    }
}