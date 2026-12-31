package com.wanderer.journal.helpers

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import com.wanderer.journal.DiaryAlarm
import com.wanderer.journal.automation.broadcast.DiaryAlarmReceiver
import com.wanderer.journal.auxiliary.enums.unique.PendingRequestCode
import com.wanderer.journal.data.save.store.diaryAlarmStore
import kotlinx.coroutines.flow.first
import java.time.LocalDateTime
import java.time.LocalTime
import java.time.ZoneId

object AlarmHelper {
    /**
     * 安排精确闹钟
     *
     * @param dateTime    闹钟触发时间
     * @param requestCode 请求代码（用于区分不同的闹钟）
     * @param intent      闹钟触发后执行的意图
     * @param context     上下文
     */
    fun setAlarm(
        dateTime: LocalDateTime,
        requestCode: Int,
        intent: Intent,
        context: Context
    ) {
        // 使用当前时区转换为时间戳
        val timeMillis = dateTime.atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()

        // 获取闹钟管理器
        val am = context.getSystemService(AlarmManager::class.java) ?: return

        // 设置单一的闹钟
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.S || am.canScheduleExactAlarms()) {
            am.setExact(AlarmManager.RTC_WAKEUP, timeMillis, pi)
        }
    }

    /**
     * 取消已设置的定时任务
     *
     * @param requestCode 已设置的定时任务的请求代码
     * @param intent      已设置的定时任务的意图对象
     * @param context     上下文
     */
    fun cancelAlarm(requestCode: Int, intent: Intent, context: Context) {
        // 重新构建 PendingIntent（FLAG_NO_CREATE 表示如果不存在就不创建）
        val pendingIntent = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_NO_CREATE or PendingIntent.FLAG_IMMUTABLE
        )

        if (pendingIntent != null) {
            val alarmManager = context.getSystemService(AlarmManager::class.java)
            alarmManager?.cancel(pendingIntent)

            // 彻底释放这个 PendingIntent
            pendingIntent.cancel()
        }
    }

    /**
     * 设置日记提醒闹钟，重复执行会刷新闹钟时间
     *
     * @param context 上下文
     */
    suspend fun setDiaryAlarm(context: Context) {
        syncDiaryAlarm(context, context.diaryAlarmStore.data.first())
    }

    fun syncDiaryAlarm(context: Context, settings: DiaryAlarm) {
        val next = nextDiaryAlarm(settings, LocalDateTime.now())
        if (next == null) {
            cancelDiaryAlarm(context)
            return
        }
        setAlarm(
            dateTime = next,
            requestCode = PendingRequestCode.REQUEST_SET_DIARY_ALARM.ordinal,
            intent = Intent(context, DiaryAlarmReceiver::class.java),
            context = context
        )
    }

    internal fun nextDiaryAlarm(settings: DiaryAlarm, now: LocalDateTime): LocalDateTime? {
        if (!settings.switch) return null
        val times = settings.alarmTimeList
            .filter { it in 0 until 86_400 }
            .map { LocalTime.ofSecondOfDay(it.toLong()) }
            .ifEmpty { listOf(LocalTime.of(21, 0)) }
        val today = now.toLocalDate()
        return times.minOf { time ->
            val candidate = today.atTime(time)
            if (candidate > now) candidate else candidate.plusDays(1)
        }
    }

    /**
     * 取消日记提醒定时任务
     *
     * @param context 上下文
     */
    fun cancelDiaryAlarm(context: Context) {
        val toDiaryAlarmReceiver = Intent(context, DiaryAlarmReceiver::class.java)
        cancelAlarm(
            PendingRequestCode.REQUEST_SET_DIARY_ALARM.ordinal,
            toDiaryAlarmReceiver,
            context
        )
    }
}
