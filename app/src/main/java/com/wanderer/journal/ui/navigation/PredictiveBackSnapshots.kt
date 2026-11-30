package com.wanderer.journal.ui.navigation

import android.graphics.Bitmap
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.Window
import androidx.annotation.RequiresApi
import androidx.compose.runtime.mutableStateMapOf
import androidx.core.graphics.createBitmap
import androidx.core.graphics.scale

/**
 * 预测性返回动画所需的「上一级界面」快照缓存。
 *
 * Navigation Compose 同一时刻只会组合当前目的地，返回手势开始时上一级界面并不在屏幕上，
 * 因此与系统自身的预测性返回动画一样，用一张快照作为背景。
 *
 * 快照在离开某个目的地时抓取，并以目的地（[androidx.navigation.NavBackStackEntry]）的 id 为键，
 * 这样「当前界面」永远可以取到它下面那一层界面的快照。
 *
 * 内部使用 Compose 的快照状态，快照在异步抓取完成后写入会触发重组，
 * 从而让容器及时启用动画能力。
 */
// TODO:上一级界面可以添加淡淡的黑色遮罩，透明度随着返回进度增加
// TODO:返回手势方向未知（如经典系统导航栏时）的时候应该默认向右飞出，当前是默认向左飞出
internal object PredictiveBackSnapshots {

    /** 最多缓存多少张快照，正常同时只会用到 1~2 张 */
    private const val MAX_SIZE = 3

    /**
     * 快照相对屏幕的缩放比例。
     *
     * 快照会被铺满屏幕显示，比例过低会明显发虚（返回动画结束后切回真实界面时能看出清晰度跳变），
     * 0.7 在清晰度与内存占用之间比较平衡：1440x3168 的屏幕约 9MB/张。
     */
    private const val DOWNSCALE = 0.7f

    private val snapshots = mutableStateMapOf<String, Bitmap>()

    fun get(entryId: String): Bitmap? = snapshots[entryId]

    fun contains(entryId: String): Boolean = snapshots.containsKey(entryId)

    fun put(entryId: String, bitmap: Bitmap) {
        snapshots[entryId] = bitmap
        // 超出上限时丢弃最早写入的一张（返回栈本身也会做一次 retain 清理）
        while (snapshots.size > MAX_SIZE) {
            val oldest = snapshots.keys.firstOrNull() ?: return
            snapshots.remove(oldest)
        }
    }

    /** 只保留仍存在于返回栈中的目的地快照 */
    fun retain(entryIds: Set<String>) {
        snapshots.keys.retainAll(entryIds)
    }

    /**
     * 抓取窗口当前画面的快照。
     *
     * 调用时机是导航发生的瞬间：此时新界面还没有组合、绘制，窗口缓冲里仍是即将离开的那一层界面。
     */
    @RequiresApi(Build.VERSION_CODES.TIRAMISU)
    fun capture(window: Window, onCaptured: (Bitmap) -> Unit) {
        val decor = window.decorView
        val width = decor.width
        val height = decor.height
        if (width <= 0 || height <= 0) return

        val full = createBitmap(width, height)
        PixelCopy.request(
            window,
            Rect(0, 0, width, height),
            full,
            { result: Int ->
                if (result == PixelCopy.SUCCESS) {
                    val scaled = full.scale(
                        (width * DOWNSCALE).toInt().coerceAtLeast(1),
                        (height * DOWNSCALE).toInt().coerceAtLeast(1)
                    )
                    if (scaled !== full) full.recycle()
                    onCaptured(scaled)
                } else {
                    full.recycle()
                }
            },
            Handler(Looper.getMainLooper())
        )
    }
}
