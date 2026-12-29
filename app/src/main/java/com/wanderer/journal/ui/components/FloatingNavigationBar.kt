package com.wanderer.journal.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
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
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanderer.journal.ui.pages.main.MainDestination
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur

private val BarInset = 4.dp
private val MaxBarShift = 6.dp

/** 按住底栏时预览手指位置，松手后提交翻页。平时指示器跟随 Pager。 */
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

    val motion = remember(pagerState, direction) {
        FloatingBarMotion(
            scope = scope,
            direction = direction,
            pagePosition = { pagerState.currentPage + pagerState.currentPageOffsetFraction },
            animateToPage = { pagerState.animateScrollToPage(it) },
        )
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .windowInsetsPadding(safeInsets)
            .padding(start = 8.dp, end = 8.dp, bottom = 12.dp),
        contentAlignment = Alignment.BottomCenter,
    ) {
        Surface(
            // 手势坐标系固定在原处，避免底栏自身的移动反过来干扰触点。
            modifier = Modifier
                .floatingBarGestures(motion)
                .graphicsLayer { translationX = motion.translationX },
            shape = CircleShape,
            color = Color.Transparent,
            shadowElevation = 6.dp,
            border = BorderStroke(Dp.Hairline, colors.outlineVariant.copy(alpha = 0.5f)),
        ) {
            Row(
                modifier = Modifier
                    .hazeBlur(input = HazeInput.Sources(hazeState), style = blurStyle)
                    .padding(BarInset)
                    .width(76.dp * tabs.size)
                    .selectableGroup()
                    .drawBehind {
                        val tabWidth = size.width / tabs.size
                        drawRoundRect(
                            color = colors.primary.copy(alpha = 0.15f),
                            topLeft = Offset(motion.indicatorOffset * tabWidth, 0f),
                            size = Size(tabWidth, size.height),
                            cornerRadius = CornerRadius(size.height / 2f),
                        )
                    },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val highlighted = motion.previewTab ?: pagerState.currentPage
                tabs.forEachIndexed { index, tab ->
                    val tint = if (index == highlighted) colors.primary else colors.onSurface
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 56.dp)
                            .clip(CircleShape)
                            .selectable(
                                selected = index == pagerState.currentPage,
                                role = Role.Tab,
                                interactionSource = null,
                                indication = null,
                                onClick = { motion.selectPage(index) },
                            )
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

private fun Modifier.floatingBarGestures(motion: FloatingBarMotion) = pointerInput(motion) {
    val inset = BarInset.roundToPx()
    val maxShift = MaxBarShift.toPx()
    awaitEachGesture {
        // 先于子项接管触摸，让 selectable 只处理键盘和无障碍点击。
        val down = awaitFirstDown(pass = PointerEventPass.Initial)
        down.consume()
        val width = (size.width - 2 * inset).coerceAtLeast(1)
        motion.press(down.position.x - inset, width, maxShift)
        var commit = false
        try {
            while (true) {
                val event = awaitPointerEvent(PointerEventPass.Initial)
                if (event.changes.size != 1) {
                    // 第二根手指可能落在另一个标签上，不能让该标签再单独响应点击。
                    event.changes.forEach { it.consume() }
                    break
                }
                val change = event.changes.first()
                if (change.id != down.id || change.isConsumed) break
                change.consume()
                motion.move(change.position.x - inset)
                if (!change.pressed) {
                    val slop = viewConfiguration.touchSlop
                    commit = change.position.y in -slop..(size.height + slop)
                    break
                }
            }
        } finally {
            // 系统取消、多指中断或纵向拖离后松手均不切页。
            motion.finish(commit)
        }
    }
}
