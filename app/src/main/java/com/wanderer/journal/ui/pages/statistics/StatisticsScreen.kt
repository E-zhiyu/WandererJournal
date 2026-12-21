package com.wanderer.journal.ui.pages.statistics

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size as CanvasSize
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInWindow
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.TextStyle as ComposeTextStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.classes.Size
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphEmotionTagStatistics
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphStatistics
import com.wanderer.journal.auxiliary.enums.text.EmotionType
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.data.save.db.entities.composite.union.DiaryLengthUnionModel
import com.wanderer.journal.ui.components.BlurLargeTopAppBar
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.navigation.back.LocalScreenEntering
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.time.LocalDate
import java.time.format.TextStyle
import kotlin.math.roundToInt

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
    R.string.tuesday,
    null,
    R.string.thursday,
    null,
    R.string.saturday,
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

/** 记忆像素配色 */
private data class PixelColors(
    val empty: Color,
    val few: Color,
    val moderate: Color,
    val many: Color,
    val numerous: Color,
)

/**
 * 当前被点击的记忆像素。
 *
 * @param model 该日期对应的日记长度数据
 * @param anchorBounds 被点击格子在窗口中的矩形范围（像素），用于计算浮窗位置
 */
private data class SelectedPixel(
    val model: DiaryLengthUnionModel,
    val anchorBounds: IntRect,
)

/**
 * 数据统计界面。
 *
 * @param onNavigateBack 返回回调
 * @param onSkipToRead 跳转到读日记界面回调
 * @param viewModel 数据统计界面的 ViewModel
 */
@Composable
fun StatisticsScreen(
    onNavigateBack: () -> Unit,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
    viewModel: StatisticsViewModel = statisticsViewModel(),
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val screenEntering = LocalScreenEntering.current

    // 入栈转场动画播放期间只展示顶栏和空白内容区，
    // 等动画结束后再把统计内容渲染出来，避免首次组合重内容阻塞转场动画
    val showContent = !screenEntering
    StatisticsContent(
        uiState = if (showContent) uiState else StatisticsUiState(),
        showContent = showContent,
        onNavigateBack = onNavigateBack,
        onSkipToRead = onSkipToRead,
        onConsumeError = viewModel::consumeError,
    )
}

/**
 * 数据统计界面的界面内容。
 *
 * @param uiState 界面状态
 * @param showContent 是否展示统计内容，转场动画期间为 false，只保留顶栏
 * @param onNavigateBack 返回回调
 * @param onSkipToRead 跳转到读日记界面回调
 * @param onConsumeError 消费错误信息回调
 */
@Composable
private fun StatisticsContent(
    uiState: StatisticsUiState,
    showContent: Boolean,
    onNavigateBack: () -> Unit,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
    onConsumeError: () -> Unit,
) {
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    )
    val hazeState = rememberHazeState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            BlurLargeTopAppBar(
                hazeState = hazeState,
                title = { Text(stringResource(R.string.diary_statistics)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back),
                        )
                    }
                },
                scrollBehavior = scrollBehavior,
            )
        },
    ) { innerPadding ->
        if (!showContent) {
            // 转场动画期间只铺满背景，不组合统计内容
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            )
        } else {
            StatisticsList(
                uiState = uiState,
                innerPadding = innerPadding,
                hazeState = hazeState,
                scrollBehavior = scrollBehavior,
                onSkipToRead = onSkipToRead,
            )
        }
    }

    // 错误信息对话框
    uiState.errorMessage?.let { message ->
        ExceptionDialog(
            onDismiss = onConsumeError,
            message = message,
        )
    }
}

/**
 * 数据统计界面的统计内容列表。
 *
 * 顶部概览、记忆像素与各统计卡片都作为懒加载列表项，
 * 只组合当前可见的内容，避免进入界面时一次性组合全部重内容。
 *
 * @param uiState 界面状态
 * @param innerPadding 顶栏留出的内边距
 * @param hazeState 毛玻璃模糊状态
 * @param scrollBehavior 顶栏滚动行为
 * @param onSkipToRead 跳转到读日记界面回调
 */
