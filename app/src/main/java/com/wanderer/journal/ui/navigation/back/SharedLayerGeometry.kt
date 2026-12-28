package com.wanderer.journal.ui.navigation.back

import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Outline
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.LayoutDirection
import com.wanderer.journal.ui.navigation.SharedElementTarget
import kotlin.math.max

/**
 * 每层复用一份计算结果。统一用左上角作缩放原点，插值起点和落点的平移量，
 * 等价于对两端的中心和缩放分别插值。窗口尺寸换算回缩放前的局部坐标。
 */
internal class SharedLayerGeometry {
    private var lastTarget: SharedElementTarget? = null
    private var lastSize = Size.Zero
    private var endScale = 1f

    var scale = 1f
        private set
    var translationX = 0f
        private set
    var translationY = 0f
        private set
    var windowWidth = 0f
        private set
    var windowHeight = 0f
        private set

    fun update(
        viewport: Size,
        origin: Offset,
        target: SharedElementTarget,
        fromScale: Float,
        pivotX: Float,
        pivotY: Float,
        fraction: Float,
    ) {
        val cell = target.bounds
        if (target !== lastTarget || viewport != lastSize) {
            lastTarget = target
            lastSize = viewport
            endScale = homeScale(viewport, cell, target.aspect)
        }
        val t = fraction.coerceIn(0f, 1f)
        val remaining = 1f - t
        scale = fromScale * remaining + endScale * t
        val anchorShift = (1f - fromScale) * remaining
        translationX = viewport.width * pivotX * anchorShift +
                (cell.center.x - origin.x - endScale * viewport.width / 2f) * t
        translationY = viewport.height * pivotY * anchorShift +
                (cell.center.y - origin.y - endScale * viewport.height / 2f) * t
        windowWidth = (viewport.width * fromScale * remaining + cell.width * t) / scale
        windowHeight = (viewport.height * fromScale * remaining + cell.height * t) / scale
    }
}

/** 交给 graphicsLayer 直接裁剪圆角矩形，无需在内容绘制时再计算几何或构建 Path。 */
internal class SharedWindow(
    private val width: Float,
    private val height: Float,
    private val radius: Float,
) : Shape {
    override fun createOutline(size: Size, layoutDirection: LayoutDirection, density: Density): Outline {
        val left = (size.width - width) / 2f
        val top = (size.height - height) / 2f
        return Outline.Rounded(
            RoundRect(left, top, left + width, top + height, CornerRadius(radius.coerceAtLeast(0f)))
        )
    }
}

/**
 * 落点处整页要缩到多小：让图片**刚好铺满**那一格。
 *
 * 铺满（而不是完整放进去）是为了和列表里缩略图的 `ContentScale.Crop` 对齐——
 * 最后一帧和缩略图重合，出栈时才不会跳一下。所以要按图片比例算：
 * 先把图片按 `Fit` 摆到整页上，再看它要放大多少倍才能盖住那一格。
 *
 * @param aspect 图片宽高比；<= 0 表示还不知道，退化成「宽度对齐」。
 */
private fun homeScale(viewport: Size, cell: Rect, aspect: Float): Float {
    if (viewport.width <= 0f || viewport.height <= 0f) return 1f
    if (cell.width <= 0f || cell.height <= 0f) return 1f
    if (aspect <= 0f) return (cell.width / viewport.width).coerceIn(0.02f, 1f)
    // 图片按 Fit 铺在整页上时占的尺寸
    val fitWidth = if (aspect > viewport.width / viewport.height) {
        viewport.width
    } else {
        viewport.height * aspect
    }
    val fitHeight = fitWidth / aspect
    return max(cell.width / fitWidth, cell.height / fitHeight).coerceIn(0.02f, 1f)
}
