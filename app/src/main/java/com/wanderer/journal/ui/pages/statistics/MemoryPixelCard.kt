package com.wanderer.journal.ui.pages.statistics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ElevatedCard
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.data.save.db.entities.composite.DiaryLengthUnionModel
import com.wanderer.journal.data.save.db.services.JournalDay
import com.wanderer.journal.data.save.db.services.YearStatistics
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.roundToInt
import androidx.compose.ui.geometry.Size as CanvasSize
import androidx.compose.ui.text.TextStyle as ComposeTextStyle

/** 单个记忆像素格子的边长（包含四周 2dp 的间距） */
private val PixelCellSize = 18.dp

/** 记忆像素色块的边长 */
private val PixelCubeSize = 14.dp


/** 记忆像素顶部月份标签区域的高度 */
private val MonthHeaderHeight = 16.dp

/** 一周的天数，也是每列记忆像素的格子数 */
private const val WeekDayCount = 7

/** 记忆像素色块的圆角半径 */
private val PixelCornerRadius = 3.dp

/** 记忆像素色块的圆角 */
private val PixelCornerShape = RoundedCornerShape(PixelCornerRadius)

/** 记忆像素网格总高度：月份标签区域 + 7 行格子 */
private val MemoryPixelHeight = MonthHeaderHeight + PixelCellSize * 7

/** 记忆像素左侧固定显示的星期标签（与周一到周日逐行对应，null 表示留空） */
private val WeekdayLabelResources = listOf(
    null,
    R.string.common_weekday_tuesday,
    null,
    R.string.common_weekday_thursday,
    null,
    R.string.common_weekday_saturday,
    null,
)

/**
 * 记忆像素按周分列后的数据。
 *
 * @param days 该周周一到周日对应的像素数据，null 表示占位或该位置没有日期
 */
private data class MemoryPixelWeek(
    val days: List<DiaryLengthUnionModel?>,
)

private data class SelectedPixel(
    val model: DiaryLengthUnionModel,
    val anchorBounds: IntRect,
)

private data class PixelPalette(
    val words: List<Color>,
    val paragraphs: List<Color>,
    val moods: List<Color>
)

@Composable
internal fun MemoryCard(report: YearStatistics, list: LazyListState) {
    val actions = LocalStats.current
    var mode by rememberSaveable { mutableIntStateOf(0) }
    val title = stringResource(R.string.jstat_pixel)
    val colors = MaterialTheme.colorScheme
    val palette = PixelPalette(
        words = listOf(
            colorResource(R.color.contribution_empty),
            colorResource(R.color.contribution_level_1),
            colorResource(R.color.contribution_level_2),
            colorResource(R.color.contribution_level_3),
            colorResource(R.color.contribution_level_4),
        ),
        paragraphs = (0..4).map {
            androidx.compose.ui.graphics.lerp(
                colors.surfaceContainerHighest,
                colors.primary,
                it / 4f
            )
        },
        moods = moodColors() + listOf(colors.inverseSurface, colors.outline),
    )
    StatCard(title) {
        Choices(
            listOf(R.string.jstat_words, R.string.jstat_paragraph, R.string.jstat_emotions),
            mode
        ) { mode = it }
        key(report.year) { MemoryPixelSection(report, mode, list, palette) }
        Crossfade(mode, animationSpec = tween(200), label = "Pixel legend") { selected ->
            if (selected == 2) MoodLegend(palette.moods, true)
            else Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Caption(stringResource(R.string.common_label_less))
                (if (selected == 0) palette.words else palette.paragraphs).forEach {
                    Box(
                        Modifier
                            .size(PixelCubeSize)
                            .background(it, PixelCornerShape)
                    )
                }
                Caption(stringResource(R.string.common_label_more))
            }
        }
        if (report.days.isEmpty()) Caption(stringResource(R.string.jstat_no_year))
        else Caption(stringResource(R.string.stats_memory_pixel_guide_tip))
        TextButton(onClick = {
            actions.open(StatSheet(title, report.end.monthValue) { i ->
                val name = monthName(i + 1)
                val start = LocalDate.of(report.year, i + 1, 1)
                val last = minOf(report.end, start.withDayOfMonth(start.lengthOfMonth()))
                StatLink(name, days(report.months[i].days.size)) {
                    actions.open(StatSheet(name, last.dayOfMonth) { d ->
                        val date = start.plusDays(d.toLong())
                        val day = report.byDate[date]
                        StatLink(
                            date.label(),
                            pixelDetails(day, mode),
                            onClick = if (day == null) null else {
                                { actions.read(date) }
                            })
                    })
                }
            })
        }) { Text(stringResource(R.string.jstat_data)) }
    }
}

@Composable
private fun pixelDetails(day: JournalDay?, mode: Int): String {
    if (day == null) return stringResource(R.string.jstat_empty_day)
    if (mode == 0) return chars(day.length)
    if (mode == 1) return daySummary(day)
    if (day.labels.isEmpty()) return stringResource(R.string.jstat_untagged)
    return moodDetails(day.types) + "\n" + day.labels.take(3).joinToString(" · ") { it.name }
}