@Composable
private fun StatisticsList(
    uiState: StatisticsUiState,
    innerPadding: PaddingValues,
    hazeState: HazeState,
    scrollBehavior: TopAppBarScrollBehavior,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
) {
    // 落地后的第一帧先展示顶部概览与记忆像素，
    // 其余统计卡片等下一帧再组合，把首次渲染的工作量分散到多帧，避免单帧过长
    var showDetails by remember { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        withFrameNanos { }
        showDetails = true
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .hazeSource(hazeState)
            .nestedScroll(scrollBehavior.nestedScrollConnection)
            .padding(horizontal = 10.dp),
        // 顶栏展开时的高度，内容滚动时从顶栏下方穿过
        contentPadding = PaddingValues(
            top = innerPadding.calculateTopPadding() + 5.dp,
            bottom = innerPadding.calculateBottomPadding() + 10.dp,
        ),
    ) {
            // 顶部概览：连续记日记天数、最大和平均日记长度
            item(key = "overview") {
                Column(modifier = Modifier.fillMaxWidth()) {
                    // 连续记日记天数
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Interval.AdjacentPadding),
                    ) {
                        StatCard(
                            value = uiState.currentContinuousDays.toString(),
                            title = stringResource(R.string.diary_continuous_count),
                            shape = cornerShape(
                                topStart = Radius.Large,
                                topEnd = Radius.Small,
                                bottomStart = Radius.Small,
                                bottomEnd = Radius.Small,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        StatCard(
                            value = uiState.maxContinuousDays.toString(),
                            title = stringResource(R.string.max_diary_continuous),
                            shape = cornerShape(
                                topStart = Radius.Small,
                                topEnd = Radius.Large,
                                bottomStart = Radius.Small,
                                bottomEnd = Radius.Small,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                    Spacer(Modifier.height(Interval.AdjacentPadding))

                    // 最大和平均日记长度
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Interval.AdjacentPadding),
                    ) {
                        StatCard(
                            value = uiState.maxDiaryLength
                                ?.let { stringResource(R.string.character_count, it) }
                                ?: stringResource(R.string.infinity),
                            title = stringResource(R.string.max_character_count),
                            shape = cornerShape(
                                topStart = Radius.Small,
                                topEnd = Radius.Small,
                                bottomStart = Radius.Large,
                                bottomEnd = Radius.Small,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                        StatCard(
                            value = uiState.averageDiaryLength
                                ?.let { stringResource(R.string.character_count, it) }
                                ?: stringResource(R.string.infinity),
                            title = stringResource(R.string.average_character_count),
                            shape = cornerShape(
                                topStart = Radius.Small,
                                topEnd = Radius.Small,
                                bottomStart = Radius.Small,
                                bottomEnd = Radius.Large,
                            ),
                            modifier = Modifier.weight(1f),
                        )
                    }
                }
            }

            // 记忆像素与图例
            item(key = "memory_pixel") {
                val pixelColors = rememberPixelColors()
                Column(modifier = Modifier.padding(top = 15.dp)) {
                    MemoryPixelSection(
                        pixels = uiState.memoryPixels,
                        averageLength = uiState.pixelAverageLength,
                        pixelColors = pixelColors,
                        onSkipToRead = onSkipToRead,
                    )
                    Spacer(Modifier.height(5.dp))
                    PixelLegend(
                        pixelColors = pixelColors,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(end = 10.dp),
                    )
                }
            }

            if (showDetails) {
                // 角色统计
                uiState.roleStatistics?.let { roleStatistics ->
                    item(key = "role_statistics") {
                        RoleStatisticsCard(
                            statistics = roleStatistics,
                            modifier = Modifier.padding(top = Interval.DefaultPadding),
                        )
                    }
                }

                // 情绪标签统计
                uiState.emotionStatistics?.let { emotionStatistics ->
                    item(key = "emotion_statistics") {
                        EmotionStatisticsCard(
                            statistics = emotionStatistics,
                            modifier = Modifier.padding(top = Interval.DefaultPadding),
                        )
                    }
                }

                // 段落统计
                item(key = "paragraph_statistics") {
                    ParagraphStatisticsCard(
                        statistics = uiState.paragraphStatistics,
                        modifier = Modifier.padding(top = Interval.DefaultPadding),
                    )
                }
            }
        }
}

/**
 * 创建指定四角圆角大小的卡片形状。
 */
private fun cornerShape(
    topStart: Dp,
    topEnd: Dp,
    bottomStart: Dp,
    bottomEnd: Dp,
): Shape = RoundedCornerShape(
    topStart = topStart,
    topEnd = topEnd,
    bottomEnd = bottomEnd,
    bottomStart = bottomStart,
)

/**
 * 统计数据卡片。
 *
 * @param value 统计数值文本
 * @param title 统计项标题
 * @param shape 卡片形状
 * @param modifier 布局修饰符
 */
@Composable
private fun StatCard(
    value: String,
    title: String,
    shape: Shape,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier,
        shape = shape,
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 20.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineSmall,
            )
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/**
 * 记忆像素区域：左侧固定星期标签，右侧按周横向滚动的像素网格。
 *
 * 点击任意像素格子会弹出该日期的日记字数浮窗，字数不为 0 时提供跳转到读日记界面的按钮。
 *
 * @param pixels 按日期顺序排列的记忆像素数据，null 为对齐星期的占位项
 * @param averageLength 平均日记长度，作为像素颜色分级的依据
 * @param pixelColors 像素配色
 * @param onSkipToRead 跳转到读日记界面回调
 */
@Composable
private fun MemoryPixelSection(
    pixels: List<DiaryLengthUnionModel?>,
    averageLength: Int,
    pixelColors: PixelColors,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
) {
    val weeks = remember(pixels) {
        pixels.chunked(7).map { column ->
            MemoryPixelWeek(List(7) { index -> column.getOrNull(index) })
        }
    }

    // 当前展示的浮窗数据与浮窗可见状态。
    // 取消选中后 Popup 会保留到淡出动画结束，因此 displayedPixel 不在取消时立即清空。
    var displayedPixel by remember { mutableStateOf<SelectedPixel?>(null) }
    var popupVisible by remember { mutableStateOf(false) }
    val popupTransitionState = remember { MutableTransitionState(false) }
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

            if (weeks.isEmpty()) {
                // 数据尚未加载时只占据相同高度的空白区域，
                // 避免网格先从头排版一次、数据到达后又滚动到末尾重新排版
                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 10.dp),
                )
            } else {
                // 初始位置设为最大值，排版时会被钳制到最大滚动距离，即直接显示最新的一周
                val scrollState = rememberScrollState(initial = Int.MAX_VALUE)
                MemoryPixelGrid(
                    weeks = weeks,
                    averageLength = averageLength,
                    pixelColors = pixelColors,
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(horizontal = 10.dp)
                        .horizontalScroll(scrollState),
                    onSelect = { model, anchorBounds ->
                        displayedPixel = SelectedPixel(model, anchorBounds)
                        popupVisible = true
                    },
                )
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
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        MemoryPixelPopupCard(
                            model = pixel.model,
                            onSkipToRead = {
                                popupVisible = false
                                onSkipToRead(ScreenNavKey.Read(pixel.model.diaryDate))
                            },
                        )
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
 * @param averageLength 平均日记长度
 * @param pixelColors 像素配色
 * @param onSelect 选中某个像素格子回调，参数为对应数据与格子在窗口中的矩形范围
 * @param modifier 布局修饰符，需要包含固定宽度以外的约束（横向滚动等）
 */
@Composable
private fun MemoryPixelGrid(
    weeks: List<MemoryPixelWeek>,
    averageLength: Int,
    pixelColors: PixelColors,
    onSelect: (DiaryLengthUnionModel, IntRect) -> Unit,
    modifier: Modifier = Modifier,
) {
    val locale = LocalConfiguration.current.locales[0]
    val labelColor = MaterialTheme.colorScheme.outline
    val textMeasurer = rememberTextMeasurer()

    // 周一落在当月前 7 天时，在该列上方显示月份缩写作为月份分隔标签
    val monthLabels = remember(weeks, locale, textMeasurer, labelColor) {
        val style = ComposeTextStyle(color = labelColor, fontSize = 9.sp)
        weeks.mapIndexedNotNull { index, week ->
            val monday = week.days.firstOrNull()?.diaryDate ?: return@mapIndexedNotNull null
            if (monday.dayOfMonth > 7) return@mapIndexedNotNull null
            index to textMeasurer.measure(
                text = monday.month.getDisplayName(TextStyle.SHORT, locale),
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
            .pointerInput(weeks) {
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
                    x = index * columnWidth + (columnWidth - label.size.width) / 2f,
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
                        color = pixelColorFor(model.diaryLength, averageLength, pixelColors),
                        topLeft = Offset(left, headerHeight + row * rowHeight + (rowHeight - cubeSize) / 2f),
                        size = CanvasSize(cubeSize, cubeSize),
                        cornerRadius = cornerRadius,
                    )
                }
            }
        }
    }
}

/**
 * 记忆像素点击后的事务浮窗，显示日期与当天日记字数。
 *
 * @param model 该日期对应的日记长度数据
 * @param onSkipToRead 点击查看日记按钮回调
 */
@Composable
private fun MemoryPixelPopupCard(
    model: DiaryLengthUnionModel,
    onSkipToRead: () -> Unit,
) {
    Card(
        shape = RoundedCornerShape(Radius.Large),
        colors = CardDefaults.elevatedCardColors(),
        elevation = CardDefaults.elevatedCardElevation(defaultElevation = 3.dp),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Text(
                text = model.diaryDate.format(CustomDateTimeFormatter.LocalDate),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(top = 10.dp, bottom = 10.dp),
            )
            Text(
                text = if (model.diaryLength == 0) {
                    stringResource(R.string.no_diary)
                } else {
                    stringResource(R.string.diary_length_chars, model.diaryLength)
                },
                style = MaterialTheme.typography.bodyMedium,
                modifier = Modifier.padding(bottom = if (model.diaryLength == 0) 10.dp else 0.dp),
            )
            if (model.diaryLength != 0) {
                TextButton(
                    onClick = onSkipToRead,
                    modifier = Modifier.padding(bottom = 2.dp),
                ) {
                    Text(stringResource(R.string.check_diary))
                }
            }
        }
    }
}

/**
 * 记忆像素图例：从少到多的颜色说明。
 *
 * @param pixelColors 像素配色
 * @param modifier 布局修饰符
 */
@Composable
private fun PixelLegend(
    pixelColors: PixelColors,
    modifier: Modifier = Modifier,
) {
    val legendColors = listOf(
        pixelColors.empty,
        pixelColors.few,
        pixelColors.moderate,
        pixelColors.many,
        pixelColors.numerous,
    )

    Row(
        modifier = modifier,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f),
            horizontalArrangement = Arrangement.Start,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                modifier = Modifier.size(Size.bodySmallIcon),
                painter = painterResource(R.drawable.outline_info_24),
                tint = MaterialTheme.colorScheme.outline,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(Interval.TipTextIconPadding))
            Text(
                text = stringResource(R.string.memory_pixel_guide_tip),
                color = MaterialTheme.colorScheme.outline,
                style = MaterialTheme.typography.bodySmall
            )
        }

        Text(
            text = stringResource(R.string.less),
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.padding(end = 6.dp),
        )
        legendColors.forEach { color ->
            Box(
                modifier = Modifier
                    .size(PixelCubeSize)
                    .background(color = color, shape = PixelCornerShape),
            )
            Spacer(Modifier.width(4.dp))
        }
        Text(
            text = stringResource(R.string.more),
            style = MaterialTheme.typography.bodyMedium,
        )
    }
}

