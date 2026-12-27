package com.wanderer.journal.data.save.db.services

import android.content.Context
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.daos.escapeForLike
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity

/** 情绪标签、段落引用和使用统计的读写入口。 */
internal class EmotionTagService(db: DiaryDb) {
    constructor(context: Context) : this(DiaryDb.getInstance(context))

    private val dao = db.emotionTagDao()

    fun count() = dao.getEmotionTagCountFlow()

    fun allTags() = dao.getEmotionTagFlow()

    fun tags(keyword: String) = dao.getTagsWithUseCount(keyword.trim().escapeForLike())

    fun usedTags() = dao.getUsedEmotionTagFlow()

    fun paragraphStatistics() = dao.getParagraphEmotionTagStatisticsFlow()

    suspend fun load(id: Long) = dao.getEmotionTagById(id)

    /** 编辑时只更新原记录，标签已被删除时返回 false。 */
    suspend fun save(tag: EmotionTagEntity): Boolean {
        require(tag.name.isNotBlank())
        if (tag.emotionId != 0L) return dao.updateEmotionTag(tag) == 1
        dao.insertEmotionTag(tag)
        return true
    }

    suspend fun delete(tag: EmotionTagEntity) = dao.deleteEmotionTag(tag)

    /** 在段落保存事务中更新关联，新增段落无需清除旧关联。 */
    suspend fun saveParagraphTags(paragraphId: Long, emotions: Map<Long, Int>, isNew: Boolean) {
        if (!isNew) dao.deleteEmotionTagRefByParagraphId(paragraphId)
        if (emotions.isNotEmpty()) {
            dao.insertEmotionTagRef(emotions.map { [emotionId, degree] ->
                EmotionParagraphRefEntity(paragraphId, emotionId, degree)
            })
        }
    }
}
