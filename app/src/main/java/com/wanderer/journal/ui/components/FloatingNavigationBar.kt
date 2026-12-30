package com.wanderer.journal.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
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
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToUp
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanderer.journal.ui.pages.main.MainDestination
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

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
                    // 只隔离图标和文字，避免选中框的混合模式影响下层毛玻璃。
                    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
                    .drawWithContent { drawTabIndicator(motion.indicatorOffset, tabs.size, colors.primary) },
                verticalAlignment = Alignment.CenterVertically,
            ) {
                tabs.forEachIndexed { index, tab ->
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
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = null,
                            tint = colors.onSurface,
                        )
                        Text(
                            text = stringResource(tab.titleRes),
                            color = colors.onSurface,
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

private fun ContentDrawScope.drawTabIndicator(offset: Float, tabCount: Int, color: Color) {
    drawContent()
    val tabWidth = size.width / tabCount
    val origin = Offset(offset * tabWidth, 0f)
    val bounds = Size(tabWidth, size.height)
    val radius = CornerRadius(size.height / 2f)

    // 仅给胶囊内已有的图文像素着色，保留镂空和抗锯齿边缘，再用同一轮廓补上底色。
    drawRoundRect(color, origin, bounds, radius, blendMode = BlendMode.SrcAtop)
    drawRoundRect(color.copy(alpha = 0.15f), origin, bounds, radius, blendMode = BlendMode.DstOver)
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
                // 按下后持续跟踪同一根手指，松手时只用横坐标选页，不限制松手区域。
                commit = change.changedToUp()
                change.consume()
                motion.move(change.position.x - inset)
                if (commit) break
            }
        } finally {
            // 系统取消或多指中断时不切页。
            motion.finish(commit)
        }
    }
}

/** 独立于数据库和 ViewModel，可在交互式预览中点击底栏或横向翻页。 */
@Preview(name = "浅色", widthDp = 360, heightDp = 160)
@Preview(name = "深色", widthDp = 360, heightDp = 160, uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "窄屏大字", widthDp = 232, heightDp = 180, fontScale = 2f)
@Composable
private fun FloatingNavigationBarPreview() {
    FloatingNavigationBarSample(initialOffset = 0f)
}

@Preview(name = "选中框跨越两个图标", widthDp = 360, heightDp = 160)
@Composable
private fun FloatingNavigationBarOverlapPreview() {
    FloatingNavigationBarSample(initialOffset = 0.5f)
}

@Composable
private fun FloatingNavigationBarSample(initialOffset: Float) {
    MaterialAppTheme {
        val tabs = MainDestination.entries
        val pager = rememberPagerState(
            initialPage = MainDestination.HOME.ordinal,
            initialPageOffsetFraction = initialOffset,
        ) { tabs.size }
        val haze = rememberHazeState()
        val colors = MaterialTheme.colorScheme
        Box(Modifier.fillMaxSize().background(colors.surface), contentAlignment = Alignment.BottomCenter) {
            HorizontalPager(pager, Modifier.fillMaxSize().hazeSource(haze)) { index ->
                val background = when (tabs[index]) {
                    MainDestination.DIARY -> colors.primaryContainer
                    MainDestination.HOME -> colors.secondaryContainer
                    MainDestination.SETTINGS -> colors.tertiaryContainer
                }
                Box(
                    Modifier.fillMaxSize()
                        .padding(start = 16.dp, top = 12.dp, end = 16.dp, bottom = 48.dp)
                        .background(background, RoundedCornerShape(20.dp))
                        .padding(16.dp)
                ) {
                    Text(stringResource(tabs[index].titleRes), color = colors.onSurface)
                }
            }
            FloatingNavigationBar(pager, haze)
        }
    }
}
