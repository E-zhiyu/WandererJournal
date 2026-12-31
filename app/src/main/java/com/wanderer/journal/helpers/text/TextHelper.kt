package com.wanderer.journal.helpers.text

import android.content.res.Resources
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.LinkAnnotation
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextLinkStyles
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.withLink
import androidx.compose.ui.text.withStyle
import com.wanderer.journal.R
import java.text.NumberFormat

/**
 * 一条富文本规则：命中任意一条 [patterns] 的文本都按同一种富文本渲染。
 *
 * 一条规则可以挂多条正则，用来把不同写法的文本渲染成同一种富文本
 * （例如同一个角色既可以写成 `[role_ref:@名字](编号)`，也可以写成 `@名字#编号`）。
 *
 * @param key       富文本的类型标识：会写进 [AnnotatedString] 的 StringAnnotation，便于保存时解析
 * @param color     富文本的颜色（关键词高亮时会覆盖这里的颜色）
 * @param patterns  该规则包含的正则，任意一条命中即按本规则渲染
 * @param displayText 命中后在界面上显示的文本，默认原样显示匹配到的内容
 * @param payload   富文本携带的数据（写进 annotation、传给 [onClick]），默认取匹配到的原文
 * @param onClick   点击回调，为 null 时富文本不可点击
 */
@Immutable
class RichTextRule(
    val key: String,
    val color: Color,
    val patterns: List<Regex>,
    val displayText: (match: MatchResult) -> String = { it.value },
    val payload: (match: MatchResult) -> String = { it.value },
    val onClick: ((payload: String) -> Unit)? = null,
) {
    /** 只有一条正则时的便捷写法（后面的参数按需命名传入） */
    constructor(
        key: String,
        color: Color,
        pattern: Regex,
        vararg morePatterns: Regex,
        displayText: (match: MatchResult) -> String = { it.value },
        payload: (match: MatchResult) -> String = { it.value },
        onClick: ((payload: String) -> Unit)? = null,
    ) : this(key, color, listOf(pattern, *morePatterns), displayText, payload, onClick)

    /** 富文本的基础样式，目前只带颜色；关键词高亮会在这个样式上叠加 */
    internal val baseStyle: SpanStyle = SpanStyle(color = color)
}

/**
 * 一次匹配的结果。
 *
 * @param rule    命中的规则
 * @param start   在原始文本中的起始下标（含）
 * @param end     在原始文本中的结束下标（不含）
 * @param display 界面上显示的文本
 * @param payload 富文本携带的数据
 * @param order   规则在列表中的顺序，用于同起点时的优先级比较
 */
private class RichTextMatch(
    val rule: RichTextRule,
    val start: Int,
    val end: Int,
    val display: String,
    val payload: String,
    val order: Int,
)

/**
 * 把 [text] 渲染成富文本，并按 [keywords] 高亮关键词。
 *
 * 这是最常用的入口：文中命中的规则按各自颜色渲染，关键词用 [keywordColor] 高亮
 * （关键词颜色会覆盖富文本颜色）。结果按各项参数缓存，不会在每次重组时重新解析。
 *
 * 注意：[rules] 与 [keywords] 需要是稳定的实例（用 `remember` 持有），否则缓存会失效。
 *
 * @param text         原始文本
 * @param rules        富文本规则，列表顺序即匹配优先级（越靠前越优先）
 * @param keywords     需要高亮的关键词，空列表表示不做高亮
 * @param keywordColor 关键词高亮的颜色
 */
@Composable
fun rememberRichText(
    text: String,
    rules: List<RichTextRule> = emptyList(),
    keywords: List<String> = emptyList(),
    keywordColor: Color = MaterialTheme.colorScheme.error,
): AnnotatedString {
    val keywordStyle = remember(keywordColor) { SpanStyle(color = keywordColor) }
    return remember(text, rules, keywords, keywordStyle) {
        buildRichText(text, rules, keywords, keywordStyle)
    }
}

/**
 * 富文本渲染的完整版本（非 Composable）。
 *
 * 与 [rememberRichText] 的区别是可以传入完整的关键词样式 [keywordStyle]（例如加粗、加背景），
 * 传 null 表示不做关键词高亮，适合需要自定义复杂渲染的场景。
 *
 * @param text         原始文本
 * @param rules        富文本规则，列表顺序即匹配优先级（越靠前越优先）
 * @param keywords     需要高亮的关键词
 * @param keywordStyle 关键词样式，会叠加在富文本自身样式之上（颜色被其覆盖）；null 表示不高亮
 */
fun buildRichText(
    text: String,
    rules: List<RichTextRule> = emptyList(),
    keywords: List<String> = emptyList(),
    keywordStyle: SpanStyle? = null,
): AnnotatedString {
    if (text.isEmpty()) return AnnotatedString("")

    val matches = findRichTextMatches(text, rules)
    val highlighter = if (keywords.isEmpty() || keywordStyle == null) {
        null
    } else {
        KeywordHighlighter(keywords)
    }
    if (matches.isEmpty() && highlighter == null) return AnnotatedString(text)

    // 预先按文本长度开好缓冲区，避免反复扩容
    val builder = AnnotatedString.Builder(text.length)
    var cursor = 0
    for (match in matches) {
        if (match.start > cursor) {
            builder.appendPlainText(text, cursor, match.start, highlighter, keywordStyle)
        }
        builder.appendRichText(match, highlighter, keywordStyle)
        cursor = match.end
    }
    if (cursor < text.length) {
        builder.appendPlainText(text, cursor, text.length, highlighter, keywordStyle)
    }
    return builder.toAnnotatedString()
}

