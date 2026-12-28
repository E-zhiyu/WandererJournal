package com.wanderer.journal.ui.navigation.back

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.withFrameNanos
import com.wanderer.journal.ui.navigation.AppNavigator
import com.wanderer.journal.ui.navigation.SHARED_ELEMENT_DURATION
import com.wanderer.journal.ui.navigation.SharedElementTransition
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/** 松手后向手势对侧飞出的时长 */
private const val EXIT_DURATION = 160

/** 松手后「缩小归位」的时长：已经跟着手势缩过一段，剩下的路比从静止出发短 */
private const val SHRINK_DURATION = 240

/** 手势取消时回弹的时长 */
private const val CANCEL_DURATION = 220

/**
 * 出栈之后最多等几帧，让场景把「正在离开的那一层」真正从组合里移除。
 *
 * 复位（[PredictiveBackSceneState.reset]）必须等这一层走了再做：退出动画结束时它正停在
 * 「已经飞出屏幕 / 已经缩回格子」的姿态上（看不见），而提前复位会让它在被移除前
 * 用原姿态再画几帧，也就是退出动画播完后闪一下原界面。
 *
 * 实测 NavDisplay 摘掉这一层比出栈晚约 3 帧；等不到也只是多看几帧「停在落点上」的画面，
 * 不会有副作用，所以给一个宽松的上限。
 */
private const val MAX_SETTLE_FRAMES = 12

/**
 * 同一个回调处理手势、普通返回键和主动退出。回弹可以被下一次操作打断，
 * 确认退出之后则一直到场景移除旧页面才允许再次返回。
 */
internal class PredictiveBackCallback(
    private val navigator: AppNavigator,
    private val state: PredictiveBackSceneState,
    private val scope: CoroutineScope,
    private var contentKey: Any,
    private val windowHeight: () -> Int,
) : OnBackPressedCallback(false) {
    private var displayedTop = navigator.top
    private var gestureNav = true
    private var gestureTop: AppNavigator.Top? = null
    private var motion: Job? = null
    private var transition: SharedElementTransition? = displayedTop.transition

    val popWithoutAnimation get() = state.settling

    fun update(
        top: AppNavigator.Top,
        topContentKey: Any,
        gestureNavigation: Boolean,
        sharedTransition: SharedElementTransition? = top.transition,
    ) {
        if (displayedTop !== top && (!state.settling || top.pushed)) {
            // 正常出栈要等场景移除旧层。若收尾期间又入栈（甚至是同一路由），
            // 新页面不能继承旧层的变换。保留旧手势的目标，丢弃迟到的完成事件。
            motion?.cancel()
            state.reset()
        }
        transition = sharedTransition
        displayedTop = top
        contentKey = topContentKey
        gestureNav = gestureNavigation
        // API 28～33 没有进度事件，但仍会调用 handleOnBackPressed。
        isEnabled = top.canHandleBack
    }

    override fun handleOnBackStarted(backEvent: BackEventCompat) {
        gestureTop = displayedTop
        if (state.committed || !displayedTop.canHandleBack || displayedTop !== navigator.top) return
        motion?.cancel()
        state.begin(contentKey)
        updateGesture(backEvent)
    }

    override fun handleOnBackProgressed(backEvent: BackEventCompat) {
        if (state.phase != BackPhase.Dragging || gestureTop !== navigator.top) return
        updateGesture(backEvent)
    }

    override fun handleOnBackCancelled() {
        val target = gestureTop
        gestureTop = null
        if (state.phase != BackPhase.Dragging || target !== navigator.top) return
        state.cancel()
        val from = state.progress
        motion = scope.launch {
            animate(
                initialValue = from,
                targetValue = 0f,
                animationSpec = tween(CANCEL_DURATION, easing = FastOutSlowInEasing),
            ) { value, _ ->
                state.rollback(value)
            }
            // 被新手势取消时不会执行到这里，不能在 finally 中清掉新手势。
            state.reset()
        }
    }

    override fun handleOnBackPressed() {
        val target = gestureTop
        gestureTop = null
        if (!displayedTop.canHandleBack) return
        // 上一次退出收尾期间起手的手势没有开始变换，不能在收尾后误退下一层。
        if (target != null && state.phase != BackPhase.Dragging) return
        exit(
            target = target ?: displayedTop,
            fromGesture = target != null && state.progress > 0f,
            explicitExit = false,
        )
    }

    /** 只接受发起主动退出的那个页面，例如身份验证成功的回调。 */
    fun requestExit(target: AppNavigator.Top) {
        exit(target, fromGesture = false, explicitExit = true)
    }

    private fun updateGesture(event: BackEventCompat) {
        val edge = if (gestureNav && event.swipeEdge == BackEventCompat.EDGE_RIGHT) {
            BackEventCompat.EDGE_RIGHT
        } else {
            FALLBACK_EDGE
        }
        val height = windowHeight()
        val pivot = if (height > 0 && event.touchY > 0f) event.touchY / height else state.pivotYFraction
        state.drag(event.progress, edge, pivot)
    }

    private fun exit(target: AppNavigator.Top, fromGesture: Boolean, explicitExit: Boolean) {
        if (state.committed || target.depth <= 1 || target !== displayedTop || target !== navigator.top) return
        motion?.cancel()

        // 翻页或列表重建可能改变落点。到提交时才解析，随后整段动画只使用这个快照。
        val targetRect = transition?.homeTarget()
        state.commit(contentKey, fromGesture, targetRect)
        val scrimFrom = state.scrimAlpha
        val duration = when {
            targetRect == null -> EXIT_DURATION
            fromGesture -> SHRINK_DURATION
            else -> SHARED_ELEMENT_DURATION
        }
        motion = scope.launch {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(
                    duration,
                    easing = if (targetRect == null) FastOutLinearInEasing else LinearEasing,
                ),
            ) { value, _ ->
                state.exitFrame(value, startedFromRest = !fromGesture, scrimFrom = scrimFrom)
            }

            // 在实际写栈时再次校验，覆盖栈已经变化、Compose 还没重组的窗口。
            if (!navigator.pop(target, explicitExit)) {
                state.reset()
                return@launch
            }
            state.settle()
            // 通常由场景移除旧页面时复位。只有未收到信号才在超时后兜底。
            repeat(MAX_SETTLE_FRAMES) {
                withFrameNanos { }
                if (!state.settling) return@launch
            }
            state.reset()
        }
    }
}
