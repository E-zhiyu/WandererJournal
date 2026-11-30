package com.wanderer.journal.ui.pages.main

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

/**
 * 应用内的所有页面路由。
 *
 * Navigation 3 用「路由对象」本身作为返回栈的元素（不再有字符串路由），
 * 因此这里直接继承 [NavKey]，并保持 `@Serializable`：
 * `rememberNavBackStack` 要把整个返回栈写进 SavedState，进程被回收后可以原样恢复。
 *
 * 注意：所有成员都必须显式声明 `: ScreenRoutes`，
 * 否则它们只是 `ScreenRoutes` 的嵌套类、并不是它的子类型，无法放进返回栈。
 */
@Serializable
sealed interface ScreenRoutes : NavKey {
    // 主界面三个子界面
    @Serializable data object MainTabs : ScreenRoutes

    // 关于软件
    @Serializable
    data object About : ScreenRoutes

    // 疑难解答
    @Serializable
    data object Troubleshooting : ScreenRoutes

    // 权限设置界面
    @Serializable
    data object PermissionSettings: ScreenRoutes

    // 分享设置界面
    @Serializable
    data object ShareSettings: ScreenRoutes

    // 日记提醒设置界面
    @Serializable
    data object DiaryAlarmSettings: ScreenRoutes

    // 数据管理界面
    @Serializable
    data object DataManage: ScreenRoutes

    // 媒体列表界面
    @Serializable
    data object MediaList: ScreenRoutes

    // 全屏大图界面
    @Serializable
    data class FullScreenMedia(val uris: List<String>, val initialPos: Int = 0) : ScreenRoutes

    // 媒体详情界面
    @Serializable
    data class MediaInfo(val uri: String) : ScreenRoutes
}
