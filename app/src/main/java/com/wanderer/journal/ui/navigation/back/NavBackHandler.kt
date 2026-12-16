package com.wanderer.journal.ui.navigation.back

import androidx.activity.compose.BackHandler
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf

/**
 * 当前界面是否位于导航返回栈的栈顶（最上层）。
 *
 * 由 [PredictiveBackHost] 的场景按层提供（见 PredictiveBackScene 的 EntryLayer），
 * 默认是 `true`，方便预览或单独使用界面时照常工作。
 */
val LocalIsTopNavScreen = compositionLocalOf { true }

/**
 * 只在所在界面位于栈顶时才生效的返回拦截。
 *
 * 预测性返回场景为了让手势能露出上一层，会把返回栈最后两层**同时**留在组合里。
 * 压在下面的界面仍然活着，它内部的 `BackHandler` 也仍然挂在 Activity 的返回分发器上；
 * 分发器按「注册顺序从新到旧」派发，下层界面注册得更早，当栈顶界面没有启用返回拦截时
 * 就会抢先消费返回事件（例如主界面的「先回到初始标签再退出」会先于二级界面的退出被触发）。
 *
 * 界面里的返回拦截请使用本函数替代 `BackHandler`：它会额外要求 [LocalIsTopNavScreen]，
 * 压在下面的层自动不生效，回到栈顶时又自动恢复。
 *
 * ```kotlin
 * NavBackHandler(enabled = writeModeIsModifying) {
 *     // 这里一定是栈顶界面自己的返回逻辑
 * }
 * ```
 *
 * 为什么不直接在场景层屏蔽下层界面的返回分发器：对话框（如 `ModalBottomSheet`、`Dialog`）
 * 会继承父组合的返回分发器 CompositionLocal，一旦遮蔽就会让对话框收不到自己窗口的返回手势。
 */
@Composable
fun NavBackHandler(enabled: Boolean = true, onBack: () -> Unit) {
    BackHandler(enabled = enabled && LocalIsTopNavScreen.current, onBack = onBack)
}
