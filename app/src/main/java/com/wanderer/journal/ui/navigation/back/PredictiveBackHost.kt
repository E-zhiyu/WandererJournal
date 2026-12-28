package com.wanderer.journal.ui.navigation.back

import android.content.Context
import android.provider.Settings
import androidx.activity.compose.LocalOnBackPressedDispatcherOwner
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.navigation3.scene.SceneStrategy
import com.wanderer.journal.ui.navigation.AppNavigator
import com.wanderer.journal.ui.navigation.NavTransitions

/**
 * 「让当前界面像返回一样离开」的入口：播完整的退出动画（缩放 → 向对侧飞出 → 遮罩淡出），
 * 动画播完才真正出栈。
 *
 * 给那些不是由返回触发、但界面确实该走了的场合用，例如身份验证成功之后隐藏
 * [com.wanderer.journal.ui.pages.AuthScreen]。调用它得到的观感与「点顶栏返回箭头」
 * 完全一致；没有上一层（栈底）时什么也不做。
 *
 * 由 [PredictiveBackHost] 向下提供，界面里用 [rememberAnimatedExit] 取。
 */
val LocalAnimatedExit = compositionLocalOf { {} }

/**
 * 全局的 Compose 预测性返回动画控制器（Navigation 3）。
 *
 * 效果：
 * 1. 从一侧边缘触发返回手势时，当前界面以**对侧边缘 + 手指所在 Y 坐标**为锚点线性缩小、
 *    带上 [com.wanderer.journal.auxiliary.classes.Radius.XLarge] 的圆角，露出上一级界面；
 * 2. 手指上下移动时锚点跟随手指，缩小的界面呈现出跟随手指 Y 轴的观感；
 * 3. 松手返回时，缩小的界面向手势的另一侧快速平移飞出，随后完成返回；
 *    若这一层是以**共享元素**入场的（见 [com.wanderer.journal.ui.navigation.SharedElementTransition]），改为继续缩小、
 *    平移回到它在上一级界面里的那块矩形，落点跟着翻页走；
 * 4. 露出的上一级界面盖着一层黑色遮罩：手势阶段随返回进度变淡，
 *    松手飞出时继续平滑淡到完全透明，上一级界面是「慢慢变亮」的；
 * 5. 点击顶栏返回箭头同样会播放飞出动画（顶栏回调应使用 [rememberAnimatedNavigateBack]）；
 * 6. 不是由返回触发的离场（例如身份验证成功）也能播同一套动画，
 *    界面里用 [rememberAnimatedExit] 取到回调后调用即可。
 */
@Composable
internal fun <T : Any> PredictiveBackHost(
    navigator: AppNavigator,
    topContentKey: Any,
    content: @Composable (sceneStrategy: SceneStrategy<T>, popWithoutAnimation: Boolean) -> Unit,
) {
    val context = LocalContext.current
    val windowInfo = LocalWindowInfo.current
    val dispatcherOwner = LocalOnBackPressedDispatcherOwner.current
    val scope = rememberCoroutineScope()

    /**
     * 是否手势导航；三键导航下没有可靠的手势方向，飞出方向一律走 [FALLBACK_EDGE]。
     */
    var gestureNav by remember(context) { mutableStateOf(context.usesGestureNavigation()) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        gestureNav = context.usesGestureNavigation()
    }

    val top = navigator.top
    val screenCount = top.depth
    val currentWindow by rememberUpdatedState(windowInfo)
    val state = remember { PredictiveBackSceneState() }
    val callback = remember(navigator, scope) {
        PredictiveBackCallback(navigator, state, scope, topContentKey) {
            currentWindow.containerSize.height
        }
    }

    // 同优先级按注册逆序分发。Host 先注册，栈顶页面的 NavBackHandler 后注册，
    // 从而优先处理验证、退出编辑和关闭搜索。导航模式变化只更新参数，不重新排队。
    if (dispatcherOwner != null) {
        DisposableEffect(dispatcherOwner, callback) {
            dispatcherOwner.onBackPressedDispatcher.addCallback(dispatcherOwner, callback)
            onDispose { callback.remove() }
        }
    }
    SideEffect { callback.update(top, topContentKey, gestureNav) }

    /**
     * 本次栈变化是不是「入栈」。
     */
    var lastScreenCount by remember { mutableIntStateOf(screenCount) }
    val pushed = screenCount > lastScreenCount
    SideEffect { lastScreenCount = screenCount }
    val currentPushed = rememberUpdatedState(pushed)

    /**
     * 交给 `NavDisplay` 的场景策略。
     *
     * key 里带上 [PredictiveBackSceneState.revealing]：手势一开始就换一个新实例，
     * `NavDisplay` 内部 `rememberSceneState` 的 `remember` 因此重算场景
     * （详见 [PredictiveBackSceneStrategy] 的注释）。
     */
    val sceneStrategy: SceneStrategy<T> =
        remember(state, state.revealing) {
            PredictiveBackSceneStrategy(state) { currentPushed.value }
        }

    // 把主动退出绑定到这次栈顶，防止延迟到达的验证回调关闭别的页面。
    val exitAnimated: () -> Unit = remember(callback, top) { { callback.requestExit(top) } }
    CompositionLocalProvider(LocalAnimatedExit provides exitAnimated) {
        content(sceneStrategy, callback.popWithoutAnimation)
    }

    // 栈变浅之后，把已经离开的层登记的转场丢掉，免得下次入栈到同一个深度时
    // 又读到上一次的落点。
    LaunchedEffect(screenCount) {
        NavTransitions.trimTo(screenCount)
    }
}

/**
 * 顶栏返回箭头应该走的返回方式。
 */
@Composable
fun rememberAnimatedNavigateBack(): () -> Unit {
    val dispatcher = LocalOnBackPressedDispatcherOwner.current?.onBackPressedDispatcher
    return remember(dispatcher) {
        { dispatcher?.onBackPressed() }
    }
}

/**
 * 「不经过返回、但要让界面带着退出动画离开」时用的回调，例如身份验证成功。
 *
 * 取到后直接调用即可：界面会按与返回完全一致的动画（缩放 → 向对侧飞出 → 遮罩淡出）
 * 离开，动画播完才真正出栈。详见 [LocalAnimatedExit]。
 */
@Composable
fun rememberAnimatedExit(): () -> Unit = LocalAnimatedExit.current

/**
 * 是否处于手势导航模式。
 *
 * `navigation_mode` 是系统级的导航方式配置：0 = 三键、1 = 双键、2 = 手势。
 */
private fun Context.usesGestureNavigation(): Boolean {
    val mode = try {
        Settings.Secure.getInt(contentResolver, "navigation_mode")
    } catch (_: Settings.SettingNotFoundException) {
        return true
    }
    return mode >= 2
}
