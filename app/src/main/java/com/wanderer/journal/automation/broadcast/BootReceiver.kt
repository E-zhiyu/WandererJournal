package com.wanderer.journal.automation.broadcast

import android.app.AlarmManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.wanderer.journal.helpers.AlarmHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/**
 * 系统重启或重新授予精确闹钟权限后，按当前设置恢复日记提醒。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (intent.action != Intent.ACTION_BOOT_COMPLETED &&
            intent.action != AlarmManager.ACTION_SCHEDULE_EXACT_ALARM_PERMISSION_STATE_CHANGED
        ) return

        // 广播接收器的 onReceive 结束后进程随时可能被回收，
        // 因此需要 goAsync 把生命周期延长到协程执行完毕
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                AlarmHelper.setDiaryAlarm(context)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                // 开机恢复失败时，应用启动后仍会重新安排提醒。
            } finally {
                // 释放广播生命周期，通知系统可以回收了
                pendingResult.finish()
            }
        }
    }
}
