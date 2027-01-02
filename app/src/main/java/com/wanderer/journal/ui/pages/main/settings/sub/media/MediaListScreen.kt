package com.wanderer.journal.ui.pages.main.settings.sub.media

import android.content.res.Configuration
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SplitButtonDefaults
import androidx.compose.material3.SplitButtonLayout
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberTopAppBarState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import coil3.compose.AsyncImage
import coil3.imageLoader
import coil3.request.ImageRequest
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.data.save.db.daos.MediaReference
import com.wanderer.journal.helpers.file.MediaFileInfo
import com.wanderer.journal.helpers.file.imagePickerRequest
import com.wanderer.journal.helpers.text.shortenFileSize
import com.wanderer.journal.ui.components.screen.BlurLargeTopAppBar
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.components.dropdown.ActionMenuItem
import com.wanderer.journal.ui.components.dropdown.DeleteMenuItem
import com.wanderer.journal.ui.components.dropdown.LargeRadiusDropdownMenu
import com.wanderer.journal.ui.components.dropdown.SelectableMenuOption
import com.wanderer.journal.ui.components.dropdown.TouchPositionDropdownMenu
import com.wanderer.journal.ui.navigation.ParagraphTarget
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.navigation.SharedElementTransition
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import com.wanderer.journal.ui.pages.media.MediaGridGeometry
import com.wanderer.journal.ui.pages.media.rememberMediaGridGeometry
import com.wanderer.journal.ui.pages.media.sharedElementFrom
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.launch
import java.time.LocalDate

