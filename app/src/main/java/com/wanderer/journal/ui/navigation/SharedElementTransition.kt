package com.wanderer.journal.ui.navigation

import androidx.compose.runtime.Immutable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Rect
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey

/*
 * 共享元素转场（Navigation 3）的使用手册。
 *
 * ## 一、两步就能用
 *
 * 1. 源界面在**点击那一刻**描述「从哪儿来、回哪儿去」：
 *    ```kotlin
 *    onOpenDetail(
 *        Detail(id),
 *        SharedElementTransition(
 *            key = id,                                   // 共享元素身份
 *            origin = { grid.targetOf(id) },             // 入场起点（根坐标）
 *            home = { element -> grid.targetOf(element) },// 退场落点（可随内容变化）
 *        ),
 *    )
 *    ```
 * 2. 目标界面如果有「可切换的内容」，把当前展示的元素回报一次：
 *    ```kotlin
 *    val transition = LocalSharedElementTransition.current
 *    LaunchedEffect(currentId) { transition?.focusedKey = currentId }
 *    ```
 *
 * 入栈时用 [push] 带上它即可：整页从 `origin` 那块矩形长到整屏；退场时（手势松手或返回箭头）
 * 又缩回 `home` 解析出来的矩形，而不是飞出屏幕。
 *
 * ## 二、不传就是普通转场
 *
 * `push(route)`（不传 `transition`）走默认的「右滑入 + 旧界面向左让出 1/3」；
 * 即使传了，只要 `origin` 解析不到（例如列表还没测量完），也会自动降级成普通转场。
 *
 * ## 三、想接一个新界面时保留什么
 *
 * - 起点 / 落点必须是**根坐标**（`boundsInRoot()`），这样手势与转场用的是同一套坐标系；
 * - 落点解析器要能在**目标内容变化后**重新给出答案（媒体列表就是按 uri 查格子的矩形，
 *   所以翻到第几张就缩回第几张）；
 * - 目标界面里凡是「会随内容变化的元素」都要回报 [SharedElementTransition.focusedKey]，
 *   否则退场永远回到点开时的那一个。
 */

/**
 * 共享元素「展开 / 收回」的时长（毫秒）。
 *
 * 入栈时新界面从这个时长里从源矩形长到整屏；退场时用同样的时长缩回落点。
 */
const val SHARED_ELEMENT_DURATION = 300

/**
 * 导航转场用到的固定键。
 *
 * 所有「框架约定」的键都登记在这里，避免字符串散落在各处互相撞车；
 * 需要给某类界面加新的转场标记时，也请在这里补一条并写清楚含义。
 */
object NavTransitionKeys {

    /**
     * `NavEntry.metadata` 的键：声明「这一层永远以共享元素转场入场」。
     *
     * 值是 [SharedElementTransition]。适合起点固定、不需要每次点击重新测量的界面
     * （例如从屏幕中心弹出的面板）；点击时才确定起点的界面（例如列表里的某一格）
     * 请改用 [push] 的 `transition` 参数，两者等价。
     */
    const val SHARED_ELEMENT = "nav.transition.sharedElement"
}

/**
 * 一处「共享元素落点」：画面该长成 / 缩回到的那块矩形。
 *
 * @param bounds 矩形，**根坐标**（`boundsInRoot`）。窗口坐标与根坐标在这种全屏导航里
 *   通常一致，但用根坐标能兼容被系统栏 / 输入法顶起的情况。
 * @param aspect 内容的宽高比（宽 ÷ 高）；`<= 0` 表示未知，退化成「按宽度对齐」。
 *   它决定退场最后一帧缩到多小——让内容刚好铺满 [bounds]，与缩略图的 `Crop` 对齐。
 */
@Immutable
class SharedElementTarget(
    val bounds: Rect,
    val aspect: Float = 0f,
)

