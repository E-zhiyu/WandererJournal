package com.wanderer.journal.helpers

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.ContentResolver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.net.toUri
import com.hjq.permissions.permission.PermissionLists
import com.wanderer.journal.R
import com.wanderer.journal.data.save.store.updateStore
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import java.net.URL
import java.util.Locale
import javax.net.ssl.HttpsURLConnection

/**
 * 版本信息
 */
@Serializable
@JsonIgnoreUnknownKeys
data class VersionInfo(
    @SerialName("splitVersionCode")
    val versionCode: Long = 0,                  //版本代码
    @SerialName("splitVersionName")
    private val _splitVersionName: String = "", //版本名称
) {
    val versionName: String
        get() = if (_splitVersionName.startsWith("v", ignoreCase = true)) {
            _splitVersionName
        } else {
            "v$_splitVersionName"
        }
}

/**
 * 更新检测结果
 */
sealed class UpdateCheckResult {
    class DetectedNew(val info: VersionInfo, val changelog: String) : UpdateCheckResult()
    class NotDetected(val message: String) : UpdateCheckResult()
}

/**
 * 安装包下载结果
 */
sealed class DownloadResult {
    class Success(val fileUri: Uri, val contentUri: Uri) : DownloadResult()
    class Failure(val message: String) : DownloadResult()
}

private const val RELEASE_FILE_NAME = "WandererJournal"
private const val REPOSITORY_ADDRESS = "https://gitee.com/e-zhiyu/wanderer-journal"
private const val VERSION_INFO_PART = "/raw/main/VERSION.json"
private const val CHANGE_LOG_PART = "/raw/main/CHANGELOG.md"

/**
 * 检查更新
 *
 * @param context 上下文
 * @param isManual 是否为手动检查更新
 * @return 更新检测的结果
 */
suspend fun checkUpdate(
    context: Context,
    isManual: Boolean
): UpdateCheckResult {
    return try {
        val versionInfo = readVersionInfoFromRemote()

        // 保存读取到的版本信息
        context.updateStore.updateData {
            it.toBuilder()
                .setDetectedVersionName(versionInfo.versionName)
                .setDetectedVersionCode(versionInfo.versionCode)
                .build()
        }

        // 与跳过的版本比较
        val notDetectedMessage = context.getString(R.string.update_not_detected_message)
        if (!isManual && versionInfo.versionCode <= context.updateStore.data.first().skipVersionCode) {
            return UpdateCheckResult.NotDetected(notDetectedMessage)
        }

        // 获取更新日志
        val changeLog = readChangeLogFromRemote(
            AboutHelper.getVersionName(context),
            versionInfo.versionName
        )

        // 与当前版本进行比较
        val currentVersionCode = AboutHelper.getVersionCode(context)
        if (versionInfo.versionCode > currentVersionCode) {
            UpdateCheckResult.DetectedNew(versionInfo, changeLog)
        } else {
            UpdateCheckResult.NotDetected(notDetectedMessage)
        }
    } catch (_: Exception) {
        UpdateCheckResult.NotDetected(context.getString(R.string.update_check_error_message))
    }
}

/**
 * 从远程仓库获取版本信息
 */
suspend fun readVersionInfoFromRemote(): VersionInfo = withContext(Dispatchers.IO) {
    // 获取连接
    val url = URL(REPOSITORY_ADDRESS + VERSION_INFO_PART)
    val versionConnection = (url.openConnection() as HttpsURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 5_000
        readTimeout = 5_000
    }

    try {
        // 获取 JSON 字符串
        val content = versionConnection.inputStream.bufferedReader().use { reader ->
            buildString {
                var line: String?
                while (reader.readLine().also { line = it } != null) {
                    append(line).append('\n')
                }
            }
        }

        // 解析为 Kotlin 对象
        Json.decodeFromString<VersionInfo>(content)
    } finally {
        versionConnection.disconnect()
    }
}

/**
 * 从远程仓库获取更新日志
 * @param currentVersionName 当前版本名称
 * @param latestVersionName 提前从远程仓库获取的最新的版本名称
 */
private suspend fun readChangeLogFromRemote(
    currentVersionName: String,
    latestVersionName: String
): String = withContext(Dispatchers.IO) {
    // 创建连接
    val url = URL("$REPOSITORY_ADDRESS$CHANGE_LOG_PART")
    val connection = (url.openConnection() as HttpsURLConnection).apply {
        requestMethod = "GET"
        connectTimeout = 5_000
        readTimeout = 5_000
    }

    // 获取更新日志内容
    val content = StringBuilder()

    try {
        connection.inputStream.bufferedReader().use { reader ->
            // 逐行解析
            var isCollecting = false
            val versionRegex = Regex("^#\\s+v.*")

            var line: String?
            while (reader.readLine().also { line = it } != null) {
                val currentLine = line!!
                val trimmedLine = currentLine.trim()

                if (versionRegex.matches(trimmedLine)) {
                    // 如果版本号为当前版本，说明新版本的更新日志已经读取完毕，直接结束循环
                    if (trimmedLine.contains(currentVersionName)) {
                        break
                    }
                    // 仅从远程文件的最新版本开始读取更新日志
                    if (isCollecting || trimmedLine.contains(latestVersionName)) {
                        isCollecting = true
                        content.append(currentLine).append("\n")
                    }
                } else if (isCollecting) {
                    // 在目标版本日志范围内，直接拼接行
                    content.append(currentLine).append("\n")
                }
            }
        }
    } finally {
        connection.disconnect()
    }

    content.toString()
}