/**
 * 只在输入框的显示缓冲区折叠富文本，草稿始终保留完整标记。
 * 每个匹配一次性替换，让 Compose 按整段引用映射光标和选区。
 *
 * @param rules 富文本规则，列表顺序即匹配优先级
 */
fun richTextOutputTransformation(rules: List<RichTextRule>): OutputTransformation =
    OutputTransformation {
        val matches = findRichTextMatches(asCharSequence(), rules)
        // 从后往前替换，前面尚未处理的匹配仍可使用原文下标。
        for (match in matches.asReversed()) {
            replace(match.start, match.end, match.display)
        }

        // 文本定稿后再上色，避免相邻引用在替换时互相影响样式范围。
        var offset = 0
        for (match in matches) {
            val start = match.start + offset
            val end = start + match.display.length
            if (end > start) addStyle(match.rule.baseStyle, start, end)
            offset = end - match.end
        }
    }

/**
 * 找出所有规则的匹配并解决冲突。
 *
 * 每条正则只扫描一遍文本（而不是逐个匹配位置反复 `find`），最后统一按
 * 「起点靠前 → 匹配更长 → 规则靠前」排序，重叠的匹配只保留优先级最高的那个。
 */
private fun findRichTextMatches(text: CharSequence, rules: List<RichTextRule>): List<RichTextMatch> {
    if (rules.isEmpty()) return emptyList()

    val found = ArrayList<RichTextMatch>()
    rules.forEachIndexed { order, rule ->
        for (pattern in rule.patterns) {
            for (result in pattern.findAll(text)) {
                found += RichTextMatch(
                    rule = rule,
                    start = result.range.first,
                    end = result.range.last + 1,
                    display = rule.displayText(result),
                    payload = rule.payload(result),
                    order = order,
                )
            }
        }
    }
    if (found.size <= 1) return found

    found.sortWith(
        compareBy<RichTextMatch> { it.start }
            .thenByDescending { it.end - it.start }
            .thenBy { it.order }
    )

    val accepted = ArrayList<RichTextMatch>(found.size)
    var cursor = 0
    for (match in found) {
        if (match.start >= cursor) {
            accepted += match
            cursor = match.end
        }
    }
    return accepted
}

/** 追加一段普通文本（[from]..[to]），其中命中的关键词用 [keywordStyle] 高亮 */
private fun AnnotatedString.Builder.appendPlainText(
    text: String,
    from: Int,
    to: Int,
    highlighter: KeywordHighlighter?,
    keywordStyle: SpanStyle?,
) {
    val piece = text.substring(from, to)
    appendRuns(
        text = piece,
        hitRanges = highlighter?.findRanges(piece).orEmpty(),
        normalStyle = null,
        highlightStyle = keywordStyle,
        link = null,
    )
}

/** 追加一个富文本匹配：按规则显示文本、上色，有回调时同时挂上点击 */
private fun AnnotatedString.Builder.appendRichText(
    match: RichTextMatch,
    highlighter: KeywordHighlighter?,
    keywordStyle: SpanStyle?,
) {
    val start = length
    val rule = match.rule
    val onClick = rule.onClick

    appendRuns(
        text = match.display,
        hitRanges = highlighter?.findRanges(match.display).orEmpty(),
        normalStyle = rule.baseStyle,
        // 关键词样式叠加在富文本样式之上，颜色因而一定覆盖富文本颜色
        highlightStyle = keywordStyle?.let { rule.baseStyle.merge(it) },
        link = onClick?.let { callback ->
            { style: SpanStyle ->
                LinkAnnotation.Clickable(
                    tag = rule.key,
                    styles = TextLinkStyles(
                        style = style.copy(textDecoration = TextDecoration.None)
                    ),
                    linkInteractionListener = { callback(match.payload) },
                )
            }
        },
    )

    // 把数据以 StringAnnotation 存一份，方便日后解析保存
    addStringAnnotation(tag = rule.key, annotation = match.payload, start = start, end = length)
}

/**
 * 按关键词命中区间把 [text] 拆成若干段追加，普通片段用 [normalStyle]，命中片段用 [highlightStyle]。
 *
 * 富文本与普通文本共用这一段逻辑，因此关键词高亮的处理完全相同：
 * 它只是在原有样式上多叠一层，颜色必然覆盖富文本自身的颜色。
 *
 * @param normalStyle    普通片段的样式，null 表示沿用外部样式（普通文本）
 * @param highlightStyle 命中片段的样式，null 表示不做高亮
 * @param link           富文本点击回调，每次以一个样式生成链接（关键词片段要用自己的颜色）
 */
