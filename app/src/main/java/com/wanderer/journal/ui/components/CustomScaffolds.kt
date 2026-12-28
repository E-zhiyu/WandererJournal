package com.wanderer.journal.ui.components

import android.annotation.SuppressLint
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyItemScope
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.CircularProgressIndicator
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
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.wanderer.journal.R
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

/** 带返回按钮的大标题顶栏。搜索时切换为单行顶栏，避免同时创建两个输入框。 */
@Composable
fun BlurLargeTopAppBar(
    hazeState: HazeState,
    title: String,
    onNavigateBack: (() -> Unit)?,
    scrollBehavior: TopAppBarScrollBehavior,
    searchField: (@Composable () -> Unit)? = null,
    actions: @Composable RowScope.() -> Unit = {},
) {
    val navigationIcon: @Composable () -> Unit = {
        if (onNavigateBack != null) {
            IconButton(onClick = onNavigateBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.btn_back))
            }
        }
    }
    if (searchField == null) {
        BlurLargeTopAppBar(
            hazeState = hazeState,
            title = { Text(title) },
            navigationIcon = navigationIcon,
            actions = actions,
            scrollBehavior = scrollBehavior,
        )
    } else {
        BlurTopAppBar(
            hazeState = hazeState,
            title = searchField,
            navigationIcon = navigationIcon,
            actions = actions,
        )
    }
}

/**
 * 带有毛玻璃 LargeTopAppBar 的懒加载列表界面脚手架。
 *
 * 加载时优先展示 [loadingContent]，加载完成后根据 [isEmpty] 展示 [emptyContent] 或列表。
 *
 * @param onNavigateBack 返回回调
 * @param title 界面标题
 * @param snackHostState snackBar 状态
 * @param actions 标题栏的操作图标布局
 * @param floatingActionButton FAB 按钮
 * @param topbarScrollBehavior 自定义标题栏的滚动行为
 * @param listState 自定义 LazyColumn 的列表状态
 * @param isEmpty 列表元素是否为空
 * @param useDefaultTopPadding LazyColumn 中是否使用默认的顶部内边距
 * @param bottomContentPadding LazyColumn 底部额外预留的内边距（如底栏高度）
 * @param emptyContent 列表为空时的内容
 * @param isLoading 是否正在加载列表
 * @param loadingContent 加载时的内容，默认为居中的圆形进度条
 * @param searchField 非空时用单行搜索框替代可折叠标题
 * @param hasStickyHeaders 让粘性头部停在顶栏下方，其他列表项仍可滚入顶栏背后
 * @param content 列表内容
 */
@Composable
fun LazyLargeTopAppBarScaffold(
    modifier: Modifier = Modifier,
    onNavigateBack: (() -> Unit)? = null,
    title: String,
    snackHostState: @Composable (() -> Unit) = {},
    actions: @Composable RowScope.() -> Unit = {},
    floatingActionButton: @Composable () -> Unit = {},
    topbarScrollBehavior: TopAppBarScrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    ),
    listState: LazyListState = rememberLazyListState(),
    isEmpty: Boolean = false,
    useDefaultTopPadding: Boolean = true,
    bottomContentPadding: Dp = Interval.ListEdgeContentPadding,
    emptyContent: @Composable BoxScope.() -> Unit = {},
    isLoading: Boolean = false,
    loadingContent: @Composable BoxScope.() -> Unit = {
        CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
    },
    searchField: (@Composable () -> Unit)? = null,
    hasStickyHeaders: Boolean = false,
    content: LazyListScope.() -> Unit
) {
    val hazeState = rememberHazeState()

    Scaffold(
        topBar = {
            BlurLargeTopAppBar(
                hazeState = hazeState,
                title = title,
                onNavigateBack = onNavigateBack,
                searchField = searchField,
                actions = actions,
                scrollBehavior = topbarScrollBehavior
            )
        },
        floatingActionButton = floatingActionButton,
        snackbarHost = snackHostState
    ) { innerPadding ->
        val extraTopPadding = if (useDefaultTopPadding) Interval.DefaultPadding else 0.dp
        // 列表需要覆盖顶栏背后的区域，只有加载和空状态在顶栏下方居中。
        val contentModifier = if (hasStickyHeaders) {
            val direction = LocalLayoutDirection.current
            Modifier
                .padding(
                    start = innerPadding.calculateStartPadding(direction),
                    end = innerPadding.calculateEndPadding(direction),
                    top = if (isLoading || isEmpty) innerPadding.calculateTopPadding() else 0.dp,
                )
                .consumeWindowInsets(innerPadding)
        } else {
            Modifier
        }
        val scrollModifier = if (searchField == null) {
            Modifier.nestedScroll(topbarScrollBehavior.nestedScrollConnection)
        } else {
            Modifier.imePadding()
        }

        Box(
            modifier = modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .then(contentModifier)
                .then(scrollModifier)
        ) {
            when {
                isLoading -> loadingContent()
                isEmpty -> emptyContent()
                else -> LazyColumn(
                    state = listState,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = Interval.SidePadding),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    contentPadding = PaddingValues(
                        bottom = innerPadding.calculateBottomPadding() + bottomContentPadding,
                        top = innerPadding.calculateTopPadding() + extraTopPadding,
                    ),
                ) {
                    if (hasStickyHeaders) {
                        TopBarListScope(this, listState, extraTopPadding).content()
                    } else {
                        content()
                    }
                }
            }
        }
    }
}

/**
 * 列表通过 contentPadding 预留顶栏高度时，让粘性头部停在顶栏下方。
 * [extraTopPadding] 是顶部内边距中除顶栏高度以外的间距。
 */
internal class TopBarListScope(
    private val list: LazyListScope,
    private val state: LazyListState,
    private val extraTopPadding: Dp = 0.dp,
) : LazyListScope by list {
    private data class HeaderType(val contentType: Any?)

    override fun stickyHeader(
        key: Any?,
        contentType: Any?,
        content: @Composable LazyItemScope.(Int) -> Unit,
    ) {
        list.stickyHeader(key, HeaderType(contentType)) { index ->
            val itemScope = this
            Box(modifier = this@TopBarListScope.headerModifier(index)) {
                itemScope.content(index)
            }
        }
    }

    // 列表项坐标以 contentPadding 之后的位置为零点，滚动时只需重新摆放。
    @SuppressLint("ModifierFactoryExtensionFunction")
    private fun headerModifier(index: Int) = Modifier
        .zIndex(1f)
        .offset {
            val items = state.layoutInfo.visibleItemsInfo
            val header = items.firstOrNull { it.index == index } ?: return@offset IntOffset.Zero
            val top = -extraTopPadding.roundToPx()
            if (header.offset >= top) return@offset IntOffset.Zero

            val next = items.firstOrNull { it.index > index && it.contentType is HeaderType }
            IntOffset(0, stickyHeaderTranslationY(header.offset, header.size, top, next?.offset))
        }
}

/** 在 LazyColumn 已计算的位置上补足偏移，下一组接近时给它留出空间。 */
internal fun stickyHeaderTranslationY(
    offset: Int,
    height: Int,
    pinOffset: Int,
    nextHeaderOffset: Int?,
): Int {
    val target = nextHeaderOffset?.let { minOf(pinOffset, it - height) } ?: pinOffset
    return (target - offset).coerceAtLeast(0)
}
