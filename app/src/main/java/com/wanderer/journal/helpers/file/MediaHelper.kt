package com.wanderer.journal.helpers.file

import android.content.ContentResolver
import android.content.ContentValues
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Canvas
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.provider.MediaStore
import android.util.Log
import android.util.Size
import android.webkit.MimeTypeMap
import android.webkit.WebView
import androidx.core.graphics.createBitmap
import androidx.exifinterface.media.ExifInterface
import androidx.lifecycle.LifecycleOwner
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.enums.DirectoryPaths
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import com.wanderer.journal.data.save.db.TypeConverter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import top.zibin.luban.api.Luban
import top.zibin.luban.api.OnCompressListener
import java.io.File
import java.io.FileInputStream
import java.io.FileOutputStream
import java.io.IOException
import java.io.InputStream
import java.nio.file.Files
import java.nio.file.StandardCopyOption
import java.nio.file.attribute.BasicFileAttributes
import java.time.LocalDateTime
import java.time.format.DateTimeParseException
import kotlin.coroutines.resume

interface ImageCompressCallback {
    fun failed(message: String)

    fun succeed()
}

/**
 * 媒体文件信息
 *
 * @property uri              文件 Uri
 * @property size             文件大小，单位 B
 * @property name             文件名
 * @property createdTimeStamp 拍摄时间的毫秒时间戳，无法获取时使用文件最后修改时间
 */
data class MediaFileInfo(
    val uri: Uri,
    val size: Long,
    val name: String,
    val createdTimeStamp: Long,
)

/**
 * 媒体文件详细信息
 *
 * @param dateTime    拍摄时间，无法获取时使用文件最后修改时间
 * @param size        文件大小，单位 B
 * @param width       像素宽度
 * @param height      像素高度
 * @param fileName    文件名称
 * @param device      拍摄设备
 * @param aperture    光圈大小
 * @param shutter     快门速度
 * @param iso         ISO 值
 * @param focalLength 焦距
 * @param isFlashUsed 是否使用闪光灯
 * @param latitude    纬度
 * @param longitude   经度
 */
data class MediaDetail(
    val dateTime: LocalDateTime? = null,
    val size: Long = 0,
    val width: Int = 0,
    val height: Int = 0,
    val fileName: String? = null,
    val device: String? = null,
    val aperture: Double = 0.0,
    val shutter: Double = 0.0,
    val iso: Int = 0,
    val focalLength: Double = 0.0,
    val isFlashUsed: Boolean = false,
    val latitude: Double? = null,
    val longitude: Double? = null
)

// ==================== WebView 截图 ====================

/**
 * 后台测绘并将 WebView 转换为全量长图
 *
 * 注意：WebView 的 measure/layout/draw 必须在主线程调用，
 * 调用方需保证在主线程。
 */
suspend fun captureWebView(webView: WebView): Bitmap? = withContext(Dispatchers.Main) {
    try {
        val context = webView.context
        val screenWidthPx = context.resources.displayMetrics.widthPixels
        val density = context.resources.displayMetrics.density
        Log.d(LogTags.MEDIA_HELPER.n(), "屏幕密度：$density")
        val realHeight = (webView.contentHeight * density).toInt()

        webView.measure(screenWidthPx, realHeight)
        webView.layout(0, 0, screenWidthPx, realHeight)
        Log.d(LogTags.MEDIA_HELPER.n(), "宽度：$screenWidthPx")
        Log.d(LogTags.MEDIA_HELPER.n(), "高度：$realHeight")

        val bitmap = createBitmap(screenWidthPx, realHeight)
        val canvas = Canvas(bitmap)
        webView.scrollTo(0, 0)
        webView.draw(canvas)

        bitmap
    } catch (_: OutOfMemoryError) {
        Log.e(LogTags.MEDIA_HELPER.n(), "内存不足，无法转换为图片")
        null
    }
}

/**
 * 将 Bitmap 保存为文件
 */
suspend fun saveBitmapToFile(context: Context, bitmap: Bitmap): File? =
    withContext(Dispatchers.IO) {
        val shareFolder = DirectoryPaths.MEDIA_TEMP.getDir(context) ?: return@withContext null
        val imageFile = File(shareFolder, "diary_share_${System.currentTimeMillis()}.jpg")

        try {
            FileOutputStream(imageFile).use { stream ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 100, stream)
                stream.flush()
            }
            imageFile
        } catch (_: IOException) {
            Log.e(LogTags.MEDIA_HELPER.n(), "无法创建图片")
            null
        }
    }

