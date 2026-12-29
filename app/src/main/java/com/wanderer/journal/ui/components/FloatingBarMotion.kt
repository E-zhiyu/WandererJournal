package com.wanderer.journal.ui.components

import androidx.compose.animation.core.LinearOutSlowInEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.util.lerp
import com.wanderer.journal.ui.pages.main.MainDestination
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 手势只更新底栏预览，翻页和指示器吸附各自运行，重新按下可立即接管指示器。 */
internal class FloatingBarMotion(
    private val scope: CoroutineScope,
    private val direction: LayoutDirection,
    private val pagePosition: () -> Float,
    private val animateToPage: suspend (Int) -> Unit,
) {
    var translationX by mutableFloatStateOf(0f)
        private set
    var previewTab by mutableStateOf<Int?>(null)
        private set

    private var previewOffset by mutableFloatStateOf(-1f)
    val indicatorOffset: Float
        get() = if (previewOffset >= 0f) previewOffset else mainTabOffset(pagePosition(), direction)

    private var downX = 0f
    private var initialShift = 0f
    private var maxShift = 0f
    private var width = 1
    private var fingerOffset = 0f
    private var indicatorAnimation: Job? = null
    private var paging: Job? = null

    fun press(x: Float, width: Int, maxShift: Float) {
        indicatorAnimation?.cancel()
        val from = indicatorOffset
        downX = x
        initialShift = translationX
        this.maxShift = maxShift
        this.width = width
        updateTouch(x)
        previewOffset = from
        if (from == fingerOffset) return

        indicatorAnimation = scope.launch {
            // 目标可在平移中改变。按本帧占剩余进度的比例，从已绘制位置追向最新触点，
            // 避免用新目标重算已经走过的路程，同时保证末帧抵达手指位置。
            var previous = 0f
            animate(0f, 1f, animationSpec = tween(150, easing = LinearOutSlowInEasing)) { t, _ ->
                val step = if (t >= 1f) 1f else (t - previous) / (1f - previous)
                previewOffset = lerp(previewOffset, fingerOffset, step)
                previous = t
            }
        }
    }

    fun move(x: Float) {
        updateTouch(x)
        if (indicatorAnimation?.isActive != true) previewOffset = fingerOffset
    }

    private fun updateTouch(x: Float) {
        val shift = initialShift + (x - downX) * 2f * maxShift / width
        translationX = shift.coerceIn(-maxShift, maxShift)
        // 扣除底栏的移动量，使选中框中心保持在触点下方。两端保留完整的选中框。
        val localX = x - translationX
        val tabs = MainDestination.entries
        fingerOffset = (localX * tabs.size / width - 0.5f).coerceIn(0f, tabs.lastIndex.toFloat())
        previewTab = mainTabAt(localX, width, direction)
    }

    fun finish(commit: Boolean) {
        // 快速点按时从当前画面衔接吸附动画，不能让按下动画继续写入位置。
        indicatorAnimation?.cancel()
        val target = if (commit) previewTab else null
        val from = previewOffset
        val shift = translationX
        val pageChange = target?.let { selectPage(it) }
        previewTab = target
        indicatorAnimation = scope.launch {
            animate(0f, 1f, animationSpec = tween(180, easing = LinearOutSlowInEasing)) { t, _ ->
                val to = mainTabOffset(target?.toFloat() ?: pagePosition(), direction)
                previewOffset = lerp(from, to, t)
                translationX = lerp(shift, 0f, t)
            }
            // 翻页可能比吸附慢，在 Pager 到位前保持指示器，避免它跳回出发页。
            pageChange?.join()
            previewOffset = -1f
            previewTab = null
        }
    }

    fun selectPage(index: Int): Job {
        paging?.cancel()
        return scope.launch { animateToPage(index) }.also { paging = it }
    }
}

/** 返回指示器的物理位置，以单个标签的宽度为单位。 */
internal fun mainTabOffset(page: Float, direction: LayoutDirection): Float {
    val last = MainDestination.entries.lastIndex.toFloat()
    return (if (direction == LayoutDirection.Rtl) last - page else page).coerceIn(0f, last)
}

internal fun mainTabAt(x: Float, width: Int, direction: LayoutDirection): Int {
    val tabs = MainDestination.entries
    val index = (x * tabs.size / width.coerceAtLeast(1)).toInt().coerceIn(tabs.indices)
    return if (direction == LayoutDirection.Rtl) tabs.lastIndex - index else index
}
