package com.wanderer.journal.ui.navigation.back

import androidx.compose.runtime.Stable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.wanderer.journal.ui.navigation.SharedElementTarget

internal enum class BackPhase {
    Idle, Dragging, Cancelling, Exiting, Settling
}

/**
 * 一次返回只改变一个页面。回弹可被打断，提交之后保持最后一帧直到场景移除旧页面。
 * 入栈进度由场景独立维护，取消返回不会复位另一个页面的入栈动画。
 */
@Stable
internal class PredictiveBackSceneState {
    var phase by mutableStateOf(BackPhase.Idle)
        private set
    val revealing by derivedStateOf { phase != BackPhase.Idle }
    val settling by derivedStateOf { phase == BackPhase.Settling }
    val committed get() = phase == BackPhase.Exiting || phase == BackPhase.Settling

    var transformingKey: Any? by mutableStateOf(null)
        private set
    var progress by mutableFloatStateOf(0f)
        private set
    var exitFraction by mutableFloatStateOf(0f)
        private set
    var pivotYFraction by mutableFloatStateOf(0.5f)
        private set
    var swipeEdge by mutableIntStateOf(FALLBACK_EDGE)
        private set
    var scrimAlpha by mutableFloatStateOf(0f)
        private set
    var exitTarget: SharedElementTarget? by mutableStateOf(null)
        private set

    private fun prepare(key: Any) {
        transformingKey = key
        swipeEdge = FALLBACK_EDGE
        pivotYFraction = 0.5f
        move(0f)
    }

    fun begin(key: Any) {
        check(!committed)
        prepare(key)
        phase = BackPhase.Dragging
    }

    fun drag(fraction: Float, edge: Int, pivot: Float) {
        check(phase == BackPhase.Dragging)
        swipeEdge = edge
        pivotYFraction = pivot.coerceIn(0f, 1f)
        move(fraction)
    }

    fun cancel() {
        check(phase == BackPhase.Dragging)
        phase = BackPhase.Cancelling
    }

    fun rollback(fraction: Float) {
        check(phase == BackPhase.Cancelling)
        move(fraction)
    }

    private fun move(fraction: Float) {
        progress = fraction.coerceIn(0f, 1f)
        scrimAlpha = scrimAt(progress)
    }

    fun commit(key: Any, fromGesture: Boolean, target: SharedElementTarget?) {
        check(!committed)
        if (fromGesture) {
            check(phase == BackPhase.Dragging && transformingKey == key)
        } else {
            // 返回键、顶栏和验证成功可以直接从静止或回弹进入退出阶段。
            prepare(key)
        }
        exitTarget = target
        phase = BackPhase.Exiting
    }

    /** 遮罩与窗口共享同一个缓动结果。 */
    fun exitFrame(fraction: Float, startedFromRest: Boolean, scrimFrom: Float) {
        check(phase == BackPhase.Exiting)
        exitFraction = if (exitTarget == null) fraction else landingBlend(fraction)
        scrimAlpha = scrimFrom * (1f - exitFraction)
        if (startedFromRest && exitTarget == null) progress = exitFraction
    }

    fun settle() {
        check(phase == BackPhase.Exiting)
        phase = BackPhase.Settling
    }

    fun reset() {
        phase = BackPhase.Idle
        progress = 0f
        exitFraction = 0f
        scrimAlpha = 0f
        transformingKey = null
        exitTarget = null
    }
}