/**
 * 角色统计卡片。
 *
 * @param statistics 角色统计数据
 * @param modifier 布局修饰符
 */
@Composable
private fun RoleStatisticsCard(
    statistics: RoleStatistics,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.Large),
        colors = CardDefaults.cardColors(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
        ) {
            CardTitle(text = stringResource(R.string.role_statistics))

            // 常用角色
            if (statistics.commonRoles.isNotEmpty()) {
                SubTitle(
                    text = stringResource(R.string.common_role_top_5),
                    modifier = Modifier.padding(top = 10.dp),
                )
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    statistics.commonRoles.forEach { role ->
                        AssistChip(
                            onClick = {},
                            label = { Text(role.name) }
                        )
                    }
                }
            }

            // 角色关系
            SubTitle(
                text = stringResource(R.string.role_relationship),
                modifier = Modifier.padding(
                    top = if (statistics.commonRoles.isEmpty()) 10.dp else 0.dp
                ),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                statistics.relationshipCounts.forEach { item ->
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                stringResource(
                                    R.string.chip_count_format,
                                    stringResource(item.relationship.titleRes()),
                                    item.count,
                                )
                            )
                        }
                    )
                }
            }
        }
    }
}

/**
 * 情绪标签统计卡片。
 *
 * @param statistics 情绪标签统计数据
 * @param modifier 布局修饰符
 */
