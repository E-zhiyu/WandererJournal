package com.wanderer.journal.data.save.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.ForeignKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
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
    var paragraphId: Long,
    var latitude: Double,
    var longitude: Double,
    var altitude: Double,
    @ColumnInfo(defaultValue = "1")
    var isFineLocation: Boolean,
    @ColumnInfo(defaultValue = "")
    var provider: String?,
) {
    /**
     * 仅比较位置信息本身，与所属段落无关。
     */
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
