package com.wanderer.journal.ui.pages.statistics

import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRowDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.SaveableStateHolder
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleStartEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.services.YearStatistics
import com.wanderer.journal.helpers.BiometricHelper
import com.wanderer.journal.ui.components.rememberBlurTopBarStyle
import com.wanderer.journal.ui.components.screen.BlurLargeTopAppBar
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.navigation.back.LocalScreenEntering
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import java.time.Duration
import java.time.ZonedDateTime
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlin.time.Duration.Companion.milliseconds

@Composable
fun StatisticsScreen(
    onNavigateBack: () -> Unit,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
    viewModel: StatisticsViewModel = statisticsViewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val allowed by viewModel.includePrivate.collectAsState()
    val report = state.report?.takeIf { state.includePrivate == allowed }
    val pager = rememberPagerState { 4 }
    val lists = List(4) { rememberLazyListState() }
    // 持有各页的可保存状态，页面因数据刷新暂时离开组合时仍能恢复图表与筛选状态。
    val savedItems = rememberSaveableStateHolder()
    val scope = rememberCoroutineScope()
    val snack = remember { SnackbarHostState() }
    val haze = rememberHazeState()
    val blurStyle = rememberBlurTopBarStyle()
    val scroll = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(rememberTopAppBarState())
    val entering = LocalScreenEntering.current
    var appeared by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(entering) { if (!entering) appeared = true }
    val entryAlpha by animateFloatAsState(if (appeared) 1f else 0f, tween(160), label = "Statistics")
    val currentList = lists[pager.currentPage]
    val yearIndex = if (pager.currentPage == 0 && report != null) overviewYearIndex(report) else 0
    val yearHidden by remember(currentList, yearIndex) {
        derivedStateOf {
            currentList.firstVisibleItemIndex > yearIndex ||
                currentList.layoutInfo.visibleItemsInfo.none { it.index == yearIndex && it.offset + it.size > 0 }
        }
    }
    var sheet by remember(report, allowed) { mutableStateOf<StatSheet?>(null) }
    var navigating by remember { mutableStateOf(false) }
    val gone = stringResource(R.string.jstat_gone)
    val failure = stringResource(R.string.jstat_error)
    val currentRead by rememberUpdatedState(onSkipToRead)
    val actions = remember(report, allowed, gone, failure) {
        StatActions(
            read = { date ->
                if (!navigating) {
                    navigating = true
                    sheet = null
                    scope.launch {
                        try {
                            if (viewModel.canRead(date)) currentRead(ScreenNavKey.Read(date))
                            else snack.showSnackbar(gone)
                        } catch (cancelled: CancellationException) {
                            throw cancelled
                        } catch (_: Exception) {
                            snack.showSnackbar(failure)
                        } finally {
                            navigating = false
                        }
                    }
                }
            },
            open = { sheet = it },
            dismiss = { sheet = null },
        )
    }

    LifecycleStartEffect(viewModel) {
        val clock = scope.launch {
            while (true) {
                viewModel.refreshDate()
                val now = ZonedDateTime.now()
                val midnight = now.toLocalDate().plusDays(1).atStartOfDay(now.zone)
                delay(Duration.between(now, midnight).toMillis().coerceAtLeast(100).milliseconds)
            }
        }
        onStopOrDispose {
            clock.cancel()
            viewModel.setPrivateAccess(false)
        }
    }
    val changed = stringResource(R.string.jstat_changed, report?.year.toString())
    LaunchedEffect(report) {
        if (report != null && state.yearRemoved) {
            viewModel.selectYear(report.year)
            scope.launch { snack.showSnackbar(changed) }
        }
    }

    val window = LocalWindowInfo.current.containerSize
    val density = LocalDensity.current
    val compact = window.height < with(density) { 480.dp.roundToPx() }
    val side = if (window.width < with(density) { 360.dp.roundToPx() }) 12.dp else 16.dp
    val tabs = listOf(R.string.jstat_overview, R.string.jstat_habits, R.string.jstat_emotions, R.string.jstat_memories)
    val color = MaterialTheme.colorScheme.primary
    Scaffold(
        snackbarHost = { SnackbarHost(snack) },
        topBar = {
            Column {
                val back: @Composable () -> Unit = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.common_back_button_content_desc))
                    }
                }
                val controls: @Composable RowScope.() -> Unit = {
                    if (report != null) {
                        AnimatedVisibility(yearHidden, enter = fadeIn(tween(120)), exit = fadeOut(tween(120))) {
                            val desc = stringResource(R.string.jstat_select_year)
                            TextButton(
                                onClick = { scope.launch { currentList.animateScrollToItem(yearIndex) } },
                                modifier = Modifier.semantics { contentDescription = desc },
                            ) { Text(yearLabel(report.year)) }
                        }
                    }
                    PrivateAction(allowed, viewModel, snack)
                }
                if (compact) {
                    TopAppBar(title = { Text(stringResource(R.string.stats_diary_title)) },
                        navigationIcon = back, actions = controls)
                } else {
                    BlurLargeTopAppBar(
                        hazeState = haze, title = { Text(stringResource(R.string.stats_diary_title)) },
                        navigationIcon = back, actions = controls, scrollBehavior = scroll,
                    )
                }
                PrimaryTabRow(
                    selectedTabIndex = pager.currentPage,
                    indicator = {},
                    // 大标题模式下标签栏与顶栏共用同一毛玻璃效果，避免内容在标签栏下方直接消失。
                    containerColor = if (compact) TabRowDefaults.primaryContainerColor else Color.Transparent,
                    modifier = Modifier
                        .then(
                            if (compact) Modifier
                            else Modifier.hazeBlur(input = HazeInput.Sources(haze), style = blurStyle)
                        )
                        .drawWithContent {
                            drawContent()
                            val index = pager.currentPage + pager.currentPageOffsetFraction
                            val fraction = (index + .5f) / tabs.size
                            val center = size.width * if (layoutDirection == LayoutDirection.Ltr) fraction else 1 - fraction
                            drawRoundRect(color, Offset(center - 16.dp.toPx(), size.height - 3.dp.toPx()),
                                Size(32.dp.toPx(), 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                        },
                ) {
                    tabs.forEachIndexed { i, id ->
                        Tab(
                            selected = pager.currentPage == i,
                            onClick = {
                                if (pager.currentPage != i) scope.launch { pager.animateScrollToPage(i, animationSpec = tween(260)) }
                            },
                        ) {
                            // 在窄屏上给中英文标签保留完整宽度，字号放大时允许标签栏增高。
                            Box(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(vertical = 8.dp),
                                contentAlignment = Alignment.Center) {
                                Text(stringResource(id), style = MaterialTheme.typography.labelLarge,
                                    textAlign = androidx.compose.ui.text.style.TextAlign.Center)
                            }
                        }
                    }
                }
            }
        },
    ) { padding ->
        val container = Modifier.fillMaxSize().graphicsLayer { alpha = entryAlpha }.hazeSource(haze)
            .then(if (compact) Modifier else Modifier.nestedScroll(scroll.nestedScrollConnection))
        if (!entering) {
            CompositionLocalProvider(LocalStats provides actions, LocalYear provides (report?.year ?: 0)) {
                HorizontalPager(pager, container, verticalAlignment = Alignment.Top) { index ->
                    val list = lists[index]
                    val active = index == pager.settledPage && !pager.isScrollInProgress
                    CompositionLocalProvider(LocalChartsActive provides active) {
                        Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
                            // 占位内容不复用真实列表的 state，以免加载时把返回位置重置到第一行。
                            when {
                                state.failed -> Box(Modifier.align(Alignment.TopCenter).padding(padding).padding(side)) {
                                    LoadError(viewModel::retry)
                                }
                                report == null -> Box(Modifier.align(Alignment.TopCenter).padding(padding).padding(side)) {
                                    StatPlaceholder()
                                }
                                else -> StatisticsPage(index, list, report, allowed, viewModel, PaddingValues(
                                    start = side, end = side, top = padding.calculateTopPadding() + 12.dp,
                                    bottom = padding.calculateBottomPadding() + 16.dp,
                                ), savedItems)
                            }
                        }
                    }
                }
                sheet?.let { SheetContent(it, actions.dismiss) }
            }
        }
    }
}