/**
 * 一次共享元素转场的描述：**从哪儿来、回哪儿去**。
 *
 * 用法是给入栈动作带上它（见 [push]）：源界面提供 [origin]，目标界面通过
 * [focusedKey] 回报自己当前展示的是哪个元素，退场时据此重新解析 [home]。
 *
 * 两种落点分开解析，是为了满足「退场回到**实际**位置」：
 * 全屏看图时可能已经翻到了另一张，落点必须跟着翻页走，而不是停在点开的那一格。
 *
 * @param key 共享元素身份。源与目标用同一个值；`Any` 即可（uri、id、路由都行）。
 * @param origin 入场起点。入栈那一刻读一次；返回 null 时退化为普通转场。
 * @param home 退场落点。以「目标界面当前展示的元素」为参数读一次，
 *   默认与 [origin] 相同（源与目标是同一个元素时不用写）。
 */
@Stable
class SharedElementTransition(
    val key: Any,
    val origin: () -> SharedElementTarget?,
    val home: (Any) -> SharedElementTarget? = { origin() },
) {

    /**
     * 目标界面当前展示的元素身份，由目标界面写回（见 [LocalSharedElementTransition]）。
     *
     * null 表示目标界面还没表态，退场时按 [key] 解析落点。
     */
    var focusedKey: Any? by mutableStateOf(null)

    /** 入场起点；null 表示这一层拿不到起点，只能当普通转场 */
    fun originTarget(): SharedElementTarget? = origin()

    /** 退场落点；null 表示落点已经不在（例如列表换了数据），退回普通飞出动画 */
    fun homeTarget(): SharedElementTarget? = home(focusedKey ?: key)
}

/**
 * 当前这一层所属的共享元素转场；这一层不是以共享元素入场的（或已经稳定）时为 null。
 *
 * 目标界面用它回报「我现在展示的是哪个元素」，翻页、切换内容时写回
 * [SharedElementTransition.focusedKey]，退场落点就会跟着走。
 */
val LocalSharedElementTransition = compositionLocalOf<SharedElementTransition?> { null }

/**
 * 「哪一层带了哪种转场」的登记表。
 *
 * 转场是按**次**声明的（点这一格和点那一格落点不同），而 `NavEntry` 是静态的，
 * 所以只能按栈深登记：入栈时写入第 `size + 1` 层，出栈时把更深的记录丢掉。
 *
 * 刻意不用 `mutableStateOf`：写入时机总与返回栈变化重合，栈一变就会重组，
 * 不需要额外的通知。
 */
internal object NavTransitions {

    private val byDepth = HashMap<Int, SharedElementTransition>()

    /** 登记第 [depth] 层的转场；`null` 表示这一层走普通转场（同时抹掉同深度的旧记录） */
    fun put(depth: Int, transition: SharedElementTransition?) {
        if (transition == null) byDepth.remove(depth) else byDepth[depth] = transition
    }

    /** 读第 [depth] 层的转场 */
    fun at(depth: Int): SharedElementTransition? = byDepth[depth]

    /** 栈变浅到 [depth] 之后，丢掉更深层的记录 */
    fun trimTo(depth: Int) {
        if (byDepth.isEmpty()) return
        byDepth.keys.filter { it > depth }.forEach(byDepth::remove)
    }
}

/**
 * 入栈。
 *
 * 带 [transition] 时用共享元素转场：新界面从 [SharedElementTransition.origin]
 * 那块矩形长到整屏，退场时缩回落点。**不带**（或起点解析不到）时自动降级为
 * 默认的「右滑入 + 旧界面向左让出 1/3」。
 *
 * ```kotlin
 * // 普通入栈
 * backStack.push(ScreenNavKey.About)
 *
 * // 共享元素入栈：从这一格长成整屏
 * backStack.push(
 *     ScreenNavKey.FullScreenMedia(uris, index),
 *     SharedElementTransition(
 *         key = uri,
 *         origin = { grid.targetOf(uri) },
 *         home = { element -> grid.targetOf(element.toString()) },
 *     ),
 * )
 * ```
 */
fun <T : NavKey> NavBackStack<T>.push(route: T, transition: SharedElementTransition? = null) {
    NavTransitions.put(size + 1, transition)
    add(route)
}

/**
 * 这一层静态声明的共享元素转场（[NavTransitionKeys.SHARED_ELEMENT]）。
 */
internal fun NavEntry<*>.declaredSharedElement(): SharedElementTransition? =
    metadata[NavTransitionKeys.SHARED_ELEMENT] as? SharedElementTransition
