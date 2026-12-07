package com.wanderer.journal.ui.pages.diary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledTonalIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.RangeSliderState
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberRangeSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.ui.components.PressableCard
import kotlin.math.roundToInt

/** 情绪等级范围悬浮面板的宽度 */
private val EmotionRangePanelWidth = 300.dp

/** 情绪等级范围悬浮面板与窗口边缘的最小间距 */
private val EmotionRangePanelMargin = 16.dp

/**
 * 读日记模式顶部的搜索框。
 *
 * 获得焦点后会展开多词搜索模式切换与搜索历史，失去焦点后自动收起。
 *
 * @param filter 当前的搜索与筛选条件
 * @param onFilterChange 筛选条件变更回调
 * @param searchHistory 搜索历史
 * @param onClearHistory 清除搜索历史回调
 */
@Composable
fun ParagraphSearchHeader(
    filter: ParagraphFilter,
    onFilterChange: (ParagraphFilter) -> Unit,
    searchHistory: List<String>,
    onClearHistory: () -> Unit
) {
    var expanded by remember { mutableStateOf(false) }
    val keyboard = LocalSoftwareKeyboardController.current

    Column(modifier = Modifier.fillMaxWidth()) {
        OutlinedTextField(
            value = filter.keyword,
            onValueChange = { keyword -> onFilterChange(filter.copy(keyword = keyword)) },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Interval.SidePadding, vertical = 4.dp)
                .onFocusChanged { state -> expanded = state.isFocused },
            singleLine = true,
            shape = CircleShape,
            textStyle = MaterialTheme.typography.bodyLarge,
            placeholder = {
                Text(
                    text = stringResource(R.string.diary_read_search_hint),
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            leadingIcon = {
                Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
                if (filter.keyword.isNotEmpty()) {
                    IconButton(onClick = {
                        onFilterChange(filter.copy(keyword = ""))
                        keyboard?.hide()
                    }) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.close_btn)
                        )
                    }
                }
            }
        )

        AnimatedVisibility(visible = expanded) {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Interval.SidePadding, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 多词搜索模式
                    FilterChip(
                        selected = filter.andMode,
                        onClick = { onFilterChange(filter.copy(andMode = !filter.andMode)) },
                        label = {
                            Text(
                                text = stringResource(
                                    if (filter.andMode) {
                                        R.string.multi_word_search_and
                                    } else {
                                        R.string.multi_word_search_or
                                    }
                                )
                            )
                        }
                    )
                }

                if (filter.keyword.isBlank() && searchHistory.isNotEmpty()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Interval.SidePadding),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = stringResource(R.string.search_history),
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.outline
                        )
                        Spacer(modifier = Modifier.weight(1f))
                        TextButton(onClick = onClearHistory) {
                            Text(text = stringResource(R.string.clear_search_history))
                        }
                    }

                    FlowRow(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = Interval.SidePadding),
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        searchHistory.forEach { keyword ->
                            SuggestionChip(
                                onClick = { onFilterChange(filter.copy(keyword = keyword)) },
                                label = { Text(text = keyword) }
                            )
                        }
                    }
                }
            }
        }
    }
}

/**
 * 匹配项跳转面板：匹配项计数、上一项与下一项。
 *
 * @param currentIndex 当前匹配项下标
 * @param totalCount 匹配项总数
 * @param onJumpToPosition 点击计数卡片直接输入跳转位置
 * @param onPrevious 上一项
 * @param onNext 下一项
 */
