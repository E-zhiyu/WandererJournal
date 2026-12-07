package com.wanderer.journal.data.save.db.services

import android.content.Context
import android.location.Location
import android.net.Uri
import androidx.sqlite.db.SimpleSQLiteQuery
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.entities.MediaEntity
import com.wanderer.journal.data.save.db.entities.ParagraphEntity
import com.wanderer.journal.helpers.file.FileHelper
import com.wanderer.journal.ui.pages.diary.ParagraphFilter
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

object ParagraphService {

    /**
     * 插入新日记段落并插入新添加的媒体
     *
     * @param startDate              写日记界面的起始日期
     * @param paragraph              新段落实体
     * @param mediaUriList           媒体 Uri 列表
     * @param location               段落的位置信息
     * @param isHiddenParagraphShown 隐藏的段落是否显示
     * @param context                上下文
     * @return 段落插入结果（-1 表示内容为空未插入）
     */
    suspend fun addParagraph(
        startDate: LocalDate,
        paragraph: ParagraphEntity,
        mediaUriList: List<Uri>?,
        location: Location?,
        isHiddenParagraphShown: Boolean,
        context: Context,
    ): Int = withContext(Dispatchers.IO) {
        val db = DiaryDb.getInstance(context)
        if (paragraph.content.isEmpty()) return@withContext -1

        val locationPair: Pair<Boolean, Location>? = location?.let {
            val isFineLocation = XXPermissions.isGrantedPermission(
                context,
                PermissionLists.getAccessFineLocationPermission()
            )
            isFineLocation to it
        }

        db.paragraphDao().addParagraph(
            startDate,
            paragraph,
            mediaUriList,
            locationPair,
            isHiddenParagraphShown,
            db.mediaDao()
        )
    }

    /**
     * 更新段落并插入新添加的媒体
     *
     * @param paragraph 更新后的段落
     * @param mediaList 最终的媒体列表
     * @param location  段落的位置信息
     * @param context   上下文
     */
    suspend fun modifyParagraph(
        paragraph: ParagraphEntity,
        mediaList: List<MediaEntity>,
        location: Location?,
        context: Context,
    ) = withContext(Dispatchers.IO) {
        val db = DiaryDb.getInstance(context)
        val paragraphDao = db.paragraphDao()

        val locationPair: Pair<Boolean, Location>? = location?.let {
            val isFineLocation = XXPermissions.isGrantedPermission(
                context,
                PermissionLists.getAccessFineLocationPermission()
            )
            isFineLocation to it
        }

        val oldMediaUriSet = paragraphDao.modifyParagraph(
            paragraph,
            mediaList,
            locationPair,
            db.mediaDao()
        )

        // 删除旧媒体文件
        oldMediaUriSet?.forEach { uri ->
            FileHelper.deleteFile(uri, context)
        }
    }

    /**
     * 根据段落编号更新创建时间
     *
     * @param paragraphId            需要更新的段落的编号
     * @param startDate              列表中最开始的日期
     * @param newCreateTime          更新后的创建时间
     * @param isHiddenParagraphShown 隐藏的段落是否显示
     * @param db                     数据库实例
     * @return 更新后段落在列表中的下标
     */
    suspend fun modifyCreateTime(
        paragraphId: Long,
        startDate: LocalDate,
        newCreateTime: LocalTime,
        isHiddenParagraphShown: Boolean,
        db: DiaryDb,
    ): Int = withContext(Dispatchers.IO) {
        db.paragraphDao().modifyCreateTime(
            startDate,
            newCreateTime,
            paragraphId,
            isHiddenParagraphShown
        )
    }

    /**
     * 删除段落的同时删除其绑定的媒体文件
     *
     * @param paragraph 待删除的段落
     * @param context   上下文
     */
    suspend fun deleteParagraphAndMedia(
        paragraph: ParagraphEntity,
        context: Context,
    ) = withContext(Dispatchers.IO) {
        val db = DiaryDb.getInstance(context)
        val mediaDao = db.mediaDao()
        val paragraphDao = db.paragraphDao()

        // 删除媒体文件
        val mediasToBeDeleted = mediaDao.getMediaByParagraphId(paragraph.paragraphId)
        for (media in mediasToBeDeleted) {
            FileHelper.deleteFile(media.fileUri, context)
        }

        // 删除数据库中的记录
        paragraphDao.deleteParagraph(paragraph)
    }