@Composable
private fun EmotionStatisticsCard(
    statistics: EmotionStatistics,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.Large),
        colors = CardDefaults.cardColors(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
        ) {
            CardTitle(text = stringResource(R.string.emotion_statistics))

            // 常用情绪标签
            SubTitle(
                text = stringResource(R.string.common_emotion_tag_top_5),
                modifier = Modifier.padding(top = 10.dp),
            )
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                statistics.commonTags.forEach { tag ->
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                stringResource(
                                    R.string.chip_count_format,
                                    tag.name,
                                    tag.useCount,
                                )
                            )
                        }
                    )
                }
            }

            // 使用过的情绪标签种类
            SubTitle(
                text = stringResource(R.string.used_emotion_tag_type),
                modifier = Modifier.padding(top = 10.dp),
            )
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
            ) {
                statistics.typeCounts.forEach { item ->
                    AssistChip(
                        onClick = {},
                        label = {
                            Text(
                                stringResource(
                                    R.string.chip_count_format,
                                    stringResource(item.type.titleRes()),
                                    item.count,
                                )
                            )
                        }
                    )
                }
            }

            // 情绪标签统计文本
            val paragraphStatistics = statistics.paragraphStatistics
            if (paragraphStatistics.maxTagCountInOneParagraph > 0) {
                val markdown = stringResource(
                    R.string.emotion_tag_statistics_detail,
                    paragraphStatistics.avgTagCountInOneParagraph,
                    paragraphStatistics.maxTagCountInOneParagraph,
                    paragraphStatistics.avgEmotionDegreeInOneParagraph,
                    paragraphStatistics.maxEmotionDegreeInOneParagraph,
                    paragraphStatistics.strongEmotionDegreeParagraphCount,
                )
                StatisticsRichText(
                    markdown = markdown,
                    modifier = Modifier.padding(top = 15.dp),
                )
            } else {
                Text(
                    text = stringResource(R.string.no_emotion_tag_used),
                    style = MaterialTheme.typography.bodyLarge,
                    modifier = Modifier.padding(top = 15.dp),
                )
            }
        }
    }
}

