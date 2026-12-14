package com.wanderer.journal.ui.components

import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.exclude
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp

/**
 * 「沉浸式导航栏」底部弹窗的内容窗口内边距。
 *
 * `ModalBottomSheet` 默认使用 `BottomSheetDefaults.modalWindowInsets`，会在内容底部垫出
 * 系统导航栏的高度，弹窗底部因此多出一条固定的空白，导航栏看起来是贴在弹窗外面。
 * 这里只保留顶部安全区、去掉底部：弹窗表面一直铺到屏幕底边，导航栏悬浮在弹窗内容之上。
 *
 * 底部空出来的高度由内容自己承担，见 [immersiveSheetBottomInset]。
 */
@Composable
fun immersiveSheetContentWindowInsets(): WindowInsets =
    WindowInsets.safeDrawing.only(WindowInsetsSides.Top)

/**
 * 沉浸式底部弹窗里，可滚动内容需要额外让出的底部高度。
 *
 * 取系统导航栏高度，并排除已被键盘覆盖的部分：键盘弹出时键盘位移本身已经盖住导航栏区域，
 * 底部避让交给 `imePadding()`，这里再补一份就会出现双份空白。
 *
 * 用法是把它加进可滚动组件的内边距（`verticalScroll` 之后的 `padding(bottom = ...)`），
 * 这样内容既能滚到导航栏上方，又能在滚动途中从导航栏下方穿过，形成导航栏悬浮在内容上的效果。
 */
@Composable
fun immersiveSheetBottomInset(): Dp {
    val density = LocalDensity.current
    return with(density) {
        WindowInsets.navigationBars.exclude(WindowInsets.ime).getBottom(density).toDp()
    }
}