// ==================== 保存媒体到相册 ====================

/**
 * 将媒体文件保存至相册
 *
 * @return 保存后的媒体文件的 content Uri
 */
suspend fun saveMediaToGallery(context: Context, mediaUri: Uri?): Uri? = withContext(
    Dispatchers.IO
) {
    if (mediaUri?.path == null) {
        return@withContext null
    }

    val sourceFile = File(mediaUri.path!!)
    if (!sourceFile.exists()) {
        return@withContext null
    }

    // 根据文件后缀获取 MimeType
    val mimeType = detectMimeType(context = context, uri = mediaUri)
    val isVideo = mimeType.startsWith("video")

    val resolver = context.contentResolver
    val fileName = sourceFile.name
    val values = ContentValues().apply {
        put(MediaStore.MediaColumns.DISPLAY_NAME, fileName)
        put(MediaStore.MediaColumns.MIME_TYPE, mimeType)
    }

    val collectionUri: Uri
    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
        if (isVideo) {
            collectionUri = MediaStore.Video.Media.EXTERNAL_CONTENT_URI
            values.put(
                MediaStore.Video.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_MOVIES}/${context.packageName}"
            )
        } else {
            collectionUri = MediaStore.Images.Media.EXTERNAL_CONTENT_URI
            values.put(
                MediaStore.Images.Media.RELATIVE_PATH,
                "${Environment.DIRECTORY_PICTURES}/${context.packageName}"
            )
        }
        values.put(MediaStore.MediaColumns.IS_PENDING, 1)
    } else {
        val targetDir = if (isVideo) {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_MOVIES)
        } else {
            Environment.getExternalStoragePublicDirectory(Environment.DIRECTORY_PICTURES)
        }
        val appDir = File(targetDir, context.packageName)
        if (!appDir.exists() && !appDir.mkdirs()) {
            return@withContext null
        }
        val targetFile = File(appDir, fileName)
        values.put(MediaStore.MediaColumns.DATA, targetFile.absolutePath)

        collectionUri = if (isVideo) {
            MediaStore.Video.Media.EXTERNAL_CONTENT_URI
        } else {
            MediaStore.Images.Media.EXTERNAL_CONTENT_URI
        }
    }

    val itemUri = resolver.insert(collectionUri, values)

    itemUri?.let {
        try {
            FileInputStream(sourceFile).use { inputStream ->
                resolver.openOutputStream(it)?.use { outputStream ->
                    val buffer = ByteArray(4096)
                    var byteCount: Int
                    while (inputStream.read(buffer).also { count -> byteCount = count } != -1) {
                        outputStream.write(buffer, 0, byteCount)
                    }
                    outputStream.flush()
                } ?: throw IOException("无法打开输出流")
            }

            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
                values.clear()
                values.put(MediaStore.MediaColumns.IS_PENDING, 0)
                resolver.update(it, values, null, null)
            }
        } catch (e: IOException) {
            resolver.delete(it, null, null)
            throw e
        }
    }

    itemUri
}

// ==================== HDR 检测 ====================

/**
 * 根据图片的 Uri 判断其是否为 HDR 图片
 */
suspend fun isHdrImage(context: Context, imageUri: Uri?): Boolean =
    withContext(Dispatchers.IO) {
        // GainMap API 在 Android 14 (API 34) 引入
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            return@withContext false
        }
        imageUri ?: return@withContext false

        context.contentResolver.openInputStream(imageUri)?.use { stream ->
            val options = BitmapFactory.Options().apply { inSampleSize = 4 }
            val bitmap = BitmapFactory.decodeStream(stream, null, options) ?: return@use false
            try {
                bitmap.hasGainmap()
            } finally {
                bitmap.recycle()
            }
        } ?: false
    }

// ==================== 读取媒体目录 ====================

/**
 * 读取媒体文件夹中的图片文件
 */