/**
 * 下载新版安装包
 *
 * @param context     上下文
 * @param versionName 需要下载的版本名称
 * @param callback    下载完成/失败后的回调，形参为结果对象
 */
fun downloadLatestFile(
    context: Context,
    versionName: String,
    callback: (result: DownloadResult) -> Unit,
) {
    // 生成文件名 (<RELEASE_FILE_NAME>_<versionName>_<bestAbi>.apk)
    val bestAbi = primaryCpuAbi
    val fileName = String.format("%s_%s_%s.apk", RELEASE_FILE_NAME, versionName, bestAbi)

    // 生成下载链接
    val downloadUrl = String.format(
        Locale.getDefault(),
        "%s/releases/download/%s/%s",
        REPOSITORY_ADDRESS,
        versionName,
        fileName
    )

    // 请求下载
    val request = DownloadManager.Request(downloadUrl.toUri()).apply {
        setAllowedNetworkTypes(
            DownloadManager.Request.NETWORK_WIFI or DownloadManager.Request.NETWORK_MOBILE
        )
        setTitle(context.getString(R.string.update_notification_title))
        setDescription(
            context.getString(
                R.string.update_notification_description,
                context.getString(R.string.common_app_name)
            )
        )
        setNotificationVisibility(
            DownloadManager.Request.VISIBILITY_VISIBLE_NOTIFY_COMPLETED
        )
        // 设置下载路径
        setDestinationInExternalPublicDir(Environment.DIRECTORY_DOWNLOADS, fileName)
    }

    // 获取下载服务
    val downloadManager = context.getSystemService(DownloadManager::class.java)
    val downloadId = downloadManager.enqueue(request)

    // 实例化下载完成的广播接收器
    val downloadFinishReceiver = object : BroadcastReceiver() {
        override fun onReceive(context: Context, intent: Intent) {
            val id = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1L)
            if (id == downloadId) {
                // 检测下载完成的状态
                val query = DownloadManager.Query().setFilterById(downloadId)
                downloadManager.query(query).use { cursor ->
                    if (cursor.moveToFirst()) {
                        try {
                            // 获取下载状态
                            val statusColumn = cursor.getColumnIndex(DownloadManager.COLUMN_STATUS)
                            if (statusColumn == -1) {
                                callback(DownloadResult.Failure(context.getString(R.string.update_apk_download_state_unknown)))
                            }
                            val status = cursor.getInt(statusColumn)

                            if (status == DownloadManager.STATUS_SUCCESSFUL) {
                                // 获取文件 URI
                                val uriColumn =
                                    cursor.getColumnIndex(DownloadManager.COLUMN_LOCAL_URI)
                                if (uriColumn == -1) {
                                    callback(DownloadResult.Failure(context.getString(R.string.update_apk_position_unknown)))
                                }
                                val fileUriStr = cursor.getString(uriColumn)
                                val contentUri = downloadManager.getUriForDownloadedFile(downloadId)
                                callback(DownloadResult.Success(fileUriStr.toUri(), contentUri))
                            } else {
                                callback(DownloadResult.Failure(context.getString(R.string.update_apk_download_failed)))
                            }
                        } catch (e: Exception) {
                            e.message?.let { callback(DownloadResult.Failure(it)) }
                        }
                    }
                }
            }

            // 注销自身
            context.unregisterReceiver(this)
        }
    }

    // 注册下载完毕监听器
    val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
        context.registerReceiver(downloadFinishReceiver, filter, Context.RECEIVER_EXPORTED)
    } else {
        ContextCompat.registerReceiver(
            context,
            downloadFinishReceiver,
            filter,
            ContextCompat.RECEIVER_EXPORTED
        )
    }
}

/**
 * 安装下载好的 APK 安装包
 *
 * @param context 上下文
 * @param contentUri 安装包的 content 类型 Uri
 */
fun installLatestApk(context: Context, contentUri: Uri) {
    // 判断是否为 content 类型
    if (contentUri.scheme != ContentResolver.SCHEME_CONTENT) {
        Toast.makeText(context, context.getString(R.string.update_error_not_content_uri), Toast.LENGTH_SHORT).show()
        return
    }

    fun install(context: Context, fileUri: Uri) {
        // 启动安装逻辑
        val intent = Intent(Intent.ACTION_VIEW).apply {
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            setDataAndType(fileUri, "application/vnd.android.package-archive")
        }
        context.startActivity(intent)
    }

    try {
        install(context, contentUri)
    } catch (_: Exception) {
        // 申请权限
        requestPermission(
            context = context,
            activity = null,
            onAllGranted = { install(context, contentUri) },
            onRequested = { granted, _ ->
                if (granted.isNotEmpty()) {
                    install(context, contentUri)
                }
            },
            permissions = listOf(PermissionLists.getRequestInstallPackagesPermission())
        )
    }
}

/**
 * 获取设备当前首选的 CPU ABI 架构（如 "arm64-v8a", "armeabi-v7a", "x86_64"）
 */
val primaryCpuAbi: String
    get() = Build.SUPPORTED_ABIS?.firstOrNull() ?: "arm64-v8a"