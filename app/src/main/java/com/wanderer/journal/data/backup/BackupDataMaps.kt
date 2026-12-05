package com.wanderer.journal.data.backup

import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.EmotionParagraphRefEntity
import com.wanderer.journal.data.save.db.entities.EmotionTagEntity
import com.wanderer.journal.data.save.db.entities.LifeNoteEntity
import com.wanderer.journal.data.save.db.entities.LifeNoteHistoryEntity
import com.wanderer.journal.data.save.db.entities.LocationEntity
import com.wanderer.journal.data.save.db.entities.MediaEntity
import com.wanderer.journal.data.save.db.entities.ParagraphEntity
import com.wanderer.journal.data.save.db.entities.RoleAliaEntity
import com.wanderer.journal.data.save.db.entities.RoleEntity
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/**
 * 备份文件信息。
 *
 * [fileNames] 与 [com.wanderer.journal.auxiliary.enums.types.BackupDataType] 的枚举序数一一对应，
 * 其中的 `null` 表示对应数据类型没有导出。
 */
@Serializable
@JsonIgnoreUnknownKeys
data class DataInfoMap(
    val appVersionCode: Long = 0,               // 备份时的应用版本号
    val fileNames: List<String?> = emptyList(), // 备份数据的文件名，null 表示该位置的数据类型没有导出
)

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

/**
 * 一次角色数据备份中包含的所有数据集合。
 */
@Serializable
@JsonIgnoreUnknownKeys
data class RoleDataMap(
    val roleList: List<RoleEntity>? = null,           // 角色列表
    val roleAliaList: List<RoleAliaEntity>? = null,   // 角色别称
)

/**
 * 一次人生笔记数据备份中包含的所有数据集合。
 */
@Serializable
@JsonIgnoreUnknownKeys
data class LifeNoteDataMap(
    val lifeNoteList: List<LifeNoteEntity>? = null,               // 人生笔记
    val lifeNoteHistoryList: List<LifeNoteHistoryEntity>? = null, // 人生笔记历史
)