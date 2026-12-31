package com.wanderer.journal.ui.pages.main.diary

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.outlined.DateRange
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.data.save.db.TypeConverter
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.composite.DiaryContentUnionModel
import com.wanderer.journal.helpers.text.rememberRichText
import com.wanderer.journal.helpers.text.rich.RoleRichText
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.screen.LocalBottomBarExtraPadding
import com.wanderer.journal.ui.components.PressableCard
import com.wanderer.journal.ui.components.PressableFab
import com.wanderer.journal.ui.components.dialogs.DatePickerDialogWithFilter
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.components.dropdown.ActionMenuItem
import com.wanderer.journal.ui.components.dropdown.DeleteMenuItem
import com.wanderer.journal.ui.components.dropdown.TouchPositionDropdownMenu
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.launch
import java.time.LocalDate

/**
 * 日期选择模式：跳转 or 改某篇日记的日期
 */
sealed interface DatePickerMode {
    /**
     * 日记列表跳转到指定日期
     */
    data object Skip : DatePickerMode

    /**
     * 修改这篇日记的日期
     *
     * @property diary 需要修改日期的日记实体
     */
    data class DateChange(val diary: DiaryEntity) : DatePickerMode
}

/**
 * 日期选择对话框显示请求
 *
 * @property mode 日期选择的请求种类
 * @property initDate 日期选择对话框的初始日期
 * @property dateFilter 判断日期是否可以选择的函数
 * @property yearRange 可选年份的范围
 */
private data class DatePickerRequest(
    val mode: DatePickerMode,
    val initDate: LocalDate?,
    val dateFilter: ((Long) -> Boolean)? = null,
    val yearRange: IntRange = DatePickerDefaults.YearRange
)

// 日记删除请求
private data class DiaryDeleteRequest(
    val message: String,
    val onConfirm: () -> Unit
)

