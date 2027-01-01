package com.wanderer.journal.ui.pages.paragraph

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RangeSlider
import androidx.compose.material3.SheetValue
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
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.helpers.text.toRoman
import com.wanderer.journal.ui.components.PressableFab
import com.wanderer.journal.ui.components.dialogs.EditTextDialog
import com.wanderer.journal.ui.components.immersiveSheetBottomInset
import com.wanderer.journal.ui.components.immersiveSheetContentWindowInsets
import com.wanderer.journal.ui.components.input.FilledTextField
import com.wanderer.journal.ui.components.rememberBlurBottomBarStyle
import com.wanderer.journal.ui.pages.paragraph.auxiliary.DefaultEmotionDegreeRange
import com.wanderer.journal.ui.pages.paragraph.auxiliary.MAX_EMOTION_DEGREE
import com.wanderer.journal.ui.pages.paragraph.auxiliary.MIN_EMOTION_DEGREE
import com.wanderer.journal.ui.pages.paragraph.auxiliary.MatchBoundary
import com.wanderer.journal.ui.pages.paragraph.auxiliary.ParagraphEmotion
import com.wanderer.journal.ui.pages.paragraph.auxiliary.ParagraphFilter
import com.wanderer.journal.ui.pages.paragraph.auxiliary.ParagraphMatchPosition
import com.wanderer.journal.ui.pages.paragraph.auxiliary.normalizedDegreeRange
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import kotlin.math.roundToInt

/** 情绪等级范围悬浮面板的宽度 */
private val EmotionRangePanelWidth = 300.dp

/** 情绪等级范围悬浮面板与窗口边缘的最小间距 */
private val EmotionRangePanelMargin = 16.dp

/**
 * 阅读模式下的筛选入口。启用筛选后，匹配导航从按钮旁向外展开。
 *
 * @param hazeState 用于模糊跳转工具栏背后的段落列表
 * @param filterCount 已启用的筛选条件数量
 * @param position 当前匹配项或相邻跳转目标，无匹配结果时为空
 * @param totalCount 匹配项总数
 * @param onOpenFilter 打开筛选面板
 * @param onJumpToPosition 点击计数直接输入跳转位置
 * @param onPrevious 上一项
 * @param onNext 下一项
 */
