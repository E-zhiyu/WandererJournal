package com.wanderer.journal.automation.worker.backup

import android.content.Context
import androidx.core.net.toUri
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.ImportResult
import com.wanderer.journal.auxiliary.enums.types.BackupDataType
import com.wanderer.journal.auxiliary.enums.unique.KeyStrings
import com.wanderer.journal.helpers.file.ZipHelper
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * 数据恢复 Worker。
 *
 * 由原来的 {@code RxWorker} 改为 [CoroutineWorker]，文件解压和数据导入通过 Kotlin 协程执行。
 */
class RestoreWorker(
    appContext: Context,
    workerParams: WorkerParameters,
) : CoroutineWorker(appContext, workerParams) {

    override suspend fun doWork(): Result {
        // 获取输入的数据
        val context = applicationContext
        val notifications = BackupNotifications(context, R.string.import_data)
        val inputUriStr = inputData.getString(KeyStrings.BACKUP_TARGET)
        val choices = inputData.getBooleanArray(KeyStrings.BACKUP_CHOICES)

        // 判断输入参数是否为空
        if (inputUriStr == null) {
            notifications.complete("未选择备份文件，无法导入。")
            return Result.failure()
        }
        // TODO: 文案要放到 strings.xml 中

        // 解压文件并写入数据
        notifications.progress("正在导入数据……")
        val uri = inputUriStr.toUri()
        val resultFlagList = BackupDataType.entries.map { type ->
            if (choices == null || choices.getOrNull(type.ordinal) == true) {
                ImportResult.missed()
            } else {
                ImportResult.success()
            }
        }.toMutableList() // 存有数据导入结果的列表

        return try {
            // 读取备份文件信息
            val infoMap = withContext(Dispatchers.IO) {
                ZipHelper.getDataInfoFromBackupFile(context, uri)
            } ?: throw RuntimeException("无法读取备份文件信息，请选择正确的备份文件")

            // 获取需要解压的文件名
            val allowedFileNameSet = mutableSetOf<String>()
            infoMap.fileNames.forEachIndexed { i, fileName ->
                val selected = choices == null ||
                        (i < choices.size && choices[i])
                if (selected && fileName != null) {
                    allowedFileNameSet.add(fileName)
                }
            }

            val includeMedia = choices == null || (
                    choices.getOrNull(BackupDataType.DIARY.ordinal) == true &&
                            infoMap.fileNames.getOrNull(BackupDataType.DIARY.ordinal) != null
                    )

            // 解压备份文件
            val extractedFiles = ZipHelper.unpackBackupFileWithFilter(
                context,
                uri,
                allowedFileNameSet,
                includeMedia,
            )

            // 逐个导入数据
            for (file in extractedFiles) {
                // 根据文件名判断数据类型
                val type = BackupDataType.fromFileName(file.name) ?: continue

                // 使用对应的备份 Helper 导入数据
                try {
                    val helper = type.createBackupHelper(context)
                    resultFlagList[type.ordinal] =
                        helper.importDataFromTempFile(context, file)
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    resultFlagList[type.ordinal] = ImportResult.failure(e)
                }
            }

            if (resultFlagList.all { it is ImportResult.Success }) {
                notifications.complete("所有数据均导入成功。")
                Result.success()
            } else {
                notifications.complete(buildResultMessage(resultFlagList, choices))
                Result.failure()
            }
        } catch (e: CancellationException) {
            notifications.cancel()
            throw e
        } catch (_: Exception) {
            notifications.complete("数据导入失败，请检查备份文件。")
            Result.failure()
        }
    }

    /**
     * 根据数据导入情况生成通知内容。
     *
     * @param resultList 数据导入标识符列表
     * @param choices 用户导入数据的选择情况
     * @return 数据导入反馈通知的内容
     */
    private fun buildResultMessage(
        resultList: List<ImportResult>,
        choices: BooleanArray?,
    ): String {
        val strBuilder = StringBuilder("数据导入发生异常")

        // 根据结果生成反馈信息
        for (dataType in BackupDataType.entries) {
            val result = resultList[dataType.ordinal]
            if (result is ImportResult.Success ||
                (choices != null && choices.getOrNull(dataType.ordinal) == false)
            ) {
                continue
            }

            strBuilder.append("，“").append(dataType.title).append("”").append(result.title)
        }

        return strBuilder.append("。").toString()
    }
}
