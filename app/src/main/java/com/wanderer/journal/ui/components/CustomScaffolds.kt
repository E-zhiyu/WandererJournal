package com.wanderer.journal.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LargeTopAppBar
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanderer.journal.auxiliary.classes.Interval
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

/**
 * 基础的模糊顶栏容器。
 *
 * 在铺满宽度的容器上应用毛玻璃效果，使绘制在其下方的内容被模糊后透出；
 * 高度、状态栏避让与内部布局由调用方通过 [content] 自定义。
 *
 * @param hazeState 与内容区域模糊源共用的 Haze 状态
 * @param modifier 布局修饰符
 * @param content 顶栏内容
 */
@Composable
fun BlurTopBar(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    content: @Composable BoxScope.() -> Unit,
) {
    val style = rememberBlurTopBarStyle()
    Box(
        modifier = modifier
            .fillMaxWidth()
            .hazeBlur(
                input = HazeInput.Sources(hazeState),
                style = style,
            ),
        content = content,
    )
}

/**
 * 底栏（不含系统导航栏避让部分）额外占据的高度。
 *
 * 当界面内容铺满到系统底栏后方时，可滚动内容底部需要额外预留这段高度，
 * 避免最后一项被底栏遮挡；非主界面情况下默认为 0.dp。
 */
val LocalBottomBarExtraPadding = staticCompositionLocalOf { 0.dp }

/**
 * 带毛玻璃效果的导航底栏（[NavigationBar]）。
 *
 * 容器背景透明，模糊效果完全由 Haze 绘制，因此内容区域需要铺到底栏下方。
 *
 * @param hazeState 与内容区域模糊源共用的 Haze 状态
 * @param modifier 布局修饰符
 * @param content 导航项内容
 */
@Composable
fun BlurNavigationBar(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit,
) {
    val style = rememberBlurBottomBarStyle()
    NavigationBar(
        modifier = modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = style,
        ),
        containerColor = Color.Transparent,
        tonalElevation = 0.dp,
        content = content
    )
}

/**
 * 带毛玻璃效果的大标题顶栏（[LargeTopAppBar]）。
 *
 * 容器背景透明，模糊效果完全由 Haze 绘制，因此内容区域需要铺到顶栏下方。
 *
 * @param hazeState 与内容区域模糊源共用的 Haze 状态
 * @param title 标题内容
 * @param modifier 布局修饰符
 * @param navigationIcon 返回等导航图标
 * @param actions 右侧操作图标布局
 * @param scrollBehavior 顶栏滚动行为
 */
@Composable
fun BlurLargeTopAppBar(
    hazeState: HazeState,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
    scrollBehavior: TopAppBarScrollBehavior? = null,
) {
    val style = rememberBlurTopBarStyle()
    LargeTopAppBar(
        title = title,
        modifier = modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = style,
        ),
        navigationIcon = navigationIcon,
        actions = actions,
        scrollBehavior = scrollBehavior,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
        )
    )
}

/**
 * 带毛玻璃效果的普通高度顶栏（[TopAppBar]）。
 *
 * @param hazeState 与内容区域模糊源共用的 Haze 状态
 * @param modifier 布局修饰符
 * @param navigationIcon 返回等导航图标
 * @param title 标题内容
 * @param actions 右侧操作图标布局
 */
@Composable
fun BlurTopAppBar(
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    navigationIcon: @Composable () -> Unit = {},
    title: @Composable () -> Unit = {},
    actions: @Composable RowScope.() -> Unit = {},
) {
    val style = rememberBlurTopBarStyle()
    TopAppBar(
        title = title,
        modifier = modifier.hazeBlur(
            input = HazeInput.Sources(hazeState),
            style = style,
        ),
        navigationIcon = navigationIcon,
        actions = actions,
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.Transparent,
            scrolledContainerColor = Color.Transparent,
        )
    )
}

