package com.wanderer.journal

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.net.Uri
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.WorkManager
import com.wanderer.journal.automation.worker.WorkerScheduler
import com.wanderer.journal.automation.worker.backup.BackupWorker
import com.wanderer.journal.auxiliary.enums.settings.AuthOpportunity
import com.wanderer.journal.auxiliary.enums.settings.BackupFrequency
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import com.wanderer.journal.auxiliary.enums.unique.TagStrings
import com.wanderer.journal.data.save.store.AppSettingSerializer
import com.wanderer.journal.data.save.store.appSettingStore
import com.wanderer.journal.data.save.store.autoBackupStore
import com.wanderer.journal.data.save.store.securityStore
import com.wanderer.journal.data.save.store.updateStore
import com.wanderer.journal.helpers.NotificationHelper
import com.wanderer.journal.helpers.ShortcutHelper
import com.wanderer.journal.helpers.file.deleteFile
import com.wanderer.journal.helpers.launcherIcon
import com.wanderer.journal.ui.pages.AuthState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutionException

class WandererJournal : Application() {
    override fun onCreate() {
        super.onCreate()

        NotificationHelper.createNotificationChannels(context = this)

        // 判断是否为主进程
        if (getProcessName() != packageName) return

        // 冷启动时同步已保存的图标，之后仅在图标设置改变时重新绑定桌面快捷方式。
        applicationScope.launch {
            appSettingStore.data
                .catch { if (it is IOException) emit(AppSettingSerializer.defaultValue) else throw it }
                .map { it.launcherIcon() }
                .distinctUntilChanged()
                .collect { icon ->
                    try {
                        val launcher = icon.applyTo(this@WandererJournal)
                        ShortcutHelper.buildShortcuts(this@WandererJournal, launcher)
                    } catch (e: RuntimeException) {
                        Log.e(LogTags.APPLICATION.n(), "同步桌面图标或快捷方式失败", e)
                    }
                }
        }

        // 备份配置和 WorkManager 的查询无需阻塞首帧。
        applicationScope.launch { scheduleAutoBackup() }

        // 注册应用级生命周期观察者
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                val context = this@WandererJournal

                // onStart() 是同步回调，而 DataStore 读取是挂起操作，
                // 因此放到应用级作用域中执行，避免阻塞主线程
                applicationScope.launch {
                    // 注意：DataStore 的 data 是无限 Flow，不能用 lastOrNull()（永远不会返回），
                    // 读取一次应当用 first()
                    val security = context.securityStore.firstOrDefault(
                        SecuritySettings.getDefaultInstance()
                    )

                    // 读取完成后回到主线程处理界面相关逻辑
                    withContext(Dispatchers.Main) {
                        // 隐藏最近任务
                        hideTaskFromRecents(context, security.excludeRecentTask)

                        Log.d(LogTags.APPLICATION.n(), "触发全局生命周期观察者的onStart()")
                        if (isLifecycleObserverLocked) {
                            Log.d(LogTags.APPLICATION.n(), "消费掉生命周期观察者的锁")
                            isLifecycleObserverLocked = false // 重新启动时消费掉锁定
                            return@withContext
                        }

                        // 应用进入前台，检查是否需要解锁
                        val currentTimeMillis = System.currentTimeMillis()
                        val lastSuccessTimeMillis = AuthState.lastSuccessTimeMillis
                        val minDifference = AuthOpportunity.entries[
                            security.authOpportunity
                        ].timeMilli
                        if (security.authSwitch &&
                            currentTimeMillis - lastSuccessTimeMillis >= minDifference
                        ) {
                            AuthState.requestAuth()
                        }
                    }
                }
            }
        })

        // 启动时检测是否有需要删除的安装包
        applicationScope.launch {
            try {
                val apkUri = this@WandererJournal.updateStore
                    .firstOrDefault(Update.getDefaultInstance())
                    .apkUri
                if (apkUri.isEmpty()) return@launch

                deleteFile(Uri.parse(apkUri), this@WandererJournal)
                this@WandererJournal.updateStore.updateData {
                    it.toBuilder().setApkUri("").build()
                }
            } catch (e: Exception) {
                Log.e(LogTags.APPLICATION.n(), "删除安装包失败", e)
            }
        }
    }

    private suspend fun scheduleAutoBackup() {
        val autoBackup = autoBackupStore.firstOrDefault(AutoBackup.getDefaultInstance())
        if (autoBackup.switchStat) {
            val frequency = BackupFrequency.entries.getOrElse(
                autoBackup.backupFrequency
            ) {
                BackupFrequency.DAY
            }
            WorkerScheduler.schedulePeriodicTask(
                this,
                frequency.intervalMillis,
                TagStrings.BACKUP_WORKER.t(),
                BackupWorker::class.java
            )

            // 打印任务状态日志
            try {
                val info = WorkManager.getInstance(this)
                    .getWorkInfosForUniqueWork(TagStrings.BACKUP_WORKER.t())
                    .get()
                    .firstOrNull()
                if (info != null) {
                    Log.d(LogTags.WORK_STATS.n(), "State: ${info.state}")
                } else {
                    Log.d(LogTags.WORK_STATS.n(), "State: ${BackupWorker::class.java}未正常工作")
                }
            } catch (e: ExecutionException) {
                Log.d(LogTags.WORK_STATS.n(), "State: ${BackupWorker::class.java}未正常工作", e)
            } catch (e: InterruptedException) {
                Log.d(LogTags.WORK_STATS.n(), "State: ${BackupWorker::class.java}未正常工作", e)
                Thread.currentThread().interrupt()
            }
        }
    }

    companion object {
        private var isLifecycleObserverLocked = false // 生命周期观察者是否被锁定

        // 应用级协程作用域，用于 Application 生命周期内的异步任务
        private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /**
         * 读取一次 DataStore 中的数据，读取失败（IO 异常）时回退到默认值
         *
         * @param default 读取失败时返回的默认值
         */
        private suspend fun <T> DataStore<T>.firstOrDefault(default: T): T = data
            .catch { cause -> if (cause is IOException) emit(default) else throw cause }
            .first()

        /**
         * 设置是否在最近任务中隐藏任务卡片
         *
         * @param context  上下文
         * @param isHidden 是否隐藏
         */
        fun hideTaskFromRecents(context: Context, isHidden: Boolean) {
            Log.d(LogTags.APPLICATION.n(), "触发最近任务隐藏")
            val am = context.getSystemService(ActivityManager::class.java) ?: return

            // 获取任务列表
            val taskList = am.appTasks ?: return

            // 将所有任务都标记为排除
            taskList.forEach { task ->
                task.setExcludeFromRecents(isHidden)
            }
        }

        /**
         * 锁定生命周期观察者
         */
        @JvmStatic
        fun lockLifecycleObserver(isLocked: Boolean) {
            isLifecycleObserverLocked = isLocked
        }
    }
}
