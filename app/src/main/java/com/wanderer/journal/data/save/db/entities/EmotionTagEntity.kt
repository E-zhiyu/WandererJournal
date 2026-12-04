package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/**
 * 情绪标签实体类。
 *
 * @property emotionId 自增主键
 * @property name 名称
 * @property description 描述
 * @property type 情绪类型
 */
@Serializable
@JsonIgnoreUnknownKeys
@Entity(
    tableName = "emotionTags",
    indices = [Index(value = ["emotionId"])],
)
data class EmotionTagEntity(
    @PrimaryKey(autoGenerate = true)
    var emotionId: Long = 0,
    var name: String?,
    var description: String?,
    var type: Int,
)
