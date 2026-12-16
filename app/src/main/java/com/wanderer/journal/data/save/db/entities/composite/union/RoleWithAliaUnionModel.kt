package com.wanderer.journal.data.save.db.entities.composite.union

import androidx.room.Embedded
import androidx.room.Relation
import com.wanderer.journal.data.save.db.entities.RoleAliaEntity
import com.wanderer.journal.data.save.db.entities.RoleEntity

class RoleWithAliaUnionModel(
    @Embedded
    val role: RoleEntity,

    @Relation(
        entity = RoleAliaEntity::class,
        parentColumn = "roleId",
        entityColumn = "roleId",
    )
    val roleAliaList: List<RoleAliaEntity>,
)