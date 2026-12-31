package com.wanderer.journal.ui.pages.paragraph.auxiliary

import androidx.compose.foundation.lazy.LazyListLayoutInfo

internal data class ParagraphMatch(val paragraphId: Long, val itemIndex: Int)

/** 按实际显示顺序记录匹配项。日期头部占一个列表位置，尚未出现在列表中的编号不参与跳转。 */
internal fun List<ParagraphListEntry>.paragraphMatches(ids: List<Long>): List<ParagraphMatch> {
    if (ids.isEmpty()) return emptyList()
    val matchedIds = ids.toHashSet()
    return buildList {
        var itemIndex = 0
        for ([_, paragraphs] in this@paragraphMatches) {
            itemIndex++ // 日期头部
            for ([paragraph] in paragraphs) {
                val id = paragraph.paragraphId
                if (matchedIds.remove(id)) {
                    add(ParagraphMatch(id, itemIndex))
                    if (matchedIds.isEmpty()) return@buildList
                }
                itemIndex++
            }
        }
    }
}

/** 首项之前和末项之后的循环跳转目标相同，显示位置时需要区分。 */
internal enum class MatchBoundary { BEFORE_FIRST, AFTER_LAST }

/** 视口中没有匹配项时 currentIndex 为空，上下按钮分别指向两侧最近的匹配项。 */
internal data class ParagraphMatchPosition(
    val currentIndex: Int?,
    val previousIndex: Int,
    val nextIndex: Int,
    val boundary: MatchBoundary? = null,
)

/** 列表坐标 0 位于顶栏下方，不把粘在上方的日期头部当成滚动起点。 */
internal fun LazyListLayoutInfo.matchViewport(firstVisibleIndex: Int, scrollOffset: Int): IntRange {
    // 已经滚过开头的段落可以向上找回，底部只露出一部分的段落可以向下跳到。
    val first = if (scrollOffset > 0) firstVisibleIndex + 1 else firstVisibleIndex
    val last = visibleItemsInfo.lastOrNull {
        // 超过一屏的长段落在开头对齐时也算命中。
        it.offset == 0 || it.offset + it.size <= viewportEndOffset
    }?.index ?: -1
    return first..last
}

internal fun List<ParagraphMatch>.matchPosition(
    viewport: IntRange,
    selectedIndex: Int? = null,
): ParagraphMatchPosition? {
    if (isEmpty()) return null

    // 找到视口起点在匹配列表中的插入位置，允许落在最后一项之后。
    val result = binarySearchBy(viewport.first) { it.itemIndex }
    val insertion = if (result >= 0) result else -result - 1
    val current = selectedIndex ?: insertion.takeIf { it < size && this[it].itemIndex in viewport }

    // 只有当前确实命中时，向下才需要越过当前项。
    val previous = (current ?: insertion) - 1
    val next = current?.plus(1) ?: insertion
    return ParagraphMatchPosition(
        currentIndex = current,
        previousIndex = if (previous < 0) lastIndex else previous,
        nextIndex = if (next == size) 0 else next,
        boundary = when {
            current != null -> null
            insertion == 0 -> MatchBoundary.BEFORE_FIRST
            insertion == size -> MatchBoundary.AFTER_LAST
            else -> null
        },
    )
}
