package com.wanderer.journal.auxiliary.enums

import android.content.Context
import java.io.File

enum class DirectoryPaths(
    private val contextFileFunction: (Context) -> File?,
    val childDirName: String,
) {
    DATA_TEMP(Context::getExternalCacheDir, "data_temp"),
    MEDIA({ context -> context.getExternalFilesDir(null) }, "medias"),
    MEDIA_TEMP(Context::getExternalCacheDir, "media_temp");

    /**
     * 获取文件夹路径并自动创建文件夹
     *
     * @param context 上下文
     * @return 文件夹 File 实例（文件夹创建失败返回 null）
     */
    fun getDir(context: Context): File? {
        val parentDir = contextFileFunction(context) ?: return null
        val targetDir = File(parentDir, childDirName)
        return if (!targetDir.exists() && !targetDir.mkdirs()) null else targetDir
    }
}