package com.wanderer.journal.ui.pages.statistics

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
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
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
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
import com.mikepenz.markdown.m3.Markdown
import com.mikepenz.markdown.model.rememberMarkdownState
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
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.time.LocalDate
import java.time.format.TextStyle

/** 单个记忆像素格子的边长（包含四周 2dp 的间距） */
private val PixelCellSize = 18.dp

/** 记忆像素色块的边长 */
private val PixelCubeSize = 14.dp

/** 记忆像素顶部月份标签区域的高度 */
private val MonthHeaderHeight = 16.dp

/** 记忆像素色块的圆角 */
private val PixelCornerShape = RoundedCornerShape(3.dp)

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

    StatisticsContent(
        uiState = uiState,
        onNavigateBack = onNavigateBack,
        onSkipToRead = onSkipToRead,
        onConsumeError = viewModel::consumeError,
    )
}

/**
 * 数据统计界面的界面内容。
 *
 * @param uiState 界面状态
 * @param onNavigateBack 返回回调
 * @param onSkipToRead 跳转到读日记界面回调
 * @param onConsumeError 消费错误信息回调
 */
@Composable
private fun StatisticsContent(
    uiState: StatisticsUiState,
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
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 10.dp),
        ) {
            // 顶栏展开时的高度，内容滚动时从顶栏下方穿过
            Spacer(Modifier.height(innerPadding.calculateTopPadding() + 5.dp))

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
            Spacer(Modifier.height(15.dp))

            // 记忆像素
            MemoryPixelSection(
                pixels = uiState.memoryPixels,
                averageLength = uiState.pixelAverageLength,
                onSkipToRead = onSkipToRead,
            )
            Spacer(Modifier.height(5.dp))

            // 记忆像素图例
            PixelLegend(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 10.dp),
            )

            // 角色统计
            uiState.roleStatistics?.let { roleStatistics ->
                Spacer(Modifier.height(Interval.DefaultPadding))
                RoleStatisticsCard(roleStatistics)
            }

            // 情绪标签统计
            uiState.emotionStatistics?.let { emotionStatistics ->
                Spacer(Modifier.height(Interval.DefaultPadding))
                EmotionStatisticsCard(emotionStatistics)
            }

            // 段落统计
            Spacer(Modifier.height(Interval.DefaultPadding))
            ParagraphStatisticsCard(uiState.paragraphStatistics)

            Spacer(Modifier.height(innerPadding.calculateBottomPadding() + 10.dp))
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
 * @param onSkipToRead 跳转到读日记界面回调
 */
