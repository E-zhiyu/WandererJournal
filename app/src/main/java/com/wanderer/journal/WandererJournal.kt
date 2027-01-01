package com.wanderer.journal

import android.app.ActivityManager
import android.app.Application
import android.content.Context
import android.content.res.Configuration
import android.net.Uri
import android.os.LocaleList
import androidx.core.content.ContextCompat
import androidx.datastore.core.DataStore
import androidx.datastore.core.IOException
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import com.wanderer.journal.automation.worker.WorkerScheduler
import com.wanderer.journal.automation.worker.backup.BackupWorker
import com.wanderer.journal.auxiliary.enums.settings.AuthOpportunity
import com.wanderer.journal.auxiliary.enums.settings.BackupFrequency
import com.wanderer.journal.auxiliary.enums.unique.TagStrings
import com.wanderer.journal.data.save.store.AppSettingSerializer
import com.wanderer.journal.data.save.store.appSettingStore
import com.wanderer.journal.data.save.store.autoBackupStore
import com.wanderer.journal.data.save.store.diaryAlarmStore
import com.wanderer.journal.data.save.store.securityStore
import com.wanderer.journal.data.save.store.updateStore
import com.wanderer.journal.helpers.AlarmHelper
import com.wanderer.journal.helpers.NotificationHelper
import com.wanderer.journal.helpers.ShortcutHelper
import com.wanderer.journal.helpers.file.deleteFile
import com.wanderer.journal.helpers.launcherIcon
import com.wanderer.journal.ui.pages.AuthState
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class WandererJournal : Application() {
    private val displayLocales = MutableStateFlow(LocaleList.getEmptyLocaleList())

    // Android 12 及以下，AppCompat 将应用语言应用在 Activity 上，Application 仍可能使用系统语言。
    internal fun syncLanguage(context: Context) {
        val locales = context.resources.configuration.locales
        if (displayLocales.value == locales) return
        displayLocales.value = locales
        NotificationHelper.createNotificationChannels(context)
    }

    override fun onConfigurationChanged(newConfig: Configuration) {
        super.onConfigurationChanged(newConfig)
        syncLanguage(ContextCompat.getContextForLanguage(this))
    }

    override fun onCreate() {
        super.onCreate()

        syncLanguage(ContextCompat.getContextForLanguage(this))

        // 判断是否为主进程
        if (getProcessName() != packageName) return

        // 冷启动、图标或显示语言变化时更新桌面快捷方式。
        applicationScope.launch {
            appSettingStore.data
                .catch { if (it is IOException) emit(AppSettingSerializer.defaultValue) else throw it }
                .map { it.launcherIcon() }
                .distinctUntilChanged()
                .combine(displayLocales) { icon, locales -> icon to locales }
                .collect { [icon, locales] ->
                    try {
                        val launcher = icon.applyTo(this@WandererJournal)
                        val config = Configuration().apply { setLocales(locales) }
                        ShortcutHelper.buildShortcuts(createConfigurationContext(config), launcher)
                    } catch (_: RuntimeException) {
                        // 本次同步失败时继续监听图标设置。
                    }
                }
        }

        applicationScope.launch { scheduleAutoBackup() }

        // 启动和设置写入完成后统一刷新闹钟，避免界面与 DataStore 并发读写旧时间。
        applicationScope.launch {
            diaryAlarmStore.data
                .catch { if (it !is IOException) throw it }
                .collect { AlarmHelper.syncDiaryAlarm(this@WandererJournal, it) }
        }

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

                        if (isLifecycleObserverLocked) {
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
            } catch (_: Exception) {
                // 保留安装包地址，下次启动时重试。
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
                TagStrings.BACKUP_WORKER,
                BackupWorker::class.java
            )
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
        fun lockLifecycleObserver(isLocked: Boolean) {
            isLifecycleObserverLocked = isLocked
        }
    }
}
