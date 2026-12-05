package com.wanderer.journal.data.save.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import kotlinx.serialization.json.JsonNames
import java.util.Objects

/**
 * 段落位置信息实体类。
 *
 * @property paragraphId 段落编号（外键）
 * @property latitude 纬度
 * @property longitude 经度
 * @property altitude 海拔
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
    val altitude: Double,
    @ColumnInfo(defaultValue = "1")
    @JsonNames("fineLocation")
    val isFineLocation: Boolean,
    @ColumnInfo(defaultValue = "")
    val provider: String?,
) {
    /**
     * 仅比较位置信息本身，与所属段落无关。
     */
    // TODO:完全重构写日记和读日记后，可将这两个方法移除
    override fun equals(other: Any?): Boolean {
        if (other == null || javaClass != other.javaClass) return false
        val location = other as LocationEntity
        return latitude.compareTo(location.latitude) == 0 &&
                longitude.compareTo(location.longitude) == 0 &&
                altitude.compareTo(location.altitude) == 0 &&
                isFineLocation == location.isFineLocation &&
                Objects.equals(provider, location.provider)
    }

    override fun hashCode(): Int =
        Objects.hash(latitude, longitude, altitude, isFineLocation, provider)
}