@Composable
fun MediaListScreen(
    onNavigateBack: () -> Unit,
    onSkipToRead: (ScreenNavKey.Read) -> Unit,
    onSkipToFullScreenMedia: (ScreenNavKey.FullScreenMedia, SharedElementTransition) -> Unit,
    viewModel: MediaListViewModel = viewModel(),
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackHostState = remember { SnackbarHostState() }

    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    var showOnlyUnreferenced by rememberSaveable { mutableStateOf(false) }  // 是否仅显示未关联的媒体
    var compressTarget by remember { mutableStateOf<MediaListItem?>(null) } // 需要压缩的目标
    var deleteTarget by remember { mutableStateOf<MediaListItem?>(null) }   // 需要删除的目标
    var errorMessage by remember { mutableStateOf<String?>(null) }          // 错误提示信息

    // 系统选图期间网格可能重排或重建，按 URI 记住原文件，不能按下标替换。
    var replaceTarget by rememberSaveable { mutableStateOf<Uri?>(null) }
    val picker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { selected ->
        val original = replaceTarget
        replaceTarget = null
        if (original != null && selected != null) viewModel.prepareReplacement(original, selected)
    }

    // 从详情退回大图时，列表会先作为隐藏的下层重建。等它真正回到栈顶再扫描目录。
    val isTop = LocalIsTopNavScreen.current
    var refreshed by remember(viewModel) { mutableStateOf(false) }
    LaunchedEffect(viewModel, isTop) {
        if (isTop && !refreshed) {
            refreshed = true
            viewModel.refresh()
        }
    }

    // ViewModel 加载失败时显示错误对话框
    LaunchedEffect(isTop, uiState.error) {
        if (!isTop) return@LaunchedEffect
        uiState.error?.let { error ->
            errorMessage = error.localizedMessage ?: error.toString()
            viewModel.clearError()
        }
    }

    val tipCompressSuccess = stringResource(R.string.media_compress_success)
    val tipOriginalRetained = stringResource(R.string.media_compress_original_retained)

    uiState.message?.let { id ->
        val message = stringResource(id)
        LaunchedEffect(message) {
            snackHostState.showSnackbar(message)
            viewModel.clearMessage()
        }
    }

    /**
     * 打开全屏媒体查看界面。
     *
     * [transition] 描述「从哪一格展开、退场回哪一格」，由列表按网格几何算出来；
     * 传下去之后这一层就是共享元素转场，进场与退场都由场景接管。
     */
    val openMedia: (Int, List<MediaListItem>, SharedElementTransition) -> Unit =
        { index, itemList, transition ->
            val uriStrings = itemList.map { it.info.uri.toString() }
            val route = ScreenNavKey.FullScreenMedia(uriStrings, index)
            onSkipToFullScreenMedia(route, transition)
        }

    // 主内容
    MediaListContent(
        uiState = uiState,
        showOnlyUnreferenced = showOnlyUnreferenced,
        onToggleUnreferencedFilter = { showOnlyUnreferenced = it },
        onNavigateBack = onNavigateBack,
        onRefresh = viewModel::refresh,
        onSelectOrdering = viewModel::setOrdering,
        onSetAscending = viewModel::setAscending,
        onOpenMedia = openMedia,
        onReplaceMedia = {
            replaceTarget = it.info.uri
            picker.launch(imagePickerRequest())
        },
        onViewInDiary = { reference ->
            val target = ParagraphTarget(
                id = reference.paragraphId,
                hidden = reference.privacyType == ParagraphPrivacyType.HIDE_FROM_LIST.ordinal,
            )
            onSkipToRead(ScreenNavKey.Read(reference.diaryDate, target))
        },
        onCompressMedia = { compressTarget = it },
        onDeleteMedia = { deleteTarget = it },
        snackHostState = snackHostState,
    )

    uiState.replacement?.let { replacement ->
        MediaReplacementDialog(
            state = replacement,
            onConfirm = viewModel::confirmReplacement,
            onDismiss = viewModel::cancelReplacement,
        )
    }

    // 压缩对话框，包含压缩质量设置
    compressTarget?.let { target ->
        ImageCompressionDialog(
            file = target.info,
            onDismiss = { compressTarget = null },
            onCompressed = { originalRemoved ->
                compressTarget = null
                // 同格式覆盖或换扩展名后，清除旧图缓存并重新查询媒体引用。
                context.imageLoader.memoryCache?.let { cache ->
                    cache.keys.filter { it.key == target.info.uri.toString() }
                        .forEach { cache.remove(it) }
                }
                viewModel.refresh()
                scope.launch {
                    snackHostState.showSnackbar(if (originalRemoved) tipCompressSuccess else tipOriginalRetained)
                }
            }
        )
    }

    // 删除确认对话框
    deleteTarget?.let {
        MessageDialog(
            onDismiss = { deleteTarget = null },
            onConfirm = {
                viewModel.onDeleteMedia(it)
                viewModel.refresh()
                deleteTarget = null
            },
            title = stringResource(R.string.media_delete_title),
            message = stringResource(R.string.media_delete_message)
        )
    }

    // 异常对话框
    errorMessage?.let { message ->
        ExceptionDialog(
            onDismiss = { errorMessage = null },
            message = message,
        )
    }
}

/**
 * 媒体列表的内容部分（不持有 ViewModel，便于 Preview 和测试）。
 */