/**
 * 段落统计卡片。
 *
 * @param statistics 段落统计数据，null 表示尚未加载
 * @param modifier 布局修饰符
 */
@Composable
private fun ParagraphStatisticsCard(
    statistics: ParagraphStatistics?,
    modifier: Modifier = Modifier,
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Radius.Large),
        colors = CardDefaults.cardColors(),
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(15.dp),
        ) {
            CardTitle(text = stringResource(R.string.paragraph_statistics))

            ParagraphLengthRow(
                label = stringResource(R.string.min_paragraph_length),
                value = statistics?.let { stringResource(R.string.character_count, it.minLength) },
            )
            ParagraphLengthRow(
                label = stringResource(R.string.max_paragraph_length),
                value = statistics?.let { stringResource(R.string.character_count, it.maxLength) },
            )
            ParagraphLengthRow(
                label = stringResource(R.string.avg_paragraph_length),
                value = statistics?.let { stringResource(R.string.character_count, it.avgLength) },
            )

            // 段落时间统计
            if (statistics != null) {
                if (statistics.totalCount > 0) {
                    StatisticsRichText(
                        markdown = paragraphTimeStatisticsText(statistics),
                        modifier = Modifier.padding(top = 15.dp),
                    )
                } else {
                    Text(
                        text = stringResource(R.string.no_diary_written_yet),
                        style = MaterialTheme.typography.bodyLarge,
                        modifier = Modifier.padding(top = 15.dp),
                    )
                }
            }
        }
    }
}

/**
 * 段落长度统计行。
 *
 * @param label 统计项标题
 * @param value 统计值文本，null 时不显示数值
 */
@Composable
private fun ParagraphLengthRow(
    label: String,
    value: String?,
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyLarge,
        )
        if (value != null) {
            Text(
                text = value,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.outline,
            )
        }
    }
}

/**
 * 渲染统计说明文本。
 *
 * 统计文案只用到少量 Markdown 语法（`**加粗**` 与 `` `等宽` ``），
 * 这里直接转换为 [AnnotatedString] 交给单个 [Text] 绘制，
 * 避免为两段说明文本引入完整的 Markdown 解析与节点树，减少首次进入界面时的组合耗时。
 *
 * @param markdown 含有简单 Markdown 标记的统计说明文本
 * @param modifier 布局修饰符
 */
@Composable
private fun StatisticsRichText(
    markdown: String,
    modifier: Modifier = Modifier,
) {
    val codeBackground = MaterialTheme.colorScheme.surfaceVariant
    val text = remember(markdown, codeBackground) {
        buildStatisticsRichText(markdown, codeBackground)
    }
    Text(
        text = text,
        style = MaterialTheme.typography.bodyLarge,
        modifier = modifier,
    )
}

