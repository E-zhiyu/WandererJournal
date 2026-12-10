package com.wanderer.journal.data.save.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import kotlinx.serialization.json.JsonNames

/**
 * 段落位置信息实体类。
 *
 * @property paragraphId 段落编号（外键）
 * @property latitude 纬度
 * @property longitude 经度
 * @property altitude 海拔，为 null 表示没有海拔信息
 * @property isFineLocation 是否为精确位置
 * @property provider 位置提供者
 */
@OptIn(ExperimentalSerializationApi::class)
@Serializable
@JsonIgnoreUnknownKeys
@Entity(
    tableName = "locations",
    primaryKeys = ["paragraphId"],
    foreignKeys = [
        ForeignKey(
            entity = ParagraphEntity::class,
            parentColumns = ["paragraphId"],
            childColumns = ["paragraphId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
)
data class LocationEntity(
    val paragraphId: Long,
    val latitude: Double,
    val longitude: Double,
    val altitude: Double?,
    @ColumnInfo(defaultValue = "1")
    @JsonNames("fineLocation")
    val isFineLocation: Boolean,
    @ColumnInfo(defaultValue = "")
    val provider: String?,
)