private fun pixelColor(
    report: YearStatistics,
    model: DiaryLengthUnionModel,
    mode: Int,
    palette: PixelPalette
): Color {
    val shades = if (mode == 0) palette.words else palette.paragraphs
    val day = report.byDate[model.diaryDate] ?: return shades.first()
    if (mode == 2) return palette.moods[day.mood]
    val relative =
        if (mode == 0) day.length / report.period.average!! else day.parts.size / report.period.meanParts!!
    return shades[when {
        relative < .5 -> 1
        relative < 1 -> 2
        relative < 1.5 -> 3
        else -> 4
    }]
}

@Composable
private fun MemoryPixelSection(
    report: YearStatistics,
    mode: Int,
    list: LazyListState,
    palette: PixelPalette,
) {
    val pixels = report.pixels
    val actions = LocalStats.current
    val active = LocalChartsActive.current
    val weeks = remember(pixels.days) {
        pixels.days.chunked(WeekDayCount).map { column ->
            MemoryPixelWeek(List(WeekDayCount) { index -> column.getOrNull(index) })
        }
    }

    // 当前展示的浮窗数据与浮窗可见状态。
    // 取消选中后 Popup 会保留到淡出动画结束，因此 displayedPixel 不在取消时立即清空。
    var displayedPixel by remember(report, mode, active) { mutableStateOf<SelectedPixel?>(null) }
    var popupVisible by remember(report, mode, active) { mutableStateOf(false) }
    val popupTransitionState = remember(mode, active) { MutableTransitionState(false) }
    popupTransitionState.targetState = popupVisible

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(MemoryPixelHeight),
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            // 左侧固定的星期标签
            WeekdayLabels()
            Spacer(Modifier.width(6.dp))

            BoxWithConstraints(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .padding(horizontal = 10.dp),
            ) {
                val focusCenter = PixelCellSize * (pixels.focusWeek + 0.5f)
                val initial = with(LocalDensity.current) {
                    (focusCenter - maxWidth / 2).roundToPx().coerceAtLeast(0)
                }
                val scrollState = rememberScrollState(initial = initial)
                LaunchedEffect(scrollState, list) {
                    snapshotFlow { scrollState.isScrollInProgress || list.isScrollInProgress }.collect {
                        if (it) {
                            popupVisible = false
                            displayedPixel = null
                        }
                    }
                }
                Box(
                    Modifier
                        .keepHorizontalDrag()
                        .horizontalScroll(scrollState)
                ) {
                    Crossfade(mode, animationSpec = tween(200), label = "Pixel colors") { current ->
                        MemoryPixelGrid(
                            weeks = weeks,
                            today = pixels.today,
                            colorFor = { model -> pixelColor(report, model, current, palette) },
                            onSelect = { model, anchorBounds ->
                                displayedPixel = SelectedPixel(model, anchorBounds)
                                popupVisible = true
                            },
                        )
                    }
                }
            }
        }

        // 浮窗淡入淡出：选中时淡入；取消选中后保留 Popup 直到淡出动画结束
        displayedPixel?.let { pixel ->
            if (popupVisible || !popupTransitionState.isIdle) {
                val density = LocalDensity.current
                val gapPx = with(density) { 5.dp.roundToPx() }
                val marginPx = with(density) { 8.dp.roundToPx() }
                val anchorBounds = pixel.anchorBounds
                Popup(
                    popupPositionProvider = remember(gapPx, marginPx, anchorBounds) {
                        MemoryPixelPopupPositionProvider(gapPx, marginPx, anchorBounds)
                    },
                    onDismissRequest = { popupVisible = false },
                    properties = PopupProperties(focusable = true),
                ) {
                    AnimatedVisibility(
                        visibleState = popupTransitionState,
                        enter = fadeIn(tween(140)) + scaleIn(tween(140), initialScale = .96f),
                        exit = fadeOut(tween(100)),
                    ) {
                        val date = pixel.model.diaryDate
                        val day = report.byDate[date]
                        ElevatedCard(
                            modifier = Modifier.widthIn(max = 290.dp),
                            shape = RoundedCornerShape(Radius.Large),
                        ) {
                            Column(
                                Modifier.padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(6.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(date.label(), style = MaterialTheme.typography.titleMedium)
                                Text(pixelDetails(day, mode))
                                if (day != null) {
                                    TextButton(onClick = {
                                        popupVisible = false
                                        actions.read(date)
                                    }) { Text(stringResource(R.string.jstat_day_open)) }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 左侧固定的星期标签列。
 */
@Composable
private fun WeekdayLabels(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier
            .padding(top = MonthHeaderHeight)
            .fillMaxHeight(),
        horizontalAlignment = Alignment.End,
    ) {
        WeekdayLabelResources.forEach { labelRes ->
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.Center,
            ) {
                if (labelRes != null) {
                    Text(
                        text = stringResource(labelRes),
                        color = MaterialTheme.colorScheme.outline,
                        fontSize = 11.sp,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

/**
 * 按周横向排列的记忆像素网格。
 *
 * 所有周列与月份标签都绘制在同一个 Canvas 上，只按点击位置换算被点击的是哪一天，
 * 不为一周或一个格子创建单独的组合节点，避免进入界面时大量子节点组合与测量造成的卡顿。
 *
 * @param weeks 按周排列的像素数据
 * @param today 今天之后的格子淡化显示且不可点击
 * @param colorFor 按选中模式决定日期颜色
 * @param onSelect 选中某个像素格子回调，参数为对应数据与格子在窗口中的矩形范围
 * @param modifier 布局修饰符，需要包含固定宽度以外的约束（横向滚动等）
 */
@Composable
private fun MemoryPixelGrid(
    weeks: List<MemoryPixelWeek>,
    today: LocalDate,
    colorFor: (DiaryLengthUnionModel) -> Color,
    onSelect: (DiaryLengthUnionModel, IntRect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val labelColor = MaterialTheme.colorScheme.outline
    val textMeasurer = rememberTextMeasurer()

    // 按每月 1 日定位标签，兼容元旦所在的不完整周。
    val monthLabels = remember(weeks, locale, textMeasurer, labelColor) {
        val style = ComposeTextStyle(color = labelColor, fontSize = 9.sp)
        weeks.mapIndexedNotNull { index, week ->
            val first = week.days.firstOrNull { it?.diaryDate?.dayOfMonth == 1 }
                ?: return@mapIndexedNotNull null
            index to textMeasurer.measure(
                text = first.diaryDate.month.getDisplayName(TextStyle.SHORT, locale),
                style = style,
                softWrap = false,
                maxLines = 1,
            )
        }
    }

    // 像素网格在窗口中的位置，点击时用于计算被点击格子的窗口矩形
    var gridOrigin by remember { mutableStateOf(Offset.Zero) }
    val currentOnSelect = rememberUpdatedState(onSelect)

    Canvas(
        modifier = modifier
            .width(PixelCellSize * weeks.size)
            .fillMaxHeight()
            .onGloballyPositioned { gridOrigin = it.positionInWindow() }
            .pointerInput(weeks, today) {
                detectTapGestures { offset ->
                    val columnWidth = PixelCellSize.toPx()
                    val headerHeight = MonthHeaderHeight.toPx()
                    val rowHeight = (size.height - headerHeight) / WeekDayCount
                    if (offset.y < headerHeight || rowHeight <= 0f) return@detectTapGestures

                    val column = (offset.x / columnWidth).toInt()
                    val row = ((offset.y - headerHeight) / rowHeight).toInt()
                    if (column !in weeks.indices || row !in 0 until WeekDayCount) {
                        return@detectTapGestures
                    }
                    val model = weeks[column].days.getOrNull(row) ?: return@detectTapGestures
                    if (model.diaryDate.isAfter(today)) return@detectTapGestures

                    val left = gridOrigin.x + column * columnWidth
                    val top = gridOrigin.y + headerHeight + row * rowHeight
                    currentOnSelect.value(
                        model,
                        IntRect(
                            left = left.roundToInt(),
                            top = top.roundToInt(),
                            right = (left + columnWidth).roundToInt(),
                            bottom = (top + rowHeight).roundToInt(),
                        ),
                    )
                }
            },
    ) {
        val columnWidth = PixelCellSize.toPx()
        val headerHeight = MonthHeaderHeight.toPx()
        val rowHeight = (size.height - headerHeight) / WeekDayCount
        val cubeSize = PixelCubeSize.toPx()
        val cubeOffsetX = (columnWidth - cubeSize) / 2f
        val cornerRadius = CornerRadius(PixelCornerRadius.toPx())

        // 月份标签
        monthLabels.forEach { [index, label] ->
            drawText(
                textLayoutResult = label,
                topLeft = Offset(
                    x = (index * columnWidth + (columnWidth - label.size.width) / 2f).coerceAtLeast(
                        0f
                    ),
                    y = (headerHeight - label.size.height) / 2f,
                ),
            )
        }

        // 周一到周日共 7 行像素色块
        weeks.forEachIndexed { column, week ->
            val left = column * columnWidth + cubeOffsetX
            week.days.forEachIndexed { row, model ->
                if (model != null) {
                    drawRoundRect(
                        color = colorFor(model),
                        alpha = if (model.diaryDate.isAfter(today)) 0.35f else 1f,
                        topLeft = Offset(
                            left,
                            headerHeight + row * rowHeight + (rowHeight - cubeSize) / 2f
                        ),
                        size = CanvasSize(cubeSize, cubeSize),
                        cornerRadius = cornerRadius,
                    )
                }
            }
        }
    }
}

private class MemoryPixelPopupPositionProvider(
    private val gapPx: Int,
    private val marginPx: Int,
    private val cellBounds: IntRect,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
        val x = (cellBounds.center.x - popupContentSize.width / 2).coerceIn(marginPx, maxX)

        val above = cellBounds.top - popupContentSize.height - gapPx
        val y = if (above >= marginPx) {
            above
        } else {
            val maxY = (windowSize.height - popupContentSize.height - marginPx)
                .coerceAtLeast(marginPx)
            (cellBounds.bottom + gapPx).coerceAtMost(maxY)
        }

        return IntOffset(x, y)
    }
}