/**
 * 把统计说明文本中的简单 Markdown 标记转换为带样式的文本。
 *
 * @param markdown 含有简单 Markdown 标记的统计说明文本
 * @param codeBackground 等宽文字的背景色
 */
private fun buildStatisticsRichText(markdown: String, codeBackground: Color): AnnotatedString =
    buildAnnotatedString {
        var index = 0
        while (index < markdown.length) {
            when {
                // 加粗：**文字**
                markdown.startsWith("**", index) -> {
                    val end = markdown.indexOf("**", index + 2)
                    if (end < 0) {
                        append(markdown, index, markdown.length)
                        index = markdown.length
                    } else {
                        pushStyle(SpanStyle(fontWeight = FontWeight.Bold))
                        append(markdown, index + 2, end)
                        pop()
                        index = end + 2
                    }
                }

                // 行内代码：`文字`
                markdown[index] == '`' -> {
                    val end = markdown.indexOf('`', index + 1)
                    if (end < 0) {
                        append(markdown, index, markdown.length)
                        index = markdown.length
                    } else {
                        pushStyle(
                            SpanStyle(
                                fontFamily = FontFamily.Monospace,
                                background = codeBackground,
                            )
                        )
                        append(markdown, index + 1, end)
                        pop()
                        index = end + 1
                    }
                }

                else -> {
                    append(markdown[index])
                    index++
                }
            }
        }
    }

/**
 * 生成段落时间统计的说明文本（含有加粗等简单 Markdown 标记）。
 *
 * @param statistic 段落统计数据
 */
@Composable
private fun paragraphTimeStatisticsText(statistic: ParagraphStatistics): String {
    val builder = StringBuilder()
    builder.append(stringResource(R.string.paragraph_time_statistics_start, statistic.totalCount))

    if (statistic.weeHoursCount > 0) {
        builder.append(
            stringResource(R.string.paragraph_time_statistics_wee_hours, statistic.weeHoursCount)
        )
    }
    if (statistic.forenoonCount > 0) {
        builder.append(
            stringResource(R.string.paragraph_time_statistics_forenoon, statistic.forenoonCount)
        )
    }
    if (statistic.noonCount > 0) {
        builder.append(
            stringResource(R.string.paragraph_time_statistics_noon, statistic.noonCount)
        )
    }
    if (statistic.afternoonCount > 0) {
        builder.append(
            stringResource(
                R.string.paragraph_time_statistics_afternoon,
                statistic.afternoonCount
            )
        )
    }
    if (statistic.nightCount > 0) {
        builder.append(
            stringResource(R.string.paragraph_time_statistics_night, statistic.nightCount)
        )
    }
    if (statistic.midnightCount > 0) {
        builder.append(
            stringResource(R.string.paragraph_time_statistics_midnight, statistic.midnightCount)
        )
    }
    if (statistic.timeUnknownCount > 0) {
        builder.append(
            stringResource(
                R.string.paragraph_time_statistics_unknown,
                statistic.timeUnknownCount
            )
        )
    }

    builder.append(stringResource(R.string.paragraph_time_statistics_end))
    return builder.toString()
}

/**
 * 卡片标题。
 *
 * @param text 标题文本
 */
@Composable
private fun CardTitle(text: String) {
    Text(
        text = text,
        style = MaterialTheme.typography.titleLarge,
        textAlign = TextAlign.Center,
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 7.dp),
    )
}

/**
 * 卡片内的分组小标题。
 *
 * @param text 小标题文本
 * @param modifier 布局修饰符
 */
@Composable
private fun SubTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.outline,
        modifier = modifier,
    )
}

/**
 * 根据当前主题的深浅色解析记忆像素颜色资源。
 *
 * 应用内可能强制切换深浅色，与系统 uiMode 不一致，
 * 因此按当前 Material 主题的表面色亮度判断深浅色后重新解析资源。
 */
