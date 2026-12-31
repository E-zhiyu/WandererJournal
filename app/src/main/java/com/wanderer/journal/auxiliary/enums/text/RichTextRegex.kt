package com.wanderer.journal.auxiliary.enums.text

import java.util.regex.Pattern

enum class RichTextRegex(
    val regexStr: String, // 正则表达式字符串
    private val minLength: Int, // 最短匹配文本的长度
) {
    // 角色引用正则表达式：[role_ref:@角色名](角色ID)
    ROLE_REF(
        "\\[role_ref:@([^\\]]+)\\]\\((\\d+)\\)",
        16,
    );

    /** 编译后的正则（Pattern 不可变且线程安全，构造时编译一次即可） */
    val pattern: Pattern = Pattern.compile(regexStr)

    /**
     * 得到最短的正则表达式长度
     *
     * @return 最短的正则表达式长度
     */
    companion object {
        fun getShortestPatternLength(): Int = entries.minOf { it.minLength }
    }
}