    /**
     * 获取匹配搜索的段落的编号
     *
     * @param filter 段落过滤条件
     * @param db     数据库实例
     * @return 包含所有匹配搜索的段落编号列表的 [Flow]
     */
    fun getFilterMatchedParagraphIdsFlow(
        filter: ParagraphFilter,
        db: DiaryDb,
    ): Flow<List<Long>> {
        if (!filter.hasFilter) return emptyFlow()

        val paragraphDao = db.paragraphDao()
        val sql = StringBuilder("SELECT p.paragraphId FROM paragraphs p WHERE 1=1 ")

        if (!filter.showHiddenParagraph) {
            sql.append(" AND p.privacyType != 2 ")
        }

        val keywords = filter.keyword.split("\\s+".toRegex()).filter { it.isNotEmpty() }
        val args = getSearchArgs(keywords, filter.emotionWhiteList, sql, filter.andMode)

        // 媒体
        if (filter.mediaRequired) {
            sql.append(" AND p.paragraphId IN (SELECT parentParagraphId FROM medias)")
        }

        // 位置
        if (filter.locationRequired) {
            sql.append(" AND p.paragraphId IN (SELECT paragraphId FROM locations)")
        }

        val rawQuery = SimpleSQLiteQuery(sql.toString(), args.toTypedArray())
        return paragraphDao.getSearchMatchedParagraphIdsRawFlow(rawQuery)
    }

    /**
     * 获取搜索参数
     *
     * @param keywordList      搜索关键词列表
     * @param emotionWhiteList 情绪标签白名单（k：标签编号；v：要求的等级范围，闭区间 `first..last`）
     * @param sql              SQL 语句构建器
     * @param isAndMode        多词搜索模式是否为“与”模式
     * @return 匹配 SQL 中参数通配符的参数列表
     */
    private fun getSearchArgs(
        keywordList: List<String>?,
        emotionWhiteList: Map<Long, IntRange>?,
        sql: StringBuilder,
        isAndMode: Boolean,
    ): List<Any> {
        val args = mutableListOf<Any>()

        // 动态拼接多词内容过滤 (LIKE 方案)
        val useContentFilter = !keywordList.isNullOrEmpty()
        if (useContentFilter) {
            sql.append(" AND (")
            val joiner = if (isAndMode) " AND " else " OR "
            val effectiveKeywords = keywordList.filter { it.isNotEmpty() }

            effectiveKeywords.forEachIndexed { index, keyword ->
                // 转义处理，防止用户输入 % 或 _ 导致逻辑崩溃
                val safeKeyword = keyword
                    .replace("/", "//")
                    .replace("%", "/%")
                    .replace("_", "/_")

                sql.append(" content LIKE ? ESCAPE '/'")
                args.add("%$safeKeyword%")

                if (index < effectiveKeywords.size - 1) {
                    sql.append(joiner)
                }
            }

            sql.append(")")
        }

        // 动态拼接情绪标签过滤：等级落在闭区间 [下限, 上限] 内才算命中
        val useEmotionFilter = !emotionWhiteList.isNullOrEmpty()
        if (useEmotionFilter) {
            sql.append(" AND EXISTS (SELECT 1 FROM emotionParagraphCrossRef ref WHERE ref.paragraphId = p.paragraphId AND (")
            emotionWhiteList.entries.forEachIndexed { index, entry ->
                sql.append("(ref.emotionId = ? AND ref.degree BETWEEN ? AND ?)")
                args.add(entry.key)                  // emotionId
                args.add(entry.value.first)          // 等级下限
                args.add(entry.value.last)           // 等级上限
                if (index < emotionWhiteList.size - 1) sql.append(" OR ")
            }
            sql.append("))")
        }

        return args
    }
}