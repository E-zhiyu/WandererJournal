package com.wanderer.journal.ui.navigation

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * 应用级待处理导航请求。
 *
 * 通知点击等从界面外部发起的跳转（如点击日记提醒通知进入写日记界面）无法直接操作
 * Compose 导航栈：由 [com.wanderer.journal.ui.pages.main.MainActivity] 在
 * onCreate/onNewIntent 中解析 Intent 后写入这里，[AppNavHost] 在导航树就绪后消费。
 */
object PendingNavigation {
    private val _key = MutableStateFlow<ScreenNavKey?>(null)

    /** 待处理的目标路由；为 null 表示没有待处理请求 */
    val key: StateFlow<ScreenNavKey?> = _key.asStateFlow()

    /**
     * 发起一次导航请求
     *
     * @param key 目标路由
     */
    fun request(key: ScreenNavKey) {
        _key.value = key
    }

    /**
     * 消费掉当前请求（导航完成后调用）
     */
    fun consume() {
        _key.value = null
    }
}
