package com.wanderer.journal.data.save.db.services

import android.content.ContentResolver
import android.content.Context
import android.net.Uri
import androidx.core.net.toUri
import androidx.room.withTransaction
import androidx.sqlite.db.SimpleSQLiteQuery
import com.wanderer.journal.auxiliary.classes.ParagraphAttachment
import com.wanderer.journal.auxiliary.classes.ParagraphFilter
import com.wanderer.journal.auxiliary.enums.DirectoryPaths
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.daos.escapeForLike
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.LocationEntity
import com.wanderer.journal.data.save.db.entities.MediaEntity
import com.wanderer.journal.data.save.db.entities.ParagraphEntity
import com.wanderer.journal.helpers.file.copyFile
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.LocalTime

/** 管理段落、所属日记及情绪、位置、媒体等关联数据。 */
internal class ParagraphService(
    context: Context,
    private val db: DiaryDb = DiaryDb.getInstance(context),
) {
    private val appContext = context.applicationContext
    private val diaries = DiaryService(appContext, db)
    private val dao = db.paragraphDao()
    private val mediaDao = db.mediaDao()
    private val emotionDao = db.emotionTagDao()

    fun paragraphs(showHidden: Boolean) = dao.getAllParagraphFlow(showHidden)

    fun count() = dao.getParagraphCountFlow()

    suspend fun countOn(date: LocalDate) = dao.getParagraphCountByDateRange(date, date.plusDays(1))

    fun statistics() = dao.getParagraphStatisticsFlow()

    fun emotionTags() = emotionDao.getEmotionTagFlow()

    fun emotionStatistics() = emotionDao.getParagraphEmotionTagStatisticsFlow()

    fun matchedIds(filter: ParagraphFilter): Flow<List<Long>> =
        if (filter.hasFilter) dao.getSearchMatchedParagraphIdsRawFlow(filter.toSearchQuery())
        else flowOf(emptyList())

    /**
     * 新增时返回新编号，编辑时保留段落编号和仍在使用的媒体记录。
     *
     * @param paragraphId 段落编号，传递 `null` 表示新增段落，否则表示修改指定编号的段落
     * @param content 段落原文
     * @param attachment 段落附属数据
     */
    suspend fun save(
        paragraphId: Long?,
        content: String,
        attachment: ParagraphAttachment,
    ): Long = withContext(Dispatchers.IO) {
        val time = attachment.time ?: LocalTime.now()
        val copied = mutableListOf<Uri>()
        val removed = mutableListOf<Uri>()
        val savedId = try {
            // 文件复制可能耗时，放在 Room 写事务之外。
            for (uri in attachment.mediaUris) {
                if (uri.scheme != ContentResolver.SCHEME_CONTENT) continue
                val file = copyFile(appContext, uri, DirectoryPaths.MEDIA.getDir(appContext))
                copied.add(checkNotNull(file) { "无法复制段落媒体文件" }.toUri())
            }

            db.withTransaction {
                val paragraph = ParagraphEntity(
                    paragraphId = paragraphId ?: 0L,
                    parentDiaryId = diaries.getOrCreateId(attachment.date),
                    content = content.trim(),
                    createTime = time,
                    privacyType = attachment.privacyType,
                )
                val id = if (paragraphId == null) {
                    dao.insertParagraph(paragraph)
                } else {
                    check(dao.updateParagraph(paragraph) == 1) { "要修改的段落已不存在" }
                    emotionDao.deleteEmotionTagRefByParagraphId(paragraphId)
                    dao.deleteLocationByParagraphId(paragraphId)
                    val obsolete = dao.getMediaByParagraphId(paragraphId)
                        .filterNot { it.fileUri in attachment.mediaUris }
                    for (batch in obsolete.chunked(SQL_BATCH_SIZE)) {
                        mediaDao.deleteMediaById(batch.map { it.mediaId })
                        batch.mapTo(removed) { it.fileUri }
                    }
                    paragraphId
                }

                emotionDao.insertEmotionTagRef(attachment.emotions.map { [emotionId, degree] ->
                    EmotionParagraphRefEntity(id, emotionId, degree)
                })
                attachment.location?.let { [fine, location] ->
                    dao.insertLocation(
                        LocationEntity(
                            paragraphId = id,
                            latitude = location.latitude,
                            longitude = location.longitude,
                            altitude = location.altitude.takeIf { location.hasAltitude() },
                            isFineLocation = fine,
                            provider = location.provider,
                        )
                    )
                }
                mediaDao.insertMedia(copied.map {
                    MediaEntity(
                        fileUri = it,
                        parentParagraphId = id
                    )
                })
                id
            }
        } catch (e: Exception) {
            mediaDao.deleteUnreferencedFiles(appContext, copied)
            throw e
        }
        mediaDao.deleteUnreferencedFiles(appContext, removed)
        savedId
    }

    /**
     * 删除段落
     *
     * @param ids 需要删除的段落的编号
     */
    suspend fun delete(ids: Set<Long>) {
        if (ids.isEmpty()) return
        val files = db.withTransaction {
            ids.chunked(SQL_BATCH_SIZE).flatMap { batch ->
                val paragraphIds = batch.toSet()
                val uris = mediaDao.getMediaUriByParagraphId(paragraphIds)
                dao.deleteParagraphById(paragraphIds)
                uris
            }
        }
        mediaDao.deleteUnreferencedFiles(appContext, files)
    }
}

/** 仅拼接固定的筛选条件，用户输入通过占位符绑定。匹配顺序与段落列表一致。 */
internal fun ParagraphFilter.toSearchQuery(): SimpleSQLiteQuery {
    val conditions = mutableListOf<String>()
    val args = mutableListOf<Any>()
    if (!showHiddenParagraph) {
        conditions += "p.privacyType != ?"
        args += ParagraphPrivacyType.HIDE_FROM_LIST.ordinal
    }
    val words = keywords
    if (words.isNotEmpty()) {
        val joiner = if (andMode) " AND " else " OR "
        conditions += words.joinToString(joiner, "(", ")") { word ->
            args += "%${word.escapeForLike()}%"
            "p.content LIKE ? ESCAPE '/'"
        }
    }
    if (emotionWhiteList.isNotEmpty()) {
        val tags = emotionWhiteList.entries.joinToString(" OR ") { [emotionId, range] ->
            args += emotionId
            args += range.first
            args += range.last
            "(ref.emotionId = ? AND ref.degree BETWEEN ? AND ?)"
        }
        conditions += "EXISTS (SELECT 1 FROM emotionParagraphCrossRef ref " +
                "WHERE ref.paragraphId = p.paragraphId AND ($tags))"
    }
    if (mediaRequired) {
        conditions += "EXISTS (SELECT 1 FROM medias m WHERE m.parentParagraphId = p.paragraphId)"
    }
    if (locationRequired) {
        conditions += "EXISTS (SELECT 1 FROM locations l WHERE l.paragraphId = p.paragraphId)"
    }

    val sql = buildString {
        append("SELECT p.paragraphId FROM paragraphs p JOIN diaries d ON p.parentDiaryId = d.diaryId")
        if (conditions.isNotEmpty()) append(conditions.joinToString(" AND ", prefix = " WHERE "))
        append(" ORDER BY d.diaryDate, COALESCE(p.createTime, 0), p.paragraphId")
    }
    return SimpleSQLiteQuery(sql, args.toTypedArray())
}
