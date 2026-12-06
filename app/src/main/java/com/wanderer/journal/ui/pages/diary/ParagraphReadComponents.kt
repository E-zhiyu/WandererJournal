package com.wanderer.journal.ui.pages.diary

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius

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
 * 已启用的筛选条件摘要，可以点击移除单个条件。
 *
 * @param filter 当前的筛选条件
 * @param emotionTags 全量情绪标签，用于把编号还原为名称
 * @param onFilterChange 筛选条件变更回调
 */
@Composable
fun ParagraphFilterSummary(
    filter: ParagraphFilter,
    emotionTags: List<ParagraphEmotion>,
    onFilterChange: (ParagraphFilter) -> Unit
) {
    if (!filter.hasFilter) return

    val colorScheme = MaterialTheme.colorScheme

    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Interval.SidePadding, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (filter.keyword.isNotBlank()) {
            FilterChip(
                selected = true,
                onClick = { onFilterChange(filter.copy(keyword = "")) },
                label = { Text(text = filter.keyword) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }

        filter.emotionWhiteList.forEach { [emotionId, degree] ->
            val name = emotionTags.firstOrNull { it.emotionId == emotionId }?.name ?: "#$emotionId"
            FilterChip(
                selected = true,
                onClick = {
                    onFilterChange(
                        filter.copy(emotionWhiteList = filter.emotionWhiteList - emotionId)
                    )
                },
                label = { Text(text = "$name ≥ ${degreeToRoman(degree)}") },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }

        if (filter.onlyWithMedia) {
            FilterChip(
                selected = true,
                onClick = { onFilterChange(filter.copy(onlyWithMedia = false)) },
                label = { Text(text = stringResource(R.string.media)) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                }
            )
        }

        if (filter.onlyWithLocation) {
            FilterChip(
                selected = true,
                onClick = { onFilterChange(filter.copy(onlyWithLocation = false)) },
                label = { Text(text = stringResource(R.string.include_location)) },
                trailingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = colorScheme.onSurface
                    )
                }
            )
        }

        TextButton(onClick = { onFilterChange(ParagraphFilter()) }) {
            Text(text = stringResource(R.string.filter_clear))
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
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Surface(
            shape = RoundedCornerShape(Radius.Large),
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)
        ) {
            Text(
                text = if (totalCount <= 0) {
                    stringResource(R.string.not_applicable)
                } else {
                    "${currentIndex + 1}/$totalCount"
                },
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier
                    .clickable(onClick = onJumpToPosition)
                    .padding(horizontal = 15.dp, vertical = 7.dp)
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
    // 新 API 用 enabledValues 声明允许停靠的位置，只保留「隐藏」与「完全展开」，
    // 等价于旧参数 skipPartiallyExpanded = true。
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
                        val selected = filter.emotionWhiteList.containsKey(emotion.emotionId)
                        FilterChip(
                            selected = selected,
                            onClick = {
                                val whiteList = filter.emotionWhiteList.toMutableMap()
                                if (selected) {
                                    whiteList.remove(emotion.emotionId)
                                } else {
                                    whiteList[emotion.emotionId] = 1
                                }
                                onFilterChange(filter.copy(emotionWhiteList = whiteList))
                            },
                            label = { Text(text = emotion.name) }
                        )
                    }
                }
            }

            // 情绪等级下限
            if (filter.emotionWhiteList.isNotEmpty()) {
                val minDegree = filter.emotionWhiteList.values.minOrNull() ?: 1
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(
                            start = Interval.DefaultPadding,
                            end = Interval.DefaultPadding,
                            top = 12.dp
                        ),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.min_emotion_degree),
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = degreeToRoman(minDegree),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    state = rememberSliderState(
                        value = minDegree.toFloat(),
                        steps = 3,
                        trackRange = 1f..5f
                    ),
                    onValueChange = { value ->
                        val degree = value.toInt().coerceIn(1, 5)
                        onFilterChange(
                            filter.copy(
                                emotionWhiteList = filter.emotionWhiteList.mapValues { degree }
                            )
                        )
                    },
                    modifier = Modifier.padding(horizontal = Interval.DefaultPadding)
                )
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
                    selected = filter.onlyWithMedia,
                    onClick = { onFilterChange(filter.copy(onlyWithMedia = !filter.onlyWithMedia)) },
                    label = { Text(text = stringResource(R.string.media)) }
                )
                FilterChip(
                    selected = filter.onlyWithLocation,
                    onClick = {
                        onFilterChange(filter.copy(onlyWithLocation = !filter.onlyWithLocation))
                    },
                    label = { Text(text = stringResource(R.string.include_location)) }
                )
            }
        }
    }
}
