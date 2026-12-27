package com.wanderer.journal.ui.pages.paragraph

import android.annotation.SuppressLint
import android.content.ClipData
import android.content.res.Configuration
import android.location.Location
import android.net.Uri
import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Create
import androidx.compose.material.icons.filled.DateRange
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.mutableStateSetOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.ParagraphAttachment
import com.wanderer.journal.auxiliary.classes.ParagraphFilter
import com.wanderer.journal.auxiliary.classes.ParagraphLocationMode
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.data.save.db.TypeConverter
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.union.ParagraphUnionModel
import com.wanderer.journal.data.save.store.viewmodels.DiaryDraftViewModel
import com.wanderer.journal.data.save.store.viewmodels.DiaryShareViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsDiaryDraftViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsDiaryShareViewModel
import com.wanderer.journal.data.save.store.viewmodels.toJson
import com.wanderer.journal.helpers.BiometricHelper
import com.wanderer.journal.helpers.appearance.AndroidBridge
import com.wanderer.journal.helpers.appearance.ImageGenerateListener
import com.wanderer.journal.helpers.appearance.generateWebViewImage
import com.wanderer.journal.helpers.file.captureWebView
import com.wanderer.journal.helpers.file.clearMediaTempDir
import com.wanderer.journal.helpers.file.deleteFile
import com.wanderer.journal.helpers.file.detectMimeType
import com.wanderer.journal.helpers.file.saveBitmapToFile
import com.wanderer.journal.helpers.file.saveMediaToGallery
import com.wanderer.journal.helpers.file.shareFile
import com.wanderer.journal.helpers.text.detectAddedChar
import com.wanderer.journal.helpers.text.rich.RoleRichText
import com.wanderer.journal.helpers.text.rich.removeBrokenToken
import com.wanderer.journal.ui.components.BlurTopBar
import com.wanderer.journal.ui.components.dialogs.DatePickerDialogWithFilter
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.components.dialogs.ProgressDialog
import com.wanderer.journal.ui.components.immersiveSheetContentWindowInsets
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.navigation.SharedElementTransition
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import com.wanderer.journal.ui.navigation.back.NavBackHandler
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.rememberHazeState
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import java.io.File
import java.time.LocalDate
import kotlin.time.Duration.Companion.milliseconds

sealed class ParagraphAction(val model: ParagraphUnionModel) {
    class Modify(model: ParagraphUnionModel) : ParagraphAction(model)
    class Copy(model: ParagraphUnionModel) : ParagraphAction(model)
    class Share(model: ParagraphUnionModel) : ParagraphAction(model)
    class Delete(model: ParagraphUnionModel) : ParagraphAction(model)
    class MutiChoice(model: ParagraphUnionModel) : ParagraphAction(model)
}

// 段落分享时生成图片的进度
private data class ShareImageProgress(val current: Int = 0, val total: Int = 0)

// 发送段落等列表刷新并滚动到该段落的超时时间（毫秒）
private const val PENDING_SCROLL_TIMEOUT_MILLIS = 5_000L

// 段落输入情况
private data class InputState(
    val draft: TextFieldValue = TextFieldValue(),
    val attachment: ParagraphAttachment,
    val modifyingTargetId: Long? = null,
    val originContent: String? = null,
)

/**
 * 段落界面的数据装配层。
 *
 * 负责把 [ParagraphViewModel] 中的数据收集为界面状态，
 * 再交给纯展示的 [ParagraphScreen]；界面本身不直接接触数据库。
 *
 * @param onNavigateBack 返回回调
 * @param onSkipToFullScreenMedia 打开全屏大图的回调（带上共享元素转场）
 * @param onOpenRole 新建或编辑角色
 * @param enterDate 进入界面时对应的日记日期
 * @param initialMode 初始模式
 * @param viewModel 段落数据来源
 */
@Composable
fun ParagraphRoute(
    onNavigateBack: () -> Unit,
    onOpenRole: (Long?) -> Unit,
    onSkipToFullScreenMedia: (ScreenNavKey.FullScreenMedia, SharedElementTransition) -> Unit,
    enterDate: LocalDate,
    initialMode: ParagraphMode,
    viewModel: ParagraphViewModel = paragraphViewModel(),
) {
    val paragraphs by viewModel.paragraphs.collectAsStateWithLifecycle()
    val filterMatchedParagraphIds by viewModel.filterMatchedParagraphIds.collectAsStateWithLifecycle()
    val emotionTags by viewModel.emotionTags.collectAsStateWithLifecycle()
    val commonRoles by viewModel.commonRoles.collectAsStateWithLifecycle()
    val roleGroups by viewModel.roleGroups.collectAsStateWithLifecycle()
    val roleSearchKeyword by viewModel.roleSearchKeyword.collectAsStateWithLifecycle()
    val roleSearchResult by viewModel.roleSearchResult.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current

    ParagraphScreen(
        onNavigateBack = onNavigateBack,
        onOpenRole = { roleId ->
            // 导航后下层输入框仍在组合中，先释放焦点，避免输入被写进日记。
            focus.clearFocus()
            onOpenRole(roleId)
        },
        onSkipToFullScreenMedia = onSkipToFullScreenMedia,
        enterDate = enterDate,
        initialMode = initialMode,
        paragraphs = paragraphs.orEmpty(),
        filterMatchedParagraphIds = filterMatchedParagraphIds,
        isLoading = paragraphs == null,
        emotionTags = emotionTags,
        commonRoles = commonRoles,
        roleGroups = roleGroups.map { [relationship, roles] ->
            stringResource(relationship.titleRes) to roles
        },
        roleSearchKeyword = roleSearchKeyword,
        roleSearchResult = roleSearchResult,
        onRoleSearchKeywordChange = viewModel::searchRoles,
    )
}