@Composable
internal fun ParagraphReadToolbar(
    modifier: Modifier = Modifier,
    hazeState: HazeState,
    filterCount: Int,
    position: ParagraphMatchPosition?,
    totalCount: Int,
    onOpenFilter: () -> Unit,
    onJumpToPosition: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit
) {
    val hasFilter = filterCount > 0
    val filterState = if (hasFilter) stringResource(R.string.a11y_active_filters, filterCount) else null
    Row(
        // Scaffold 已留出末端与底部的间距，另一侧也为窄屏保留同样的边距。
        modifier = modifier.padding(start = FloatingToolbarDefaults.ScreenOffset),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AnimatedVisibility(
            visible = hasFilter,
            modifier = Modifier.weight(1f, fill = false),
            enter = fadeIn() + expandHorizontally(expandFrom = Alignment.End),
            exit = fadeOut() + shrinkHorizontally(shrinkTowards = Alignment.End)
        ) {
            val shape = FloatingToolbarDefaults.ContainerShape
            val colors = MaterialTheme.colorScheme
            HorizontalFloatingToolbar(
                expanded = true,
                modifier = Modifier
                    .padding(end = 8.dp)
                    .clip(shape)
                    .hazeBlur(
                        input = HazeInput.Sources(hazeState),
                        style = rememberBlurBottomBarStyle()
                    ),
                shape = shape,
                colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                    toolbarContainerColor = colors.surfaceContainer.copy(alpha = 0.4f),
                    toolbarContentColor = colors.onSurface
                ),
                expandedShadowElevation = 0.dp,
                collapsedShadowElevation = 0.dp
            ) {
                // 只让计数向起始侧伸缩，两个方向键始终紧靠筛选按钮。
                val jumpLabel = stringResource(R.string.a11y_jump_to_match)
                TextButton(
                    onClick = onJumpToPosition,
                    modifier = Modifier
                        .weight(1f, fill = false)
                        .semantics { onClick(label = jumpLabel, action = null) },
                    contentPadding = PaddingValues(horizontal = 8.dp)
                ) {
                    Text(
                        text = position?.formatPosition(totalCount)
                            ?: stringResource(R.string.common_label_not_applicable),
                        style = MaterialTheme.typography.titleMedium,
                        autoSize = TextAutoSize.StepBased(
                            minFontSize = 12.sp,
                            maxFontSize = MaterialTheme.typography.titleMedium.fontSize
                        ),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                IconButton(onClick = onPrevious, enabled = totalCount > 0) {
                    Icon(
                        painter = painterResource(R.drawable.outline_keyboard_arrow_up_24),
                        contentDescription = stringResource(R.string.search_previous_match_content_desc)
                    )
                }
                IconButton(onClick = onNext, enabled = totalCount > 0) {
                    Icon(
                        painter = painterResource(R.drawable.outline_keyboard_arrow_down_24),
                        contentDescription = stringResource(R.string.search_next_match_content_desc)
                    )
                }
            }
        }

        PressableFab(
            onClick = onOpenFilter,
            modifier = Modifier.semantics {
                if (filterState != null) stateDescription = filterState
            }
        ) {
            BadgedBox(badge = { if (hasFilter) Badge() }) {
                Icon(
                    painter = painterResource(R.drawable.outline_filter_alt_24),
                    contentDescription = stringResource(R.string.search_filter_title)
                )
            }
        }
    }
}

/**
 * 将段落匹配项的位置转换为文本用于显示
 *
 * @param totalCount 匹配项总数
 */
@Composable
private fun ParagraphMatchPosition.formatPosition(totalCount: Int): String = when {
    currentIndex != null -> stringResource(R.string.search_match_position, currentIndex + 1, totalCount)
    boundary == MatchBoundary.BEFORE_FIRST ->
        stringResource(R.string.search_match_before_first, 1, totalCount)
    boundary == MatchBoundary.AFTER_LAST -> stringResource(R.string.search_match_after_last, totalCount)
    else -> stringResource(
        R.string.search_match_between, previousIndex + 1, nextIndex + 1, totalCount
    )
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
    val helpText = stringResource(
        if (maxCount > 0) R.string.search_jump_position_helper else R.string.search_jump_no_matches
    )
    EditTextDialog(
        title = stringResource(R.string.search_jump_position_title),
        onDismiss = onDismiss,
        onConfirm = { input -> parseJumpPosition(input, maxCount)?.let(onConfirm) },
        placeholder = if (maxCount > 0) {
            stringResource(R.string.search_jump_position_range, 1, maxCount)
        } else "",
        helpText = helpText,
        singleLine = true,
        keyboardType = KeyboardType.Number,
        inputFilter = { it.filter(Char::isDigit) },
        disableConfirmOnError = true,
        errorMessage = { input ->
            when {
                maxCount <= 0 -> helpText
                parseJumpPosition(input, maxCount) == null ->
                    stringResource(R.string.search_jump_position_invalid, 1, maxCount)

                else -> null
            }
        },
        showError = { input, _ -> input.isNotEmpty() },
    )
}

/**
 * 将数字文本转换为跳转的匹配项的序号
 *
 * @param maxCount 段落匹配项的总数
 */
internal fun parseJumpPosition(input: String, maxCount: Int): Int? =
    input.toIntOrNull()?.takeIf { it in 1..maxCount }

/**
 * 读日记模式的段落筛选对话框：内容搜索、多词搜索模式、情绪标签、媒体与地理位置。
 *
 * @param initialFilter 当前的筛选条件
 * @param emotionTags 全量情绪标签
 * @param onDismiss 对话框消失回调，传递修改后的过滤条件
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParagraphFilterSheet(
    initialFilter: ParagraphFilter,
    emotionTags: List<ParagraphEmotion>,
    onDismiss: (ParagraphFilter) -> Unit
) {
    var filter by remember { mutableStateOf(initialFilter) }
    val search = rememberTextFieldState(initialFilter.keyword)

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    ModalBottomSheet(
        onDismissRequest = { onDismiss(filter.copy(keyword = search.text.toString())) },
        sheetState = sheetState,
        contentWindowInsets = { immersiveSheetContentWindowInsets() },
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        Text(
            text = stringResource(R.string.search_filter_title),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Interval.DefaultPadding),
            textAlign = TextAlign.Center
        )

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(bottom = immersiveSheetBottomInset())
        ) {
            ParagraphSearchField(
                search = search,
                andMode = filter.andMode,
                onAndModeChange = { andMode -> filter = filter.copy(andMode = andMode) }
            )

            // 情绪标签
            Text(
                text = stringResource(R.string.emotion_tag_title),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.padding(
                    start = Interval.DefaultPadding,
                    top = Interval.DefaultPadding,
                    bottom = 6.dp
                )
            )

            // 情绪标签 Chip
            if (emotionTags.isEmpty()) {
                Text(
                    text = stringResource(R.string.emotion_tag_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(horizontal = Interval.DefaultPadding)
                )
            } else {
                FlowRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Interval.DefaultPadding),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    emotionTags.forEach { emotion ->
                        ParagraphEmotionFilterChip(
                            emotion = emotion,
                            degreeRange = filter.emotionWhiteList[emotion.emotionId],
                            onDegreeRangeChange = { range ->
                                filter = filter.copy(
                                    emotionWhiteList = filter.emotionWhiteList +
                                            (emotion.emotionId to range)
                                )
                            },
                            onRemove = {
                                filter = filter.copy(
                                    emotionWhiteList = filter.emotionWhiteList -
                                            emotion.emotionId
                                )
                            }
                        )
                    }
                }
            }

            // 其他筛选条件
            Text(
                text = stringResource(R.string.common_label_others),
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
                    onClick = { filter = filter.copy(mediaRequired = !filter.mediaRequired) },
                    label = { Text(text = stringResource(R.string.filter_include_media)) }
                )
                FilterChip(
                    selected = filter.locationRequired,
                    onClick = {
                        filter = filter.copy(locationRequired = !filter.locationRequired)
                    },
                    label = { Text(text = stringResource(R.string.filter_include_location)) }
                )
            }
        }
    }
}

/**
 * 筛选对话框内的内容搜索框：关键词输入与多词搜索模式切换。
 *
 * @param search 关键词输入状态
 * @param andMode 是否处于「同时包含」的多词搜索模式
 * @param onAndModeChange 多词搜索模式变更回调
 */
@Composable
private fun ParagraphSearchField(
    search: TextFieldState,
    andMode: Boolean,
    onAndModeChange: (Boolean) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Interval.DefaultPadding)
    ) {
        FilledTextField(
            state = search,
            modifier = Modifier.fillMaxWidth(),
            placeholder = stringResource(R.string.search_paragraph_hint),
            leadingIcon = {
                Icon(imageVector = Icons.Filled.Search, contentDescription = null)
            },
            trailingIcon = {
                if (search.text.isNotEmpty()) {
                    IconButton(onClick = search::clearText) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.a11y_clear_search)
                        )
                    }
                }
            },
            shape = CircleShape,
            verticalPadding = 16.dp,
            textStyle = MaterialTheme.typography.bodyLarge,
        )

        Text(
            text = stringResource(R.string.search_multi_word_title),
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 10.dp, bottom = 6.dp)
        )

        val multiWordSearchAnd = stringResource(R.string.search_multi_word_and)
        val mutiWordSearchOr = stringResource(R.string.search_multi_word_or)
        ButtonGroup(
            overflowIndicator = { menuState ->
                ButtonGroupDefaults.OverflowIndicator(menuState = menuState)
            },
            horizontalArrangement = Arrangement.spacedBy(1.dp),
            modifier = Modifier.fillMaxWidth(),
        ) {
            toggleableItem(
                checked = andMode,
                label = multiWordSearchAnd,
                onCheckedChange = { checked -> if (checked) onAndModeChange(true) }
            )

            toggleableItem(
                checked = !andMode,
                label = mutiWordSearchOr,
                onCheckedChange = { checked -> if (checked) onAndModeChange(false) }
            )
        }
    }
}

