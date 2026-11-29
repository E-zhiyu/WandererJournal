package com.wanderer.journal.helpers.appearance

import android.app.Activity
import android.app.Application
import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.ViewGroup
import android.view.animation.DecelerateInterpolator
import android.widget.ImageView
import androidx.appcompat.app.AppCompatDelegate
import com.google.android.material.color.DynamicColors
import com.google.android.material.color.DynamicColorsOptions
import com.wanderer.journal.R
import com.wanderer.journal.WandererJournal
import com.wanderer.journal.auxiliary.enums.settings.ThemeMode
import androidx.core.graphics.createBitmap

/**
 * 主题相关工具：夜间模式、动态配色，以及切换设置项时的过渡动效
 *
 * Compose 界面的配色由 [com.wanderer.journal.ui.theme.MaterialAppTheme] 直接订阅 DataStore 自动重组，
 * 所以这里只负责两件事：
 * 1. 同步 XML/AppCompat 界面（AuthActivity、ReadActivity 等）的夜间模式与动态配色；
 * 2. 切换设置项时播放一次「旧界面截图淡出」的过渡。
 *
 * 过渡思路：先把当前界面截成一张图盖在窗口最上层，再真正切换主题，
 * 新主题绘制好之后让这张截图慢慢淡出，视觉上就是新旧界面自然溶解。
 */
object ThemeHelper {

    /** 遮罩淡出时长（毫秒） */
    private const val FADE_OUT_DURATION_MS = 500L

    /** 切换后等待的帧数，保证新主题已完成一次绘制再开始淡出 */
    private const val FRAMES_BEFORE_FADE_OUT = 2

    /** 遮罩 View 的标记，用于清理上一次残留的遮罩 */
    private const val OVERLAY_TAG = "theme_transition_overlay"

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
     * @param activity     当前显示的活动界面，为空时直接生效、不播放动画
     * @param themeMode    [ThemeMode] 的枚举序数
     * @param applySetting 真正写入设置项的动作（DataStore），在截图完成、遮罩就位后才执行，
     *                     保证截到的是切换前的界面
     */
    fun switchNightModeWithAnimation(
        activity: Activity?,
        themeMode: Int,
        applySetting: () -> Unit = {},
    ) {
        WandererJournal.lockLifecycleObserver(true)
        runSnapshotTransition(activity) {
            applyTheme(themeMode)
            applySetting()
        }
    }

    /**
     * 开关动态配色并播放过渡动效
     *
     * @param activity     当前显示的活动界面，为空时直接生效、不播放动画
     * @param isOpened     是否启用动态配色
     * @param applySetting 真正写入设置项的动作（DataStore），在截图完成、遮罩就位后才执行
     */
    fun switchDynamicColorWithAnimation(
        activity: Activity?,
        isOpened: Boolean,
        applySetting: () -> Unit = {},
    ) {
        WandererJournal.lockLifecycleObserver(true)
        runSnapshotTransition(activity) {
            activity?.let { applyDynamicColor(it, isOpened) }
            applySetting()
        }
    }

    /**
     * 「旧界面截图淡出」的过渡
     *
     * 1. 截取当前窗口画面；
     * 2. 把截图以 [ImageView] 的形式铺满窗口最上层（此时用户看到的仍是旧界面，毫无感知）；
     * 3. 执行 [action] 真正切换主题；
     * 4. 等新主题绘制完成后，让截图慢慢淡出并移除。
     *
     * @param activity 当前显示的活动界面
     * @param action   需要被遮罩掩盖的切换动作
     */
    private fun runSnapshotTransition(activity: Activity?, action: () -> Unit) {
        val root = activity?.window?.decorView as? ViewGroup
        if (activity == null || root == null || activity.isFinishing) {
            action()
            return
        }

        // 连续切换时先清掉上一次的遮罩，避免把它一起截进新截图
        root.removeTransitionOverlays()

        captureSnapshot(activity, root) { bitmap ->
            if (bitmap == null || activity.isFinishing || activity.isDestroyed) {
                bitmap?.recycle()
                action()
                return@captureSnapshot
            }

            val overlay = ImageView(activity).apply {
                setImageBitmap(bitmap)
                scaleType = ImageView.ScaleType.FIT_XY
                isClickable = true // 淡出期间吞掉触摸，避免误触到下面的界面
                isFocusable = false
                importantForAccessibility = View.IMPORTANT_FOR_ACCESSIBILITY_NO
                contentDescription = null
                tag = OVERLAY_TAG
            }
            root.addView(
                overlay,
                ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
            )

            // 截图与旧界面完全一致，遮罩就位后立刻切换，用户不会看到颜色突变
            action()

            // 等新主题绘制完成（若干帧）再淡出，否则会先露出一下旧色值
            overlay.postAfterFrames(FRAMES_BEFORE_FADE_OUT) {
                startFadeOut(root, overlay)
            }
        }
    }

