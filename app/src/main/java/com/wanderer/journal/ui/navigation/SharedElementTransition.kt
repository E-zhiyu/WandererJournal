package com.wanderer.journal.ui.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.navigation3.runtime.NavEntry

/** 共享元素从静止状态展开或收回的时长（毫秒）。 */
const val SHARED_ELEMENT_DURATION = 300

/** 除了在 [AppNavigator.push] 时指定，也可以在 NavEntry 的 metadata 中声明固定转场。 */
object NavTransitionKeys {
    const val SHARED_ELEMENT = "nav.transition.sharedElement"
}

/** 根坐标中的目标矩形。宽高比未知时按宽度对齐。 */
@Immutable
class SharedElementTarget(val bounds: Rect, val aspect: Float = 0f)

private fun SharedElementTarget?.validTarget(): SharedElementTarget? {
    val rect = this?.bounds ?: return null
    if (!rect.isFinite || rect.isEmpty || !rect.width.isFinite() || !rect.height.isFinite()) return null
    return if (aspect.isFinite()) this else SharedElementTarget(rect)
}

/**
 * 一次入栈的转场。入场取一次起点，确认返回时再按 [focusedKey] 取一次落点。
 * 固定转场可直接提供解析函数。列表使用 [fromSource]，不让栈持有已销毁页面的布局。
 */
@Stable
class SharedElementTransition(
    val key: Any,
    val origin: () -> SharedElementTarget?,
    val home: ((Any) -> SharedElementTarget?)? = { origin() },
) {
    var focusedKey: Any? by mutableStateOf(null)

    // 只在事件回调中读取。新列表可能先登记，旧列表稍后才收到 onDispose。
    private var source: ((Any) -> SharedElementTarget?)? = null

    internal fun attach(resolve: (Any) -> SharedElementTarget?) {
        if (home == null) source = resolve
    }

    internal fun detach(resolve: (Any) -> SharedElementTarget?) {
        if (source === resolve) source = null
    }

    fun originTarget(): SharedElementTarget? = origin().validTarget()

    fun homeTarget(): SharedElementTarget? = (home ?: source)?.invoke(focusedKey ?: key).validTarget()

    companion object {
        /** 点击时只保存矩形。源界面未登记或已经移除时，返回自动走普通飞出。 */
        internal fun fromSource(key: Any, origin: SharedElementTarget?) =
            SharedElementTransition(key, origin = { origin }, home = null)
    }
}

/** 仅目标界面读取并回报当前元素。 */
val LocalSharedElementTransition = compositionLocalOf<SharedElementTransition?> { null }

/** 仅上一级界面提供落点。重新进入组合时，新的布局会接管原转场。 */
internal val LocalOutgoingTransition = compositionLocalOf<SharedElementTransition?> { null }

@Composable
internal fun BindSharedElementSource(resolve: (Any) -> SharedElementTarget?) {
    val transition = LocalOutgoingTransition.current ?: return
    DisposableEffect(transition, resolve) {
        transition.attach(resolve)
        onDispose { transition.detach(resolve) }
    }
}

internal fun NavEntry<*>.declaredSharedElement(): SharedElementTransition? =
    metadata[NavTransitionKeys.SHARED_ELEMENT] as? SharedElementTransition
