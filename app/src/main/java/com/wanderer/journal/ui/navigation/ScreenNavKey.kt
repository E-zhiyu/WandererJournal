package com.wanderer.journal.ui.navigation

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
sealed interface ScreenNavKey : NavKey {
    // 主界面三个子界面
    @Serializable data object MainTabs : ScreenNavKey

    // 关于软件
    @Serializable
    data object About : ScreenNavKey

    // 疑难解答
    @Serializable
    data object Troubleshooting : ScreenNavKey

    // 权限设置界面
    @Serializable
    data object PermissionSettings: ScreenNavKey

    // 分享设置界面
    @Serializable
    data object ShareSettings: ScreenNavKey

    // 日记提醒设置界面
    @Serializable
    data object DiaryAlarmSettings: ScreenNavKey

    // 数据管理界面
    @Serializable
    data object DataManage: ScreenNavKey

    // 媒体列表界面
    @Serializable
    data object MediaList: ScreenNavKey

    // 全屏大图界面
    @Serializable
    data class FullScreenMedia(val uris: List<String>, val initialPos: Int = 0) : ScreenNavKey

    // 媒体详情界面
    @Serializable
    data class MediaInfo(val uri: String) : ScreenNavKey

    // 身份验证界面
    @Serializable
    data object Auth: ScreenNavKey
}
