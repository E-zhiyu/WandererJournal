package com.wanderer.journal.ui.pages.media

import android.app.Activity
import android.content.pm.ActivityInfo
import android.content.res.Configuration
import android.os.Bundle
import android.webkit.MimeTypeMap
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.ButtonGroup
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FabPosition
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.enums.unique.KeyStrings
import com.wanderer.journal.data.save.store.viewmodels.AppSettingsViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsAppSettingsViewModel
import com.wanderer.journal.helpers.file.getMediaDetail
import com.wanderer.journal.helpers.file.isHdrImage
import com.wanderer.journal.helpers.file.saveMediaToGallery
import com.wanderer.journal.helpers.file.shareFile
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.navigation.SharedElementReturn
import com.wanderer.journal.ui.pages.main.ScreenNavKey
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.launch
import me.saket.telephoto.zoomable.coil.ZoomableAsyncImage
import java.io.File
import java.time.LocalDateTime

// TODO:重构写日记和读日记界面后删除该类
class FullScreenMediaActivity : AppCompatActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val bundle = intent.extras
        val uris = bundle?.getStringArray(KeyStrings.FILE_URIS.v())
        val position = bundle?.getInt(KeyStrings.VIEW_HOLDER_POSITION.v())

        setContent {
            MaterialAppTheme {
                FullScreenMediaScreen(
                    uris = uris?.toList() ?: emptyList(),
                    initialPos = position ?: 0,
                    onNavigateBack = { finish() },
                    onNavigateInfo = {}
                )
            }
        }
    }
}

