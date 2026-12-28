package com.wanderer.journal.ui.navigation

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavKey

/**
 * 所有栈修改都经过这里。每次修改后换一个栈顶标识，即使同一路由在同一深度重新入栈，
 * 旧手势、退出动画或验证回调也不能操作新页面。
 */
internal class AppNavigator(private val stack: NavBackStack<NavKey>) {
    // 与当前导航栈同寿命。恢复栈时没有旧布局，已有条目按普通页面处理。
    private val transitions = MutableList<SharedElementTransition?>(stack.size) { null }

    class Top(
        val route: NavKey,
        val depth: Int,
        val transition: SharedElementTransition? = null,
        val pushed: Boolean = false,
    ) {
        val canHandleBack get() = depth > 1 && route !is ScreenNavKey.Auth
    }

    var top by mutableStateOf(Top(stack.last(), stack.size))
        private set

    fun push(route: ScreenNavKey, transition: SharedElementTransition? = null) {
        // 验证期间屏蔽下层页面延迟到达的跳转，通知请求由 AppNavHost 延后消费。
        if (stack.last() is ScreenNavKey.Auth) return
        stack.add(route)
        transitions.add(transition)
        top = Top(route, stack.size, transition, pushed = true)
    }

    fun pop(expected: Top, explicitExit: Boolean = false): Boolean {
        if (expected !== top || stack.size != expected.depth || stack.last() !== expected.route) {
            return false
        }
        if (stack.size <= 1 || (!explicitExit && !expected.canHandleBack)) return false
        stack.removeAt(stack.lastIndex)
        transitions.removeAt(transitions.lastIndex)
        top = Top(stack.last(), stack.size, transitions.last())
        return true
    }
}
