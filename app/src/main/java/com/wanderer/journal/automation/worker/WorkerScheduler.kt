package com.wanderer.journal.automation.worker

import android.content.Context
import android.util.Log
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ListenableWorker
import androidx.work.OneTimeWorkRequest
import androidx.work.PeriodicWorkRequest
import androidx.work.WorkManager
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import java.util.UUID
import java.util.concurrent.ExecutionException
import java.util.concurrent.TimeUnit

object WorkerScheduler {

    /**
     * 安排重复 Worker 任务
     *
     * @param context        上下文
     * @param intervalMillis 备份间隔（毫秒）
     * @param tag            Worker 的标签
     * @param workerClass    Worker 的类型
     */
    @JvmStatic
    fun schedulePeriodicTask(
        context: Context,
        intervalMillis: Long,
        tag: String,
        workerClass: Class<out ListenableWorker>
    ) {
        // 创建约束条件
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true) // 电量不低于临界值
            .build()

        // 创建周期性工作请求
        val backupWorkRequest = PeriodicWorkRequest.Builder(
            workerClass,
            intervalMillis,
            TimeUnit.MILLISECONDS
        )
            .setConstraints(constraints)
            .build()

        // 获取 WorkManager 实例并安排工作
        val workManager = WorkManager.getInstance(context)
        workManager.enqueueUniquePeriodicWork(
            tag,
            ExistingPeriodicWorkPolicy.UPDATE, // 如果工作已存在就更新
            backupWorkRequest
        )

        // 打印日志
        try {
            val info = workManager.getWorkInfosForUniqueWork(tag).get().firstOrNull()
            if (info != null) {
                Log.d(LogTags.WORK_STATS.n(), "State: ${info.state}")
            } else {
                Log.d(LogTags.WORK_STATS.n(), "State: $workerClass 未正常工作")
            }
        } catch (e: ExecutionException) {
            Log.d(LogTags.WORK_STATS.n(), "State: $workerClass 未正常工作", e)
        } catch (e: InterruptedException) {
            Log.d(LogTags.WORK_STATS.n(), "State: $workerClass 未正常工作", e)
            Thread.currentThread().interrupt() // 恢复中断状态
        }
    }

    /**
     * 取消 Worker 的任务
     *
     * @param context   上下文
     * @param workerTag Worker 对应的标签
     */
    @JvmStatic
    fun cancelUniqueWork(context: Context, workerTag: String) {
        WorkManager.getInstance(context).cancelUniqueWork(workerTag)
    }

    /**
     * 立即执行一次 Worker 中的任务
     *
     * @param context     上下文
     * @param workerClass Worker 的类型
     * @param data        需要传递给 Worker 的参数
     * @return Worker 请求的唯一标识符，可用于监听其运行状态
     */
    @JvmStatic
    fun executeWorkOnceNow(
        context: Context,
        workerClass: Class<out ListenableWorker>,
        data: Data?
    ): UUID {
        val oneTimeRequest = OneTimeWorkRequest.Builder(workerClass)
            .apply { if (data != null) setInputData(data) }
            .build()

        WorkManager.getInstance(context).enqueue(oneTimeRequest)

        return oneTimeRequest.id
    }
}