@Composable
private fun StatisticsPage(
    page: Int,
    list: LazyListState,
    report: YearStatistics,
    allowed: Boolean,
    viewModel: StatisticsViewModel,
    padding: PaddingValues,
    savedItems: SaveableStateHolder,
) {
    var ready by remember(report, page) { mutableStateOf(page != 1 && page != 2) }
    var lastYear by rememberSaveable { mutableIntStateOf(report.year) }
    val alpha = remember { Animatable(1f) }
    LaunchedEffect(page, report) {
        if (!ready) {
            withContext(Dispatchers.Default) {
                if (page == 1) report.habits else report.emotions
            }
            ready = true
        }
        if (lastYear != report.year) {
            lastYear = report.year
            alpha.snapTo(.35f)
        }
        alpha.animateTo(1f, tween(180))
    }
    if (!ready) {
        Box(Modifier.fillMaxSize().padding(padding)) { StatPlaceholder() }
        return
    }
    CompositionLocalProvider(LocalAnnualAlpha provides alpha.asState()) {
        savedItems.SaveableStateProvider(page) {
            LazyColumn(
                state = list,
                modifier = Modifier.widthIn(max = 680.dp).fillMaxSize(),
                contentPadding = padding,
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                if (page == 0) overviewHeader(report)
                item("years") {
                    Years(report, list, if (page == 0) overviewYearIndex(report) else 0, allowed, viewModel::selectYear)
                }
                when (page) {
                    0 -> overviewCards(report, list)
                    1 -> habitCards(report)
                    2 -> emotionCards(report)
                    3 -> memoryCards(report, viewModel)
                }
            }
        }
    }
}

