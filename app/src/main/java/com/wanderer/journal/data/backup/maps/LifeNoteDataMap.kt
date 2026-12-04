package com.wanderer.journal.data.backup.maps

import com.wanderer.journal.data.save.db.entities.LifeNoteEntity
import com.wanderer.journal.data.save.db.entities.LifeNoteHistoryEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/**
 * 一次人生笔记数据备份中包含的所有数据集合。
 */
@Serializable
@JsonIgnoreUnknownKeys
data class LifeNoteDataMap(
    val lifeNoteList: List<LifeNoteEntity>? = null,               // 人生笔记
    val lifeNoteHistoryList: List<LifeNoteHistoryEntity>? = null, // 人生笔记历史
)
