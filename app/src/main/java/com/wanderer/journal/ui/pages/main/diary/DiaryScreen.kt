package com.wanderer.journal.ui.pages.main.diary

import android.content.Intent
import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePickerDefaults
import androidx.compose.material3.DropdownMenuItem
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.mikepenz.markdown.model.rememberMarkdownState
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.data.save.db.TypeConverter
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.composite.union.DiaryContentUnionModel
import com.wanderer.journal.helpers.text.rememberRichText
import com.wanderer.journal.helpers.text.rich.RoleRichText
import com.wanderer.journal.ui.components.LargeRadiusDropdownMenu
import com.wanderer.journal.ui.components.LargeTopAppBarListScaffold
import com.wanderer.journal.ui.components.LocalBottomBarExtraPadding
import com.wanderer.journal.ui.components.PressableCard
import com.wanderer.journal.ui.components.PressableFab
import com.wanderer.journal.ui.components.dialogs.DatePickerDialogWithFilter
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MarkdownDialog
import com.wanderer.journal.ui.components.rememberFabVisible
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.pages.role.RoleInputActivity
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt

// 日期选择模式：跳转 or 改某篇日记的日期
sealed interface DatePickerMode {
    data object Skip : DatePickerMode                               // 日记列表跳转到指定日期
    data class DateChange(val diary: DiaryEntity) : DatePickerMode  // 修改这篇日记的日期
}

// 日期选择对话框显示请求
private data class DatePickerRequest(
    val mode: DatePickerMode,                               // 日期选择的请求种类
    val initDate: LocalDate?,                               // 日期选择对话框的初始日期
    val dateFilter: ((Long) -> Boolean)? = null,            // 判断日期是否可以选择的函数
    val yearRange: IntRange = DatePickerDefaults.YearRange  // 可选年份的范围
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
    vm: DiaryViewModel = diaryViewModel(),
) {
    val context = LocalContext.current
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
                is DiaryUiEvent.Toast -> snackHostState.showSnackbar(evt.message)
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

    // FAB 可见性
    val fabVisible by rememberFabVisible(listState)

    // 列表滚动状态
    val listScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    )

    // 列表底部需要为悬浮在主界面底栏后方的区域额外预留高度
    val extraBottom = LocalBottomBarExtraPadding.current

    LargeTopAppBarListScaffold(
        title = stringResource(R.string.diary),
        snackHostState = {
            SnackbarHost(
                snackHostState,
                modifier = Modifier.padding(bottom = if (fabVisible) 0.dp else extraBottom)
            )
        },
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
                    contentDescription = stringResource(R.string.date_skip_btn)
                )
            }
        },
        floatingActionButton = {
            Box(Modifier.padding(bottom = extraBottom)) {
                AnimatedVisibility(
                    visible = fabVisible,
                    enter = slideInVertically { it } + fadeIn(),
                    exit = slideOutVertically { it } + fadeOut()
                ) {
                    PressableFab(
                        onClick = { onSkipToWrite(ScreenNavKey.Write()) }
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Add,
                            contentDescription = stringResource(R.string.btn_add)
                        )
                    }
                }
            }
        },
        isEmpty = state.isEmpty && !state.isLoading,
        bottomContentPadding = extraBottom + Interval.ListEdgeContentPadding,
        emptyContent = {
            Text(
                text = stringResource(R.string.no_diary),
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
                    val message =
                        "确认要删除`${CustomDateTimeFormatter.LocalDate.format(item.diary.diaryDate)}`的日记吗？"
                    diaryDeleteRequest = DiaryDeleteRequest(
                        message = message,
                        onConfirm = {
                            vm.deleteDiary(item.diary, context)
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
        val message = rememberMarkdownState(it.message)
        MarkdownDialog(
            onDismiss = { diaryDeleteRequest = null },
            onConfirm = it.onConfirm,
            title = stringResource(R.string.delete_diary),
            message = message,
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
    onHighlightFinished: () -> Unit,
    onChangeDate: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current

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
    val roleRules = remember(context, highlightColor) {
        RoleRichText.rules(highlightColor) { roleId ->
            // TODO:角色输入界面重构后，修改此处的导航逻辑
            context.startActivity(
                Intent(context, RoleInputActivity::class.java).apply {
                    putExtra(RoleRichText.key, roleId.toLong())
                }
            )
        }
    }
    val annotated = rememberRichText(
        text = item.paragraphFragment,
        rules = roleRules,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = Interval.AdjacentPadding)
    ) {
        PressableCard(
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
                    text = "${item.charCount}字",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
        }

        // 长按菜单：DropdownMenu
        Box(
            modifier = Modifier
                .offset {
                    IntOffset(
                        pointOffset.x.roundToInt(),
                        pointOffset.y.roundToInt()
                    )
                }
                .size(0.dp)
        ) {
            LargeRadiusDropdownMenu(
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                DropdownMenuItem(
                    text = { Text(stringResource(R.string.modify_date)) },
                    onClick = {
                        expanded = false
                        onChangeDate()
                    },
                    shape = MenuDefaults.leadingItemShape
                )
                DropdownMenuItem(
                    text = {
                        Text(
                            text = stringResource(R.string.delete_diary),
                            color = MaterialTheme.colorScheme.error
                        )
                    },
                    onClick = {
                        expanded = false
                        onDelete()
                    },
                    shape = MenuDefaults.trailingItemShape
                )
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
        )
    }
}