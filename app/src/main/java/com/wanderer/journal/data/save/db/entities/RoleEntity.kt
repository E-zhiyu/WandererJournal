package com.wanderer.journal.data.save.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.wanderer.journal.data.backup.LocalDateTimeMillisSerializer
import com.wanderer.journal.data.save.db.TypeConverter
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import java.time.LocalDateTime
import java.util.Locale

/**
 * 角色实体类。
 *
 * @property roleId 自增主键
 * @property name 名称
 * @property displayName 显示名称
 * @property identity 身份描述
 * @property impression 印象描述
 * @property relationship 关系程度
 * @property useCount 使用次数
 * @property latestUseTime 最后使用的时间
 */
@Serializable
@JsonIgnoreUnknownKeys
@Entity(
    tableName = "roles",
    indices = [
        Index(value = ["roleId"]),
        Index(value = ["name"]),
        Index(value = ["displayName"]),
        Index(value = ["relationship"]),
        Index(value = ["identity"]),
        Index(value = ["impression"]),
        Index(value = ["useCount"]),
        Index(value = ["latestUseTime"]),
    ],
)
data class RoleEntity (
    @PrimaryKey(autoGenerate = true)
    var roleId: Long = 0,
    var name: String?,
    @ColumnInfo(defaultValue = "")
    var displayName: String?,
    var identity: String?,
    var impression: String?,
    @ColumnInfo(defaultValue = "2")
    var relationship: Int,
    @ColumnInfo(defaultValue = "0")
    var useCount: Int = 0,
    @Serializable(with = LocalDateTimeMillisSerializer::class)
    @ColumnInfo(defaultValue = "0")
    var latestUseTime: LocalDateTime? = TypeConverter.toLocalDateTime(0L),
) {
    /**
     * 生成用于界面展示的角色名称。
     *
     * 未设置显示名称时直接返回名称，否则返回“显示名称 (名称)”的形式。
     *
     * @return 用于界面展示的角色名称
     */
    fun generateDisplayName(): String {
        val display = displayName
        return if (display.isNullOrEmpty()) {
            name ?: ""
        } else {
            String.format(Locale.getDefault(), "%s (%s)", display, name)
        }
    }
}
