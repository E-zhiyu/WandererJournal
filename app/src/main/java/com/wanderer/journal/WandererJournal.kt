package com.wanderer.journal

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import androidx.work.WorkManager
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import com.wanderer.journal.automation.worker.WorkerScheduler
import com.wanderer.journal.automation.worker.backup.BackupWorker
import com.wanderer.journal.auxiliary.enums.settings.AuthOpportunity
import com.wanderer.journal.auxiliary.enums.settings.BackupFrequency
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import com.wanderer.journal.auxiliary.enums.unique.TagStrings
import com.wanderer.journal.data.save.store.appSettingStore
import com.wanderer.journal.data.save.store.autoBackupStore
import com.wanderer.journal.data.save.store.securityStore
import com.wanderer.journal.data.save.store.updateStore
import com.wanderer.journal.helpers.NotificationHelper
import com.wanderer.journal.helpers.ShortcutHelper
import com.wanderer.journal.helpers.appearance.ThemeHelper
import com.wanderer.journal.helpers.file.FileHelper
import com.wanderer.journal.ui.pages.AuthActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.lastOrNull
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.util.concurrent.ExecutionException

class WandererJournal : Application() {
    override fun onCreate() {
        super.onCreate()

        // 动态注册（通知渠道、快捷方式）
        NotificationHelper.createNotificationChannels(this)
        ShortcutHelper.buildShortcuts(this)

        // 判断是否为主进程
        if (getProcessName() != packageName) return

        // 主题与动态配色必须在任何界面创建之前生效，而 DataStore 只提供挂起接口，
        // 因此在启动阶段同步读取一次（仅在主进程 onCreate 中执行，且读取的是体积很小的 proto 文件）
        val startupConfig = runBlocking { loadStartupConfig() }

        // 初始化动态配色
        if (startupConfig.dynamicColor) {
            val options = DynamicColorsOptions.Builder()
                .setThemeOverlay(R.style.Theme_WandererJournal_Dynamic)
                .build()
            DynamicColors.applyToActivitiesIfAvailable(this, options)
        }

        // 初始化主题模式
        ThemeHelper.applyTheme(startupConfig.themeMode)

        // 安排自动备份任务
        if (startupConfig.autoBackupEnabled) {
            val frequency = BackupFrequency.entries.getOrElse(startupConfig.backupFrequency) {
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

        // 注册应用级生命周期观察者
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) {
                val context = this@WandererJournal

                // onStart() 是同步回调，而 DataStore 读取是挂起操作，
                // 因此放到应用级作用域中执行，避免阻塞主线程
                applicationScope.launch {
                    val security = context.securityStore.data.lastOrNull()

                    // 读取完成后回到主线程处理界面相关逻辑
                    security?.let {
                        withContext(Dispatchers.Main) {
                            // 隐藏最近任务
                            hideTaskFromRecents(context, it.excludeRecentTask)

                            Log.d(LogTags.APPLICATION.n(), "触发全局生命周期观察者的onStart()")
                            if (isLifecycleObserverLocked) {
                                Log.d(LogTags.APPLICATION.n(), "消费掉生命周期观察者的锁")
                                isLifecycleObserverLocked = false // 重新启动时消费掉锁定
                                return@withContext
                            }

                            // 应用进入前台，检查是否需要解锁
                            val currentTimeMillis = System.currentTimeMillis()
                            val lastSuccessTimeMillis = AuthActivity.getLastSuccessTimeMillis()
                            val minDifference = AuthOpportunity.entries[
                                it.authOpportunity
                            ].timeMilli
                            if (it.authSwitch &&
                                currentTimeMillis - lastSuccessTimeMillis >= minDifference
                            ) {
                                val intent = Intent(context, AuthActivity::class.java).apply {
                                    addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                                }
                                startActivity(intent)
                            }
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

                FileHelper.deleteFile(Uri.parse(apkUri), this@WandererJournal)
                this@WandererJournal.updateStore.updateData {
                    it.toBuilder().setApkUri("").build()
                }
            } catch (e: Exception) {
                Log.e(LogTags.APPLICATION.n(), "删除安装包失败", e)
            }
        }
    }

    /**
     * 启动阶段需要的设置项快照
     *
     * @property dynamicColor      是否启用动态配色
     * @property themeMode         {@link com.wanderer.journal.auxiliary.enums.settings.ThemeMode} 的枚举序数
     * @property autoBackupEnabled 是否启用自动备份
     * @property backupFrequency   {@link BackupFrequency} 的枚举序数
     */
    private data class StartupConfig(
        val dynamicColor: Boolean,
        val themeMode: Int,
        val autoBackupEnabled: Boolean,
        val backupFrequency: Int
    )

    /**
     * 并行读取启动阶段所需的各项设置
     */
    private suspend fun loadStartupConfig(): StartupConfig = coroutineScope {
        val appSettings = async {
            appSettingStore.firstOrDefault(AppSettings.getDefaultInstance())
        }
        val autoBackup = async {
            autoBackupStore.firstOrDefault(AutoBackup.getDefaultInstance())
        }

        val settings = appSettings.await()
        val backup = autoBackup.await()

        StartupConfig(
            dynamicColor = settings.dynamicColor,
            themeMode = settings.themeMode,
            autoBackupEnabled = backup.switchStat,
            backupFrequency = backup.backupFrequency
        )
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