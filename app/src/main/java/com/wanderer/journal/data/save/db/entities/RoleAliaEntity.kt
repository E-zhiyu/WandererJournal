package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonIgnoreUnknownKeys

/**
 * 角色别名实体类。
 *
 * @property aliaId 别名 ID
 * @property roleId 角色 ID
 * @property alia 称呼
 */
@Serializable
@JsonIgnoreUnknownKeys
@Entity(
    tableName = "roleAlias",
    foreignKeys = [
        ForeignKey(
            entity = RoleEntity::class,
            parentColumns = ["roleId"],
            childColumns = ["roleId"],
            onDelete = ForeignKey.CASCADE,
        ),
    ],
    indices = [
        Index(value = ["roleId"]),
        Index(value = ["alia"]),
    ],
)
data class RoleAliaEntity(
    @PrimaryKey(autoGenerate = true)
    var aliaId: Long = 0,
    var roleId: Long,
    var alia: String?,
)
