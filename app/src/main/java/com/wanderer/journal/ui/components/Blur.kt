package com.wanderer.journal.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect

/**
 * 基础模糊样式
 *
 * @param backgroundColor 没有模糊内容部分的背景色
 * @param blurRadius 模糊半径
 * @param colorEffects 在模糊结果上方覆盖的颜色，用于提高毛玻璃容器中内容的可读性
 */
@Composable
fun rememberBlurStyle(
    backgroundColor: Color,
    blurRadius: Dp = 25.dp,
    colorEffects: List<HazeColorEffect> = listOf(HazeColorEffect.tint(backgroundColor.copy(alpha = 0.35f)))
): HazeBlurStyle {
    return remember(backgroundColor) {
        HazeBlurStyle {
            blurRadius(blurRadius)
            noiseFactor(0f)
            backgroundColor(backgroundColor)
            colorEffects(colorEffects)
        }
    }
}

/**
 * 顶栏毛玻璃效果使用的模糊样式。
 *
 * 以主题表面色作为底色覆盖无内容区域，再在模糊后的内容上叠加一层半透明表面色，
 * 保证顶栏上的图标与文字清晰可读。
 */
@Composable
fun rememberBlurTopBarStyle(): HazeBlurStyle {
    val surfaceColor = MaterialTheme.colorScheme.surface
    return rememberBlurStyle(
        backgroundColor = surfaceColor,
    )
}

/**
 * 底栏毛玻璃效果使用的模糊样式。
 *
 * 以主题表面容器色作为底色覆盖无内容区域，再在模糊后的内容上叠加一层半透明底色，
 * 使底栏能隐约透出下方内容，同时保证图标与文字清晰可读。
 */
@Composable
fun rememberBlurBottomBarStyle(): HazeBlurStyle {
    val containerColor = MaterialTheme.colorScheme.surfaceContainer
    return rememberBlurStyle(
        backgroundColor = containerColor,
    )
}