package com.wanderer.journal.ui.components.screen

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.progressSemantics
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp

/**
 * 一张骨架屏共用一条从左向右移动的光带。用 [modifier] 指定尺寸，
 * 在 [content] 中用 [SkeletonScope.block] 排列占位块，坐标相对于整个组件。
 */
@Composable
fun ShimmerSkeleton(
    modifier: Modifier = Modifier,
    baseColor: Color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f),
    highlightColor: Color = Color.White.copy(alpha = 0.56f),
    durationMillis: Int = 1650,
    content: SkeletonScope.() -> Unit
) {
    val transition = rememberInfiniteTransition(label = "Skeleton")
    val progress = transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis, easing = LinearEasing)),
        label = "Shimmer"
    )

    Spacer(
        modifier.progressSemantics().drawWithCache {
            if (size.isEmpty()) return@drawWithCache onDrawBehind {}

            val placeholders = Path()
            val backgrounds = mutableMapOf<Color, Path>()
            val skeleton = SkeletonScope(this, size, layoutDirection) { rect, color ->
                val path = if (color == Color.Unspecified) placeholders else backgrounds.getOrPut(color) { Path() }
                path.addRoundRect(rect)
            }
            skeleton.content()
            val band = size.width * 0.52f
            val tilt = 0.12f
            val transparent = highlightColor.copy(alpha = 0f)
            val brush = Brush.linearGradient(
                colors = listOf(transparent, highlightColor, transparent),
                start = Offset.Zero,
                end = Offset(band, band * tilt)
            )
            // 倾斜光带在上下边缘都有延伸，循环起止时让它完全离开可视区域。
            val from = -band * (1f + tilt * tilt)
            val to = size.width + size.height * tilt
            onDrawBehind {
                clipRect {
                    backgrounds.forEach { (color, path) -> drawPath(path, color) }
                    drawPath(placeholders, baseColor)
                    // 只在绘制阶段读取进度，动画帧复用同一份轮廓和渐变。
                    val x = from + (to - from) * progress.value
                    clipPath(placeholders) {
                        translate(left = x) {
                            drawRect(brush, topLeft = Offset(-x, 0f), size = size)
                        }
                    }
                }
            }
        }
    )
}

/** 骨架屏的可用宽高和占位块坐标都以 dp 为单位。 */
class SkeletonScope internal constructor(
    private val density: Density,
    size: Size,
    private val layoutDirection: LayoutDirection,
    private val addBlock: (RoundRect, Color) -> Unit
) {
    val width = with(density) { size.width.toDp() }
    val height = with(density) { size.height.toDp() }

    /** 默认绘制参与扫光的胶囊。指定 [color] 时绘制静态底板，如分组卡片。 */
    fun block(
        start: Dp,
        top: Dp,
        width: Dp,
        height: Dp,
        topRadius: Dp = height / 2,
        bottomRadius: Dp = topRadius,
        color: Color = Color.Unspecified
    ) {
        if (width <= 0.dp || height <= 0.dp || top >= this.height) return
        val left = if (layoutDirection == LayoutDirection.Ltr) start else this.width - start - width
        with(density) {
            val upper = CornerRadius(topRadius.toPx())
            val lower = CornerRadius(bottomRadius.toPx())
            addBlock(
                RoundRect(
                    left.toPx(), top.toPx(), (left + width).toPx(), (top + height).toPx(),
                    upper, upper, lower, lower
                ),
                color
            )
        }
    }
}