/**
 * 段落界面（读写二合一）。
 *
 * @param onNavigateBack 返回回调
 * @param onSkipToFullScreenMedia 打开全屏大图的回调（带上「从哪一格展开」的转场描述）
 * @param enterDate 进入界面时对应的日记日期
 * @param initialMode 初始模式
 * @param paragraphs 待显示的段落
 * @param filterMatchedParagraphIds 符合过滤条件的段落编号列表
 * @param isLoading 段落是否仍在首次加载中
 * @param emotionTags 全量情绪标签
 * @param commonRoles 常用角色
 * @param roleGroups 角色分组
 * @param roleSearchKeyword 角色搜索关键词
 * @param roleSearchResult 角色搜索的命中结果
 * @param onAddEmotionTag 新建情绪标签回调
 * @param onOpenRole 传入角色编号时编辑角色，传入 null 时新建角色
 * @param onRoleSearchKeywordChange 角色搜索关键词变更回调
 */
@SuppressLint("FrequentlyChangingValue")
@Composable
fun ParagraphScreen(
    onNavigateBack: () -> Unit,
    onSkipToFullScreenMedia: (ScreenNavKey.FullScreenMedia, SharedElementTransition) -> Unit = { _, _ -> },
    enterDate: LocalDate,
    initialMode: ParagraphMode = ParagraphMode.WRITE,
    paragraphs: List<ParagraphUnionModel> = emptyList(),
    filterMatchedParagraphIds: List<Long> = emptyList(),
    isLoading: Boolean = false,
    emotionTags: List<ParagraphEmotion> = emptyList(),
    commonRoles: List<RoleEntity> = emptyList(),
    roleGroups: List<Pair<String, List<RoleEntity>>> = emptyList(),
    roleSearchKeyword: String = "",
    roleSearchResult: RoleSearchResult = RoleSearchResult(),
    onAddEmotionTag: () -> Unit = {},
    onOpenRole: (Long?) -> Unit = {},
    onRoleSearchKeywordChange: (String) -> Unit = {},
    paragraphViewModel: ParagraphViewModel = paragraphViewModel(),
    draftViewModel: DiaryDraftViewModel = dsDiaryDraftViewModel(),
    shareViewModel: DiaryShareViewModel = dsDiaryShareViewModel(),
) {
    val context = LocalContext.current
    val activity = LocalActivity.current as? FragmentActivity
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboard.current
    val paragraphHazeState = rememberHazeState()   // 模糊内容区域的模糊源

    // 分享设置项
    val shareSettings by shareViewModel.diaryShare.collectAsStateWithLifecycle()

    /**
     * 打开全屏大图。
     *
     * [transition] 描述「从哪一格展开、退场回哪一格」，由缩略图按自身所在的位置算出来；
     * 传下去之后这一层就是共享元素转场，进场与退场都由导航场景接管。
     */
    val openMedia: (Int, List<Uri>, SharedElementTransition) -> Unit = { index, uris, transition ->
        keyboard?.hide()
        onSkipToFullScreenMedia(
            ScreenNavKey.FullScreenMedia(uris.map { it.toString() }, index),
            transition,
        )
    }

    // 文本资源
    val biometricTitle = stringResource(R.string.show_private_paragraph)
    val showHiddenParagraphMessage = stringResource(R.string.show_private_paragraph_message)
    val hideHiddenParagraphMessage = stringResource(R.string.hide_private_paragraph_message)
    val copyMessage = stringResource(R.string.copy_paragraph_message)
    val deleteMessage = stringResource(R.string.delete_paragraph_message)
    val howToExitMutiChoice = stringResource(R.string.how_to_exit_muti_choice_message)

    // SnackBar显示
    var snackMessage by remember { mutableStateOf<String?>(null) }
    val snackHostState = remember { SnackbarHostState() }
    LaunchedEffect(snackMessage) {
        snackMessage?.let {
            snackHostState.showSnackbar(it)
            snackMessage = null
        }
    }

    // ---- 界面状态 ----
    var mode by rememberSaveable { mutableStateOf(initialMode) }
    var inputState by remember { mutableStateOf(InputState(attachment = ParagraphAttachment(date = LocalDate.now()))) }
    var revealedParagraphIds by remember { mutableStateOf(emptySet<Long>()) }   // 显示文本内容的非隐私段落编号

    // 角色改名后，编辑中的段落或草稿也要使用新引用，避免下一次输入又写回旧名称。
    LaunchedEffect(roleGroups) {
        val draft = inputState.draft
        if (RoleRichText.regex.containsMatchIn(draft.text)) {
            val roles = roleGroups.flatMap { it.second }.associateBy { it.roleId }
            inputState = inputState.copy(draft = RoleRichText.refreshMentions(draft, roles))
        }
    }

    // 进入界面时填充保存的草稿
    LaunchedEffect(Unit) {
        val savedDraft = draftViewModel.loadDiaryDraft()

        // 读取期间用户已经开始输入或改段落时不覆盖他的内容
        if (savedDraft.isEmpty() || inputState.draft.text.isNotEmpty()) {
            return@LaunchedEffect
        }

        inputState = inputState.copy(
            draft = TextFieldValue(
                text = savedDraft,
                selection = TextRange(savedDraft.length)
            )
        )
    }

    /**
     * 设置草稿内容并保存
     */
    val saveDraft: (draft: String) -> Unit = {
        // 仅在不修改段落时保存草稿
        if (inputState.modifyingTargetId == null) {
            draftViewModel.setDiaryDraft(it)
        }
    }

    // ---- 对话框与底部弹窗状态 ----
    var showFilterSheet by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showRoleSheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }

    // 「@」在输入文本中的位置，用于选择角色后替换
    var mentionAtIndex by remember { mutableIntStateOf(-1) }

    // ---- 输入框高度与导航栏高度 ----
    val density = LocalDensity.current
    val navigationBarsDp = with(density) {
        WindowInsets.navigationBars.getBottom(density).toDp()
    }

    var inputBarHeightPx by remember { mutableIntStateOf(0) }
    val inputBarHeightDp = with(density) { inputBarHeightPx.toDp() }

    // ---- 列表内容 ----
    val entries = remember(paragraphs) { paragraphs.groupByDiary() }
    // 在协程里等待数据刷新时读取最新的列表内容，避免捕获旧值
    val latestEntries by rememberUpdatedState(entries)
    val latestParagraphs by rememberUpdatedState(paragraphs)

    // 搜索关键词高亮
    val filter by paragraphViewModel.filter.collectAsStateWithLifecycle()
    val highlightKeywords = remember(filter.keyword) { filter.keywords }

    // 段落跳转相关的变量
    var currentMatchIndex by remember { mutableIntStateOf(-1) }         // 匹配项跳转的下标
    var flashParagraphId by remember { mutableStateOf<Long?>(null) }    // 需要闪烁的段落 id；null 表示没有

    /**
     * 滚动到指定日期的日记开头
     */
    suspend fun scrollByDate(date: LocalDate, withAnimation: Boolean = true) {
        var index = -1
        for ([diary, models] in entries) {
            index++ // 粘性日期头部
            if (!diary.diaryDate.isBefore(date)) {
                break
            }
            index += models.size
        }

        val scrollIndex =
            if (index >= 0) index.coerceIn(paragraphs.getIndexRange()) else entries.lastIndex
        if (withAnimation) {
            val firstVisible = listState.firstVisibleItemIndex
            if (firstVisible < scrollIndex - 5) {
                listState.scrollToItem(scrollIndex - 5)
            } else if (firstVisible > scrollIndex + 5) {
                listState.scrollToItem(scrollIndex + 5)
            }
            listState.animateScrollToItem(scrollIndex)
        } else {
            listState.scrollToItem(scrollIndex)
        }
    }

    /**
     * 把指定编号的段落滚动到可见位置。
     */
    suspend fun scrollById(id: Long) {
        // 计算段落在 LazyColumn 中的下标：每组顶部的粘性日期头部也占一个下标
        var index = -1
        var itemIndex = 0
        for ([_, models] in latestEntries) {
            itemIndex++     // 粘性日期头部
            val offset = models.indexOfFirst { it.paragraph.paragraphId == id }
            if (offset >= 0) {
                index = itemIndex + offset
                break
            }
            itemIndex += models.size
        }
        if (index >= 0) {
            val firstVisible = listState.firstVisibleItemIndex
            if (firstVisible < index - 5) {
                listState.scrollToItem(index - 5)
            } else if (firstVisible > index + 5) {
                listState.scrollToItem(index + 5)
            }
            listState.animateScrollToItem(index)
            flashParagraphId = id
        }
    }

    /**
     * 发送后等待列表刷新，再滚动到新增/修改的段落并闪烁高亮。
     *
     * 保存段落是异步写数据库，Room 重新发射列表需要一点时间，
     * 因此这里等该段落真正出现在列表中后再滚动（带超时兜底，避免永远等待）。
     */
    var pendingScrollParagraphId by remember { mutableStateOf<Long?>(null) }
    LaunchedEffect(pendingScrollParagraphId) {
        val targetId = pendingScrollParagraphId ?: return@LaunchedEffect
        val found = withTimeoutOrNull(PENDING_SCROLL_TIMEOUT_MILLIS.milliseconds) {
            snapshotFlow {
                latestParagraphs.any { it.paragraph.paragraphId == targetId }
            }.first { it }
        }
        if (found == true) {
            scrollById(targetId)
        }
        pendingScrollParagraphId = null
    }

    // 进入界面时的初始位置滚动
    var didInitialScroll by rememberSaveable { mutableStateOf(false) }  // 是否已经做过一次初始滚动
    LaunchedEffect(isLoading, entries.size) {
        if (didInitialScroll || isLoading || entries.isEmpty()) return@LaunchedEffect

        // 滚动并标记为已经滚动过
        scrollByDate(enterDate, false)
        didInitialScroll = true
    }

    // 各条匹配段落在列表里的下标（含每组顶部的粘性日期头部），用于按视口位置推算「当前」匹配项
    val matchEntryIndexes = remember(entries, filterMatchedParagraphIds) {
        val indexOfParagraph = HashMap<Long, Int>(paragraphs.size)
        var itemIndex = 0
        entries.forEach { group ->
            itemIndex++     // 粘性日期头部占一个列表项
            group.paragraphs.forEach { paragraph ->
                indexOfParagraph[paragraph.paragraph.paragraphId] = itemIndex
                itemIndex++
            }
        }
        filterMatchedParagraphIds.map { indexOfParagraph[it] ?: -1 }
    }

    // 下标随列表滚动更新：视口顶部及之后的第一条匹配段落就是「当前」匹配项；
    // 滚过最后一条匹配段落之后停在最后一条，避免用户滚动较远后跳转又往回滚。
    LaunchedEffect(matchEntryIndexes) {
        if (matchEntryIndexes.isEmpty()) {
            currentMatchIndex = -1
            return@LaunchedEffect
        }
        snapshotFlow { listState.firstVisibleItemIndex }.collect { topIndex ->
            val firstVisibleMatch = matchEntryIndexes.indexOfFirst { it >= topIndex }
            currentMatchIndex = if (firstVisibleMatch >= 0) {
                firstVisibleMatch
            } else {
                matchEntryIndexes.indexOfLast { it >= 0 }
            }
        }
    }

    // 是否显示日期选择对话框
    var showDatePicker by remember { mutableStateOf(false) }

    // 切换模式时收起键盘；切到写日记模式后自动聚焦输入框
    var hasRequestedFocus by rememberSaveable { mutableStateOf(false) }
    if (!hasRequestedFocus) {
        LaunchedEffect(mode, showAttachmentSheet, showRoleSheet) {
            if (mode.isWrite && !showAttachmentSheet && !showRoleSheet) {
                hasRequestedFocus = true
                focusRequester.requestFocus()
            } else if (mode.isRead) {
                keyboard?.hide()
                showFilterSheet = false
                showAttachmentSheet = false
            }
        }
    }

    // 删除对话框是否显示
    var showDeleteDialog by remember { mutableStateOf(false) }

    // 多选状态
    var isMutiChoice by remember { mutableStateOf(false) }
    val selectedIds = remember { mutableStateSetOf<Long>() }

    // 分享段落的图片（控制分享对话框的显示和隐藏）
    var shareImage by remember { mutableStateOf<File?>(null) }

    // 段落分享时生成图片的进度
    var shareAndroidBridge by remember { mutableStateOf<AndroidBridge?>(null) }
    var shareImageProgress by remember { mutableStateOf<ShareImageProgress?>(null) }

    /**
     * 执行段落操作
     */
    val doParagraphAction: (action: ParagraphAction) -> Unit = {
        when (it) {
            is ParagraphAction.Modify -> {
                val model = it.model
                val emotions = model.emotionModelList.associateBy(
                    keySelector = { emotion -> emotion.emotionTag.emotionId },
                    valueTransform = { emotion -> emotion.ref.degree }
                )

                // 修改附属数据
                val locationPair = if (model.location == null) {
                    null
                } else {
                    val location = Location(model.location.provider).apply {
                        latitude = model.location.latitude
                        longitude = model.location.longitude
                        model.location.altitude?.let {
                            altitude = model.location.altitude
                        }
                    }
                    Pair(model.location.isFineLocation, location)
                }

                inputState = inputState.copy(
                    draft = TextFieldValue(
                        text = model.paragraph.content,
                        selection = TextRange(model.paragraph.content.length)
                    ),
                    modifyingTargetId = model.paragraph.paragraphId,
                    originContent = model.paragraph.content,
                    attachment = ParagraphAttachment(
                        mediaUris = model.mediaList.map { media -> media.fileUri },
                        emotions = emotions,
                        privacyType = model.paragraph.privacyType,
                        date = model.date,
                        time = model.paragraph.createTime,
                        location = locationPair
                    )
                )

                // 切换到写模式并申请焦点
                mode = ParagraphMode.WRITE
                scope.launch {
                    if (focusRequester.requestFocus()) {
                        keyboard?.show()
                    }
                }
            }

            is ParagraphAction.Copy -> {
                val clipData = if (selectedIds.isEmpty()) {
                    ClipData.newPlainText("[Wanderer]Paragraph", it.model.paragraph.content)
                } else {
                    selectedIds.add(it.model.paragraph.paragraphId)
                    val contents =
                        paragraphs.filter { p -> selectedIds.contains(p.paragraph.paragraphId) }
                            .map { model -> model.paragraph.content }
                    val text = contents.joinToString("\n")
                    ClipData.newPlainText("[Wanderer]Paragraph", text)
                }

                val clipEntry = ClipEntry(clipData)
                scope.launch {
                    clipboard.setClipEntry(clipEntry)
                }
                selectedIds.clear()
                snackMessage = copyMessage
            }

            is ParagraphAction.Share -> {
                // 没有选中任何一个段落时，将该段落设置为选中
                if (selectedIds.isEmpty()) {
                    selectedIds.add(it.model.paragraph.paragraphId)
                }

                // 获取所有选中的段落
                val selectedParagraphs = paragraphs
                    .filter { paragraph -> selectedIds.contains(paragraph.paragraph.paragraphId) }

                // 将段落内容序列化为 JSON
                val jsonList = selectedParagraphs.toJson(shareSettings)

                // 生成图片
                shareAndroidBridge = generateWebViewImage(
                    jsonData = jsonList,
                    context = context,
                    listener = object : ImageGenerateListener {
                        override fun onLoadingStart() {
                            shareImageProgress = ShareImageProgress()
                        }

                        override fun onLoading(current: Int, total: Int) {
                            shareImageProgress =
                                ShareImageProgress(current = current, total = total)
                        }

                        override fun onDomFinished(bridge: AndroidBridge, total: Int) {
                            shareImageProgress = null
                            scope.launch {
                                val bitmap = captureWebView(bridge.backgroundWebView)
                                shareImage = bitmap?.let { b ->
                                    val file = saveBitmapToFile(context, b)
                                    b.recycle() // 回收 Bitmap
                                    return@let file
                                }
                                bridge.destroyWebView() // 销毁 WebView
                            }
                        }

                        override fun onError(message: String) {
                            shareImageProgress = null
                            snackMessage = message
                        }
                    }
                )
            }

            is ParagraphAction.Delete -> {
                if (selectedIds.isEmpty()) {
                    selectedIds.add(it.model.paragraph.paragraphId)
                }
                showDeleteDialog = true
            }

            is ParagraphAction.MutiChoice -> {
                selectedIds.add(it.model.paragraph.paragraphId)
                isMutiChoice = true
                snackMessage = howToExitMutiChoice
            }
        }
    }

    // 返回时若为写模式则先退出编辑，若为读模式则先清空筛选条件
    val readModeHasFilter = mode.isRead && filter.hasFilter
    val writeModeIsModifying = mode.isWrite && inputState.modifyingTargetId != null
    NavBackHandler(enabled = isMutiChoice || readModeHasFilter || writeModeIsModifying) {
        if (isMutiChoice) {
            isMutiChoice = false
            selectedIds.clear()
        } else if (readModeHasFilter) {
            paragraphViewModel.setFilter(ParagraphFilter())
        } else if (writeModeIsModifying) {
            inputState = InputState(attachment = ParagraphAttachment(date = LocalDate.now()))
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackHostState) },
        topBar = {
            ParagraphTopBar(
                hazeState = paragraphHazeState,
                mode = mode,
                filterCount = filter.conditionCount,
                onNavigateBack = onNavigateBack,
                onToggleMode = {
                    mode = if (mode.isRead) ParagraphMode.WRITE else ParagraphMode.READ
                    if (mode.isWrite) {
                        scope.launch {
                            if (focusRequester.requestFocus()) {
                                keyboard?.show()
                            }
                        }
                    } else {
                        keyboard?.hide()
                    }
                },
                onOpenFilter = { showFilterSheet = true },
                onShowDateSkipPickerDialog = { showDatePicker = true },
                paragraphFilter = filter,
                onToggleParagraphVisibility = {
                    val toggleVisibility: (Boolean) -> Unit = { show ->
                        paragraphViewModel.setFilter(
                            filter.copy(
                                showHiddenParagraph = show
                            )
                        )
                        snackMessage = if (show) {
                            showHiddenParagraphMessage
                        } else {
                            hideHiddenParagraphMessage
                        }
                    }

                    if (!it) {
                        toggleVisibility(false)
                    } else if (activity != null) {
                        BiometricHelper.showBiometricPrompt(
                            title = biometricTitle,
                            activity = activity,
                            callback = object : BiometricPrompt.AuthenticationCallback() {
                                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                                    toggleVisibility(it)
                                }

                                override fun onAuthenticationError(
                                    errorCode: Int,
                                    errString: CharSequence
                                ) {
                                    if (errorCode == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE || errorCode == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED) {
                                        toggleVisibility(true)
                                    }
                                }
                            }
                        )
                    } else {
                        toggleVisibility(true)
                    }
                }
            )
        },
        bottomBar = {
            // 贴在键盘上方的输入框
            /**
             * 输入内容变更，输入「@」时呼出角色选择对话框。
             */
            val onDraftChange: (TextFieldValue) -> Unit = { newValue ->
                val added = detectAddedChar(newValue.text, inputState.draft.text)
                // 删到角色引用上时整条删掉，避免露出「[role_ref:…]」的原始标记
                inputState = inputState.copy(
                    draft = removeBrokenToken(inputState.draft.text, newValue, RoleRichText)
                        ?: newValue
                )
                saveDraft(inputState.draft.text)

                if (added == '@') {
                    val caretIndex = newValue.selection.start - 1
                    mentionAtIndex = if (caretIndex in newValue.text.indices &&
                        newValue.text[caretIndex] == '@'
                    ) {
                        caretIndex
                    } else {
                        newValue.text.lastIndexOf('@')
                    }
                    showRoleSheet = true
                }
            }

            AnimatedVisibility(
                visible = mode.isWrite,
                enter = fadeIn() + slideInVertically { it },
                exit = fadeOut() + slideOutVertically { it }
            ) {
                ParagraphInputBar(
                    draft = inputState.draft,
                    onDraftChange = onDraftChange,
                    focusRequester = focusRequester,
                    originalContent = inputState.originContent,
                    onExitModify = {
                        inputState = InputState(
                            attachment = ParagraphAttachment(date = LocalDate.now())
                        )
                    },
                    attachment = inputState.attachment,
                    onOpenAttachment = { showAttachmentSheet = true },
                    onSend = {
                        scope.launch {
                            val content = inputState.draft.text.trim()
                            if (content.isNotEmpty()) {
                                // 保存数据，得到新增/修改的段落编号
                                val id = paragraphViewModel.sendParagraph(
                                    paragraphId = inputState.modifyingTargetId,
                                    content = content,
                                    attachment = inputState.attachment,
                                ) ?: return@launch
                                // 等列表刷新后滚动到该段落并高亮
                                pendingScrollParagraphId = id

                                // 清空输入框和附属数据，重置正在修改的段落编号
                                val attachment =
                                    ParagraphAttachment(date = inputState.attachment.date)  // 延续上一次的日期
                                inputState = InputState(
                                    attachment = attachment
                                )
                                saveDraft(inputState.draft.text)
                            }
                        }
                    },
                    onRemoveMedia = { index ->
                        val attachment = inputState.attachment.copy(
                            mediaUris = inputState.attachment.mediaUris.filterIndexed { i, _ -> i != index }
                        )
                        inputState = inputState.copy(
                            attachment = attachment
                        )
                    },
                    onHeightChanged = { inputBarHeightPx = it },
                    modifier = Modifier.imePadding(),
                    hazeState = paragraphHazeState
                )
            }
        }
    ) { innerPadding ->
        val topBarHeight = innerPadding.calculateTopPadding()
        // 仅占位内容在顶栏下方居中。列表从屏幕顶部开始布局，让卡片滚入顶栏背后。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = if (isLoading || entries.isEmpty()) topBarHeight else 0.dp)
        ) {
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .imePadding()
            ) {
                if (mode.isRead) {
                    // ---------------- 读日记模式 ----------------
                    Box(modifier = Modifier.weight(1f)) {
                        if (isLoading) {
                            ParagraphLoadingState()
                        } else if (entries.isEmpty()) {
                            ParagraphEmptyState()
                        } else {
                            ParagraphLazyList(
                                entries = entries,
                                hazeState = paragraphHazeState,
                                listState = listState,
                                contentPadding = PaddingValues(
                                    top = topBarHeight,
                                    // 筛选时右下角会显示跳转面板，底部需要额外避让
                                    bottom = navigationBarsDp + Interval.ListEdgeContentPadding + if (filter.hasFilter) 176.dp else 0.dp
                                ),
                                flashParagraphId = flashParagraphId,
                                onFlashFinished = { flashParagraphId = null },
                                isMutiChoice = isMutiChoice,
                                selectedIds = selectedIds,
                                revealedParagraphIds = revealedParagraphIds,
                                highlightKeywords = highlightKeywords,
                                onRevealContent = { paragraphId ->
                                    revealedParagraphIds += paragraphId
                                },
                                onDoAction = doParagraphAction,
                                onOpenRole = onOpenRole,
                                onOpenMedia = openMedia,
                            )
                        }

                        /**
                         * 在匹配项之间循环跳转。
                         */
                        val jumpToMatch: (step: Int) -> Unit = { step ->
                            if (filterMatchedParagraphIds.isNotEmpty()) {
                                val size = filterMatchedParagraphIds.size
                                val next = ((currentMatchIndex + step) % size + size) % size
                                currentMatchIndex = next
                                scope.launch { scrollById(filterMatchedParagraphIds[next]) }
                            }
                        }

                        this@Column.AnimatedVisibility(
                            modifier = Modifier.align(Alignment.BottomEnd),
                            visible = filter.hasFilter,
                            enter = fadeIn() + slideInHorizontally { it } + scaleIn(),
                            exit = fadeOut() + slideOutHorizontally { it } + scaleOut()
                        ) {
                            ParagraphJumpPanel(
                                currentIndex = currentMatchIndex,
                                totalCount = filterMatchedParagraphIds.size,
                                onJumpToPosition = { showJumpDialog = true },
                                onPrevious = { jumpToMatch(-1) },
                                onNext = { jumpToMatch(1) }
                            )
                        }
                    }
                } else {
                    // ---------------- 写日记模式 ----------------
                    if (isLoading) {
                        ParagraphLoadingState(bottomPadding = inputBarHeightDp)
                    } else if (entries.isEmpty()) {
                        ParagraphEmptyState(bottomPadding = inputBarHeightDp)
                    } else {
                        ParagraphLazyList(
                            entries = entries,
                            hazeState = paragraphHazeState,
                            listState = listState,
                            contentPadding = PaddingValues(
                                top = topBarHeight,
                                bottom = inputBarHeightDp + Interval.ListEdgeContentPadding
                            ),
                            flashParagraphId = flashParagraphId,
                            onFlashFinished = { flashParagraphId = null },
                            isMutiChoice = isMutiChoice,
                            selectedIds = selectedIds,
                            revealedParagraphIds = revealedParagraphIds,
                            onRevealContent = { paragraphId ->
                                revealedParagraphIds += paragraphId
                            },
                            onDoAction = doParagraphAction,
                            onOpenRole = onOpenRole,
                            onOpenMedia = openMedia,
                        )
                    }
                }
            }
        }
    }

    // 日期选择对话框
    if (showDatePicker) {
        DatePickerDialogWithFilter(
            initialDate = entries.getDate(listState.firstVisibleItemIndex),
            selectableDates = { timeMillis ->
                val effectiveMillis = entries.mapNotNull { TypeConverter.fromLocalDate(it.date) }
                effectiveMillis.contains(timeMillis)
            },
            yearRange = if (entries.isNotEmpty()) {
                entries.first().date.year..entries.last().date.year
            } else {
                val currentDate = LocalDate.now()
                currentDate.year..currentDate.year
            },
            onDismiss = { showDatePicker = false },
            onConfirm = { scope.launch { scrollByDate(it) } }
        )
    }

    // 分享时图片生成进度的对话框
    shareImageProgress?.let {
        val pictureIsGeneratingMessage = stringResource(R.string.picture_is_generating_message)
        ProgressDialog(
            current = it.current,
            total = it.total,
            onDismiss = { shareImageProgress = null },
            onConfirm = null,
            onCancel = {
                scope.launch { shareAndroidBridge?.destroyWebView() }
            },
            title = stringResource(R.string.share_diary),
            message = pictureIsGeneratingMessage
        )
    }

    // 分享 BottomSheet
    shareImage?.let { image ->
        ShareImageBottomSheet(
            imageFile = image,
            onDismiss = {
                scope.launch {
                    deleteFile(uri = image.toUri(), context = context)  // 删除单个文件
                    shareImage = null
                    clearMediaTempDir(context)  // 清理临时媒体目录
                }
            },
            showMessage = { snackMessage = it }
        )
    }

    paragraphViewModel.error?.let {
        ExceptionDialog(onDismiss = paragraphViewModel::dismissError, message = it)
    }

    // 段落删除对话框
    if (showDeleteDialog) {
        MessageDialog(
            onDismiss = { showDeleteDialog = false },
            title = stringResource(R.string.delete_paragraph),
            message = stringResource(R.string.delete_paragraph_dialog_message),
            onConfirm = {
                val ids = selectedIds.toSet()
                scope.launch {
                    if (paragraphViewModel.deleteParagraph(ids)) {
                        selectedIds.removeAll(ids)
                        snackMessage = deleteMessage
                    }
                }
            }
        )
    }

    // 过滤对话框
    if (showFilterSheet) {
        ParagraphFilterSheet(
            initialFilter = filter,
            emotionTags = emotionTags,
            onDismiss = {
                showFilterSheet = false
                paragraphViewModel.setFilter(it)
            }
        )
    }

    // 附属数据对话框
    if (showAttachmentSheet) {
        ParagraphAttachmentSheet(
            attachment = inputState.attachment,
            emotionTags = emotionTags,
            onAddEmotionTag = onAddEmotionTag,
            onDismiss = {
                showAttachmentSheet = false
                inputState = inputState.copy(
                    attachment = it
                )
            }
        )
    }

    // 角色对话框
    // 新建角色时下层页面仍可能保留在组合中。暂时隐藏弹窗，返回后继续本次 @ 选择。
    if (showRoleSheet && LocalIsTopNavScreen.current) {
        RoleSelectSheet(
            commonRoles = commonRoles,
            roleGroups = roleGroups,
            searchKeyword = roleSearchKeyword,
            searchResult = roleSearchResult,
            onSearchKeywordChange = onRoleSearchKeywordChange,
            onRoleSelected = { role ->
                val draft = if (mentionAtIndex >= 0) {
                    replaceMention(
                        draft = inputState.draft,
                        atIndex = mentionAtIndex,
                        role = role,
                    )
                } else {
                    // 找不到「@」时把引用插在光标处，格式与 replaceMention 保持一致
                    val mention = RoleRichText.mention(role)
                    val caret =
                        inputState.draft.selection.min.coerceIn(0, inputState.draft.text.length)
                    TextFieldValue(
                        text = inputState.draft.text.substring(0, caret) + mention +
                                inputState.draft.text.substring(caret),
                        selection = TextRange(caret + mention.length)
                    )
                }
                inputState = inputState.copy(
                    draft = draft
                )
                saveDraft(draft.text)
                mentionAtIndex = -1
                showRoleSheet = false
                onRoleSearchKeywordChange("")

                // 增加一次角色使用次数并修改最近使用时间
                paragraphViewModel.onRoleUsed(role.roleId)

            },
            onAddRole = {
                onRoleSearchKeywordChange("")
                onOpenRole(null)
            },
            onDismiss = {
                mentionAtIndex = -1
                showRoleSheet = false
                onRoleSearchKeywordChange("")
            }
        )
    }

    // 匹配的段落跳转对话框
    if (showJumpDialog) {
        JumpPositionDialog(
            maxCount = filterMatchedParagraphIds.size,
            onDismiss = { showJumpDialog = false },
            onConfirm = { position ->
                currentMatchIndex = position - 1
                filterMatchedParagraphIds.getOrNull(position - 1)
                    ?.let { scope.launch { scrollById(it) } }
            }
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ShareImageBottomSheet(
    imageFile: File,
    onDismiss: () -> Unit,
    showMessage: (String?) -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    // 是否已保存
    var isPictureSaved by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        contentWindowInsets = { immersiveSheetContentWindowInsets() },
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        // 标题
        Text(
            text = stringResource(R.string.share_preview),
            style = MaterialTheme.typography.titleLarge,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = Interval.DefaultPadding),
            textAlign = TextAlign.Center
        )

        // 图片预览
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 0.dp, max = 500.dp)
                .verticalScroll(rememberScrollState())
        ) {
            AsyncImage(
                model = imageFile,
                contentDescription = stringResource(R.string.preview_of_media_file),
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 80.dp)
                    .clip(RoundedCornerShape(Radius.Large)),
                error = painterResource(R.drawable.outline_error_24),
            )
        }

        // 操作按钮
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(Interval.DefaultPadding),
            horizontalArrangement = Arrangement.spacedBy(Interval.DefaultPadding)
        ) {
            Button(
                modifier = Modifier.weight(1f),
                onClick = {
                    val uri = imageFile.toUri()
                    val mineType = detectMimeType(context = context, uri = uri)
                    scope.launch {
                        try {
                            shareFile(
                                context = context,
                                targetFile = imageFile,
                                intentType = mineType
                            )
                        } catch (e: Exception) {
                            showMessage(e.message)
                        }
                    }
                },
            ) {
                Icon(imageVector = Icons.Default.Share, contentDescription = null)
                Spacer(modifier = Modifier.width(Interval.TextButtonIconPadding))
                Text(text = stringResource(R.string.share))
            }

            OutlinedButton(
                modifier = Modifier.weight(1f),
                onClick = {
                    if (isPictureSaved) return@OutlinedButton

                    val uri = imageFile.toUri()
                    scope.launch {
                        try {
                            val savedUri = saveMediaToGallery(context = context, mediaUri = uri)
                            if (savedUri != null) {
                                isPictureSaved = true
                            }
                        } catch (e: Exception) {
                            showMessage(e.message)
                        }
                    }
                }
            ) {
                if (!isPictureSaved) {
                    Icon(painter = painterResource(R.drawable.save_24px), contentDescription = null)
                    Spacer(modifier = Modifier.width(Interval.TextButtonIconPadding))
                    Text(text = stringResource(R.string.save_to_album))
                } else {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(Interval.TextButtonIconPadding))
                    Text(text = stringResource(R.string.saved))
                }
            }
        }
    }
}