@Composable
private fun MemoryPixelSection(
    pixels: List<DiaryLengthUnionModel?>,
    averageLength: Int,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
) {
    val pixelColors = rememberPixelColors()

    val weeks = remember(pixels) {
        pixels.chunked(7).map { column ->
            MemoryPixelWeek(List(7) { index -> column.getOrNull(index) })
        }
    }
    val listState = rememberLazyListState()

    var selectedDate by remember { mutableStateOf<LocalDate?>(null) }

    // 首次加载完成后滚动到最新的一周
    LaunchedEffect(weeks.isNotEmpty()) {
        if (weeks.isNotEmpty()) {
            listState.scrollToItem(weeks.lastIndex)
        }
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(MemoryPixelHeight),
    ) {
        // 左侧固定的星期标签，同时作为引导浮窗的锚点
        WeekdayLabels()
        Spacer(Modifier.width(6.dp))

        LazyRow(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxHeight()
                .padding(horizontal = 10.dp),
        ) {
            items(weeks) { week ->
                MemoryPixelWeekColumn(
                    week = week,
                    averageLength = averageLength,
                    pixelColors = pixelColors,
                    selectedDate = selectedDate,
                    onSelect = { model -> selectedDate = model.diaryDate },
                    onDismiss = { selectedDate = null },
                    onSkipToRead = onSkipToRead,
                )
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
 * 一周对应的一列记忆像素。
 *
 * @param week 这一周的像素数据（周一到周日）
 * @param averageLength 平均日记长度
 * @param pixelColors 像素配色
 * @param selectedDate 当前选中的日期，用于控制浮窗显示
 * @param onSelect 选中某个像素格子回调
 * @param onDismiss 关闭浮窗回调
 * @param onSkipToRead 跳转到读日记界面回调
 */
@Composable
private fun MemoryPixelWeekColumn(
    week: MemoryPixelWeek,
    averageLength: Int,
    pixelColors: PixelColors,
    selectedDate: LocalDate?,
    onSelect: (DiaryLengthUnionModel) -> Unit,
    onDismiss: () -> Unit,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
) {
    val locale = LocalConfiguration.current.locales[0]

    // 周一落在当月前 7 天时，在该列上方显示月份缩写作为月份分隔标签
    val monthLabel = remember(week, locale) {
        val monday = week.days.firstOrNull()?.diaryDate
        if (monday != null && monday.dayOfMonth <= 7) {
            monday.month.getDisplayName(TextStyle.SHORT, locale)
        } else {
            null
        }
    }

    Column(
        modifier = Modifier
            .width(PixelCellSize)
            .fillMaxHeight(),
    ) {
        // 月份标签区域
        Box(
            modifier = Modifier
                .height(MonthHeaderHeight)
                .fillMaxWidth(),
            contentAlignment = Alignment.Center,
        ) {
            if (monthLabel != null) {
                Text(
                    text = monthLabel,
                    color = MaterialTheme.colorScheme.outline,
                    fontSize = 9.sp,
                    maxLines = 1,
                    softWrap = false,
                )
            }
        }

        // 周一到周日共 7 个格子
        week.days.forEach { model ->
            if (model == null) {
                Spacer(Modifier.size(PixelCellSize))
            } else {
                MemoryPixelCell(
                    model = model,
                    color = pixelColorFor(model.diaryLength, averageLength, pixelColors),
                    selected = selectedDate == model.diaryDate,
                    onSelect = { onSelect(model) },
                    onDismiss = onDismiss,
                    onSkipToRead = onSkipToRead,
                )
            }
        }
    }
}

/**
 * 单个记忆像素格子。
 *
 * @param model 该日期对应的日记长度数据
 * @param color 像素色块颜色
 * @param selected 是否处于选中状态（显示日记信息浮窗）
 * @param onSelect 选中回调
 * @param onDismiss 关闭浮窗回调
 * @param onSkipToRead 跳转到读日记界面回调
 */
@Composable
private fun MemoryPixelCell(
    model: DiaryLengthUnionModel,
    color: Color,
    selected: Boolean,
    onSelect: () -> Unit,
    onDismiss: () -> Unit,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
) {
    Box(
        modifier = Modifier
            .size(PixelCellSize)
            .clip(PixelCornerShape)
            .clickable(onClick = onSelect),
        contentAlignment = Alignment.Center,
    ) {
        Box(
            modifier = Modifier
                .size(PixelCubeSize)
                .background(color = color, shape = PixelCornerShape),
        )

        // 浮窗淡入淡出：选中时淡入；取消选中后保留 Popup 直到淡出动画结束
        val popupTransitionState = remember { MutableTransitionState(false) }
        popupTransitionState.targetState = selected

        if (selected || !popupTransitionState.isIdle) {
            val density = LocalDensity.current
            val gapPx = with(density) { 5.dp.roundToPx() }
            val marginPx = with(density) { 8.dp.roundToPx() }
            Popup(
                popupPositionProvider = remember(gapPx, marginPx) {
                    MemoryPixelPopupPositionProvider(gapPx, marginPx)
                },
                onDismissRequest = onDismiss,
                properties = PopupProperties(focusable = true),
            ) {
                AnimatedVisibility(
                    visibleState = popupTransitionState,
                    enter = fadeIn(),
                    exit = fadeOut(),
                ) {
                    MemoryPixelPopupCard(
                        model = model,
                        onSkipToRead = {
                            onDismiss()
                            onSkipToRead(ScreenNavKey.Read(model.diaryDate))
                        },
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
 * @param modifier 布局修饰符
 */
@Composable
private fun PixelLegend(modifier: Modifier = Modifier) {
    val pixelColors = rememberPixelColors()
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
 */
@Composable
private fun RoleStatisticsCard(statistics: RoleStatistics) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
 */
@Composable
private fun EmotionStatisticsCard(statistics: EmotionStatistics) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                Markdown(
                    markdownState = rememberMarkdownState(markdown),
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
 */
@Composable
private fun ParagraphStatisticsCard(statistics: ParagraphStatistics?) {
    Card(
        modifier = Modifier.fillMaxWidth(),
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
                    val markdown = paragraphTimeStatisticsMarkdown(statistics)
                    Markdown(
                        content = markdown,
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
 * 生成段落时间统计的 Markdown 文本。
 *
 * @param statistic 段落统计数据
 */
@Composable
private fun paragraphTimeStatisticsMarkdown(statistic: ParagraphStatistics): String {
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
 * 记忆像素浮窗的位置计算：水平居中对齐锚点，底边贴在锚点上方。
 *
 * 上方空间不足时改放到锚点下方，并保证不越出窗口边缘。
 *
 * @param gapPx 浮窗与锚点之间的间距（像素）
 * @param marginPx 浮窗与窗口边缘的最小间距（像素）
 */
private class MemoryPixelPopupPositionProvider(
    private val gapPx: Int,
    private val marginPx: Int,
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize,
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(marginPx, maxX)

        val above = anchorBounds.top - popupContentSize.height - gapPx
        val y = if (above >= marginPx) {
            above
        } else {
            val maxY = (windowSize.height - popupContentSize.height - marginPx)
                .coerceAtLeast(marginPx)
            (anchorBounds.bottom + gapPx).coerceAtMost(maxY)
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
            onNavigateBack = {},
            onSkipToRead = {},
            onConsumeError = {},
        )
    }
}