@Composable
private fun rememberPixelColors(): PixelColors {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val darkTheme = MaterialTheme.colorScheme.surface.luminance() < 0.5f

    return remember(context, configuration, darkTheme) {
        val config = Configuration(configuration).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    if (darkTheme) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
        val resources = context.createConfigurationContext(config).resources
        val theme = context.theme

        PixelColors(
            empty = Color(resources.getColor(R.color.contribution_empty, theme)),
            few = Color(resources.getColor(R.color.contribution_level_1, theme)),
            moderate = Color(resources.getColor(R.color.contribution_level_2, theme)),
            many = Color(resources.getColor(R.color.contribution_level_3, theme)),
            numerous = Color(resources.getColor(R.color.contribution_level_4, theme)),
        )
    }
}

/**
 * 根据日记长度与平均长度计算像素颜色。
 *
 * @param diaryLength 当天日记长度
 * @param averageLength 平均日记长度
 * @param colors 像素配色
 */
private fun pixelColorFor(
    diaryLength: Int,
    averageLength: Int,
    colors: PixelColors,
): Color {
    val lv1 = averageLength / 2
    val lv3 = averageLength + averageLength / 2

    return when {
        diaryLength == 0 -> colors.empty
        diaryLength < lv1 -> colors.few
        diaryLength < averageLength -> colors.moderate
        diaryLength < lv3 -> colors.many
        else -> colors.numerous
    }
}

/**
 * 角色关系对应的标题文本资源。
 */
private fun RoleRelationship.titleRes(): Int = when (this) {
    RoleRelationship.POOR -> R.string.role_relationship_poor
    RoleRelationship.NOT_GET_ALONG -> R.string.role_relationship_not_get_along
    RoleRelationship.NORMAL -> R.string.role_relationship_normal
    RoleRelationship.NOT_BAD -> R.string.role_relationship_not_bad
    RoleRelationship.CLOSE -> R.string.role_relationship_close
}

/**
 * 情绪类型对应的标题文本资源。
 */
private fun EmotionType.titleRes(): Int = when (this) {
    EmotionType.POSITIVE -> R.string.emotion_type_positive
    EmotionType.NEUTRAL -> R.string.emotion_type_neutral
    EmotionType.NEGATIVE -> R.string.emotion_type_negative
}

/**
 * 记忆像素浮窗的位置计算：水平居中对齐被点击的格子，底边贴在格子上方。
 *
 * 上方空间不足时改放到格子下方，并保证不越出窗口边缘。
 *
 * @param gapPx 浮窗与格子之间的间距（像素）
 * @param marginPx 浮窗与窗口边缘的最小间距（像素）
 * @param cellBounds 被点击格子在窗口中的矩形范围（像素）
 */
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

@Preview(
    name = "Light Mode",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
)
@Preview(
    name = "Dark Mode",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
)
@Composable
private fun StatisticsScreenPreview() {
    val start = LocalDate.now().minusDays(20)
    val pixels = buildList {
        repeat(start.dayOfWeek.value - 1) { add(null) }
        for (i in 0L..20L) {
            val date = start.plusDays(i)
            val length = when {
                date == LocalDate.now() -> 0
                i % 5 == 0L -> 0
                else -> (i * 37 % 200).toInt()
            }
            add(DiaryLengthUnionModel(date, length))
        }
    }
    val previewState = StatisticsUiState(
        currentContinuousDays = 3,
        maxContinuousDays = 12,
        maxDiaryLength = 213,
        averageDiaryLength = 45,
        memoryPixels = pixels,
        pixelAverageLength = 45,
        roleStatistics = RoleStatistics(
            commonRoles = listOf(
                RoleUsage("小林 (朋友)", 8),
                RoleUsage("阿哲", 5),
            ),
            relationshipCounts = listOf(
                RelationshipCount(RoleRelationship.CLOSE, 2),
                RelationshipCount(RoleRelationship.NORMAL, 1),
            ),
        ),
        emotionStatistics = EmotionStatistics(
            commonTags = listOf(
                EmotionTagUsage("开心", 9),
                EmotionTagUsage("平静", 4),
            ),
            typeCounts = listOf(
                EmotionTypeCount(EmotionType.POSITIVE, 9),
                EmotionTypeCount(EmotionType.NEUTRAL, 4),
            ),
            paragraphStatistics = ParagraphEmotionTagStatistics(3, 1.5, 8, 4.2, 2),
        ),
        paragraphStatistics = ParagraphStatistics(
            120, 8, 36, 10, 1, 2, 3, 1, 2, 1, 0,
        ),
    )

    MaterialAppTheme {
        StatisticsContent(
            uiState = previewState,
            showContent = true,
            onNavigateBack = {},
            onSkipToRead = {},
            onConsumeError = {},
        )
    }
}