/**
 * 情绪标签的筛选 Chip。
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
            trailingIcon = {
                Box(
                    modifier = Modifier.animateContentSize(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioMediumBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        )
                    ),
                ) {
                    if (degreeRange != null) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(R.string.filter_remove_emotion_content_desc, emotion.name),
                            modifier = Modifier
                                .size(FilterChipDefaults.IconSize)
                                .clip(CircleShape)
                                .clickable(role = Role.Button) {
                                    sliderVisible = false
                                    onRemove()
                                }
                        )
                    }
                }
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
            sliderState.apply {
                startValue = range.first.toFloat()
                endValue = range.last.toFloat()
            }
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
                        text = if (range.first == range.last) {
                            range.first.toRoman()
                        } else {
                            stringResource(
                                R.string.emotion_degree_range, range.first.toRoman(), range.last.toRoman()
                            )
                        },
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
                        sliderState.apply {
                            startValue = startDegree.toFloat()
                            endValue = endDegree.toFloat()
                        }

                        // 触发回调
                        if (range.first != startDegree || range.last != endDegree) {
                            onDegreeRangeChange(startDegree..endDegree)
                        }
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 5.dp)
                )

                Text(
                    text = if (range.first == range.last) {
                        stringResource(
                            R.string.filter_emotion_degree_single_helper,
                            range.first.toRoman()
                        )
                    } else {
                        stringResource(
                            R.string.filter_emotion_degree_range_helper,
                            range.first.toRoman(), range.last.toRoman()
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
 * 悬浮面板的位置计算：把面板底边贴在锚点（情绪标签）上方。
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
                .coerceAtMost(
                    (windowSize.height - popupContentSize.height - marginPx).coerceAtLeast(
                        marginPx
                    )
                )
        }
        return IntOffset(x, y)
    }
}

