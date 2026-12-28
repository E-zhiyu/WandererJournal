package com.wanderer.journal.ui.navigation.back

import androidx.activity.BackEventCompat
import androidx.activity.OnBackPressedCallback
import androidx.compose.animation.core.FastOutLinearInEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import com.wanderer.journal.ui.navigation.AppNavigator
import com.wanderer.journal.ui.navigation.SHARED_ELEMENT_DURATION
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
    private var rollbackJob: Job? = null
    private var exitJob: Job? = null
    private val exiting get() = exitJob?.isActive == true

    var popWithoutAnimation by mutableStateOf(false)
        private set

    fun update(top: AppNavigator.Top, topContentKey: Any, gestureNavigation: Boolean) {
        if (displayedTop !== top && !popWithoutAnimation) {
            // 外部导航抢先改变了栈。保留旧手势的目标，丢弃随后到达的完成事件。
            rollbackJob?.cancel()
            exitJob?.cancel()
            if (state.revealing) state.reset()
        }
        displayedTop = top
        contentKey = topContentKey
        gestureNav = gestureNavigation
        // API 28～33 没有进度事件，但仍会调用 handleOnBackPressed。
        isEnabled = top.canHandleBack
    }

    override fun handleOnBackStarted(backEvent: BackEventCompat) {
        gestureTop = displayedTop
        if (exiting || !displayedTop.canHandleBack || displayedTop !== navigator.top) return
        begin()
        updateGesture(backEvent)
    }

    override fun handleOnBackProgressed(backEvent: BackEventCompat) {
        if (exiting || gestureTop !== navigator.top || !state.revealing) return
        updateGesture(backEvent)
    }

    override fun handleOnBackCancelled() {
        val target = gestureTop
        gestureTop = null
        if (exiting || target !== navigator.top || !state.revealing) return
        val from = state.progress
        rollbackJob = scope.launch {
            animate(
                initialValue = from,
                targetValue = 0f,
                animationSpec = tween(CANCEL_DURATION, easing = FastOutSlowInEasing),
            ) { value, _ ->
                state.progress = value
                state.scrimAlpha = scrimAt(value)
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
        if (target != null && !state.revealing) return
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

    private fun begin() {
        rollbackJob?.cancel()
        state.transformingKey = contentKey
        state.revealing = true
        state.swipeEdge = FALLBACK_EDGE
        state.pivotYFraction = 0.5f
        state.progress = 0f
        state.exitFraction = 0f
        state.scrimAlpha = scrimAt(0f)
    }

    private fun updateGesture(event: BackEventCompat) {
        state.swipeEdge = if (gestureNav && event.swipeEdge == BackEventCompat.EDGE_RIGHT) {
            BackEventCompat.EDGE_RIGHT
        } else {
            FALLBACK_EDGE
        }
        val height = windowHeight()
        if (height > 0 && event.touchY > 0f) {
            state.pivotYFraction = (event.touchY / height).coerceIn(0f, 1f)
        }
        state.progress = event.progress
        state.scrimAlpha = scrimAt(event.progress)
    }

    private fun exit(target: AppNavigator.Top, fromGesture: Boolean, explicitExit: Boolean) {
        if (exiting || target.depth <= 1 || target !== displayedTop || target !== navigator.top) return
        if (!fromGesture) begin()
        exitJob = scope.launch {
            playExit(
                startedFromRest = !fromGesture,
                scrimFrom = state.scrimAlpha,
                shrinkHome = state.sharedHome,
            )
            // 在实际写栈时再次校验，覆盖栈已经变化、Compose 还没重组的窗口。
            if (navigator.pop(target, explicitExit)) {
                popWithoutAnimation = true
                try {
                    var waited = 0
                    while (state.revealing && waited < MAX_SETTLE_FRAMES) {
                        withFrameNanos { }
                        waited++
                    }
                } finally {
                    popWithoutAnimation = false
                }
            }
            if (state.revealing) state.reset()
        }
    }

    private suspend fun playExit(
        startedFromRest: Boolean,
        scrimFrom: Float,
        shrinkHome: Boolean,
    ) {
        if (shrinkHome) {
            // 从松手时的姿态继续归位，场景负责插值，不能再改 progress。
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(
                    if (startedFromRest) SHARED_ELEMENT_DURATION else SHRINK_DURATION,
                    easing = LinearEasing,
                ),
            ) { value, _ ->
                state.exitFraction = value
                // 遮罩同步退干净：格子从暗到亮，落地时正好是列表本来的亮度
                state.scrimAlpha = scrimFrom * (1f - landingBlend(value))
            }
        } else {
            animate(
                initialValue = 0f,
                targetValue = 1f,
                animationSpec = tween(EXIT_DURATION, easing = FastOutLinearInEasing),
            ) { value, _ ->
                state.exitFraction = value
                state.scrimAlpha = scrimFrom * (1f - value)
                // 没有手势进度时补上缩放，动作与手势松手一致
                if (startedFromRest) state.progress = value
            }
        }
    }
}
