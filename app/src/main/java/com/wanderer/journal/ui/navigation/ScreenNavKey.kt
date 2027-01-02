package com.wanderer.journal.ui.navigation

import androidx.navigation3.runtime.NavKey
import com.wanderer.journal.data.backup.LocalDateMillisSerializer
import kotlinx.serialization.Serializable
import java.time.LocalDate

/** 从媒体进入阅读页时，需要定位的段落及其在列表中的可见性。 */
@Serializable
data class ParagraphTarget(val id: Long, val hidden: Boolean)

/**
 * 应用内的所有页面路由。
 *
 * Navigation 3 用「路由对象」本身作为返回栈的元素（不再有字符串路由），
 */
@Serializable
sealed interface ScreenNavKey : NavKey {
    // 主界面三个子界面
    @Serializable
    data object MainTabs : ScreenNavKey

    // 关于软件
    @Serializable
    data object About : ScreenNavKey

    // 疑难解答
    @Serializable
    data object Troubleshooting : ScreenNavKey

    // 权限设置界面
    @Serializable
    data object PermissionSettings : ScreenNavKey

    // 分享设置界面
    @Serializable
    data object ShareSettings : ScreenNavKey

    // 日记提醒设置界面
    @Serializable
    data object DiaryAlarmSettings : ScreenNavKey

    // 数据管理界面
    @Serializable
    data object DataManage : ScreenNavKey

    // 媒体列表界面
    @Serializable
    data object MediaList : ScreenNavKey

    // 全屏大图界面
    @Serializable
    data class FullScreenMedia(val uris: List<String>, val initialPos: Int = 0) : ScreenNavKey

    // 媒体详情界面
    @Serializable
    data class MediaInfo(val uri: String) : ScreenNavKey

    // 身份验证界面
    @Serializable
    data object Auth : ScreenNavKey

    // 读日记
    @Serializable
    data class Read(
        @Serializable(with = LocalDateMillisSerializer::class)
        val date: LocalDate = LocalDate.now(),
        val target: ParagraphTarget? = null,
    ) : ScreenNavKey

    // 写日记
    @Serializable
    data class Write(
        @Serializable(with = LocalDateMillisSerializer::class)
        val date: LocalDate = LocalDate.now()
    ) : ScreenNavKey

    // 数据统计
    @Serializable
    data object Statistics : ScreenNavKey

    // 角色列表
    @Serializable
    data object RoleList : ScreenNavKey

    // 角色输入
    @Serializable
    data class RoleInput(val roleId: Long? = null) : ScreenNavKey

    // 人生笔记列表
    @Serializable
    data object LifeNoteList : ScreenNavKey

    // 人生笔记输入
    @Serializable
    data class LifeNoteInput(val lifeNoteId: Long? = null) : ScreenNavKey

    // 情绪标签列表
    @Serializable
    data object EmotionTagList : ScreenNavKey

    // 情绪标签输入
    @Serializable
    data class EmotionTagInput(val emotionId: Long? = null) : ScreenNavKey
}