@Composable
private fun MediaListContent(
    uiState: MediaListUiState,
    showOnlyUnreferenced: Boolean,
    onToggleUnreferencedFilter: (Boolean) -> Unit,
    onNavigateBack: () -> Unit,
    onRefresh: () -> Unit,
    onSelectOrdering: (Ordering) -> Unit,
    onSetAscending: (Boolean) -> Unit,
    onOpenMedia: (Int, List<MediaListItem>, SharedElementTransition) -> Unit,
    onReplaceMedia: (MediaListItem) -> Unit,
    onViewInDiary: (MediaReference) -> Unit,
    onCompressMedia: (MediaListItem) -> Unit,
    onDeleteMedia: (MediaListItem) -> Unit,
    snackHostState: SnackbarHostState,
) {
    val configuration = LocalConfiguration.current
    val columnCount = if (configuration.orientation == Configuration.ORIENTATION_LANDSCAPE) {
        9
    } else {
        4
    }

    val displayedItems = remember(uiState.items, showOnlyUnreferenced) {
        if (showOnlyUnreferenced) {
            uiState.items.filter { it.reference == null }
        } else {
            uiState.items
        }
    }
    val unreferencedCount = remember(uiState.items) {
        uiState.items.count { it.reference == null }
    }

    // 网格几何：每格的位置由格子自己登记，点击时据此构造共享元素转场。
    val gridGeometry = rememberMediaGridGeometry(
        uris = remember(displayedItems) { displayedItems.map { it.info.uri.toString() } },
        columns = columnCount,
        spacing = Interval.AdjacentPadding,
    )

    var orderingMenuExpanded by remember { mutableStateOf(false) }

    val scrollState = TopAppBarDefaults.exitUntilCollapsedScrollBehavior(
        rememberTopAppBarState()
    )
    val hazeState = rememberHazeState()

    Scaffold(
        topBar = {
            BlurLargeTopAppBar(
                hazeState = hazeState,
                title = { Text(stringResource(R.string.media_list)) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.common_back_button_content_desc),
                        )
                    }
                },
                actions = {
                    IconButton(onClick = onRefresh) {
                        Icon(
                            painter = painterResource(R.drawable.outline_refresh_24),
                            contentDescription = stringResource(R.string.media_refresh),
                        )
                    }
                },
                scrollBehavior = scrollState,
            )
        },
        snackbarHost = { SnackbarHost(snackHostState) },
    ) { innerPadding ->
        LazyVerticalGrid(
            modifier = Modifier
                .fillMaxSize()
                .hazeSource(hazeState)
                .nestedScroll(scrollState.nestedScrollConnection)
                .padding(horizontal = Interval.SidePadding),
            columns = GridCells.Fixed(columnCount),
            horizontalArrangement = Arrangement.spacedBy(Interval.AdjacentPadding),
            verticalArrangement = Arrangement.spacedBy(Interval.AdjacentPadding),
            contentPadding = PaddingValues(
                top = innerPadding.calculateTopPadding() + Interval.DefaultPadding,
                bottom = innerPadding.calculateBottomPadding(),
            ),
        ) {
            // 排序、筛选和统计信息
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(
                    modifier = Modifier.animateContentSize()
                ) {
                    SplitButtonLayout(
                        leadingButton = {
                            SplitButtonDefaults.LeadingButton(onClick = {
                                orderingMenuExpanded = true
                            }) {
                                Text(stringResource(uiState.ordering.titleRes))
                            }
                        },
                        trailingButton = {
                            SplitButtonDefaults.TrailingButton(onClick = {
                                orderingMenuExpanded = true
                            }) {
                                Icon(
                                    painter = painterResource(R.drawable.outline_unfold_more_24),
                                    contentDescription = stringResource(R.string.a11y_media_sort_filter),
                                )
                            }

                            LargeRadiusDropdownMenu(
                                expanded = orderingMenuExpanded,
                                onDismissRequest = { orderingMenuExpanded = false },
                            ) {
                                Ordering.entries.forEachIndexed { index, ordering ->
                                    SelectableMenuOption(
                                        selected = ordering == uiState.ordering,
                                        text = stringResource(ordering.titleRes),
                                        icon = ImageVector.vectorResource(ordering.iconRes),
                                        onClick = {
                                            orderingMenuExpanded = false
                                            onSelectOrdering(ordering)
                                        },
                                        shapes = MenuDefaults.itemShape(
                                            index,
                                            Ordering.entries.size,
                                        ),
                                    )
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = Interval.DividerPadding))
                                SelectableMenuOption(
                                    selected = uiState.isAscending,
                                    text = stringResource(R.string.media_order_small_to_large),
                                    icon = ImageVector.vectorResource(R.drawable.outline_arrow_upward_24),
                                    onClick = {
                                        orderingMenuExpanded = false
                                        onSetAscending(true)
                                    },
                                    shapes = MenuDefaults.itemShape(0, 2),
                                )
                                SelectableMenuOption(
                                    selected = !uiState.isAscending,
                                    text = stringResource(R.string.media_order_large_to_small),
                                    icon = ImageVector.vectorResource(R.drawable.outline_arrow_downward_24),
                                    onClick = {
                                        orderingMenuExpanded = false
                                        onSetAscending(false)
                                    },
                                    shapes = MenuDefaults.itemShape(1, 2),
                                )
                                HorizontalDivider(
                                    modifier = Modifier
                                        .padding(vertical = Interval.DividerPadding)
                                )
                                SelectableMenuOption(
                                    selected = showOnlyUnreferenced,
                                    text = stringResource(R.string.media_filter_unlinked_title),
                                    icon = ImageVector.vectorResource(R.drawable.outline_link_off_24),
                                    onClick = {
                                        orderingMenuExpanded = false
                                        onToggleUnreferencedFilter(!showOnlyUnreferenced)
                                    },
                                    shapes = MenuDefaults.itemShape(0, 1),
                                )
                            }
                        },
                    )

                    Spacer(Modifier.height(8.dp))
                    Text(
                        text = stringResource(
                            R.string.media_list_summary,
                            uiState.items.size,
                            unreferencedCount,
                        ),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                    Spacer(Modifier.height(8.dp))
                    if (uiState.isLoading) {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .padding(vertical = Interval.DefaultPadding / 2)
                                .fillMaxWidth()
                        )
                    }
                }
            }

            if (displayedItems.isEmpty() && !uiState.isLoading) {
                item(span = { GridItemSpan(maxLineSpan) }) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 48.dp),
                        contentAlignment = Alignment.Center,
                    ) {
                        Text(
                            text = stringResource(
                                if (showOnlyUnreferenced) {
                                    R.string.media_no_unlinked_message
                                } else {
                                    R.string.media_empty
                                }
                            ),
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            } else {
                itemsIndexed(
                    items = displayedItems,
                    key = { _, item -> item.info.uri.toString() },
                ) { index, item ->
                    MediaGridItem(
                        item = item,
                        geometry = gridGeometry,
                        onClick = {
                            onOpenMedia(
                                index,
                                displayedItems,
                                gridGeometry.sharedElementFrom(item.info.uri.toString()),
                            )
                        },
                        onCompress = { onCompressMedia(item) },
                        onReplace = { onReplaceMedia(item) },
                        onViewInDiary = { item.reference?.let(onViewInDiary) },
                        onDelete = { onDeleteMedia(item) }
                    )
                }
            }
        }
    }
}

