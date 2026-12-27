package com.wanderer.journal.data.save.db.entities

import androidx.room.ColumnInfo
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.wanderer.journal.data.backup.LocalDateTimeMillisSerializer
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys
import java.time.Instant
import java.time.LocalDateTime
import java.time.ZoneOffset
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
 * @property latestUseTime 最后使用的时间，UTC 时间戳 0 表示尚未使用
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
data class RoleEntity(
    @PrimaryKey(autoGenerate = true)
    val roleId: Long = 0,
    val name: String,
    @ColumnInfo(defaultValue = "")
    val displayName: String,
    val identity: String,
    val impression: String,
    @ColumnInfo(defaultValue = "2")
    val relationship: Int,
    @ColumnInfo(defaultValue = "0")
    val useCount: Int = 0,
    @Serializable(with = LocalDateTimeMillisSerializer::class)
    @ColumnInfo(defaultValue = "0")
    val latestUseTime: LocalDateTime = LocalDateTime.ofInstant(Instant.EPOCH, ZoneOffset.UTC),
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
        return if (display.isEmpty()) {
            name
        } else {
            String.format(Locale.getDefault(), "%s (%s)", display, name)
        }
    }
}
