package com.wanderer.journal.auxiliary.enums

import android.app.NotificationChannel
import android.app.NotificationManager
import android.media.AudioAttributes
import android.media.RingtoneManager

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