@Composable
fun DiaryScreen(
    onSkipToWrite: (ScreenNavKey.Write) -> Unit,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
    onOpenRole: (Long) -> Unit,
    vm: DiaryViewModel = diaryViewModel(),
) {
    val resource = LocalResources.current
    val state by vm.uiState.collectAsStateWithLifecycle()
    val events by vm.events.collectAsStateWithLifecycle()
    val scope = rememberCoroutineScope()
    val listState = rememberLazyListState()
    val snackHostState = remember { SnackbarHostState() }

    // 一次性事件（Toast / 错误）
    var exceptionMessage: String? by remember { mutableStateOf(null) }
    LaunchedEffect(events) {
        events?.let { evt ->
            when (evt) {
                is DiaryUiEvent.Toast -> snackHostState.showSnackbar(resource.getString(evt.message))
                is DiaryUiEvent.Error -> exceptionMessage = evt.throwable.message ?: ""
            }
            vm.consumeEvent()
        }
    }

    // 日期选择对话框状态：null = 不显示；非 null = 显示，且携带模式
    var datePickerRequest by remember { mutableStateOf<DatePickerRequest?>(null) }

    // 日记删除请求，不为 null 时显示对话框
    var diaryDeleteRequest by remember { mutableStateOf<DiaryDeleteRequest?>(null) }

    // 需要闪烁的日记 id；null 表示没有
    var flashDiaryId by remember { mutableStateOf<Long?>(null) }

    // 列表滚动状态
    val listScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    )

    // 列表底部需要为悬浮在主界面底栏后方的区域额外预留高度
    val extraBottom = LocalBottomBarExtraPadding.current

    LazyLargeTopAppBarScaffold(
        title = stringResource(R.string.common_nav_diary),
        snackHostState = { SnackbarHost(snackHostState) },
        topbarScrollBehavior = listScrollBehavior,
        listState = listState,
        actions = {
            IconButton(onClick = {
                val diaryYears = state.diaries.map { it.diary.diaryDate.year }.toSet()
                val minYear: Int
                val maxYear: Int
                if (diaryYears.isNotEmpty()) {
                    minYear = diaryYears.min()
                    maxYear = diaryYears.max()
                } else {
                    val today = LocalDate.now()
                    minYear = today.year
                    maxYear = today.year
                }
                datePickerRequest = DatePickerRequest(
                    mode = DatePickerMode.Skip,
                    initDate = state.diaries.getOrNull(listState.firstVisibleItemIndex)?.diary?.diaryDate,
                    dateFilter = { pickerMillis ->
                        val diaryDateMillis =
                            state.diaries.map { TypeConverter.fromLocalDate(it.diary.diaryDate) }
                                .toSet()
                        diaryDateMillis.contains(pickerMillis)
                    },
                    yearRange = IntRange(minYear, maxYear)
                )
            }) {
                Icon(
                    painter = painterResource(R.drawable.outline_date_range_24),
                    contentDescription = stringResource(R.string.diary_skip_date_title)
                )
            }
        },
        floatingActionButton = {
            Box(Modifier.padding(bottom = extraBottom)) {
                PressableFab(
                    onClick = { onSkipToWrite(ScreenNavKey.Write()) }
                ) {
                    Icon(
                        imageVector = Icons.Filled.Add,
                        contentDescription = stringResource(R.string.diary_write_action)
                    )
                }
            }
        },
        isEmpty = state.isEmpty && !state.isLoading,
        bottomContentPadding = extraBottom + Interval.ListEdgeContentPadding + 88.dp,
        emptyContent = {
            Text(
                text = stringResource(R.string.diary_empty),
                style = MaterialTheme.typography.bodyLarge,
                modifier = Modifier.align(Alignment.Center),
            )
        }
    ) {
        itemsIndexed(
            items = state.diaries,
            key = { _, item -> item.diary.diaryId }
        ) { index, item ->
            DiaryListItem(
                item = item,
                isFirst = index == 0,
                isLast = index == state.diaries.lastIndex,
                highlighted = flashDiaryId == item.diary.diaryId,
                onSkipToRead = onSkipToRead,
                onOpenRole = onOpenRole,
                onHighlightFinished = { flashDiaryId = null },
                onChangeDate = {
                    val today = LocalDate.now()
                    datePickerRequest = DatePickerRequest(
                        mode = DatePickerMode.DateChange(item.diary),
                        initDate = item.diary.diaryDate,
                        dateFilter = { pickerMillis ->
                            val todayMillis = TypeConverter.fromLocalDate(today) ?: 0
                            pickerMillis <= todayMillis
                        },
                        yearRange = IntRange(today.year - 150, today.year)
                    )
                },
                onDelete = {
                    val message = resource.getString(
                        R.string.diary_delete_message,
                        CustomDateTimeFormatter.LocalDate.format(item.diary.diaryDate)
                    )
                    diaryDeleteRequest = DiaryDeleteRequest(
                        message = message,
                        onConfirm = {
                            vm.deleteDiary(item.diary)
                        }
                    )
                }
            )
        }
    }

    // 错误信息对话框
    exceptionMessage?.let {
        ExceptionDialog(
            { exceptionMessage = null },
            exceptionMessage ?: ""
        )
    }

    // 删除日记对话框
    diaryDeleteRequest?.let {
        MessageDialog(
            onDismiss = { diaryDeleteRequest = null },
            onConfirm = it.onConfirm,
            title = stringResource(R.string.diary_delete_title),
            message = it.message,
        )
    }

    vm.dateConflict?.let { conflict ->
        MessageDialog(
            title = stringResource(R.string.diary_date_conflict),
            message = stringResource(
                R.string.diary_merge_message,
                CustomDateTimeFormatter.LocalDate.format(conflict.source.diaryDate),
                CustomDateTimeFormatter.LocalDate.format(conflict.target.diaryDate),
            ),
            confirmTitle = stringResource(R.string.diary_confirm_merge),
            onConfirm = vm::confirmDateMerge,
            onDismiss = vm::dismissDateConflict,
        )
    }

    // 日期选择对话框
    datePickerRequest?.let { req ->
        DatePickerDialogWithFilter(
            initialDate = req.initDate,
            selectableDates = req.dateFilter,
            yearRange = req.yearRange,
            onDismiss = { datePickerRequest = null },
            onConfirm = { selected ->
                when (val mode = req.mode) {
                    is DatePickerMode.Skip -> vm.findScrollTargetPosition(
                        targetDate = selected,
                        onResult = { position, itemCount, targetId ->
                            scope.launch {
                                // 折叠 AppBar + 滚动
                                listScrollBehavior.state.heightOffset =
                                    listScrollBehavior.state.heightOffsetLimit

                                // 先瞬间跳到目标附近，再动画走最后一段
                                val firstItemIndex = listState.firstVisibleItemIndex
                                if (position > firstItemIndex + 10 || position < firstItemIndex - 10) {
                                    val jumpTarget = if (firstItemIndex > position)
                                        (position - 10).coerceAtLeast(0) else
                                        (position + 10).coerceAtMost(itemCount - 1)
                                    listState.scrollToItem(jumpTarget)
                                }
                                listState.animateScrollToItem(position)

                                // 修改闪烁的日记的编号
                                flashDiaryId = targetId
                            }
                        }
                    )

                    is DatePickerMode.DateChange -> {
                        vm.updateDiaryDate(mode.diary, selected)
                    }
                }
                datePickerRequest = null
            },
        )
    }
}

