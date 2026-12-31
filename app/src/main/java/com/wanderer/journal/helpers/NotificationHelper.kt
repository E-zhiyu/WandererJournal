package com.wanderer.journal.helpers

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.media.AudioAttributes
import android.media.RingtoneManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.widget.Toast
import androidx.annotation.StringRes
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.wanderer.journal.R

enum class ChannelInfo(
    val id: String,
    @param:StringRes val nameRes: Int,
    @param:StringRes private val descriptionRes: Int,
) {
    DIARY_ALARM(
        id = "diary_alarm_channel",
        nameRes = R.string.diary_alarm_title,
        descriptionRes = R.string.notification_channel_diary_alarm_description,
    ),
    BACKUP_AND_RESTORE(
        id = "backup_channel",
        nameRes = R.string.backup_and_restore,
        descriptionRes = R.string.notification_channel_backup_description,
    );

    /**
     * 获取通知渠道实例
     *
     * @param context 上下文
     * @return 通知渠道实例
     */
    fun getNotificationChannel(context: Context): NotificationChannel {
        val channel = NotificationChannel(
            id,
            context.getString(nameRes),
            NotificationManager.IMPORTANCE_HIGH,
        ).apply {
            description = context.getString(descriptionRes)
        }

        if (this == DIARY_ALARM) {
            channel.enableLights(true)                    // 灯光

            // 声音
            val defaultSoundUri = RingtoneManager.getDefaultUri(RingtoneManager.TYPE_NOTIFICATION)
            val audioAttributes = AudioAttributes.Builder()
                .setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION)
                .setUsage(AudioAttributes.USAGE_NOTIFICATION)
                .build()
            channel.setSound(defaultSoundUri, audioAttributes)
        }

        return channel.apply {
            setShowBadge(true)
        }
    }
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
            notificationManager.createNotificationChannel(info.getNotificationChannel(context))
        }
    }

    /** 横幅可能同时受应用和渠道开关控制。保留已有渠道及用户的设置。 */
    fun openSettings(context: Context, channel: ChannelInfo? = null) {
        val intents = buildList {
            if (channel != null) {
                add(Intent(Settings.ACTION_CHANNEL_NOTIFICATION_SETTINGS).apply {
                    putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
                    putExtra(Settings.EXTRA_CHANNEL_ID, channel.id)
                })
            }
            add(Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS).apply {
                putExtra(Settings.EXTRA_APP_PACKAGE, context.packageName)
            })
            val appUri = Uri.fromParts("package", context.packageName, null)
            add(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, appUri))
        }
        for (intent in intents) {
            try {
                context.startActivity(intent)
                return
            } catch (_: ActivityNotFoundException) {
                // 部分系统没有单独的通知设置页。
            } catch (_: SecurityException) {
                // 厂商限制了该入口，尝试上一级设置。
            }
        }
        Toast.makeText(context, R.string.notification_settings_unavailable, Toast.LENGTH_LONG).show()
    }

    /**
     * 发送通知
     *
     * @param notificationId 该通知的唯一标识符，如果有相同标识符的通知，则会直接覆盖更新。
     * @param builder        已经设置好的通知构建器
     * @param context        上下文
     */
    fun sendNotification(
        notificationId: Int,
        builder: NotificationCompat.Builder,
        context: Context
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ActivityCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
                != PackageManager.PERMISSION_GRANTED
        ) return

        val manager = NotificationManagerCompat.from(context)
        if (manager.areNotificationsEnabled()) manager.notify(notificationId, builder.build())
    }
}