@Composable
fun ParagraphJumpPanel(
    modifier: Modifier = Modifier,
    currentIndex: Int,
    totalCount: Int,
    onJumpToPosition: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(end = Interval.SidePadding, bottom = Interval.DefaultPadding),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        PressableCard(
            onClick = { onJumpToPosition() }
        ) {
            Text(
                text = if (totalCount <= 0) {
                    stringResource(R.string.not_applicable)
                } else {
                    "${currentIndex + 1}/$totalCount"
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.padding(horizontal = 15.dp, vertical = 7.dp)
            )
        }

        FilledTonalIconButton(onClick = onPrevious, enabled = totalCount > 0) {
            Icon(
                painter = painterResource(R.drawable.outline_keyboard_arrow_up_24),
                contentDescription = stringResource(R.string.btn_up)
            )
        }

        FilledTonalIconButton(onClick = onNext, enabled = totalCount > 0) {
            Icon(
                painter = painterResource(R.drawable.outline_keyboard_arrow_down_24),
                contentDescription = stringResource(R.string.btn_down)
            )
        }
    }
}

/**
 * 输入匹配项位置以直接跳转的对话框。
 *
 * @param maxCount 匹配项总数
 * @param onDismiss 对话框消失回调
 * @param onConfirm 确认跳转回调，参数为从 1 开始的位置
 */