@Composable
private fun Years(
    report: YearStatistics, list: LazyListState, index: Int,
    allowed: Boolean, choose: (Int) -> Unit,
) {
    Column {
        val scope = rememberCoroutineScope()
        MemoryPixelYearSelector(report.pixels.years, report.year, choose) {
            val offset = list.layoutInfo.visibleItemsInfo.firstOrNull { it.index == index }?.offset
            if (offset != null && offset < 0) scope.launch { list.scrollToItem(index) }
        }
        Caption(if (allowed) stringResource(R.string.jstat_private_on) else stringResource(R.string.jstat_visibility))
    }
}

@Composable
private fun PrivateAction(allowed: Boolean, model: StatisticsViewModel, snack: SnackbarHostState) {
    val activity = LocalActivity.current as? FragmentActivity ?: return
    val owner = LocalLifecycleOwner.current
    val title = if (allowed) stringResource(R.string.jstat_lock) else stringResource(R.string.jstat_unlock)
    val scope = rememberCoroutineScope()
    IconButton(onClick = {
        if (allowed) model.setPrivateAccess(false)
        else BiometricHelper.showBiometricPrompt(activity, title, callback = object : BiometricPrompt.AuthenticationCallback() {
            override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                if (owner.lifecycle.currentState.isAtLeast(Lifecycle.State.STARTED)) model.setPrivateAccess(true)
            }
            override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                if (errorCode != BiometricPrompt.ERROR_USER_CANCELED && errorCode != BiometricPrompt.ERROR_CANCELED) {
                    scope.launch { snack.showSnackbar(errString.toString()) }
                }
            }
        })
    }) {
        Icon(painterResource(if (allowed) R.drawable.outline_visibility_24 else R.drawable.outline_visibility_off_24), title)
    }
}