/**
 * 单个媒体网格项。
 */
@Composable
private fun MediaGridItem(
    item: MediaListItem,
    geometry: MediaGridGeometry,
    onClick: () -> Unit,
    onCompress: () -> Unit,
    onReplace: () -> Unit,
    onViewInDiary: () -> Unit,
    onDelete: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    var pressPosition by remember { mutableStateOf(Offset.Zero) }

    val uriString = item.info.uri.toString()
    val context = LocalContext.current
    val thumbnail = remember(context, item.info) {
        ImageRequest.Builder(context)
            .data(item.info.uri)
            .memoryCacheKey("media-thumbnail:$uriString:${item.info.size}:${item.info.modifiedTimeStamp}")
            .build()
    }

    // 退出全屏时整页要收缩回这一格：位置随布局实时登记（滚动、旋转都跟着更新），
    // 图片比例用来算「缩到多小刚好铺满这一格」。
    var imageAspect by remember { mutableFloatStateOf(0f) }

    // 格子被回收时撤销位置：留着过期坐标会让落点算到错误的地方
    DisposableEffect(uriString) {
        onDispose { geometry.forget(uriString) }
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(Radius.Small))
            .onGloballyPositioned {
                geometry.measure(uriString, it.boundsInRoot(), imageAspect)
            }
            // 只记录按下位置，不消费事件，点击、长按和无障碍操作继续由 combinedClickable 处理。
            .pointerInput(Unit) {
                awaitEachGesture {
                    pressPosition = awaitFirstDown(requireUnconsumed = false).position
                }
            }
            .combinedClickable(
                role = Role.Button,
                onClickLabel = stringResource(R.string.a11y_open_media),
                onLongClickLabel = stringResource(R.string.a11y_media_menu),
                onClick = onClick,
                onLongClick = { menuExpanded = true },
            )
    ) {
        // 缩略图一直都在画：它是展开的起点，也是归位的落点
        AsyncImage(
            model = thumbnail,
            contentDescription = stringResource(R.string.a11y_media_file, item.info.name),
            modifier = Modifier.fillMaxSize(),
            contentScale = ContentScale.Crop,
            error = painterResource(R.drawable.outline_error_24),
            onSuccess = { state ->
                val image = state.result.image
                if (image.height > 0) {
                    val aspect = image.width.toFloat() / image.height
                    imageAspect = aspect
                    geometry.recordAspect(uriString, aspect)
                }
            },
        )

        // 未被数据库引用的媒体文件标识
        if (item.reference == null) {
            Surface(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(4.dp),
                color = MaterialTheme.colorScheme.errorContainer,
                contentColor = MaterialTheme.colorScheme.onErrorContainer,
                shape = RoundedCornerShape(Radius.Small),
            ) {
                Text(
                    text = stringResource(R.string.media_unlinked_label),
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                )
            }
        }

        // 文件大小
        Surface(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(4.dp),
            color = Color.Black.copy(alpha = 0.55f),
            contentColor = Color.White,
            shape = RoundedCornerShape(Radius.Small),
        ) {
            Text(
                text = shortenFileSize(item.info.size),
                style = MaterialTheme.typography.labelSmall,
                modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }

        // 长按菜单
        TouchPositionDropdownMenu(
            touchPosition = pressPosition,
            expanded = menuExpanded,
            onDismissRequest = { menuExpanded = false },
        ) {
            ActionMenuItem(
                label = R.string.media_view_in_diary,
                icon = ImageVector.vectorResource(R.drawable.baseline_menu_book_24),
                shape = MenuDefaults.leadingItemShape,
                enabled = item.reference != null,
            ) {
                menuExpanded = false
                onViewInDiary()
            }
            ActionMenuItem(
                label = R.string.media_replace_title,
                icon = ImageVector.vectorResource(R.drawable.outline_autorenew_24),
                shape = MenuDefaults.middleItemShape,
                enabled = item.reference != null,
            ) {
                menuExpanded = false
                onReplace()
            }
            ActionMenuItem(
                label = R.string.media_compress_title,
                icon = ImageVector.vectorResource(R.drawable.outline_compress_24),
                shape = MenuDefaults.middleItemShape,
                enabled = item.reference != null,
            ) {
                menuExpanded = false
                onCompress()
            }
            DeleteMenuItem {
                menuExpanded = false
                onDelete()
            }
        }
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
private fun MediaListScreenPreview() {
    val items = remember {
        listOf(
            MediaListItem(
                info = MediaFileInfo(
                    "file:///preview_1.jpg".toUri(),
                    1024L * 1024L,
                    "preview_1.jpg",
                    0L,
                ),
                reference = null,
            ),
            MediaListItem(
                info = MediaFileInfo(
                    "file:///preview_2.jpg".toUri(),
                    2048L * 1024L,
                    "preview_2.jpg",
                    1L,
                ),
                reference = MediaReference(1, "file:///preview_2.jpg".toUri(), 1, LocalDate.now(), 0),
            ),
        )
    }

    MaterialAppTheme {
        MediaListContent(
            uiState = MediaListUiState(
                items = items,
                isLoading = false,
            ),
            showOnlyUnreferenced = false,
            onToggleUnreferencedFilter = {},
            onNavigateBack = {},
            onRefresh = {},
            onSelectOrdering = {},
            onSetAscending = {},
            onOpenMedia = { _, _, _ -> },
            onReplaceMedia = {},
            onViewInDiary = {},
            onCompressMedia = {},
            onDeleteMedia = {},
            snackHostState = remember { SnackbarHostState() },
        )
    }
}