/**
 * 段落界面顶部的标题栏。
 *
 * @param mode 当前模式
 * @param filterCount 已启用的筛选条件数量
 * @param onNavigateBack 返回回调
 * @param onToggleMode 切换读/写模式
 * @param onOpenFilter 打开筛选对话框
 * @param onShowDateSkipPickerDialog 打开日期跳转的日期选择对话框
 */
@Composable
private fun ParagraphTopBar(
    hazeState: HazeState,
    mode: ParagraphMode,
    filterCount: Int,
    onNavigateBack: () -> Unit,
    onToggleMode: () -> Unit,
    onOpenFilter: () -> Unit,
    onShowDateSkipPickerDialog: () -> Unit,
    paragraphFilter: ParagraphFilter,
    onToggleParagraphVisibility: (visible: Boolean) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    BlurTopBar(hazeState = hazeState) {
        Surface(color = Color.Transparent, contentColor = colorScheme.onSurface) {
            Column(modifier = Modifier.statusBarsPadding()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(64.dp)
                        .padding(start = 4.dp, end = 8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(onClick = onNavigateBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = stringResource(R.string.btn_back)
                        )
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(
                                if (mode.isRead) R.string.read_diary else R.string.write_diary
                            ),
                            style = MaterialTheme.typography.titleLarge
                        )
                    }

                    // 读日记模式：筛选入口
                    AnimatedVisibility(
                        visible = mode.isRead,
                        enter = fadeIn(),
                        exit = fadeOut(),
                    ) {
                        IconButton(onClick = onOpenFilter) {
                            Box {
                                Icon(
                                    painter = painterResource(R.drawable.outline_filter_alt_24),
                                    contentDescription = stringResource(R.string.filter_diary_paragraph)
                                )
                                if (filterCount > 0) {
                                    Box(
                                        modifier = Modifier
                                            .align(Alignment.TopEnd)
                                            .size(8.dp)
                                            .clip(CircleShape)
                                            .background(colorScheme.primary)
                                    )
                                }
                            }
                        }
                    }

                    // 日期跳转
                    IconButton(onClick = onShowDateSkipPickerDialog) {
                        Icon(
                            imageVector = Icons.Default.DateRange,
                            contentDescription = stringResource(R.string.skip_date)
                        )
                    }

                    // 隐私段落可见性切换
                    IconButton(
                        onClick = { onToggleParagraphVisibility(!paragraphFilter.showHiddenParagraph) }
                    ) {
                        if (paragraphFilter.showHiddenParagraph) {
                            Icon(
                                painter = painterResource(R.drawable.outline_visibility_24),
                                contentDescription = stringResource(R.string.toggle_private_paragraph_visibility)
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.outline_visibility_off_24),
                                contentDescription = stringResource(R.string.toggle_private_paragraph_visibility)
                            )
                        }
                    }

                    // 读/写模式切换
                    IconButton(onClick = onToggleMode) {
                        if (mode.isWrite) {
                            Icon(
                                imageVector = Icons.Default.Create,
                                contentDescription = stringResource(R.string.toggle_read_mode)
                            )
                        } else {
                            Icon(
                                painter = painterResource(R.drawable.baseline_menu_book_24),
                                contentDescription = stringResource(R.string.toggle_write_mode)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Preview(
    name = "Read Mode Light",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Read Mode Dark",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ParagraphScreenReadPreview() {
    MaterialAppTheme {
        ParagraphScreen(
            onNavigateBack = {},
            enterDate = LocalDate.now(),
            initialMode = ParagraphMode.READ,
            paragraphs = emptyList(),
            emotionTags = previewEmotionTags,
            commonRoles = emptyList(),
            roleGroups = emptyList()
        )
    }
}

@Preview(
    name = "Write Mode Light",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Write Mode Night",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ParagraphScreenWritePreview() {
    MaterialAppTheme {
        ParagraphScreen(
            onNavigateBack = {},
            enterDate = LocalDate.now(),
            initialMode = ParagraphMode.WRITE,
            paragraphs = emptyList(),
            emotionTags = previewEmotionTags,
            commonRoles = emptyList(),
            roleGroups = emptyList()
        )
    }
}

@Preview(
    name = "Attachment - Media",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Attachment - Media Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ParagraphAttachmentMediaPreview() {
    MaterialAppTheme {
        Surface {
            ParagraphAttachmentContent(
                attachment = previewAttachment,
                emotionTags = previewEmotionTags,
                onAttachmentChange = {},
                onTakePicture = {},
                onPickFromAlbum = {},
                onAddEmotionTag = {},
                onPickDate = {},
                onPickTime = {},
                initialTab = ParagraphAttachmentTab.MEDIA
            )
        }
    }
}

@Preview(
    name = "Attachment - Emotion",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Composable
private fun ParagraphAttachmentEmotionPreview() {
    MaterialAppTheme {
        Surface {
            ParagraphAttachmentContent(
                attachment = previewAttachment,
                emotionTags = previewEmotionTags,
                onAttachmentChange = {},
                onTakePicture = {},
                onPickFromAlbum = {},
                onAddEmotionTag = {},
                onPickDate = {},
                onPickTime = {},
                initialTab = ParagraphAttachmentTab.EMOTION
            )
        }
    }
}

@Preview(
    name = "Attachment - Location",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Attachment - Location Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ParagraphAttachmentLocationPreview() {
    MaterialAppTheme {
        Surface {
            ParagraphAttachmentContent(
                attachment = previewAttachment,
                emotionTags = previewEmotionTags,
                onAttachmentChange = {},
                onTakePicture = {},
                onPickFromAlbum = {},
                onAddEmotionTag = {},
                onPickDate = {},
                onPickTime = {},
                initialTab = ParagraphAttachmentTab.LOCATION
            )
        }
    }
}

@Preview(
    name = "Attachment - Location Recorded",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Composable
private fun ParagraphAttachmentLocationRecordedPreview() {
    val location = Location("gps").apply {
        latitude = 29.68220
        longitude = 116.00860
        altitude = 32.5
    }
    val originalLocation = Pair(true, location)
    MaterialAppTheme {
        Surface {
            ParagraphAttachmentContent(
                attachment = previewAttachment.copy(
                    location = originalLocation,
                    locationMode = ParagraphLocationMode.ORIGINAL
                ),
                emotionTags = previewEmotionTags,
                onAttachmentChange = {},
                onTakePicture = {},
                onPickFromAlbum = {},
                onAddEmotionTag = {},
                onPickDate = {},
                onPickTime = {},
                initialTab = ParagraphAttachmentTab.LOCATION,
                originalLocation = originalLocation
            )
        }
    }
}

@Preview(
    name = "Attachment - Location Recording",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Composable
private fun ParagraphAttachmentLocationRecordingPreview() {
    val location = Location("gps").apply {
        latitude = 29.68220
        longitude = 116.00860
        altitude = 32.5
    }
    val originalLocation = Pair(true, location)
    MaterialAppTheme {
        Surface {
            ParagraphAttachmentContent(
                attachment = previewAttachment.copy(
                    location = null,
                    locationMode = ParagraphLocationMode.CURRENT
                ),
                emotionTags = previewEmotionTags,
                onAttachmentChange = {},
                onTakePicture = {},
                onPickFromAlbum = {},
                onAddEmotionTag = {},
                onPickDate = {},
                onPickTime = {},
                initialTab = ParagraphAttachmentTab.LOCATION,
                originalLocation = originalLocation
            )
        }
    }
}

@Preview(
    name = "Attachment - Privacy",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Composable
private fun ParagraphAttachmentPrivacyPreview() {
    MaterialAppTheme {
        Surface {
            ParagraphAttachmentContent(
                attachment = previewAttachment,
                emotionTags = previewEmotionTags,
                onAttachmentChange = {},
                onTakePicture = {},
                onPickFromAlbum = {},
                onAddEmotionTag = {},
                onPickDate = {},
                onPickTime = {},
                initialTab = ParagraphAttachmentTab.PRIVACY
            )
        }
    }
}

@Preview(
    name = "Attachment - Date Time",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Composable
private fun ParagraphAttachmentDateTimePreview() {
    MaterialAppTheme {
        Surface {
            ParagraphAttachmentContent(
                attachment = previewAttachment,
                emotionTags = previewEmotionTags,
                onAttachmentChange = {},
                onTakePicture = {},
                onPickFromAlbum = {},
                onAddEmotionTag = {},
                onPickDate = {},
                onPickTime = {},
                initialTab = ParagraphAttachmentTab.DATE_TIME
            )
        }
    }
}

private val previewAttachment: ParagraphAttachment = ParagraphAttachment(
    mediaUris = listOf("".toUri(), "".toUri()),
    emotions = mapOf(1L to 3, 3L to 2),
    privacyType = ParagraphPrivacyType.HIDE_CONTENT.ordinal,
    date = LocalDate.now(),
    time = java.time.LocalTime.of(21, 30)
)
