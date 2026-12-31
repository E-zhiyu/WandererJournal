package com.wanderer.journal.ui.pages.paragraph.auxiliary

import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.remember
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import com.wanderer.journal.ui.navigation.BindSharedElementSource
import com.wanderer.journal.ui.navigation.SharedElementTarget
import com.wanderer.journal.ui.navigation.SharedElementTransition
import kotlin.math.min

/** 段落媒体预览每行最多几格，与 [com.wanderer.journal.ui.pages.paragraph.ParagraphMediaPreview] 的分行规则保持一致 */
internal const val PARAGRAPH_MEDIA_COLUMNS = 3

/**
 * 段落媒体预览的几何：回答「这张缩略图现在（或在按当前布局时）位于屏幕的哪个矩形里」。
 *
 * 与媒体列表的 [com.wanderer.journal.ui.pages.media.MediaGridGeometry] 同源——共享元素
 * 转场要这个答案两次：入场时当起点，退场时当落点。退场那次尤其不能提前记，因为全屏页
 * 可以左右翻页，翻到第 3 张时落点必须是第 3 张那一格，而不是点开时的那一格。
 *
 * 与媒体列表的差别在于这里的网格是「一段一格网」：每个段落的缩略图单独分行（最多
 * [PARAGRAPH_MEDIA_COLUMNS] 列，一格宽由该段落的媒体数量均分），段落之间互不相干。
 * 所以推算落点时只在**同一段落**的格子之间做：
 *
 * 1. 在屏的格子由 [measure] 实时登记（[forget] 在格子被回收时撤销）；
 * 2. 同一段落的其它格子按「序号差 × 格距」从最近的已测格子推算——同段落的格子等宽等高、
 *    间距固定，这个推算与真实布局严格一致。
 *
 * @see rememberParagraphMediaGeometry
 */
@Stable
class ParagraphMediaGeometry internal constructor() {

    // 只在点击和确认返回时取值，布局和图片解码写入时无需通知 Compose 重绘。
    /** 当前在屏的格子：uri → 矩形（根坐标）。格子被回收时移出，避免留下过期的位置 */
    private val onScreen = HashMap<String, Rect>()

    /** 缩略图宽高比：uri → 宽 ÷ 高。不随格子回收而清除——落点要用它算缩放 */
    private val aspects = HashMap<String, Float>()

    /**
     * 同一个段落里的媒体：uri → 该段落按顺序排列的 uri 列表（共用同一个列表实例）。
     *
     * 布局只在点击那一刻读它，不参与重组，所以用普通 Map 即可。
     */
    private val groups = HashMap<String, List<String>>()

    /** 同一段落内相邻两格的间距（像素） */
    private var spacingPx: Float = 0f

    /** 间距变化时同步一次 */
    internal fun setSpacing(spacingPx: Float) {
        this.spacingPx = spacingPx
    }

    /** 登记一个段落的网格（段落进入组合时调用） */
    fun register(uris: List<String>) {
        uris.forEach { groups[it] = uris }
    }

    /** 段落离开组合：撤销登记（只撤销仍然指向这份列表的项） */
    fun unregister(uris: List<String>) {
        uris.forEach { uri ->
            if (groups[uri] === uris) {
                groups.remove(uri)
                forget(uri)
            }
        }
    }

    /** 登记一个在屏格子的位置与内容比例 */
    fun measure(uri: String, bounds: Rect, aspect: Float) {
        onScreen[uri] = bounds
        if (aspect > 0f) aspects[uri] = aspect
    }

    /** 只登记内容比例（图片解码完成时用：那一刻还没有新的布局） */
    fun recordAspect(uri: String, aspect: Float) {
        if (aspect > 0f) aspects[uri] = aspect
    }

    /** 格子离开组合：位置作废（比例保留，落点还要用） */
    fun forget(uri: String) {
        onScreen.remove(uri)
    }

    /**
     * 某张缩略图的落点；`null` 表示算不出来（没有登记过这一组，或者一个格子都还没测到）。
     */
    fun targetOf(uri: String): SharedElementTarget? {
        val aspect = aspects[uri] ?: 0f
        onScreen[uri]?.let { return SharedElementTarget(it, aspect) }

        val group = groups[uri] ?: return null
        val index = group.indexOf(uri).takeIf { it >= 0 } ?: return null

        // 同一段落里找一个还在屏上的格子当推算基准（同段落的格子共用行宽与格距）
        val anchorIndex = group.indices.firstOrNull { it != index && onScreen.containsKey(group[it]) }
            ?: return null
        val anchor = onScreen.getValue(group[anchorIndex])

        val columns = min(PARAGRAPH_MEDIA_COLUMNS, group.size)
        val pitchX = anchor.width + spacingPx
        val pitchY = anchor.height + spacingPx
        if (columns <= 0 || pitchX <= 0f || pitchY <= 0f) return null

        val rowDelta = index / columns - anchorIndex / columns
        val columnDelta = index % columns - anchorIndex % columns
        val left = anchor.left + columnDelta * pitchX
        val top = anchor.top + rowDelta * pitchY

        return SharedElementTarget(
            bounds = Rect(
                left = left,
                top = top,
                right = left + anchor.width,
                bottom = top + anchor.height,
            ),
            aspect = aspect,
        )
    }
}

/**
 * 记住一块段落媒体预览的几何。
 *
 * @param spacing 同一段落内相邻两格的间距
 */
@Composable
fun rememberParagraphMediaGeometry(spacing: Dp): ParagraphMediaGeometry {
    val spacingPx = with(LocalDensity.current) { spacing.toPx() }
    val geometry = remember { ParagraphMediaGeometry() }
    // 布局读的是同一份数据，用 SideEffect 在组合之后同步，避免在组合期间写状态
    SideEffect { geometry.setSpacing(spacingPx) }
    BindSharedElementSource { geometry.targetOf(it.toString()) }
    return geometry
}

/**
 * 由「第 [uri] 张缩略图所在的那一格」展开到整屏的转场。
 *
 * 起点固定在点开的那一格；落点按目标界面当前展示的元素解析，
 * 所以全屏页翻到第 3 张时，退场会缩回第 3 张那一格。
 */
fun ParagraphMediaGeometry.sharedElementFrom(uri: String): SharedElementTransition =
    SharedElementTransition.fromSource(uri, targetOf(uri))
