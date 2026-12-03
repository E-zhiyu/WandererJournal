package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 情绪标签实体类。
 *
 * 注意：属性顺序与数据库中的列顺序一致，调整顺序会改变 Room 生成的建表语句与
 * identityHash，导致已安装应用的数据库校验失败，因此不要随意调整。
 *
 * @property emotionId 自增主键
 * @property name 名称
 * @property description 描述
 * @property type 情绪类型
 */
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
