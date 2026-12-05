package com.wanderer.journal.automation.broadcast

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import com.wanderer.journal.data.save.store.diaryAlarmStore
import com.wanderer.journal.helpers.time.AlarmHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

private val TAG = LogTags.BOOT_RECEIVER.n()

/**
 * 开机广播接收器。
 *
 * 开机后重新安排日记提醒闹钟。开关状态从 [diaryAlarmStore] 读取，
 * 异步逻辑通过 [goAsync] + 协程完成，避免阻塞广播主线程。
 */
class BootReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        if (Intent.ACTION_BOOT_COMPLETED != intent.action) return

        Log.i(TAG, "成功监听开机广播")

        // 广播接收器的 onReceive 结束后进程随时可能被回收，
        // 因此需要 goAsync 把生命周期延长到协程执行完毕
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                // 日记提醒开关来自 DataStore
                if (context.diaryAlarmStore.data.first().switch) {
                    // 设置日记提醒闹钟
                    AlarmHelper.setDiaryAlarm(context)
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "开机后恢复日记提醒闹钟失败\n${e.message}")
            } finally {
                // 释放广播生命周期，通知系统可以回收了
                pendingResult.finish()
            }
        }
    }
}