@Composable
fun DiaryListItem(
    item: DiaryContentUnionModel,
    isFirst: Boolean,
    isLast: Boolean,
    highlighted: Boolean,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
    onOpenRole: (Long) -> Unit,
    onHighlightFinished: () -> Unit,
    onChangeDate: () -> Unit,
    onDelete: () -> Unit
) {
    // 闪烁强度：0f = 正常，0.8f = 高亮峰值
    val flash = remember { Animatable(0f) }
    LaunchedEffect(highlighted, item.diary.diaryId) {
        if (highlighted) {
            // 闪烁动画
            flash.animateTo(1f, tween(280))
            flash.animateTo(0f, tween(280))
            onHighlightFinished()
        }
    }

    // 闪烁颜色
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val flashColor = MaterialTheme.colorScheme.secondaryContainer
    val animatedColor = lerp(baseColor, flashColor, flash.value)

    // 首项/末项圆角
    val normalRadius = when {
        isFirst && isLast -> Radius.SingleArray
        isFirst -> Radius.TopArray
        isLast -> Radius.BottomArray
        else -> Radius.MiddleArray
    }

    // 手指点击卡片的偏移量
    var pointOffset by remember {
        mutableStateOf(Offset.Zero)
    }
    var expanded by remember { mutableStateOf(false) }                  // 下拉框是否展开

    // 富文本渲染：角色引用显示为「@名字」，点击跳到角色详情
    val highlightColor = MaterialTheme.colorScheme.primary
    val roleRules = remember(onOpenRole, highlightColor) {
        RoleRichText.rules(highlightColor) { roleId ->
            roleId.toLongOrNull()?.let(onOpenRole)
        }
    }
    val annotated = rememberRichText(
        text = item.paragraphFragment ?: stringResource(
            if (item.charCount > 0) R.string.diary_preview_protected else R.string.diary_preview_empty
        ),
        rules = roleRules,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Interval.AdjacentPadding)
    ) {
        PressableCard(
            onClickLabel = stringResource(R.string.diary_check_action),
            onLongClickLabel = stringResource(R.string.a11y_diary_menu),
            normalRadius = normalRadius,
            colors = CardDefaults.cardColors(
                containerColor = animatedColor,
                contentColor = Color.Unspecified // 固定，不随 animatedColor 推导
            ),
            onClick = { _ ->
                onSkipToRead(ScreenNavKey.Read(item.diary.diaryDate))
            },
            onLongClick = { offset ->
                pointOffset = offset
                expanded = true
            }
        ) {
            Row(
                modifier = Modifier.padding(
                    start = 15.dp,
                    top = 10.dp,
                    end = 15.dp,
                    bottom = 10.dp
                ),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    Modifier.weight(1f)
                ) {
                    Text(
                        text = item.diary.diaryDate.format(CustomDateTimeFormatter.DateWithWeek)
                            ?: "",
                        style = MaterialTheme.typography.titleMedium,
                    )
                    // 富文本摘要
                    Text(
                        text = annotated,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        color = MaterialTheme.colorScheme.outline,
                        fontSize = 14.sp,
                    )
                }

                Spacer(modifier = Modifier.width(20.dp))
                Text(
                    text = stringResource(R.string.stats_character_count, item.charCount),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }

        // 长按菜单：DropdownMenu
        TouchPositionDropdownMenu(
            touchPosition = pointOffset,
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            ActionMenuItem(
                label = R.string.diary_modify_date_title,
                icon = Icons.Outlined.DateRange,
                shape = MenuDefaults.leadingItemShape,
            ) {
                expanded = false
                onChangeDate()
            }
            DeleteMenuItem {
                expanded = false
                onDelete()
            }
        }
    }
}

@Preview(
    name = "Light Mode",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Dark Mode",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun DiaryScreenPreview() {
    MaterialAppTheme {
        DiaryScreen(
            onSkipToWrite = {},
            onSkipToRead = {},
            onOpenRole = {},
        )
    }
}
