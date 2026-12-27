package com.wanderer.journal.data.save.db.services

import android.content.Context
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.daos.escapeForLike
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.store.diaryDraftStore
import com.wanderer.journal.helpers.text.rich.RoleRichText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.time.LocalDateTime

/** 角色与别名、段落引用由 Room 事务更新，未发送的草稿保存在 DataStore。 */
internal class RoleService(context: Context) {
    private val dao = DiaryDb.getInstance(context).roleDao()
    private val drafts = context.applicationContext.diaryDraftStore

    fun count() = dao.getRoleCountFlow()

    fun allRoles() = dao.getAllRoleFlow()

    fun commonRoles(limit: Int) = dao.getCommonRoleFlow(limit)

    fun searchByName(keyword: String) = dao.searchRoleByName(keyword.trim().escapeForLike())

    suspend fun markUsed(id: Long) = withContext(Dispatchers.IO) {
        dao.updateRoleUseData(id, LocalDateTime.now())
    }

    fun roles(keyword: String) = dao.getRolesWithAliases(keyword.trim().escapeForLike())

    suspend fun load(roleId: Long) = dao.getRoleWithAliases(roleId)

    suspend fun countSameName(role: RoleEntity) =
        dao.getRoleCountWithSameName(role.name, role.roleId)

    /** 编辑期间角色已不存在时返回 false，避免误建同名角色。 */
    suspend fun save(role: RoleEntity, aliases: List<String>): Boolean = withContext(Dispatchers.IO) {
        if (role.roleId == 0L) {
            dao.addRole(role, aliases)
        } else {
            if (!dao.updateRoleAndAlia(role, aliases)) return@withContext false
            updateDraft(role.roleId, RoleRichText.mention(role))
        }
        true
    }

    suspend fun delete(role: RoleEntity) = withContext(Dispatchers.IO) {
        dao.deleteRoleAndWash(role)
        updateDraft(role.roleId, RoleRichText.displayName(RoleRichText.refName(role)))
    }

    private suspend fun updateDraft(roleId: Long, replacement: String) {
        drafts.updateData { current ->
            val text = RoleRichText.replaceMentions(current.draft, roleId, replacement)
            if (text == current.draft) current else current.toBuilder().setDraft(text).build()
        }
    }
}
