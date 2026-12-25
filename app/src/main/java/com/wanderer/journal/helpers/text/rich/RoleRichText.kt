package com.wanderer.journal.helpers.text.rich

import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import com.wanderer.journal.auxiliary.enums.text.RichTextRegex
import com.wanderer.journal.auxiliary.enums.unique.KeyStrings
import com.wanderer.journal.data.save.db.entities.RoleEntity

/**
 * 角色引用的富文本定义。
 *
 * 角色引用在段落、日记摘要和输入框里都要显示成「@名字」，点击后按编号跳转，
 * 输入框还要把它折叠起来、删除时不能只删掉一半标记。这些行为都来自 [RichTextDefinition]
 * 这套通用规则，这里只声明自己的标识、正则、显示文本与携带的数据。
 *
 * 原文格式为 `[role_ref:@名字](编号)`，对应 [RichTextRegex.ROLE_REF]。
 */
object RoleRichText : RichTextDefinition(
    key = KeyStrings.ROLE_ID.v(),
    regex = RichTextRegex.ROLE_REF.pattern.toRegex(),
) {

    /** 界面展示的引用文本：`@名字` */
    override fun displayText(match: MatchResult): String = displayName(match.groupValues[1])

    /** 引用携带的数据：角色编号 */
    override fun payload(match: MatchResult): String = match.groupValues[2]

    /**
     * 引用名在界面上显示的文本。
     *
     * @param name 引用名（通常是角色的显示名称）
     * @return 「@名字」
     */
    fun displayName(name: String): String = "@$name"

    /**
     * 生成角色引用的原文。
     *
     * @param name   引用名
     * @param roleId 角色编号
     * @return `[role_ref:@名字](编号)`
     */
    fun mention(name: String, roleId: Long): String = "[role_ref:@$name]($roleId)"

    /**
     * 生成角色引用的原文（编号为字符串时使用）。
     *
     * @param name   引用名
     * @param roleId 角色编号的字符串形式
     * @return `[role_ref:@名字](编号)`
     */
    fun mention(name: String, roleId: String): String = "[role_ref:@$name]($roleId)"

    /**
     * 生成角色引用的原文。
     *
     * 引用名与角色界面保持一致：优先用显示名称，没有显示名称时退回角色名称
     * （引用名为空时正则无法识别，标记会原样露在界面与段落里）。
     *
     * @param role 角色
     * @return 角色引用的原文
     */
    fun mention(role: RoleEntity): String = mention(refName(role), role.roleId)

    /**
     * 角色的引用名：优先显示名称，没有时退回名称。
     *
     * @return 用于角色引用的名字
     */
    fun refName(role: RoleEntity): String = role.displayName.ifEmpty { role.name }

    /** 仅替换指定编号的引用。替换文本中的美元符号和反斜杠按原样保留。 */
    fun replaceMentions(text: String, roleId: Long, replacement: String): String =
        regex.replace(text) { match ->
            if (payload(match).toLongOrNull() == roleId) replacement else match.value
        }

    /** 从角色编辑页返回时同步仍在编辑的文字，按每处引用的长度变化移动选区。 */
    fun refreshMentions(draft: TextFieldValue, roles: Map<Long, RoleEntity>): TextFieldValue {
        var start = draft.selection.start
        var end = draft.selection.end
        val text = regex.replace(draft.text) { match ->
            val role = roles[payload(match).toLongOrNull()] ?: return@replace match.value
            val updated = mention(role)
            val delta = updated.length - match.value.length
            if (draft.selection.start > match.range.last) start += delta
            if (draft.selection.end > match.range.last) end += delta
            updated
        }
        return if (text == draft.text) draft else TextFieldValue(text, TextRange(start, end))
    }
}