private fun AnnotatedString.Builder.appendRuns(
    text: String,
    hitRanges: List<IntRange>,
    normalStyle: SpanStyle?,
    highlightStyle: SpanStyle?,
    link: ((style: SpanStyle) -> LinkAnnotation.Clickable)?,
) {
    if (text.isEmpty()) return

    fun emit(from: Int, to: Int, style: SpanStyle?) {
        if (to <= from) return
        val chunk = text.substring(from, to)
        when {
            link != null -> withLink(link(style ?: SpanStyle())) {
                if (style == null) append(chunk) else withStyle(style) { append(chunk) }
            }

            style == null -> append(chunk)
            else -> withStyle(style) { append(chunk) }
        }
    }

    val hits = if (highlightStyle == null) emptyList() else hitRanges
    if (hits.isEmpty()) {
        emit(0, text.length, normalStyle)
        return
    }

    var cursor = 0
    for (range in hits) {
        emit(cursor, range.first, normalStyle)
        emit(range.first, range.last + 1, highlightStyle)
        cursor = range.last + 1
    }
    emit(cursor, text.length, normalStyle)
}

/**
 * 关键词高亮器：把所有关键词拼成一条 `A|B|C` 的正则，一次扫描找出全部命中，再合并相邻区间。
 *
 * 相比逐个关键词 `indexOf` 循环，关键词多时扫描次数不会线性增长，也不会反复创建小写副本。
 */
private class KeywordHighlighter(keywords: List<String>) {

    private val pattern: Regex? = keywords
        .asSequence()
        .filter { it.isNotEmpty() }
        .distinct()
        .sortedByDescending { it.length }        // 长关键词优先，避免长词被短词吞掉
        .joinToString("|") { Regex.escape(it) }
        .takeIf { it.isNotEmpty() }
        ?.let { Regex(it, RegexOption.IGNORE_CASE) }

    /** 取得 [text] 中所有命中区间（已合并重叠与相邻的部分），按起点升序 */
    fun findRanges(text: String): List<IntRange> {
        val pattern = pattern ?: return emptyList()
        if (text.isEmpty()) return emptyList()

        val ranges = ArrayList<IntRange>(4)
        for (match in pattern.findAll(text)) ranges += match.range
        if (ranges.size <= 1) return ranges

        ranges.sortBy { it.first }
        val merged = ArrayList<IntRange>(ranges.size)
        var current = ranges[0]
        for (index in 1 until ranges.size) {
            val range = ranges[index]
            current = if (range.first <= current.last + 1) {
                current.first..maxOf(current.last, range.last)
            } else {
                merged += current
                range
            }
        }
        merged += current
        return merged
    }
}


/** 角色名只在展示时组合，数据库和正文中的角色引用保留原值。 */
@Composable
internal fun roleDisplayName(name: String, displayName: String): String =
    if (displayName.isEmpty()) name
    else stringResource(R.string.role_display_name_format, displayName, name)

/** 段落列表、编辑页和分享图片使用同一份情绪标签格式。 */
internal fun Resources.emotionTagLabel(name: String, degree: Int): String =
    getString(R.string.emotion_tag_name_with_degree, name, degree.toRoman())

private val fileSizeFormats = intArrayOf(
    R.string.media_file_size_short_kb,
    R.string.media_file_size_short_mb,
    R.string.media_file_size_short_gb,
    R.string.media_file_size_short_tb
)

/**
 * 按当前界面语言简写文件大小（字节），最多保留一位小数。
 */
@Composable
fun shortenFileSize(fileSize: Long): String {
    val locale = LocalLocale.current.platformLocale
    val formatter = remember(locale) {
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = 1
            isGroupingUsed = false
        }
    }
    var scaledValue = kotlin.math.abs(fileSize.toDouble())
    var index = 0
    while (scaledValue >= 1000 && index < fileSizeFormats.size) {
        scaledValue /= 1000
        index++
    }
    val formatted = formatter.format(scaledValue)
    return if (index == 0) formatted else stringResource(fileSizeFormats[index - 1], formatted)
}

/**
 * 判断一次文本变化里新增的单个字符（用于检测输入「@」）。
 *
 * @param newText 变化后的文本
 * @param oldText 变化前的文本
 * @return 新增的字符，不是「新增一个字符」的变化时返回 null
 */
internal fun detectAddedChar(newText: String, oldText: String): Char? {
    if (newText.length != oldText.length + 1) return null
    var index = 0
    while (index < oldText.length && newText[index] == oldText[index]) {
        index++
    }
    return newText[index]
}

/**
 * 将整型转换为罗马数字
 *
 * @return 罗马数字字符串
 */
fun Int.toRoman(): String {
    if (this !in 1..3999) return this.toString()

    val mapping = listOf(
        1000 to "M", 900 to "CM", 500 to "D", 400 to "CD",
        100 to "C", 90 to "XC", 50 to "L", 40 to "XL",
        10 to "X", 9 to "IX", 5 to "V", 4 to "IV", 1 to "I"
    )

    var remaining = this
    return buildString {
        for ([value, symbol] in mapping) {
            while (remaining >= value) {
                remaining -= value
                append(symbol)
            }
        }
    }
}