@Composable
fun JumpPositionDialog(
    maxCount: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var input by remember { mutableStateOf("") }
    val position = input.toIntOrNull()
    val isError = input.isNotEmpty() && (position == null || position !in 1..maxCount)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.jump_to_position)) },
        text = {
            Column {
                OutlinedTextField(
                    value = input,
                    onValueChange = { text -> input = text.filter { it.isDigit() } },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    isError = isError,
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    placeholder = { Text(text = "1 - ${maxCount.coerceAtLeast(1)}") }
                )
                Text(
                    text = stringResource(R.string.search_jump_position_helper),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = {
                    position?.let(onConfirm)
                    onDismiss()
                },
                enabled = !isError && input.isNotEmpty()
            ) {
                Text(text = stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
}

/**
 * 读日记模式的段落筛选对话框：情绪标签、媒体与地理位置。
 *
 * 情绪标签部分：白名单内的标签以勾选状态显示；点按标签本体弹出只作用于该标签的悬浮
 * 等级范围滑条（闭区间，可调上下限），点按标签尾部的 ✕ 把标签移出白名单。
 *
 * @param filter 当前的筛选条件
 * @param emotionTags 全量情绪标签
 * @param onFilterChange 筛选条件变更回调
 * @param onDismiss 对话框消失回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParagraphFilterSheet(
    filter: ParagraphFilter,
    emotionTags: List<ParagraphEmotion>,
    onFilterChange: (ParagraphFilter) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(bottom = Interval.DefaultPadding)
        ) {
            Text(
                text = stringResource(R.string.filter_diary_paragraph),
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = Interval.DefaultPadding),
                textAlign = androidx.compose.ui.text.style.TextAlign.Center
            )

            // 情绪标签
            Text(
                text = stringResource(R.string.emotion_tag),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(start = Interval.DefaultPadding, bottom = 6.dp)
            )

            if (emotionTags.isEmpty()) {
                Text(
                    text = stringResource(R.string.no_emotion_tag_selected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = Interval.DefaultPadding)
                )
            } else {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Interval.DefaultPadding),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    emotionTags.forEach { emotion ->
                        ParagraphEmotionFilterChip(
                            emotion = emotion,
                            degreeRange = filter.emotionWhiteList[emotion.emotionId],
                            onDegreeRangeChange = { range ->
                                onFilterChange(
                                    filter.copy(
                                        emotionWhiteList = filter.emotionWhiteList +
                                                (emotion.emotionId to range)
                                    )
                                )
                            },
                            onRemove = {
                                onFilterChange(
                                    filter.copy(
                                        emotionWhiteList = filter.emotionWhiteList -
                                                emotion.emotionId
                                    )
                                )
                            }
                        )
                    }
                }
            }

            // 其他筛选条件
            Text(
                text = stringResource(R.string.others),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(
                    start = Interval.DefaultPadding,
                    top = Interval.DefaultPadding,
                    bottom = 6.dp
                )
            )

            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Interval.DefaultPadding),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                FilterChip(
                    selected = filter.mediaRequired,
                    onClick = { onFilterChange(filter.copy(mediaRequired = !filter.mediaRequired)) },
                    label = { Text(text = stringResource(R.string.media)) }
                )
                FilterChip(
                    selected = filter.locationRequired,
                    onClick = {
                        onFilterChange(filter.copy(locationRequired = !filter.locationRequired))
                    },
                    label = { Text(text = stringResource(R.string.include_location)) }
                )
            }
        }
    }
}

/**
 * 情绪标签的筛选 Chip。
 *
 * 交互约定：
 * - 标签已在白名单内时处于勾选状态（展开对话框即可看到之前的勾选结果）；
 * - 点按标签本体：不在白名单时先以「I ~ V」加入白名单并弹出等级范围滑条，
 *   已在白名单时切换悬浮滑条的展开/收起；
 * - 点按标签尾部的 ✕ 才把标签移出白名单（勾选随之取消）。
 *
 * @param emotion 情绪标签
 * @param degreeRange 该标签当前的等级范围，null 表示不在白名单内
 * @param onDegreeRangeChange 等级范围变更回调
 * @param onRemove 移出白名单回调
 */
@Composable
private fun ParagraphEmotionFilterChip(
    emotion: ParagraphEmotion,
    degreeRange: IntRange?,
    onDegreeRangeChange: (IntRange) -> Unit,
    onRemove: () -> Unit
) {
    var sliderVisible by remember(emotion.emotionId) { mutableStateOf(false) }

    val density = LocalDensity.current
    val anchorGapPx = with(density) { 6.dp.roundToPx() }
    val windowMarginPx = with(density) { 8.dp.roundToPx() }

    Box {
        FilterChip(
            selected = degreeRange != null,
            onClick = {
                if (degreeRange == null) {
                    // 勾选：先给一个覆盖全部等级的默认范围，再让用户用滑条收窄
                    onDegreeRangeChange(DefaultEmotionDegreeRange)
                    sliderVisible = true
                } else {
                    sliderVisible = !sliderVisible
                }
            },
            label = { Text(text = emotion.name) },
            trailingIcon = if (degreeRange != null) {
                {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.remove_emotion_filter),
                        modifier = Modifier
                            .size(FilterChipDefaults.IconSize)
                            .clip(CircleShape)
                            .clickable {
                                sliderVisible = false
                                onRemove()
                            }
                    )
                }
            } else {
                null
            }
        )

        // 悬浮滑条：贴着当前标签的上方弹出，只调控这个标签自己的等级范围
        if (sliderVisible && degreeRange != null) {
            Popup(
                popupPositionProvider = remember(anchorGapPx, windowMarginPx) {
                    AboveAnchorPopupPositionProvider(anchorGapPx, windowMarginPx)
                },
                onDismissRequest = { sliderVisible = false },
                properties = PopupProperties(focusable = true)
            ) {
                EmotionDegreeRangePanel(
                    emotionName = emotion.name,
                    degreeRange = degreeRange,
                    onDegreeRangeChange = onDegreeRangeChange
                )
            }
        }
    }
}

/**
 * 单个情绪标签的等级范围调控面板（悬浮在标签上方）。
 *
 * 滑条为双滑块，框定一个闭区间；两端重合时可以只保留某一个等级（例如只保留等级 V）。
 *
 * @param emotionName 情绪标签名称
 * @param degreeRange 当前的等级范围
 * @param onDegreeRangeChange 等级范围变更回调
 */
@Composable
private fun EmotionDegreeRangePanel(
    emotionName: String,
    degreeRange: IntRange,
    onDegreeRangeChange: (IntRange) -> Unit
) {
    val range = degreeRange.normalizedDegreeRange()
    val sliderState = rememberRangeSliderState(
        startValue = range.first.toFloat(),
        endValue = range.last.toFloat(),
        steps = MAX_EMOTION_DEGREE - MIN_EMOTION_DEGREE - 1,
        trackRange = MIN_EMOTION_DEGREE.toFloat()..MAX_EMOTION_DEGREE.toFloat()
    )

    // 范围在外部被改动（重新打开面板、清除筛选等）时，让滑块回到与数值一致的位置
    LaunchedEffect(range) {
        if (sliderState.startValue != range.first.toFloat() ||
            sliderState.endValue != range.last.toFloat()
        ) {
            sliderState.applyDegreeRange(range)
        }
    }

    // 面板宽度以窗口宽度为约束：窄屏上收窄，避免被窗口边缘裁切
    BoxWithConstraints {
        val panelWidth = minOf(EmotionRangePanelWidth, maxWidth - EmotionRangePanelMargin * 2)

        Surface(
            shape = RoundedCornerShape(Radius.Medium),
            color = MaterialTheme.colorScheme.surfaceContainerHigh,
            tonalElevation = 3.dp,
            shadowElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .width(panelWidth)
                    .padding(horizontal = 16.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = emotionName,
                        style = MaterialTheme.typography.titleSmall,
                        modifier = Modifier.weight(1f)
                    )
                    Text(
                        text = range.toRomanRangeText(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                RangeSlider(
                    state = sliderState,
                    onValueChange = { values ->
                        val startDegree = values.start.roundToInt()
                            .coerceIn(MIN_EMOTION_DEGREE, MAX_EMOTION_DEGREE)
                        val endDegree = values.endInclusive.roundToInt()
                            .coerceIn(startDegree, MAX_EMOTION_DEGREE)

                        // 修改滑块状态
                        sliderState.applyDegreeRange(startDegree..endDegree)

                        // 触发回调
                        if (range.first != startDegree || range.last != endDegree) {
                            onDegreeRangeChange(startDegree..endDegree)
                        }
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Text(
                    text = if (range.first == range.last) {
                        stringResource(
                            R.string.emotion_degree_single_helper,
                            degreeToRoman(range.first)
                        )
                    } else {
                        stringResource(
                            R.string.emotion_degree_range_helper,
                            degreeToRoman(range.first),
                            degreeToRoman(range.last)
                        )
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
        }
    }
}

/**
 * 把等级范围写回滑条状态。
 *
 * 状态的 `startValue` / `endValue` 设置器会各自用另一个端点的旧值做夹取，
 * 直接按顺序写会在「整体平移」或「两端一起跳到同一侧」时被旧值卡住，
 * 因此先把上限临时放到最大，再依次写入下限与上限。
 *
 * @param range 要写入的等级范围（闭区间）
 */
private fun RangeSliderState.applyDegreeRange(range: IntRange) {
    endValue = MAX_EMOTION_DEGREE.toFloat()
    startValue = range.first.toFloat()
    endValue = range.last.toFloat()
}

/**
 * 悬浮面板的位置计算：把面板底边贴在锚点（情绪标签）上方。
 *
 * 左右方向以锚点中心对齐，并限制在窗口可视区域内；上方空间不足时退化为贴在锚点下方。
 *
 * @param gapPx 面板与锚点之间的间距（像素）
 * @param marginPx 面板与窗口边缘的最小间距（像素）
 */
private class AboveAnchorPopupPositionProvider(
    private val gapPx: Int,
    private val marginPx: Int
) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val maxX = (windowSize.width - popupContentSize.width - marginPx).coerceAtLeast(marginPx)
        val x = (anchorBounds.center.x - popupContentSize.width / 2).coerceIn(marginPx, maxX)

        val above = anchorBounds.top - popupContentSize.height - gapPx
        val y = if (above >= marginPx) {
            above
        } else {
            // 上方放不下时改放到标签下方，同样不越出窗口
            (anchorBounds.bottom + gapPx)
                .coerceAtMost((windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(marginPx))
        }
        return IntOffset(x, y)
    }
}

