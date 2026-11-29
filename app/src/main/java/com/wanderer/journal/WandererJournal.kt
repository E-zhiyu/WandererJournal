package com.wanderer.journal

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.util.Log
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
import com.wanderer.journal.data.save.preference.AppSettingsPreference
import com.wanderer.journal.data.save.preference.AutoBackupPreference
import com.wanderer.journal.data.save.preference.SecurityPreference
import com.wanderer.journal.data.save.preference.VersionPreference
import com.wanderer.journal.helpers.NotificationHelper
import com.wanderer.journal.helpers.ShortcutHelper
import com.wanderer.journal.helpers.appearance.ThemeHelper
import com.wanderer.journal.helpers.file.FileHelper
import com.wanderer.journal.ui.pages.AuthActivity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch
import java.util.concurrent.ExecutionException

class WandererJournal : Application() {
    override fun onCreate() {
        super.onCreate()

        // 动态注册（通知渠道、快捷方式）
        NotificationHelper.createNotificationChannels(this)
        ShortcutHelper.buildShortcuts(this)

        if (getProcessName() == packageName) {
            // 初始化动态配色
            if (AppSettingsPreference.getDynamicColorStat(this)) {
                val options = DynamicColorsOptions.Builder()
                    .setThemeOverlay(R.style.Theme_WandererJournal_Dynamic)
                    .build()
                DynamicColors.applyToActivitiesIfAvailable(this, options)
            }

            // 初始化主题模式
            val themeMode = AppSettingsPreference.getThemeMode(this)
            ThemeHelper.applyTheme(themeMode)

            // 安排自动备份任务
            if (AutoBackupPreference.getSwitchStat(this)) {
                val frequency = AutoBackupPreference.getBackupFrequency(this)
                val intervalMillis = BackupFrequency.entries[frequency].intervalMillis
                WorkerScheduler.schedulePeriodicTask(
                    this,
                    intervalMillis,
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

                    // 隐藏最近任务
                    hideTaskFromRecents(
                        context,
                        SecurityPreference.getHideRecentTask(context)
                    )

                    Log.d(LogTags.APPLICATION.n(), "触发全局生命周期观察者的onStart()")
                    if (isLifecycleObserverLocked) {
                        Log.d(LogTags.APPLICATION.n(), "消费掉生命周期观察者的锁")
                        isLifecycleObserverLocked = false // 重新启动时消费掉锁定
                        return
                    }

                    // 应用进入前台，检查是否需要解锁
                    val currentTimeMillis = System.currentTimeMillis()
                    val lastSuccessTimeMillis = AuthActivity.getLastSuccessTimeMillis()
                    val minDifference = AuthOpportunity.entries[
                        SecurityPreference.getAuthOpportunity(context)
                    ].timeMilli
                    if (SecurityPreference.getAuthSwitchStat(context) &&
                        currentTimeMillis - lastSuccessTimeMillis >= minDifference
                    ) {
                        val intent = Intent(context, AuthActivity::class.java).apply {
                            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                        }
                        startActivity(intent)
                    }
                }
            })

            // 启动时检测是否有需要删除的安装包
            val apkUri = VersionPreference.getApkUri(this)
            if (apkUri.isNotEmpty()) {
                applicationScope.launch {
                    try {
                        FileHelper.deleteFile(Uri.parse(apkUri), this@WandererJournal)
                        VersionPreference.setApkUri(this@WandererJournal, "")
                    } catch (e: Exception) {
                        Log.e(LogTags.APPLICATION.n(), "删除安装包失败", e)
                    }
                }
            }
        }
    }

    companion object {
        private var isLifecycleObserverLocked = false // 生命周期观察者是否被锁定

        // 应用级协程作用域，用于 Application 生命周期内的异步任务
        private val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

        /**
         * 设置是否在最近任务中隐藏任务卡片
         *
         * @param context  上下文
         * @param isHidden 是否隐藏
         */
        @JvmStatic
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