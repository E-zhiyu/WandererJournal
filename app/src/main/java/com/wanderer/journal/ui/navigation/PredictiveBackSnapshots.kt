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
 * NavDisplay 同一时刻只绘制返回栈最上面那一层，返回手势开始时上一级界面并不在屏幕上，
 * 因此与系统自身的预测性返回动画一样，用一张快照作为背景。
 *
 * 快照在**离开某个界面（前进导航）**的瞬间抓取，并以该界面（Navigation 3 的路由对象，
 * 即 `NavKey`）为键，这样「当前界面」永远可以取到它下面那一层界面的快照：
 * 返回栈里倒数第二个元素就是它。
 *
 * 内部使用 Compose 的快照状态：快照是异步抓取的，写入后会触发重组，
 * 让动画容器及时获得动画能力。
 */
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

    private val snapshots = mutableStateMapOf<Any, Bitmap>()

    fun get(key: Any): Bitmap? = snapshots[key]

    fun contains(key: Any): Boolean = snapshots.containsKey(key)

    fun put(key: Any, bitmap: Bitmap) {
        snapshots[key] = bitmap
        // 超出上限时丢弃最早写入的一张（返回栈本身也会做一次 retain 清理）
        while (snapshots.size > MAX_SIZE) {
            val oldest = snapshots.keys.firstOrNull() ?: return
            snapshots.remove(oldest)
        }
    }

    /** 只保留仍存在于返回栈中的界面快照 */
    fun retain(keys: Set<Any>) {
        snapshots.keys.retainAll(keys)
    }

    /**
     * 丢弃全部快照。
     *
     * 屏幕尺寸变了（旋转、分屏、折叠屏展开）之后，旧快照的宽高比和当前窗口对不上，
     * 铺满屏幕显示会被拉伸，所以整份丢掉，宁可少一次返回动画也不要一张变形的背景。
     * 这里只清引用、不 recycle：上一帧可能还在用这张图绘制。
     */
    fun clear() {
        snapshots.clear()
    }

    /**
     * 抓取窗口当前画面的快照。
     *
     * 调用时机是前进导航的瞬间：此时新界面还没有组合、绘制，窗口缓冲里仍是即将离开的那一层界面，
     * 因此这张图正好是「当前界面下面那一层」应有的样子。
     */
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
