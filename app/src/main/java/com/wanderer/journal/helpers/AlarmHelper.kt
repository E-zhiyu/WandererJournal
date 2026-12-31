package com.wanderer.journal.helpers

import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import com.wanderer.journal.automation.broadcast.DiaryAlarmReceiver
import com.wanderer.journal.auxiliary.enums.unique.PendingRequestCode
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import com.wanderer.journal.data.save.db.TypeConverter
import com.wanderer.journal.data.save.store.diaryAlarmStore
import kotlinx.coroutines.flow.last
import java.time.LocalDate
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
        val systemMillis = System.currentTimeMillis()
        Log.d(LogTags.ALARM_HELPER.n(), "已安排定时任务，时间：$dateTime")
        Log.d(LogTags.ALARM_HELPER.n(), "安排的任务的时间戳：$timeMillis")
        Log.d(LogTags.ALARM_HELPER.n(), "系统时间戳：$systemMillis")

        // 获取闹钟管理器
        val am = context.getSystemService(AlarmManager::class.java) ?: return

        // 设置单一的闹钟
        val pi = PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            if (am.canScheduleExactAlarms()) {
                am.setExact(AlarmManager.RTC_WAKEUP, timeMillis, pi)
                Log.i(LogTags.ALARM_HELPER.n(), "已设置定时任务")
            } else {
                Log.e(LogTags.ALARM_HELPER.n(), "无法设置定时任务")
            }
        } else {
            am.setExact(AlarmManager.RTC_WAKEUP, timeMillis, pi)
            Log.i(LogTags.ALARM_HELPER.n(), "已设置定时任务（旧版本）")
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
            Log.d(LogTags.ALARM_HELPER.n(), "定时任务已成功取消")
        } else {
            Log.d(LogTags.ALARM_HELPER.n(), "没有找到匹配的定时任务，无需取消")
        }
    }

    /**
     * 设置日记提醒闹钟
     *
     * @param context 上下文
     */
    suspend fun setDiaryAlarm(context: Context) {
        // 获取时间数据
        val alarmSettings = context.diaryAlarmStore.data.last()
        val savedTimeList =
            alarmSettings.alarmTimeList.mapNotNull { TypeConverter.toLocalTime(it * 1000) }.sorted()

        // 算出下一次提醒时间
        val nextAlarmTime = if (savedTimeList.isEmpty()) {
            val todayNightAlarmDateTime = LocalDate.now().atTime(LocalTime.of(21, 0))
            if (!LocalDateTime.now().isBefore(todayNightAlarmDateTime)) {
                todayNightAlarmDateTime.plusDays(1)
            } else {
                todayNightAlarmDateTime
            }
        } else {
            val currentDate = LocalDate.now()
            val currentTime = LocalTime.now()
            val laterTime = savedTimeList.firstOrNull { currentTime.isBefore(it) }
            if (laterTime == null) {
                currentDate.plusDays(1).atTime(savedTimeList.first())
            } else {
                currentDate.atTime(laterTime)
            }
        }

        val toDiaryAlarmReceiver = Intent(context, DiaryAlarmReceiver::class.java)
        setAlarm(
            dateTime = nextAlarmTime,
            requestCode = PendingRequestCode.REQUEST_SET_DIARY_ALARM.ordinal,
            intent = toDiaryAlarmReceiver,
            context = context
        )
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