/**
 * 带有 LargeTopAppBar 且包含 LazyColumn 的脚手架
 *
 * 顶栏使用毛玻璃效果，列表内容绘制在顶栏下方，滚动时从顶栏下面穿过。
 *
 * @param onNavigateBack 返回回调
 * @param title 界面标题
 * @param snackHostState snackBar 状态
 * @param actions 标题栏的操作图标布局
 * @param floatingActionButton FAB 按钮
 * @param useDefaultTopPadding LazyColumn 中是否使用默认的顶部内边距
 * @param bottomContentPadding LazyColumn 底部额外预留的内边距（如底栏高度）
 * @param content 列表内容
 */
@Composable
fun LazyLargeTopAppBarScaffold(
    onNavigateBack: (() -> Unit)? = null,
    title: String,
    snackHostState: @Composable (() -> Unit) = {},
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    useDefaultTopPadding: Boolean = true,
    bottomContentPadding: Dp = 0.dp,
    content: LazyListScope.() -> Unit
) {
    val scrollState = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    )
    val hazeState = rememberHazeState()

    Scaffold(
        topBar = {
            BlurLargeTopAppBar(
                hazeState = hazeState,
                title = { Text(title) },
                navigationIcon = {
                    onNavigateBack?.let {
                        IconButton(onClick = it) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                actions = actions,
                scrollBehavior = scrollState
            )
        },
        floatingActionButton = floatingActionButton,
        snackbarHost = snackHostState
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .nestedScroll(scrollState.nestedScrollConnection)
                .padding(horizontal = Interval.SidePadding),
            horizontalAlignment = Alignment.CenterHorizontally,
            contentPadding = PaddingValues(
                bottom = innerPadding.calculateBottomPadding() + bottomContentPadding,
                top = innerPadding.calculateTopPadding() +
                        if (useDefaultTopPadding) Interval.DefaultPadding else 0.dp
            )
        ) {
            content()
        }
    }
}

/**
 * 带有 LargeTopAppBar 的列表界面脚手架
 *
 * 顶栏使用毛玻璃效果，列表内容绘制在顶栏下方，滚动时从顶栏下面穿过。
 *
 * @param onNavigateBack 返回回调
 * @param title 界面标题
 * @param snackHostState snackBar 状态
 * @param actions 标题栏的操作图标布局
 * @param floatingActionButton FAB 按钮
 * @param topbarScrollBehavior 自定义标题栏的滚动行为
 * @param listState 自定义 LazyColumn 的列表状态
 * @param isEmpty 列表元素是否为空
 * @param bottomContentPadding LazyColumn 底部额外预留的内边距（如底栏高度）
 * @param emptyContent 列表为空时的内容
 * @param content 列表不为空时的内容
 */
// TODO:与上面的函数进行合并
@Composable
fun LargeTopAppBarListScaffold(
    onNavigateBack: (() -> Unit)? = null,
    title: String,
    snackHostState: @Composable (() -> Unit) = {},
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    topbarScrollBehavior: TopAppBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    ),
    listState: LazyListState = rememberLazyListState(),
    isEmpty: Boolean,
    bottomContentPadding: Dp = 0.dp,
    emptyContent: @Composable BoxScope.() -> Unit,
    content: LazyListScope.() -> Unit
) {
    val hazeState = rememberHazeState()

    Scaffold(
        topBar = {
            BlurLargeTopAppBar(
                hazeState = hazeState,
                title = { Text(title) },
                navigationIcon = {
                    onNavigateBack?.let {
                        IconButton(onClick = it) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back"
                            )
                        }
                    }
                },
                actions = actions,
                scrollBehavior = topbarScrollBehavior
            )
        },
        floatingActionButton = floatingActionButton,
        snackbarHost = snackHostState
    ) { innerPadding ->
        Box(
            modifier = Modifier.fillMaxSize()
        ) {
            if (isEmpty) {
                emptyContent()
            } else {
                LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .hazeSource(hazeState)
                        .nestedScroll(topbarScrollBehavior.nestedScrollConnection)
                        .padding(horizontal = Interval.SidePadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    contentPadding = PaddingValues(
                        top = innerPadding.calculateTopPadding() + Interval.DefaultPadding,
                        bottom = innerPadding.calculateBottomPadding() + bottomContentPadding
                    )
                ) {
                    content()
                }
            }
        }
    }
}