    /**
     * 淡出遮罩并在结束后移除
     */
    private fun startFadeOut(root: ViewGroup, overlay: ImageView) {
        if (overlay.parent !== root) {
            recycleOverlay(overlay)
            return
        }
        overlay.animate()
            .alpha(0f)
            .setDuration(FADE_OUT_DURATION_MS)
            .setInterpolator(DecelerateInterpolator())
            .withEndAction {
                root.removeView(overlay)
                recycleOverlay(overlay)
            }
            .start()
    }

    /**
     * 释放遮罩占用的位图
     */
    private fun recycleOverlay(overlay: ImageView) {
        val bitmap = (overlay.drawable as? BitmapDrawable)?.bitmap ?: return
        overlay.setImageDrawable(null)
        if (!bitmap.isRecycled) bitmap.recycle()
    }

    /**
     * 截取窗口当前画面
     *
     * 优先用 [PixelCopy] 从窗口 Surface 上直接拷贝（所见即所得，能正确带上阴影、模糊等硬件绘制内容）；
     * 失败时退化为把 View 树绘制到位图上。
     */
    private fun captureSnapshot(
        activity: Activity,
        root: ViewGroup,
        onCaptured: (Bitmap?) -> Unit,
    ) {
        val width = root.width
        val height = root.height
        if (width <= 0 || height <= 0) {
            onCaptured(null)
            return
        }

        val bitmap = try {
            createBitmap(width, height)
        } catch (_: Throwable) {
            onCaptured(null)
            return
        }

        try {
            PixelCopy.request(
                activity.window,
                bitmap,
                { result ->
                    if (result == PixelCopy.SUCCESS) {
                        onCaptured(bitmap)
                    } else {
                        bitmap.recycle()
                        onCaptured(drawSnapshot(root))
                    }
                },
                Handler(Looper.getMainLooper())
            )
        } catch (_: Throwable) {
            bitmap.recycle()
            onCaptured(drawSnapshot(root))
        }
    }

    /**
     * 把 View 树绘制到位图上（[PixelCopy] 不可用时的兜底方案）
     */
    private fun drawSnapshot(root: ViewGroup): Bitmap? = try {
        createBitmap(root.width, root.height).also { bitmap ->
            root.draw(Canvas(bitmap))
        }
    } catch (_: Throwable) {
        null
    }

    /**
     * 移除窗口上残留的过渡遮罩
     */
    private fun ViewGroup.removeTransitionOverlays() {
        for (index in childCount - 1 downTo 0) {
            if (getChildAt(index).tag == OVERLAY_TAG) {
                removeViewAt(index)
            }
        }
    }

    /**
     * 等待 [frames] 帧后执行 [action]（用于等待新主题完成绘制）
     */
    private fun View.postAfterFrames(frames: Int, action: () -> Unit) {
        if (frames <= 0) {
            action()
            return
        }
        postOnAnimation { postAfterFrames(frames - 1, action) }
    }

    /**
     * 按枚举序数取 [ThemeMode]，越界时回退到跟随系统
     */
    private fun themeModeOf(themeMode: Int): ThemeMode =
        ThemeMode.entries.getOrElse(themeMode) { ThemeMode.FOLLOW_SYSTEM }
}
