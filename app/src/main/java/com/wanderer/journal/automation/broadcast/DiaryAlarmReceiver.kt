package com.wanderer.journal.automation.broadcast

import android.Manifest
import android.app.PendingIntent
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.util.Log
import androidx.core.app.ActivityCompat
import androidx.core.app.NotificationCompat
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.ChannelInfo
import com.wanderer.journal.auxiliary.enums.intent.NotificationID
import com.wanderer.journal.auxiliary.enums.intent.PendingRequestCode
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.store.diaryAlarmStore
import com.wanderer.journal.helpers.NotificationHelper
import com.wanderer.journal.helpers.AlarmHelper
import com.wanderer.journal.ui.pages.main.MainActivity
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate

private val TAG = LogTags.DIARY_ALARM_RECEIVER.n()

/**
 * 日记提醒广播接收器。
 *
 * 检查当天是否写过日记，没写则发送提醒通知，并安排下一次提醒。
 * 开关状态从 [diaryAlarmStore] 读取，异步逻辑通过 [goAsync] + 协程完成，
 * 不再依赖 RxJava。
 */
class DiaryAlarmReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "日记提醒接收器已触发")

        // 广播接收器的 onReceive 结束后进程随时可能被回收，
        // 因此需要 goAsync 把生命周期延长到协程执行完毕
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // 没有打开开关直接结束（开关状态来自 DataStore）
                if (!context.diaryAlarmStore.data.first().switch) {
                    Log.d(TAG, "日记提醒功能未开启，跳过本次提醒")
                    return@launch
                }

                // 检查日记并决定是否发送通知
                checkTodayDiary(context)

                // 安排下一个闹钟（检查失败也要安排，否则提醒链会断掉）
                AlarmHelper.setDiaryAlarm(context)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // 广播接收器没有界面，出错时只记录日志
                Log.e(TAG, "安排下一次日记提醒失败\n${e.message}")
            } finally {
                // 释放广播生命周期，通知系统可以回收了
                pendingResult.finish()
            }
        }
    }

    /**
     * 检查当天是否写过日记，没写则发送提醒通知。
     *
     * 查询失败时只记录日志，不影响调用方继续安排下一次提醒。
     *
     * @param context 上下文
     */
    private fun checkTodayDiary(context: Context) {
        try {
            val now = LocalDate.now()
            val count = DiaryDb.getInstance(context).paragraphDao()
                .getParagraphCountByDateRange(now, now.plusDays(1))
            if (count == 0) {
                Log.d(TAG, "当天没有日记，正在发送通知……")
                sendNotification(context)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // 广播接收器没有界面，出错时只记录日志
            Log.e(TAG, "检查当天日记失败\n${e.message}")
        }
    }

    /**
     * 发送日记提醒通知。
     *
     * @param context 上下文
     */
    private fun sendNotification(context: Context) {
        if (ActivityCompat.checkSelfPermission(
                context,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            Log.d(TAG, "没有通知权限，跳过发送提醒通知")
            return
        }

        // 点击通知跳转到主界面的写日记模式段落界面。
        // 写日记界面已并入 Compose 导航，不再有单独的 WriteActivity，
        // 因此用 Intent action 告知 MainActivity 需要打开写日记界面，
        // 由其在 onCreate/onNewIntent 中转换为导航请求。
        val skipToWrite = Intent(context, MainActivity::class.java).apply {
            action = ACTION_OPEN_WRITE_DIARY
            // 如果任务栈已有 MainActivity，直接复用并回到栈顶；若其上方还有其他界面则一并清理
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                        Intent.FLAG_ACTIVITY_CLEAR_TOP or
                        Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        val contentIntent = PendingIntent.getActivity(
            context,
            PendingRequestCode.TO_WRITE_DIARY.ordinal,
            skipToWrite,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        ) ?: return

        // 构建通知
        val builder = NotificationCompat.Builder(context, ChannelInfo.DIARY_ALARM.id)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle("日记提醒")
            .setContentText("今天还未写日记，点击跳转写日记界面")
            .setContentIntent(contentIntent)
            .setAutoCancel(true)
            .setPriority(NotificationCompat.PRIORITY_HIGH)
            .setCategory(NotificationCompat.CATEGORY_ALARM)

        // 发送通知
        NotificationHelper.sendNotification(
            NotificationID.DIARY_ALARM.ordinal,
            builder,
            context
        )
    }

    companion object {
        /** 点击日记提醒通知时附带给 [MainActivity] 的 Intent action：打开写日记界面 */
        const val ACTION_OPEN_WRITE_DIARY =
            "com.wanderer.journal.action.OPEN_WRITE_DIARY"
    }
}
