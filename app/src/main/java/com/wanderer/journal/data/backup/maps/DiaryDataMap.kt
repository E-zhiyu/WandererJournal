package com.wanderer.journal.data.backup.maps

import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity
import com.wanderer.journal.data.save.db.entities.LocationEntity
import com.wanderer.journal.data.save.db.entities.MediaEntity
import com.wanderer.journal.data.save.db.entities.ParagraphEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/**
 * 一次日记数据备份中包含的所有数据集合。
 */
@Serializable
@JsonIgnoreUnknownKeys
data class DiaryDataMap(
    val diaryList: List<DiaryEntity>? = null,                             // 日记列表
    val paragraphList: List<ParagraphEntity>? = null,                     // 段落列表
    val mediaList: List<MediaEntity>? = null,                             // 媒体文件列表
    val locationList: List<LocationEntity>? = null,                       // 段落位置信息
    val emotionTagList: List<EmotionTagEntity>? = null,                   // 情绪标签列表
    val emotionParagraphRefList: List<EmotionParagraphRefEntity>? = null, // 情绪标签与段落关系列表
)
