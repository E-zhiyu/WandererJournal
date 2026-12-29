package com.wanderer.journal.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ScaffoldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanderer.journal.ui.pages.main.MainDestination
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.launch

/** 以 Pager 为唯一选中状态。外层处理系统避让，只有胶囊内部采样页面背景。 */
@Composable
internal fun FloatingNavigationBar(pagerState: PagerState, hazeState: HazeState) {
    val tabs = MainDestination.entries
    val colors = MaterialTheme.colorScheme
    val blurStyle = rememberBlurStyle(
        backgroundColor = colors.surfaceContainer,
        colorEffects = listOf(HazeColorEffect.tint(colors.surfaceContainer.copy(alpha = 0.65f))),
    )
    val direction = LocalLayoutDirection.current
    val safeInsets = ScaffoldDefaults.contentWindowInsets
        .only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    val scope = rememberCoroutineScope()

    fun selectPage(index: Int) {
        // 手指在同一个标签内移动时，不重复启动翻页动画。
        if (pagerState.targetPage != index) {
            scope.launch { pagerState.animateScrollToPage(index) }
        }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(safeInsets)
            .padding(start = 8.dp, end = 8.dp, bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            shape = CircleShape,
            color = Color.Transparent,
            shadowElevation = 6.dp,
            border = BorderStroke(Dp.Hairline, colors.outlineVariant.copy(alpha = 0.5f)),
        ) {
            Row(
                modifier = Modifier
                    .hazeBlur(input = HazeInput.Sources(hazeState), style = blurStyle)
                    .padding(4.dp)
                    .width(76.dp * tabs.size)
                    .selectableGroup()
                    .pointerInput(pagerState, direction) {
                        detectHorizontalDragGestures { change, _ ->
                            selectPage(mainTabAt(change.position.x, size.width, direction))
                        }
                    }
                    .drawBehind {
                        // 在绘制阶段读取进度，手指拖动、点击翻页和返回起始页共用一条动画。
                        val page = pagerState.currentPage + pagerState.currentPageOffsetFraction
                        val tabWidth = size.width / tabs.size
                        drawRoundRect(
                            color = colors.primary.copy(alpha = 0.15f),
                            topLeft = Offset(mainTabOffset(page, direction) * tabWidth, 0f),
                            size = Size(tabWidth, size.height),
                            cornerRadius = CornerRadius(size.height / 2f),
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
                    val selected = index == pagerState.currentPage
                    val tint = if (selected) colors.primary else colors.onSurface
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(CircleShape)
                            .selectable(selected = selected, role = Role.Tab) { selectPage(index) }
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(1.dp, Alignment.CenterVertically),
                    ) {
                        Icon(painterResource(tab.iconRes), contentDescription = null, tint = tint)
                        Text(
                            text = stringResource(tab.titleRes),
                            color = tint,
                            style = MaterialTheme.typography.labelSmall,
                            lineHeight = 14.sp,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}

/** 返回指示器的物理位置，以单个标签的宽度为单位。 */
internal fun mainTabOffset(page: Float, direction: LayoutDirection): Float {
    val last = MainDestination.entries.lastIndex.toFloat()
    return (if (direction == LayoutDirection.Rtl) last - page else page).coerceIn(0f, last)
}

internal fun mainTabAt(x: Float, width: Int, direction: LayoutDirection): Int {
    val tabs = MainDestination.entries
    val index = (x * tabs.size / width.coerceAtLeast(1)).toInt().coerceIn(tabs.indices)
    return if (direction == LayoutDirection.Rtl) tabs.lastIndex - index else index
}
