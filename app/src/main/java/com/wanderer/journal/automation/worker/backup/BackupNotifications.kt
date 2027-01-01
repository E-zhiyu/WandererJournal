package com.wanderer.journal.automation.worker.backup

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import androidx.annotation.StringRes
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.unique.NotificationID
import com.wanderer.journal.helpers.ChannelInfo
import com.wanderer.journal.helpers.NotificationHelper
import com.wanderer.journal.ui.pages.main.MainActivity

/** 用结果替换进度，只在任务结束时提醒。 */
internal class BackupNotifications(
    private val context: Context,
    @StringRes private val title: Int
) {
    private val id = NotificationID.BACKUP_AND_RESTORE.ordinal

    private fun builder(message: String) =
        NotificationCompat.Builder(context, ChannelInfo.BACKUP_AND_RESTORE.id)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(context.getString(title))
            .setContentText(message)

    fun progress(message: String) {
        val notification = builder(message)
            .setProgress(0, 0, true)
            .setOngoing(true)
            .setSilent(true)
            .setCategory(NotificationCompat.CATEGORY_PROGRESS)
        NotificationHelper.sendNotification(id, notification, context)
    }

    fun complete(message: String) {
        val openApp = PendingIntent.getActivity(
            context, id, Intent(context, MainActivity::class.java),
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
        val notification = builder(message)
            .setStyle(NotificationCompat.BigTextStyle().bigText(message))
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setContentIntent(openApp)
            .setAutoCancel(true)
        NotificationHelper.sendNotification(id, notification, context)
    }

    fun cancel() {
        NotificationManagerCompat.from(context).cancel(id)
    }
}
