package com.wanderer.journal.helpers.text.rich

import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.delete
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextRange
import com.wanderer.journal.helpers.text.RichTextRule
import com.wanderer.journal.helpers.text.richTextOutputTransformation
import java.util.regex.Pattern

/**
 * 一类富文本的定义（基类）。
 *
 * 一种富文本（角色引用、日期……）彼此的差异只有三处：类型标识、匹配原文的正则、
 * 以及命中后怎么显示、携带什么数据；至于「怎么上色、怎么点击、怎么在输入框里折叠、
 * 删除时怎么保护标记」都是同一套逻辑。因此把这些共性放在本基类里，
 * 新增一种富文本只需继承本类、重写 [displayText] / [payload]，
 * 并在构造时传入自己的标识与正则。
 *
 * 例如新增日期富文本：
 * ```
 * object DateRichText : RichTextDefinition(
 *     key = KeyStrings.DATE_ID.v(),
 *     regex = RichTextRegex.DATE_REF.pattern.toRegex(),
 * ) {
 *     override fun displayText(match: MatchResult): String = ...
 *     override fun payload(match: MatchResult): String = ...
 * }
 * ```
 * 之后即可直接使用 [rule]、[rules]、[outputTransformation]，
 * 以及与 [protectRichTextTokens] 配合的删除保护。
 *
 * @param key   富文本的类型标识：写进 AnnotatedString 的 StringAnnotation，也用作导航参数名
 * @param regex 匹配原文的正则（`[xxx:…]` 这类标记）
 */
abstract class RichTextDefinition(
    val key: String,
    val regex: Regex,
) {

    /** 与 [regex] 相同的正则，供尚未迁移的 Java 代码调用 */
    val javaPattern: Pattern
        get() = regex.toPattern()

    /**
     * 命中后在界面上显示的文本。
     *
     * 默认原样显示匹配到的内容；需要折叠或改写的富文本（如角色引用显示成「@名字」）重写它。
     *
     * @param match 正则匹配结果，按需取分组
     * @return 界面上显示的文本
     */
    open fun displayText(match: MatchResult): String = match.value

    /**
     * 富文本携带的数据：会写进 StringAnnotation，并作为点击回调的入参。
     *
     * 默认取匹配到的原文；需要只保留编号、日期等关键信息时重写它。
     *
     * @param match 正则匹配结果，按需取分组
     * @return 富文本携带的数据
     */
    open fun payload(match: MatchResult): String = match.value

    /**
     * 本类富文本的富文本规则。
     *
     * @param color   富文本在界面上的颜色
     * @param onClick 点击回调，入参为 [payload]；为 null 时不可点击
     */
    open fun rule(
        color: Color,
        onClick: ((payload: String) -> Unit)? = null,
    ): RichTextRule = RichTextRule(
        key = key,
        color = color,
        pattern = regex,
        displayText = { displayText(it) },
        payload = { payload(it) },
        onClick = onClick,
    )

    /**
     * 本类富文本的规则列表（`rememberRichText` 的入参）。
     *
     * 默认只含一条规则；一种富文本需要多条写法时重写它。
     *
     * @param color   富文本在界面上的颜色
     * @param onClick 点击回调，入参为 [payload]；为 null 时不可点击
     */
    open fun rules(
        color: Color,
        onClick: ((payload: String) -> Unit)? = null,
    ): List<RichTextRule> = listOf(rule(color, onClick))

    /**
     * 输入框的显示转换，保留原文，界面折叠成 [displayText] 的结果。
     *
     * @param color 富文本的颜色
     */
    open fun outputTransformation(color: Color): OutputTransformation =
        richTextOutputTransformation(rules(color))
}

/**
 * 输入法只删除了标记中的一个字符时，在同一次编辑中删掉剩余标记。
 * 选区删除、整段替换和普通文字的编辑交给输入框处理。
 */
fun protectRichTextTokens(vararg definitions: RichTextDefinition): InputTransformation =
    InputTransformation {
        if (changes.changeCount != 1 || !changes.getRange(0).collapsed) return@InputTransformation
        val removed = changes.getOriginalRange(0)
        if (removed.length != 1) return@InputTransformation

        for (definition in definitions) {
            val token = definition.regex.findAll(originalText)
                .firstOrNull { removed.start in it.range } ?: continue
            // 缓冲区中已经少了一个字符，原文的最后一个下标正好是现在的右开边界。
            delete(token.range.first, token.range.last)
            selection = TextRange(token.range.first)
            break
        }
    }
