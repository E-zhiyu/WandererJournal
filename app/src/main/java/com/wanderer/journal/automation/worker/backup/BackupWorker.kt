package com.wanderer.journal.automation.worker.backup

import android.content.Context
import android.net.Uri
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import androidx.documentfile.provider.DocumentFile
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.types.BackupDataType
import com.wanderer.journal.auxiliary.enums.unique.KeyStrings
import com.wanderer.journal.data.backup.BackupJson
import com.wanderer.journal.data.backup.DataInfoMap
import com.wanderer.journal.data.backup.helpers.BackupHelperBase
import com.wanderer.journal.data.save.store.autoBackupStore
import com.wanderer.journal.helpers.file.ZipHelper
import com.wanderer.journal.helpers.file.generateBackupFileName
import com.wanderer.journal.helpers.file.writeContentToTempDataFile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext

/**
 * 数据导出 Worker。
 *
 * 由原来的 {@code RxWorker} 改为 [CoroutineWorker]，备份任务通过 Kotlin 协程并发执行。
 */
class BackupWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {
    override suspend fun doWork(): Result {
        val context = ContextCompat.getContextForLanguage(applicationContext)
        val notifications = BackupNotifications(context, R.string.backup_export_title)
        notifications.progress(context.getString(R.string.backup_exporting))
        return try {
            exportData(context)
            notifications.complete(context.getString(R.string.backup_export_complete))
            Result.success()
        } catch (e: CancellationException) {
            notifications.cancel()
            throw e
        } catch (_: Exception) {
            notifications.complete(context.getString(R.string.backup_export_failed))
            Result.failure()
        }
    }

    private suspend fun exportData(context: Context) {
        val inputUriStr = inputData.getString(KeyStrings.BACKUP_TARGET)
        val choices = inputData.getBooleanArray(KeyStrings.BACKUP_CHOICES)

        // 收集需要执行的备份任务
        val backupHelpers = if (choices != null) {
            BackupDataType.entries
                .filter { choices.getOrNull(it.ordinal) == true }
                .map { it.createBackupHelper(context) }
        } else {
            // 处理自动备份不传递选择状态的情况
            BackupDataType.entries.map { it.createBackupHelper(context) }
        }

        // 确定备份位置
        val finalBackupFileUri: Uri
        if (inputUriStr != null) {
            finalBackupFileUri = inputUriStr.toUri()
        } else {
            val savedBackupTarget = context.autoBackupStore.data.first().backupDirectory
            check(savedBackupTarget.isNotEmpty())

            // 创建备份文件
            val fileName = generateBackupFileName()
            val backupDir = DocumentFile.fromTreeUri(context, Uri.parse(savedBackupTarget))
                ?: error(context.getString(R.string.backup_error_access_directory))
            val backupFile = backupDir.createFile("application/zip", fileName)
                ?: error(context.getString(R.string.backup_error_create_file))

            finalBackupFileUri = backupFile.uri
        }

        // 执行备份逻辑
        val includeMedia =
            choices == null || choices.getOrNull(BackupDataType.DIARY.ordinal) == true

        // 写入备份数据信息
        writeDataInfoToFile(context, choices)

        // 并发导出各类数据
        coroutineScope {
            backupHelpers.map { helper ->
                async { helper.exportDataToTempFile(context) }
            }.awaitAll()
        }

        // 打包备份文件
        ZipHelper.createBackupFile(finalBackupFileUri, context, includeMedia)
    }

    /**
     * 将备份数据信息写入到 JSON 文件中。
     *
     * @param context 上下文
     * @param choice 备份数据类型的选择状况
     */
    private suspend fun writeDataInfoToFile(context: Context, choice: BooleanArray?) =
        withContext(Dispatchers.IO) {
            val infoMap = BackupHelperBase.generateDataInfo(context, choice)
            val content = BackupJson.encodeToString(DataInfoMap.serializer(), infoMap)
            writeContentToTempDataFile(
                context,
                BackupHelperBase.DATA_INFO_JSON,
                content,
            )
        }
}
