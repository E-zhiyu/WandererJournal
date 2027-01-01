package com.wanderer.journal.ui.pages.main.home

import android.content.res.Configuration
import android.os.Build
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalLocale
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.constraintlayout.compose.ConstraintLayout
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.ui.components.PressableCard
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.screen.BlurLargeTopAppBar
import com.wanderer.journal.ui.components.screen.LocalBottomBarExtraPadding
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.theme.LocalDateTimeFormats
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.text.NumberFormat
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.random.Random

/** 队首是当前提示，点击时移除它，整轮用完后再洗牌。 */
internal fun nextHomeTipOrder(
    count: Int,
    remaining: IntArray = intArrayOf(),
    random: Random = Random.Default,
): IntArray {
    if (remaining.size > 1) return remaining.copyOfRange(1, remaining.size)

    val order = IntArray(count) { it }
    order.shuffle(random)
    // 避免上一轮的最后一条紧接着再次出现。
    if (count > 1 && order[0] == remaining.firstOrNull()) {
        val other = random.nextInt(1, count)
        order[0] = order[other]
        order[other] = remaining[0]
    }
    return order
}

@Composable
fun HomeScreen(
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
    onSkipToStatistics: () -> Unit,
    onOpenEmotionTagList: () -> Unit,
    onOpenRoleList: () -> Unit,
    onOpenLifeNoteList: () -> Unit,
    vm: HomeViewModel = homeViewModel(),
) {
    val state by vm.uiState.collectAsStateWithLifecycle()
    val formats = LocalDateTimeFormats.current
    val tips = buildList {
        addAll(stringArrayResource(R.array.home_tips))
        if (Build.MANUFACTURER.equals("xiaomi", ignoreCase = true)) {
            addAll(stringArrayResource(R.array.home_xiaomi_tips))
        }
    }.distinct()
    var tipOrder by rememberSaveable(tips) { mutableStateOf(nextHomeTipOrder(tips.size)) }
    val tip = tipOrder.firstOrNull()?.let(tips::getOrNull)

    // 统一弹错误对话框
    var exceptionMessage: String? by remember { mutableStateOf(null) }
    val error by vm.error.collectAsStateWithLifecycle()
    LaunchedEffect(error) {
        error?.let { err ->
            exceptionMessage = err
            vm.consumeError()
        }
    }

    // 折叠滚动行为，对应原 CollapsingToolbarLayout
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    )
    val hazeState = rememberHazeState()

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        topBar = {
            BlurLargeTopAppBar(
                hazeState = hazeState,
                title = { Text(stringResource(R.string.common_nav_home)) },
                scrollBehavior = scrollBehavior
            )
        },
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .nestedScroll(scrollBehavior.nestedScrollConnection)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = Interval.SidePadding),
        ) {
            // 顶部留出顶栏的高度，内容滚动时从顶栏下方穿过
            Spacer(Modifier.height(innerPadding.calculateTopPadding() + Interval.DefaultPadding))

            // 随机提示卡片
            PressableCard(
                onClick = { tipOrder = nextHomeTipOrder(tips.size, tipOrder) },
                onClickLabel = stringResource(R.string.a11y_next_tip),
                normalRadius = Radius.SingleArray,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = tip?.let { stringResource(R.string.home_tip_format, it) }.orEmpty(),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(10.dp)
                        .animateContentSize(),
                    style = MaterialTheme.typography.bodyMedium,
                )
            }
            Spacer(Modifier.height(Interval.DefaultPadding))

            // 日期卡片
            PressableCard(
                onClick = {
                    onSkipToRead(ScreenNavKey.Read())
                },
                normalRadius = Radius.TopArray,
                modifier = Modifier.fillMaxWidth(),
            ) {
                ConstraintLayout(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 20.dp),
                ) {
                    val [startDateText, startDateTitle, diffText, diffTitle] = createRefs()
                    Text(
                        text = state.startDate?.let { date ->
                            stringResource(
                                R.string.home_start_date_format,
                                date.format(formats.date),
                                date.format(formats.weekday)
                            )
                        } ?: stringResource(R.string.common_label_not_applicable),
                        style = MaterialTheme.typography.headlineSmall,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.constrainAs(startDateText) {
                            top.linkTo(parent.top)
                            start.linkTo(startDateTitle.start)
                            end.linkTo(startDateTitle.end)
                            bottom.linkTo(startDateTitle.top)
                        },
                    )
                    Text(
                        text = stringResource(R.string.home_start_date),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.constrainAs(startDateTitle) {
                            top.linkTo(startDateText.bottom)
                            bottom.linkTo(parent.bottom)
                            start.linkTo(parent.start)
                            end.linkTo(diffTitle.start)
                        },
                    )
                    Text(
                        text = state.startDate?.let { date ->
                            stringResource(
                                R.string.home_day_count,
                                ChronoUnit.DAYS.between(date, LocalDate.now())
                            )
                        } ?: stringResource(R.string.common_label_not_applicable),
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.constrainAs(diffText) {
                            top.linkTo(parent.top)
                            start.linkTo(diffTitle.start)
                            end.linkTo(diffTitle.end)
                            bottom.linkTo(diffTitle.top)
                        },
                    )
                    Text(
                        text = stringResource(R.string.home_days_since_start),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.outline,
                        modifier = Modifier.constrainAs(diffTitle) {
                            bottom.linkTo(startDateTitle.bottom)
                            start.linkTo(startDateTitle.end)
                            end.linkTo(parent.end)
                            top.linkTo(diffText.bottom)
                        },
                    )
                }
            }
            Spacer(Modifier.height(1.dp))

            // 日记 + 段落 两列卡片
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Interval.AdjacentPadding)
            ) {
                StatCard(
                    value = state.diaryCount,
                    title = stringResource(R.string.home_diary_count),
                    normalRadius = Radius.MiddleArray,
                    onClick = onSkipToStatistics,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    value = state.paragraphCount,
                    title = stringResource(R.string.home_paragraph_count),
                    normalRadius = Radius.MiddleArray,
                    onClick = onSkipToStatistics,
                    modifier = Modifier.weight(1f),
                )
            }
            Spacer(Modifier.height(1.dp))

            // 情绪 / 角色 / 认知 三列
            Row(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(Interval.AdjacentPadding)
            ) {
                StatCard(
                    value = state.emotionTagCount,
                    title = stringResource(R.string.emotion_tag_title),
                    normalRadius = arrayOf(Radius.Small, Radius.Small, Radius.Large, Radius.Small),
                    onClick = onOpenEmotionTagList,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    value = state.roleCount,
                    title = stringResource(R.string.role_title),
                    normalRadius = Radius.MiddleArray,
                    onClick = onOpenRoleList,
                    modifier = Modifier.weight(1f),
                )
                StatCard(
                    value = state.lifeNoteCount,
                    title = stringResource(R.string.life_note_title),
                    normalRadius = arrayOf(Radius.Small, Radius.Small, Radius.Small, Radius.Large),
                    onClick = onOpenLifeNoteList,
                    modifier = Modifier.weight(1f),
                )
            }
            // 把安全区和底栏留白放在滚动内容末尾，卡片仍能从毛玻璃下方经过。
            val bottomPadding = innerPadding.calculateBottomPadding() +
                    LocalBottomBarExtraPadding.current + Interval.DefaultPadding + Interval.ListEdgeContentPadding
            Spacer(Modifier.height(bottomPadding))
        }
    }

    // 错误信息对话框
    exceptionMessage?.let {
        ExceptionDialog(
            { exceptionMessage = null },
            exceptionMessage ?: ""
        )
    }
}

@Composable
private fun StatCard(
    modifier: Modifier = Modifier,
    value: Int?,
    title: String,
    normalRadius: Array<Dp>,
    onClick: () -> Unit,
) {
    PressableCard(
        onClick = { _ -> onClick() },
        modifier = modifier,
        normalRadius = normalRadius
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center,
        ) {
            val locale = LocalLocale.current.platformLocale
            val numberFormat = remember(locale) { NumberFormat.getIntegerInstance(locale) }
            Text(
                text = value?.let { numberFormat.format(it) }
                    ?: stringResource(R.string.common_symbol_infinity),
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
private fun HomeScreenPreview() {
    MaterialAppTheme {
        HomeScreen(
            onSkipToRead = {},
            onSkipToStatistics = {},
            onOpenEmotionTagList = {},
            onOpenRoleList = {},
            onOpenLifeNoteList = {},
        )
    }
}