suspend fun readMediaDir(context: Context): List<MediaFileInfo> =
    withContext(Dispatchers.IO) {
        val mediaDir = DirectoryPaths.MEDIA.getDir(context) ?: return@withContext emptyList()
        val mimeTypeMap = MimeTypeMap.getSingleton()
        val resolver = context.contentResolver

        mediaDir.listFiles { _, name ->
            val extension = getFileExtension(name) ?: return@listFiles false
            val mimeType = mimeTypeMap.getMimeTypeFromExtension(extension.lowercase())
            mimeType?.startsWith(prefix = "image/", ignoreCase = true) == true
        }.orEmpty().map { file ->
            ensureActive()
            val uri = Uri.fromFile(file)
            val attrs = Files.readAttributes(file.toPath(), BasicFileAttributes::class.java)
            val dateTime =
                resolver.readExif(uri).mediaDateTime { attrs.lastModifiedTime().toMillis() }
            MediaFileInfo(
                uri = uri,
                size = attrs.size(),
                name = file.name,
                createdTimeStamp = TypeConverter.fromLocalDateTime(dateTime) ?: -1L
            )
        }
    }

// ==================== 媒体详情 ====================

/**
 * 获取媒体详情，宽高按图片的显示方向返回。
 */
suspend fun getMediaDetail(context: Context, uri: Uri): MediaDetail =
    withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val exif = resolver.readExif(uri)
        val dimensions = resolver.readImageSize(uri, exif)
        val dateTime = exif.mediaDateTime { getLastModifyTimeByUri(context, uri) }

        val detail = MediaDetail(
            dateTime = dateTime,
            size = getFileSizeByUri(context, uri),
            width = dimensions.width,
            height = dimensions.height,
            fileName = getFileNameByUri(context, uri)
        )
        if (exif == null) return@withContext detail

        val device = exif.getAttribute(ExifInterface.TAG_MODEL)?.let { model ->
            listOfNotNull(model, exif.getAttribute(ExifInterface.TAG_MAKE)).joinToString(", ")
        }
        val flash = exif.getAttributeInt(ExifInterface.TAG_FLASH, 0)
        val location = exif.latLong

        detail.copy(
            device = device,
            aperture = exif.getAttributeDouble(ExifInterface.TAG_F_NUMBER, 0.0),
            shutter = exif.getAttributeDouble(ExifInterface.TAG_EXPOSURE_TIME, -1.0),
            iso = exif.getAttributeInt(ExifInterface.TAG_PHOTOGRAPHIC_SENSITIVITY, 0),
            focalLength = exif.getAttributeDouble(ExifInterface.TAG_FOCAL_LENGTH, 0.0),
            isFlashUsed = (flash and ExifInterface.FLAG_FLASH_FIRED.toInt()) != 0,
            latitude = location?.get(0),
            longitude = location?.get(1)
        )
    }

private inline fun <T> ContentResolver.readImage(uri: Uri, read: (InputStream) -> T): T? =
    try {
        openInputStream(uri)?.use(read)
    } catch (e: IOException) {
        Log.w(LogTags.MEDIA_HELPER.n(), "读取图片信息失败", e)
        null
    }

private fun ContentResolver.readImageSize(uri: Uri, exif: ExifInterface?): Size {
    fun validSize(width: Int, height: Int) =
        if (width > 0 && height > 0) Size(width, height) else null

    val exifSize = exif?.run {
        validSize(
            getAttributeInt(ExifInterface.TAG_IMAGE_WIDTH, 0),
            getAttributeInt(ExifInterface.TAG_IMAGE_LENGTH, 0)
        )
    }
    // 无 EXIF 的 PNG 等图片仍有尺寸信息。重新打开流，只读图片头，不分配像素缓冲区。
    val size = exifSize ?: readImage(uri) { stream ->
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeStream(stream, null, options)
        validSize(options.outWidth, options.outHeight)
    } ?: return Size(0, 0)

    return when (exif?.rotationDegrees) {
        90, 270 -> Size(size.height, size.width)
        else -> size
    }
}

private fun ContentResolver.readExif(uri: Uri): ExifInterface? =
    readImage(uri) { ExifInterface(it) }

// 列表和详情共用同一取时规则，只有缺少有效拍摄时间时才查询修改时间。
private inline fun ExifInterface?.mediaDateTime(lastModified: () -> Long): LocalDateTime? =
    this?.originalDateTime() ?: TypeConverter.toLocalDateTime(lastModified().takeIf { it >= 0 })

private fun ExifInterface.originalDateTime(): LocalDateTime? {
    val value = getAttribute(ExifInterface.TAG_DATETIME_ORIGINAL) ?: return null
    return try {
        LocalDateTime.parse(value, CustomDateTimeFormatter.DateTimeSecond)
    } catch (_: DateTimeParseException) {
        null
    }
}

