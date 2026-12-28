package com.wanderer.journal.ui.pages.media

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
import kotlin.math.abs

/**
 * 媒体网格的几何：回答「某个媒体现在（或在按当前滚动位置时）位于屏幕的哪个矩形里」。
 *
 * 共享元素转场需要这个答案两次：入场时当起点，退场时当落点。退场那次尤其不能提前记，
 * 因为全屏页可以左右翻页——翻到第 7 张时，落点必须是第 7 张那一格，而不是点开时的那一格。
 *
 * 网格是 `LazyVerticalGrid`，看不见的格子不会组合，也就没有矩形可读。所以这里做两件事：
 * 1. 在屏的格子由 [measure] 实时登记（[forget] 在格子被回收时撤销）；
 * 2. 不在屏的格子按「行列差 × 格距」从**最近的已测格子**推算出来——
 *    格子等宽等高、间距固定，这个推算与真实布局严格一致，滚动到屏幕外也能算。
 */
@Stable
class MediaGridGeometry internal constructor() {

    // 只在点击和确认返回时取值，布局和图片解码写入时无需通知 Compose 重绘。
    /** 当前在屏的格子：uri → 矩形（根坐标）。格子被回收时移出，避免留下过期的位置 */
    private val onScreen = HashMap<String, Rect>()

    /** 图片宽高比：uri → 宽 / 高。不随格子回收而清除——落点要用它算缩放 */
    private val aspects = HashMap<String, Float>()

    /** uri → 在网格里的序号（不含列表头） */
    private var indices: Map<String, Int> = emptyMap()

    private var indexedUris: List<String>? = null
    private var columns: Int = 1
    private var spacingPx: Float = 0f

    /** 列表数据 / 列数变化时同步一次 */
    internal fun update(uris: List<String>, columns: Int, spacingPx: Float) {
        if (indexedUris !== uris) {
            indices = uris.withIndex().associate { (index, uri) -> uri to index }
            indexedUris = uris
        }
        this.columns = columns.coerceAtLeast(1)
        this.spacingPx = spacingPx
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
     * 某个媒体的落点；`null` 表示算不出来（列表里没有它，或者一个格子都还没测到）。
     */
    fun targetOf(uri: String): SharedElementTarget? {
        val index = indices[uri] ?: return null
        val aspect = aspects[uri] ?: 0f
        onScreen[uri]?.let { return SharedElementTarget(it, aspect) }

        val anchor = nearestMeasured(index) ?: return null
        val (anchorIndex, anchorBounds) = anchor
        val pitch = anchorBounds.width + spacingPx
        if (pitch <= 0f) return null

        // 跨行时列号会回绕，必须先分别求出两个格子的行列号。
        val rows = index / columns - anchorIndex / columns
        val cols = index % columns - anchorIndex % columns
        val left = anchorBounds.left + cols * pitch
        val top = anchorBounds.top + rows * pitch
        return SharedElementTarget(
            bounds = Rect(
                left = left,
                top = top,
                right = left + anchorBounds.width,
                bottom = top + anchorBounds.height,
            ),
            aspect = aspect,
        )
    }

    /** 找序号最接近 [index] 的已测格子，用它当推算的基准 */
    private fun nearestMeasured(index: Int): Pair<Int, Rect>? {
        var best: Pair<Int, Rect>? = null
        var bestDistance = Int.MAX_VALUE
        onScreen.forEach { (uri, bounds) ->
            val anchorIndex = indices[uri] ?: return@forEach
            val distance = abs(anchorIndex - index)
            if (distance < bestDistance) {
                bestDistance = distance
                best = anchorIndex to bounds
            }
        }
        return best
    }
}

/**
 * 记住一块媒体网格的几何，随列表数据与列数同步。
 *
 * @param uris 网格里从上到下的媒体 uri（与点击时传给全屏页的那份列表一致）
 * @param columns 列数
 * @param spacing 相邻格子的间距
 */
@Composable
fun rememberMediaGridGeometry(
    uris: List<String>,
    columns: Int,
    spacing: Dp,
): MediaGridGeometry {
    val spacingPx = with(LocalDensity.current) { spacing.toPx() }
    val geometry = remember { MediaGridGeometry() }
    // 布局读的是同一份数据，用 SideEffect 在组合之后同步，避免在组合期间写状态
    SideEffect { geometry.update(uris, columns, spacingPx) }
    BindSharedElementSource { geometry.targetOf(it.toString()) }
    return geometry
}

/**
 * 由「第 [uri] 张图所在的那一格」展开到整屏的转场。
 *
 * 起点固定在点开的那一格；落点按目标界面当前展示的元素解析，
 * 所以全屏页翻到第 7 张时，退场会缩回第 7 张那一格。
 */
fun MediaGridGeometry.sharedElementFrom(uri: String): SharedElementTransition =
    SharedElementTransition.fromSource(uri, targetOf(uri))
