package com.wanderer.journal.ui.pages.media

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.SharedTransitionScope.ResizeMode
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.graphics.RectangleShape as RectShape
import androidx.compose.ui.layout.ContentScale
import com.wanderer.journal.ui.navigation.LocalSharedTransitionScope
import com.wanderer.journal.ui.navigation.SHARED_ELEMENT_DURATION
import com.wanderer.journal.ui.navigation.rememberSharedElementScope

/**
 * 媒体列表 ↔ 全屏大图之间的共享元素状态。
 *
 * 共享元素转场要求「源」在转场期间是**退场**状态：两个同名元素如果都算「在场」，
 * 框架会认为它们都是目标，判断不出谁该长成谁（结果是原地不动）。
 * 常规的 Navigation 里列表页会随场景一起淡出，自然满足这个前提；
 * 而本项目的上一层界面是常驻的（为了保证返回手势不重建），列表不会离开组合。
 *
 * 所以这里记下「哪个缩略图正在展开」，让那一项在转场期间按退场处理；
 * 全屏页离开组合时清空，缩略图随即回到原位。
 */
object MediaSharedTransition {

    /** 正在以共享元素方式打开的媒体 uri；null = 没有进行中的转场 */
    var openedUri: String? by mutableStateOf(null)
}

/**
 * 媒体图像上的共享元素修饰符。
 *
 * 列表缩略图与全屏大图用同一个 key（媒体 uri），转场时由框架把这一块的
 * 位置与尺寸从缩略图插值到整屏；[scaleToBounds] 让图像内容跟着 bounds 一起缩放。
 * 这里必须用 `Fit` 而不是 `Crop`：全屏大图本身就是 `Fit`，两者一致才能保证
 * 展开结束时不会从"被裁满的放大图"跳成"完整图"；用 `Crop` 的话，在竖向拉长的过程中
 * 内容会被放大好几倍，看上去像"先猛放大再缩回来"。
 *
 * 不在 `SharedTransitionLayout` 里（例如 `@Preview`）时原样返回，界面不受影响。
 *
 * @param visible 这张图此刻是否「在场」：缩略图在展开期间要传 false（退场），
 *   否则两个同名元素都算目标，谁也不会动。
 * @param animateOnFirstComposition 首次组合就播一次入场（全屏页用：
 *   它一出现就该从缩略图长出来）。
 * @param anchorOnly 只做「位置对齐的锚点」、自己不参与缩放与绘制。
 *   列表那一格用它：展开过程已经由全屏页那边画在 overlay 里了，
 *   这里如果也按 [ResizeMode.scaleToBounds] 缩放，缩略图会被放大到整屏、
 *   从展开中的矩形外面漏出来，变成两份重影。
 */
@Composable
fun rememberMediaSharedBounds(
    uri: String,
    visible: Boolean = true,
    animateOnFirstComposition: Boolean = false,
    anchorOnly: Boolean = false,
): Modifier {
    val sharedScope = LocalSharedTransitionScope.current ?: return Modifier
    val visibilityScope = rememberSharedElementScope(
        visible = visible,
        animateOnFirstComposition = animateOnFirstComposition,
    )
    return with(sharedScope) {
        val state = rememberSharedContentState(key = uri)
        if (anchorOnly) {
            // sharedElement 只跟随位置、不改尺寸；配合 renderOnlyWhenVisible，
            // 退场的那一份不会被画出来，也就不会有重影。
            Modifier.sharedElement(
                sharedContentState = state,
                animatedVisibilityScope = visibilityScope,
                boundsTransform = { _, _ -> tween(SHARED_ELEMENT_DURATION) },
            )
        } else {
            // 裁剪必须在 sharedBounds 之外：resizeMode 的缩放是在 sharedBounds 内部做的，
            // 放在里面裁不到被放大的内容，它会溢出格子/屏幕
            Modifier.clipToBounds().sharedBounds(
                sharedContentState = state,
                animatedVisibilityScope = visibilityScope,
                // 内容本身不做淡入淡出：整段转场只表达「位置与尺寸」，
                // 免得图像一边移动一边变淡
                enter = EnterTransition.None,
                exit = ExitTransition.None,
                // 与作用域时长一致，避免过渡结束、图像再跳一下
                boundsTransform = { _, _ -> tween(SHARED_ELEMENT_DURATION) },
                resizeMode = ResizeMode.scaleToBounds(ContentScale.Fit, Alignment.Center),
                // 缩放后的内容必须跟着 bounds 一起裁剪：否则它会按原始尺寸溢出边界，
                // 在转场中露出「另一份被放大的同一张图」
                clipInOverlayDuringTransition = OverlayClip(RectShape),
            )
        }
    }
}