@Composable
fun FullScreenMediaScreen(
    uris: List<String>,
    initialPos: Int,
    onNavigateBack: () -> Unit,
    onNavigateInfo: (ScreenNavKey.MediaInfo) -> Unit,
    vm: AppSettingsViewModel = dsAppSettingsViewModel()
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val activity = context as? Activity

    // 控件显隐 + 淡入淡出
    var controlsVisible by remember { mutableStateOf(true) }

    // 离开组合（被出栈）时收回共享元素状态：刚才展开的那一格恢复原位。
    // 必须在缩略图重新可见之前清掉，否则它会再播一遍「从整屏缩回方格」的动画。
    DisposableEffect(Unit) {
        onDispose {
            MediaSharedTransition.openedUri = null
            // 归位落点也一并清掉：回到列表之后，再退列表就走普通的预测性返回动画
            SharedElementReturn.clear()
        }
    }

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
        initialPage = initialPos.coerceIn(0, (uris.size - 1).coerceAtLeast(0)),
        pageCount = { uris.size }
    )

    // 退场归位只对「点开的那一张」成立：翻到别的图之后，网格里那一格已经不对应
    // 屏幕上这张图了，宁可退回普通的飞出动画，也不要缩进一个装着别的照片的格子里。
    val homeBounds = remember { SharedElementReturn.bounds }
    LaunchedEffect(pagerState.currentPage) {
        SharedElementReturn.bounds = if (pagerState.currentPage == initialPos) homeBounds else null
    }

    var isHdr by remember { mutableStateOf(true) }                          // 当前页的 HDR 状态
    var mediaDateTime by remember { mutableStateOf<LocalDateTime?>(LocalDateTime.now()) }  // 当前标题

    // 设置项
    val appSettings by vm.appSettings.collectAsStateWithLifecycle()

    // 界面加载时判断一次 HDR
    LifecycleEventEffect(Lifecycle.Event.ON_CREATE) {
        val pos = pagerState.currentPage
        val uriStr = uris.getOrNull(pos) ?: return@LifecycleEventEffect
        val uri = uriStr.toUri()
        scope.launch { isHdr = isHdrImage(context, uri) }
    }

    // 翻页时异步获取文件信息
    LaunchedEffect(pagerState.currentPage) {
        val pos = pagerState.currentPage
        val uriStr = uris.getOrNull(pos) ?: return@LaunchedEffect
        if (!appSettings.showHdr) return@LaunchedEffect
        try {
            val uri = uriStr.toUri()
            isHdr = isHdrImage(context, uri)
            val mediaDetail = getMediaDetail(context, uri)
            mediaDateTime = mediaDetail.dateTime
        } catch (e: Exception) {
            errorMessage = e.message ?: "检测 HDR 失败"
            isHdr = false
        }
    }

    // 应用 HDR 色彩模式
    LaunchedEffect(isHdr, appSettings.showHdr) {
        val colorMode = if (isHdr && appSettings.showHdr)
            ActivityInfo.COLOR_MODE_HDR
        else
            ActivityInfo.COLOR_MODE_DEFAULT
        activity?.window?.colorMode = colorMode
    }

    // 系统栏显隐跟随 controlsVisible
    LaunchedEffect(controlsVisible) {
        val window = activity?.window ?: return@LaunchedEffect
        val controller = WindowCompat.getInsetsController(window, window.decorView)
        if (controlsVisible) {
            controller.show(WindowInsetsCompat.Type.systemBars())
        } else {
            controller.hide(WindowInsetsCompat.Type.systemBars())
        }
    }

    // 进入页面时配置一次系统栏行为
    DisposableEffect(Unit) {
        val window = activity?.window
        if (window != null) {
            val controller = WindowCompat.getInsetsController(window, window.decorView)
            controller.systemBarsBehavior =
                WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
            WindowCompat.setDecorFitsSystemWindows(window, false)
        }
        onDispose {
            if (window != null) {
                WindowCompat.getInsetsController(window, window.decorView)
                    .show(WindowInsetsCompat.Type.systemBars())
                WindowCompat.setDecorFitsSystemWindows(window, true)
            }
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        containerColor = MaterialTheme.colorScheme.background,
        snackbarHost = { SnackbarHost(snackHostState) },
        floatingActionButtonPosition = FabPosition.Center,
        floatingActionButton = {
            AnimatedVisibility(
                visible = controlsVisible,
                enter = fadeIn(),
                exit = fadeOut(),
                modifier = Modifier
                    .fillMaxWidth()
            ) {
                Box {
                    ButtonGroup(
                        modifier = Modifier.align(Alignment.Center),
                        overflowIndicator = { ButtonGroupDefaults.OverflowIndicator(it) }
                    ) {
                        customItem(
                            buttonGroupContent = {
                                IconButton(
                                    onClick = {
                                        val pos = pagerState.currentPage
                                        val uriStr = uris.getOrNull(pos) ?: return@IconButton
                                        scope.launch {
                                            try {
                                                val uri = uriStr.toUri()
                                                val file =
                                                    File(uri.path ?: error("无法获取文件路径"))
                                                val ext =
                                                    MimeTypeMap.getFileExtensionFromUrl(uriStr)
                                                val mime = MimeTypeMap.getSingleton()
                                                    .getMimeTypeFromExtension(ext.lowercase())
                                                shareFile(context, file, mime ?: "*/*")
                                            } catch (e: Exception) {
                                                errorMessage = e.message ?: "分享失败"
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .background(
                                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                            MaterialTheme.shapes.extraLarge
                                        )
                                        .align(Alignment.Center)
                                ) {
                                    Icon(
                                        painterResource(R.drawable.outline_share_24),
                                        contentDescription = stringResource(R.string.btn_share),
                                    )
                                }
                                IconButton(
                                    onClick = {
                                        val pos = pagerState.currentPage
                                        val uriStr = uris.getOrNull(pos) ?: return@IconButton
                                        scope.launch {
                                            try {
                                                saveMediaToGallery(context, uriStr.toUri())
                                                snackHostState.showSnackbar(savedMessage)
                                            } catch (e: Exception) {
                                                errorMessage = e.message ?: "保存失败"
                                            }
                                        }
                                    },
                                    modifier = Modifier
                                        .background(
                                            MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                            MaterialTheme.shapes.extraLarge
                                        )
                                        .align(Alignment.Center)
                                ) {
                                    Icon(
                                        painterResource(R.drawable.outline_download_24),
                                        contentDescription = stringResource(R.string.btn_save),
                                    )
                                }
                            },
                            menuContent = {}
                        )
                    }

                    IconButton(
                        onClick = {
                            val uriStr = uris.getOrNull(pagerState.currentPage)
                                ?: return@IconButton
                            val route = ScreenNavKey.MediaInfo(uri = uriStr)
                            onNavigateInfo(route)
                        },
                        modifier = Modifier
                            .padding(end = Interval.SidePadding)
                            .background(
                                MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f),
                                MaterialTheme.shapes.extraLarge
                            )
                            .align(Alignment.CenterEnd)
                    ) {
                        Icon(
                            painterResource(R.drawable.outline_info_24),
                            contentDescription = null,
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
                TopAppBar(
                    navigationIcon = {
                        IconButton(onClick = onNavigateBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                                contentDescription = "Back",
                            )
                        }
                    },
                    title = {
                        val dateStr = mediaDateTime?.format(CustomDateTimeFormatter.LocalDate)
                        val timeStr = mediaDateTime?.format(CustomDateTimeFormatter.Time)

                        Column {
                            Text(dateStr ?: "")
                            Text(
                                text = timeStr ?: "",
                                style = MaterialTheme.typography.bodyLarge,
                                color = MaterialTheme.colorScheme.outline
                            )
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        MaterialTheme.colorScheme.background.copy(
                            alpha = 0.4f
                        )
                    )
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
                ZoomableAsyncImage(
                    onClick = { controlsVisible = !controlsVisible },
                    model = uri.toUri(),
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        // 只有「被点开的这一张」参与共享元素转场：它一出现就从列表里的
                        // 那一格长到整屏。翻到别的图时不再挂这个修饰符。
                        .then(
                            if (page == initialPos) {
                                rememberMediaSharedBounds(
                                    uri = uri,
                                    animateOnFirstComposition = true,
                                )
                            } else {
                                Modifier
                            }
                        )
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
                    shape = MaterialTheme.shapes.large,
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.onBackground.copy(alpha = 0.4f)
                    )
                ) {
                    Text(
                        text = stringResource(R.string.HDR),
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