// ==================== EXIF 读写 ====================

// 只扫描一次公开的 TAG_* 常量，多个别名可能指向同一个标签。
private val exifTags by lazy {
    ExifInterface::class.java.fields
        .filter { it.name.startsWith("TAG_") && it.type == String::class.java }
        .mapNotNull { field ->
            try {
                field.get(null) as? String
            } catch (_: IllegalAccessException) {
                null
            }
        }
        .distinct()
}

/**
 * 从文件中读取 EXIF 数据
 */
suspend fun getExifFromFile(target: File): Map<String, String> =
    withContext(Dispatchers.IO) {
        val exif = ExifInterface(target)
        buildMap {
            for (tag in exifTags) {
                exif.getAttribute(tag)?.let { put(tag, it) }
            }
        }
    }

/**
 * 将 EXIF 数据写入到文件中
 */
suspend fun writeExifToFile(target: File, exifMap: Map<String, String>?) =
    withContext(Dispatchers.IO) {
        if (exifMap.isNullOrEmpty()) return@withContext

        ExifInterface(target).run {
            exifMap.forEach { [tag, value] -> setAttribute(tag, value) }
            saveAttributes()
        }
    }

// ==================== 图片压缩 ====================

/**
 * 压缩图片并替换原图
 *
 * Luban 是回调式 API，这里用 `suspendCancellableCoroutine` 桥接。
 * 成功时 resume；失败时 resume 对应的错误。
 */
suspend fun compressImage(
    uri: Uri?,
    context: Context,
    lifecycleOwner: LifecycleOwner,
    callback: ImageCompressCallback? = null
) = withContext(Dispatchers.IO) {
    // 判断 Uri 类型
    if (uri == null || ContentResolver.SCHEME_FILE != uri.scheme) {
        Log.e(LogTags.MEDIA_HELPER.n(), "Uri类型为空或不为file")
        callback?.failed("无法获取原图文件")
        return@withContext
    }

    // 获取输出目录
    val outputDir = DirectoryPaths.MEDIA_TEMP.getDir(context)
    if (outputDir == null) {
        Log.e(LogTags.MEDIA_HELPER.n(), "无法获取压缩图片输出目录")
        callback?.failed("无法获取图片输出目录")
        return@withContext
    }

    // 获取原始文件数据
    val path = uri.path ?: run {
        Log.e(LogTags.MEDIA_HELPER.n(), "无法从Uri中获取路径")
        callback?.failed("无法获取原图文件")
        return@withContext
    }
    val originFile = File(path)
    val originExifMap = getExifFromFile(originFile)
    val originSize = Files.readAttributes(
        originFile.toPath(), BasicFileAttributes::class.java
    ).size()
    val originModifiedTime = originFile.lastModified()

    // Luban 的 launch() 要求在带 Looper 的线程调用，
    // 通过 suspendCancellableCoroutine 切回 Main 触发
    withContext(Dispatchers.Main) {
        suspendCancellableCoroutine { cont ->
            Luban.with(context)
                .load(uri)
                .bindLifecycle(lifecycleOwner)
                .setTargetDir(outputDir)
                .setCompressListener(object : OnCompressListener {
                    override fun onStart() {
                    }

                    override fun onSuccess(file: File) {
                        val newSize = Files.readAttributes(
                            file.toPath(), BasicFileAttributes::class.java
                        ).size()

                        if (originSize <= newSize) {
                            Log.w(LogTags.MEDIA_HELPER.n(), "压缩后大小无变化或者更大")
                            callback?.failed("图片已无法继续压缩")
                            cont.resume(Unit)
                            return
                        }

                        val copiedPath = Files.copy(
                            file.toPath(),
                            originFile.toPath(),
                            StandardCopyOption.REPLACE_EXISTING
                        )
                        if (!copiedPath.toFile().setLastModified(originModifiedTime)) {
                            Log.w(LogTags.MEDIA_HELPER.n(), "无法恢复原来的最后编辑时间")
                        }
                        runBlocking { writeExifToFile(copiedPath.toFile(), originExifMap) }

                        callback?.succeed()
                        cont.resume(Unit)
                    }

                    override fun onError(e: Throwable) {
                        // 清理临时目录是 suspend，需在外部协程处理，这里直接调起
                        callback?.failed("图片压缩失败")
                        cont.resume(Unit)
                    }
                })
                .launch()
        }
    }
}
