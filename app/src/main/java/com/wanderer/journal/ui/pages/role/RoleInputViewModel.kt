package com.wanderer.journal.ui.pages.role

import androidx.annotation.StringRes
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.union.RoleWithAliaUnionModel
import com.wanderer.journal.data.save.db.services.RoleService
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import java.io.Serializable
import java.time.LocalDateTime

/**
 * 角色信息表单
 */
internal data class RoleForm(
    val name: String = "",
    val displayName: String = "",
    val identity: String = "",
    val impression: String = "",
    val relationship: RoleRelationship = RoleRelationship.NORMAL,
    val aliases: List<String> = emptyList(),
) : Serializable {
    constructor(model: RoleWithAliaUnionModel) : this(
        name = model.role.name,
        displayName = model.role.displayName,
        identity = model.role.identity,
        impression = model.role.impression,
        relationship = RoleRelationship.fromOrdinal(model.role.relationship),
        aliases = model.roleAliaList.map { it.alia.trim() }.distinct(),
    )

    // 角色引用使用英文方括号作为分隔符。
    @get:StringRes
    val nameError: Int?
        get() = when {
            name.isBlank() -> R.string.role_name_required
            '[' in name || ']' in name -> R.string.role_name_invalid
            else -> null
        }

    @get:StringRes
    val displayNameError: Int?
        get() = if ('[' in displayName || ']' in displayName) R.string.role_display_name_invalid else null

    @StringRes
    fun aliasError(input: String): Int? = when {
        input.isBlank() -> R.string.role_alias_required
        input.trim() in aliases -> R.string.role_alias_duplicate
        else -> null
    }

    fun toEntity(roleId: Long?) = RoleEntity(
        roleId = roleId ?: 0L,
        name = name.trim(),
        displayName = displayName.trim(),
        identity = identity.trim(),
        impression = impression.trim(),
        relationship = relationship.ordinal,
        latestUseTime = LocalDateTime.now(),
    )
}

internal class RoleInputViewModel(
    private val roleId: Long?,
    private val service: RoleService,
    private val savedState: SavedStateHandle,
) : ViewModel() {
    var form by mutableStateOf(savedState.get<RoleForm>("form"))
        private set
    var missing by mutableStateOf(false)
        private set
    var saving by mutableStateOf(false)
        private set
    var saved by mutableStateOf(false)
        private set
    var duplicateCount by mutableIntStateOf(0)
        private set
    var error by mutableStateOf<String?>(null)
        private set

    init {
        if (form == null) {
            if (roleId == null) {
                updateForm(RoleForm())
            } else {
                viewModelScope.launch {
                    try {
                        val model = service.load(roleId)
                        if (model == null) missing = true else updateForm(RoleForm(model))
                    } catch (e: CancellationException) {
                        throw e
                    } catch (e: Exception) {
                        error = e.stackTraceToString()
                    }
                }
            }
        }
    }

    /**
     * 更新表单数据
     *
     * @param value 新表单数据
     */
    fun updateForm(value: RoleForm) {
        if (saving || saved) return
        form = value
        savedState["form"] = value
    }

    fun save(confirmedDuplicate: Boolean = false) {
        val current = form ?: return
        if (saving || saved || current.nameError != null || current.displayNameError != null) return
        saving = true
        viewModelScope.launch {
            try {
                val role = current.toEntity(roleId)
                if (!confirmedDuplicate) {
                    duplicateCount = service.countSameName(role)
                    if (duplicateCount > 0) return@launch
                }
                saved = service.save(role, current.aliases)
                missing = !saved
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error = e.stackTraceToString()
            } finally {
                saving = false
            }
        }
    }

    fun dismissDuplicate() {
        duplicateCount = 0
    }

    fun dismissError() {
        error = null
    }
}