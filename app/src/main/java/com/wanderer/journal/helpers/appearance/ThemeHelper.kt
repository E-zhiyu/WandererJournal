package com.wanderer.journal.helpers.appearance

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Color
import android.view.View
import android.view.ViewGroup
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import com.wanderer.journal.R
import com.wanderer.journal.WandererJournal
import com.wanderer.journal.auxiliary.enums.settings.ThemeMode

/**
 * 主题相关工具：夜间模式、动态配色，以及切换设置项时的过渡动效
 *
 * Compose 界面的配色由 [com.wanderer.journal.ui.theme.MaterialAppTheme] 直接订阅 DataStore 自动重组，
 * 所以这里只负责两件事：
 * 1. 同步 XML/AppCompat 界面（AuthActivity、ReadActivity 等）的夜间模式与动态配色；
 * 2. 切换设置项时播放一次淡入淡出过渡。
 */
object ThemeHelper {

    /** 过渡动效时长（毫秒） */
    private const val TRANSITION_DURATION_MS = 500L

    /**
     * 应用夜间模式
     *
     * 只对 AppCompat 界面生效（AppCompatDelegate 会把夜间模式应用到 Activity 的 Configuration 上）；
     * Compose 界面由 MaterialAppTheme 根据 DataStore 中的设置直接计算，不依赖这里。
     *
     * @param themeMode [ThemeMode] 的枚举序数
     */
    fun applyTheme(themeMode: Int) {
        AppCompatDelegate.setDefaultNightMode(themeModeOf(themeMode).code)
    }

    /**
     * 应用动态配色
     *
     * 通过给后续创建的 Activity 套用主题覆盖层来实现，已创建的 Activity 不会被重建
     * （Compose 界面会因订阅了 DataStore 而自动换色，无需重建）。
     *
     * @param context  上下文
     * @param isOpened 是否启用动态配色
     */
    fun applyDynamicColor(context: Context, isOpened: Boolean) {
        val application = context.applicationContext as? Application ?: return
        val options = DynamicColorsOptions.Builder()
            .setThemeOverlay(
                if (isOpened) {
                    R.style.Theme_WandererJournal_Dynamic
                } else {
                    R.style.Theme_WandererJournal_Static
                }
            )
            .build()
        DynamicColors.applyToActivitiesIfAvailable(application, options)
    }

    /**
     * 切换主题模式并播放过渡动效
     *
     * @param activity  当前显示的活动界面，为空时跳过动画直接生效
     * @param themeMode [ThemeMode] 的枚举序数
     */
    fun switchNightModeWithAnimation(activity: Activity?, themeMode: Int) {
        WandererJournal.lockLifecycleObserver(true)
        runTransition(activity) { applyTheme(themeMode) }
    }

    /**
     * 开关动态配色并播放过渡动效
     *
     * @param activity 当前显示的活动界面，为空时跳过动画直接生效
     * @param isOpened 是否启用动态配色
     */
    fun switchDynamicColorWithAnimation(activity: Activity?, isOpened: Boolean) {
        if (activity == null) return
        WandererJournal.lockLifecycleObserver(true)
        runTransition(activity) { applyDynamicColor(activity, isOpened) }
    }

    /**
     * 在窗口最上层盖一层黑色遮罩并淡入淡出，在完全被遮住的瞬间执行 [action]
     *
     * @param activity 当前显示的活动界面
     * @param action   需要在这个“看不见”的瞬间执行的切换动作
     */
    private fun runTransition(activity: Activity?, action: () -> Unit) {
        val rootView = activity?.window?.decorView?.rootView as? ViewGroup
        if (activity == null || rootView == null) {
            action()
            return
        }

        val overlay = View(activity).apply {
            layoutParams = ViewGroup.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.MATCH_PARENT
            )
            setBackgroundColor(Color.BLACK)
            alpha = 0f
        }
        rootView.addView(overlay)

        overlay.animate()
            .alpha(1f)
            .setDuration(TRANSITION_DURATION_MS)
            .withEndAction {
                // 切换动作放在遮罩完全盖住的时刻执行，避免用户看到颜色突变
                action()

                overlay.animate()
                    .alpha(0f)
                    .setDuration(TRANSITION_DURATION_MS)
                    .withEndAction { rootView.removeView(overlay) }
                    .start()
            }
            .start()
    }

    /**
     * 按枚举序数取 [ThemeMode]，越界时回退到跟随系统
     */
    private fun themeModeOf(themeMode: Int): ThemeMode =
        ThemeMode.entries.getOrElse(themeMode) { ThemeMode.FOLLOW_SYSTEM }
}
