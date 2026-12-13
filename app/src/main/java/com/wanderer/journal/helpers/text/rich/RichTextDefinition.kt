package com.wanderer.journal.helpers.text.rich

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.TextRange
import com.wanderer.journal.helpers.text.RichTextRule
import com.wanderer.journal.helpers.text.richTextVisualTransformation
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
 * 之后即可直接使用 [rule]、[rules]、[visualTransformation]，
 * 以及与 [removeBrokenToken] 配合的删除保护。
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
     * 输入框用的视觉变换：原文保留，界面折叠成 [displayText] 的结果。
     *
     * @param color 富文本的颜色
     */
    open fun visualTransformation(color: Color): VisualTransformation =
        richTextVisualTransformation(rule(color))
}

/**
 * 删除操作删到某类富文本的标记上时，把整条标记一起删掉。
 *
 * 输入框里的标记被折叠成展示文本，标记本身看不见；如果只删掉一个标记字符，
 * 整条标记就会突然变回原文。因此这里把「删掉标记里的一个字符」升级为删除整条标记，
 * 光标停在标记原来的位置。
 *
 * 只处理「单字符删除」，范围删除（选中多个字符后删除、输入法整段替换）仍然按原文处理，
 * 否则会与用户的删除意图冲突。
 *
 * 传多个 [definitions] 时依次检查，谁先命中就按谁删（通常是角色、日期这类标记各一份定义）。
 *
 * @param oldText     变更前的文本（标记完整）
 * @param newValue    输入框回传的新内容
 * @param definitions 需要保护的富文本定义
 * @return 修正后的输入内容；本次删除没有破坏任何标记时返回 null
 */
fun removeBrokenToken(
    oldText: String,
    newValue: TextFieldValue,
    vararg definitions: RichTextDefinition,
): TextFieldValue? {
    if (newValue.text.length != oldText.length - 1) return null

    // 找出被删掉的那个字符：它之前与之后的内容都没有变化
    var index = 0
    while (index < newValue.text.length && newValue.text[index] == oldText[index]) index++
    if (newValue.text.substring(index) != oldText.substring(index + 1)) return null

    // 被删掉的字符属于某条标记：整条标记一起删除，光标落在标记原来的位置
    for (definition in definitions) {
        val token = definition.regex.findAll(oldText).firstOrNull { index in it.range } ?: continue
        val start = token.range.first
        val end = token.range.last + 1
        return TextFieldValue(text = oldText.removeRange(start, end), selection = TextRange(start))
    }
    return null
}
