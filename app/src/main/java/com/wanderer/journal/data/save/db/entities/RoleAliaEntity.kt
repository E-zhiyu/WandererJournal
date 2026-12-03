package com.wanderer.journal.data.save.db.entities

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

/**
 * 角色别名实体类。
 *
 * 注意：属性顺序与数据库中的列顺序一致，调整顺序会改变 Room 生成的建表语句与
 * identityHash，导致已安装应用的数据库校验失败，因此不要随意调整。
 *
 * @property aliaId 别名 ID
 * @property roleId 角色 ID
 * @property alia 称呼
 */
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
