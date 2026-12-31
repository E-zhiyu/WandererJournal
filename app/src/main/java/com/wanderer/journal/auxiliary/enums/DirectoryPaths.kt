package com.wanderer.journal.auxiliary.enums

import android.content.Context
import java.io.File

/**
 * 自定义的私有目录路径
 *
 * @property DATA_TEMP 数据临时目录，主要用于备份和恢复时临时解压和压缩文件
 * @property MEDIA 存放媒体文件的永久目录
 * @property MEDIA_TEMP 媒体文件临时目录，主要用于临时生成日记分享图
 * @property COMPRESS_TEMP 图像压缩临时文件目录，使用外部存储以支持替换原图时的原子化移动
 */
enum class DirectoryPaths(
    private val contextFileFunction: (Context) -> File?,
    val childDirName: String,
) {
    DATA_TEMP(Context::getExternalCacheDir, "data_temp"),
    MEDIA({ context -> context.getExternalFilesDir(null) }, "medias"),
    MEDIA_TEMP(Context::getExternalCacheDir, "media_temp"),
    COMPRESS_TEMP({ it.getExternalFilesDir(null) }, "compress_temp");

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