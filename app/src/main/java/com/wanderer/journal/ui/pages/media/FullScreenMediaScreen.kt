package com.wanderer.journal.ui.pages.media

import android.content.pm.ActivityInfo
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.material3.HorizontalFloatingToolbar
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.data.save.store.AppSettingSerializer
import com.wanderer.journal.data.save.store.viewmodels.AppSettingsViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsAppSettingsViewModel
import com.wanderer.journal.helpers.file.detectMimeType
import com.wanderer.journal.helpers.file.getMediaDetail
import com.wanderer.journal.helpers.file.isHdrImage
import com.wanderer.journal.helpers.file.saveMediaToGallery
import com.wanderer.journal.helpers.file.shareFile
import com.wanderer.journal.ui.components.screen.BlurTopAppBar
import com.wanderer.journal.ui.components.PressableFab
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.rememberBlurBottomBarStyle
import com.wanderer.journal.ui.navigation.LocalSharedElementTransition
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import com.wanderer.journal.ui.theme.LocalDateTimeFormats
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.coil.ZoomableAsyncImage
import java.io.File
import java.time.LocalDateTime

@Composable
fun FullScreenMediaScreen(
    uris: List<String>,
    initialPos: Int,
    onNavigateBack: () -> Unit,
    onNavigateInfo: (ScreenNavKey.MediaInfo) -> Unit,
    vm: AppSettingsViewModel = dsAppSettingsViewModel()
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()
    val activity = LocalActivity.current
    val appSettings = vm.appSettings.collectAsStateWithLifecycle().value
        ?: AppSettingSerializer.defaultValue

    // 控件显隐 + 淡入淡出
    var controlsVisible by remember { mutableStateOf(true) }

    // 这一次入栈所用的共享元素转场（不是共享元素入场时为 null）
    val transition = LocalSharedElementTransition.current

    // 错误对话框
    var errorMessage by remember { mutableStateOf<String?>(null) }
    if (errorMessage != null) {
        ExceptionDialog(
            onDismiss = { errorMessage = null },
            message = errorMessage!!
        )
    }

    // Snackbar 状态
    val snackHostState = remember { SnackbarHostState() }
    val savedMessage = stringResource(R.string.media_saved_to_gallery)

    // Pager
    val pagerState = rememberPagerState(
        initialPage = if (uris.isEmpty()) 0 else initialPos.coerceIn(uris.indices),
        pageCount = { uris.size }
    )

    // 退场落点跟着翻页走：把「现在展示的是哪一张」回报给导航层，
    // 于是翻到第几张就缩回第几张所在的格子（而不是点开时的那一格）。
    val focusedUri = uris.getOrNull(pagerState.currentPage)
    SideEffect { transition?.focusedKey = focusedUri }

    val isTop = LocalIsTopNavScreen.current
    var isHdr by remember(focusedUri) { mutableStateOf(false) }
    var mediaDateTime by remember { mutableStateOf<LocalDateTime?>(LocalDateTime.now()) }
    var metadataLoaded by remember(focusedUri) { mutableStateOf(false) }

    // 打开详情时取消未完成的读取。返回同一张图片时复用已读结果。
    LaunchedEffect(isTop, focusedUri, appSettings.showHdr) {
        if (!isTop || focusedUri == null || !appSettings.showHdr || metadataLoaded) return@LaunchedEffect
        try {
            val uri = focusedUri.toUri()
            isHdr = isHdrImage(context, uri)
            mediaDateTime = getMediaDetail(context, uri).dateTime
            metadataLoaded = true
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            errorMessage = e.message ?: resources.getString(R.string.media_hdr_check_failed)
            isHdr = false
        }
    }

    // 进入下层时立即交还窗口控制权，避免影响图片详情或验证页。
    if (isTop) {
        // 全屏预览只临时调整系统栏行为，退出时保留应用的边到边布局。
        DisposableEffect(activity) {
            val window = activity?.window ?: return@DisposableEffect onDispose {}
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            val previousBehavior = controller.systemBarsBehavior
            val previousColorMode = window.colorMode
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            onDispose {
                controller.show(WindowInsetsCompat.Type.systemBars())
                controller.systemBarsBehavior = previousBehavior
                window.colorMode = previousColorMode
            }
        }

        // 应用 HDR 色彩模式
        LaunchedEffect(activity, isHdr, appSettings.showHdr) {
            val colorMode = if (isHdr && appSettings.showHdr)
                ActivityInfo.COLOR_MODE_HDR
            else
                ActivityInfo.COLOR_MODE_DEFAULT
            activity?.window?.colorMode = colorMode
        }

        // 系统栏显隐跟随 controlsVisible
        LaunchedEffect(activity, controlsVisible) {
            val window = activity?.window ?: return@LaunchedEffect
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            if (controlsVisible) {
                controller.show(WindowInsetsCompat.Type.systemBars())
            } else {
                controller.hide(WindowInsetsCompat.Type.systemBars())
            }
        }
    }

    // 底部按钮模糊效果相关变量
    val hazeState = rememberHazeState()
    val blurStyle = rememberBlurBottomBarStyle()
    val glassShape = FloatingToolbarDefaults.ContainerShape
    val glassColor = MaterialTheme.colorScheme.surfaceContainer.copy(alpha = 0.4f)
    val glassContentColor = MaterialTheme.colorScheme.onSurface

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackHostState) },
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = Interval.SidePadding)
                ) {
                    // 分享 / 保存：毛玻璃胶囊工具栏
                    HorizontalFloatingToolbar(
                        expanded = true,
                        modifier = Modifier
                            .clip(glassShape)
                            .hazeBlur(
                                input = HazeInput.Sources(hazeState),
                                style = blurStyle
                            )
                            .align(Alignment.Center),
                        shape = glassShape,
                        colors = FloatingToolbarDefaults.standardFloatingToolbarColors(
                            toolbarContainerColor = glassColor,
                            toolbarContentColor = glassContentColor
                        ),
                        expandedShadowElevation = 0.dp,
                        collapsedShadowElevation = 0.dp
                    ) {
                        // 分享按钮
                        IconButton(
                            onClick = {
                                val pos = pagerState.currentPage
                                val uriStr = uris.getOrNull(pos) ?: return@IconButton
                                scope.launch {
                                    try {
                                        val uri = uriStr.toUri()
                                        val file =
                                            File(uri.path ?: error(resources.getString(R.string.media_error_file_path)))
                                        val mime = detectMimeType(context, uri)
                                        shareFile(context, file, mime)
                                    } catch (e: Exception) {
                                        errorMessage = e.message ?: resources.getString(R.string.media_share_failed)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                painterResource(R.drawable.outline_share_24),
                                contentDescription = stringResource(R.string.share_button_content_desc),
                            )
                        }

                        // 保存按钮
                        IconButton(
                            onClick = {
                                val pos = pagerState.currentPage
                                val uriStr = uris.getOrNull(pos) ?: return@IconButton
                                scope.launch {
                                    try {
                                        saveMediaToGallery(context, uriStr.toUri())
                                        snackHostState.showSnackbar(savedMessage)
                                    } catch (e: Exception) {
                                        errorMessage = e.message ?: resources.getString(R.string.media_save_failed)
                                    }
                                }
                            }
                        ) {
                            Icon(
                                painterResource(R.drawable.outline_download_24),
                                contentDescription = stringResource(R.string.media_save_to_album),
                            )
                        }
                    }

                    // 媒体详情按钮
                    PressableFab(
                        onClick = {
                            val uriStr = uris.getOrNull(pagerState.currentPage)
                                ?: return@PressableFab
                            val route = ScreenNavKey.MediaInfo(uri = uriStr)
                            onNavigateInfo(route)
                        },
                        modifier = Modifier.align(Alignment.CenterEnd),
                        hazeState = hazeState,
                        containerColor = glassColor,
                        contentColor = glassContentColor,
                        elevation = FloatingActionButtonDefaults.elevation(
                            defaultElevation = 0.dp,
                            pressedElevation = 0.dp,
                            focusedElevation = 0.dp,
                            hoveredElevation = 0.dp
                        )
                    ) {
                        Icon(
                            painterResource(R.drawable.outline_info_24),
                            contentDescription = stringResource(R.string.a11y_media_details),
                        )
                    }
                }
            }
        },
        topBar = {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut()
            ) {
                BlurTopAppBar(
                    hazeState = hazeState,
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = stringResource(R.string.common_back_button_content_desc),
                            )
                        }
                    },
                    title = {
                        val dateStr = mediaDateTime?.format(LocalDateTimeFormats.current.date)
                        val timeStr = mediaDateTime?.format(LocalDateTimeFormats.current.time)

                        Column {
                            Text(dateStr ?: "")
                            Text(
                                text = timeStr ?: "",
                                style = MaterialTheme.typography.bodyLarge,
                            )
                        }
                    },
                )
            }
        }
    ) { innerPadding ->
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val uri = uris.getOrNull(page)
            if (uri != null) {
                val controlsAction = stringResource(
                    if (controlsVisible) R.string.a11y_hide_media_controls
                    else R.string.a11y_show_media_controls
                )
                ZoomableAsyncImage(
                    onClick = { controlsVisible = !controlsVisible },
                    model = uri.toUri(),
                    contentDescription = stringResource(R.string.a11y_media_position, page + 1, uris.size),
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .semantics {
                            onClick(label = controlsAction) {
                                controlsVisible = !controlsVisible
                                true
                            }
                        }
                        .hazeSource(hazeState)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            // HDR 标志
            AnimatedVisibility(
                visible = controlsVisible && isHdr && appSettings.showHdr,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(start = 20.dp, bottom = 120.dp)
            ) {
                Card(
                    modifier = Modifier
                        .clip(MaterialTheme.shapes.large)
                        .hazeBlur(
                            input = HazeInput.Sources(hazeState),
                            style = blurStyle
                        ),
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = glassColor,
                        contentColor = glassContentColor
                    )
                ) {
                    Text(
                        text = stringResource(R.string.media_hdr_title),
                        color = MaterialTheme.colorScheme.onBackground,
                        style = MaterialTheme.typography.bodyMedium,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                    )
                }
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
private fun FullScreenMediaScreenPreview() {
    MaterialAppTheme {
        FullScreenMediaScreen(
            uris = emptyList(),
            initialPos = 0,
            onNavigateBack = {},
            onNavigateInfo = {}
        )
    }
}
