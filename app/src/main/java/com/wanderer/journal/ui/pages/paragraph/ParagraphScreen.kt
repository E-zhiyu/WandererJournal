package com.wanderer.journal.ui.pages.paragraph

import android.content.ClipData
import android.content.res.Configuration
import android.location.Location
import android.net.Uri
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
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
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil3.compose.AsyncImage
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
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
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.components.dialogs.ProgressDialog
import com.wanderer.journal.ui.components.immersiveSheetContentWindowInsets
import com.wanderer.journal.ui.navigation.back.NavBackHandler
import com.wanderer.journal.ui.navigation.ScreenNavKey
import com.wanderer.journal.ui.navigation.SharedElementTransition
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import kotlin.math.roundToInt

sealed class ParagraphAction(val model: ParagraphUnionModel) {
    class Modify(model: ParagraphUnionModel) : ParagraphAction(model)
    class Copy(model: ParagraphUnionModel) : ParagraphAction(model)
    class Share(model: ParagraphUnionModel) : ParagraphAction(model)
    class Delete(model: ParagraphUnionModel) : ParagraphAction(model)
    class MutiChoice(model: ParagraphUnionModel) : ParagraphAction(model)
}

// 段落分享时生成图片的进度
private class ShareImageProgress(val current: Int = 0, val total: Int = 0)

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
 * @param onAddRole 新建角色回调
 * @param onRoleSearchKeywordChange 角色搜索关键词变更回调
 */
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
    onAddRole: () -> Unit = {},
    onRoleSearchKeywordChange: (String) -> Unit = {},
    paragraphViewModel: ParagraphViewModel = paragraphViewModel(),
    draftViewModel: DiaryDraftViewModel = dsDiaryDraftViewModel(),
    shareViewModel: DiaryShareViewModel = dsDiaryShareViewModel(),
) {
    val context = LocalContext.current
    val activity = context as? FragmentActivity
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()
    val clipboard = LocalClipboard.current

    // 分享设置项
    val shareSettings by shareViewModel.diaryShare.collectAsStateWithLifecycle()

    /**
     * 打开全屏大图。
     *
     * [transition] 描述「从哪一格展开、退场回哪一格」，由缩略图按自身所在的位置算出来；
     * 传下去之后这一层就是共享元素转场，进场与退场都由导航场景接管。
     */
    val openMedia: (Int, List<Uri>, SharedElementTransition) -> Unit =
        { index, uris, transition ->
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
    var attachment by remember { mutableStateOf(ParagraphAttachment(date = enterDate)) }
    var draft by remember { mutableStateOf(TextFieldValue("")) }
    var modifyingTargetId by remember { mutableStateOf<Long?>(null) }        // 正在修改的段落编号
    var revealedParagraphIds by remember { mutableStateOf(emptySet<Long>()) }   // 显示文本内容的非隐私段落编号

    // 进入界面时填充保存的草稿
    LaunchedEffect(Unit) {
        val savedDraft = draftViewModel.loadDiaryDraft()
        // 读取期间用户已经开始输入或改段落时不覆盖他的内容
        if (savedDraft.isNotEmpty() && draft.text.isEmpty()) {
            draft = TextFieldValue(
                text = savedDraft,
                selection = TextRange(savedDraft.length)
            )
        }
    }

    /**
     * 设置草稿内容并保存
     */
    fun setDraftAndSave(newValue: TextFieldValue) {
        draft = newValue

        // 仅在不修改段落时保存草稿
        if (modifyingTargetId == null) {
            draftViewModel.setDiaryDraft(newValue.text)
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
    val imeInsets = WindowInsets.ime
    val navigationBarsDp = with(density) {
        WindowInsets.navigationBars.getBottom(density).toDp()
    }

    var inputBarHeightPx by remember { mutableIntStateOf(0) }
    val inputBarHeightDp = with(density) { inputBarHeightPx.toDp() }

    // 呼出对话框那一刻的键盘高度：在点击回调里读取并记下来，
    var keyboardLiftAtOpenPx by remember { mutableIntStateOf(0) }

    val sheetOpen = showAttachmentSheet || showRoleSheet
    val heldLiftPx = remember { Animatable(0f) }
    LaunchedEffect(sheetOpen) {
        if (!sheetOpen) {
            heldLiftPx.snapTo(0f)
            return@LaunchedEffect
        }

        val startLiftPx = keyboardLiftAtOpenPx.toFloat()
        if (startLiftPx <= 0f) return@LaunchedEffect

        // 先把输入框托在当前高度，这样键盘归零的那一帧它仍停在原处
        heldLiftPx.snapTo(startLiftPx)

        // 键盘高度的第一次变化：一帧内直接归零说明系统没有动画，由这里的动画补上；
        // 若是一点一点下降，说明系统正在播键盘收起动画，立刻交还给 imePadding()。
        val firstChangePx = snapshotFlow { imeInsets.getBottom(density).toFloat() }
            .drop(1)
            .first()
        if (firstChangePx == 0f) {
            heldLiftPx.animateTo(
                targetValue = 0f,
                animationSpec = tween(durationMillis = 220, easing = FastOutSlowInEasing)
            )
        } else {
            heldLiftPx.snapTo(0f)
        }
    }

    // ---- 列表内容 ----
    val entries = remember(paragraphs) { paragraphs.withDateSeparators() }

    // 搜索关键词高亮
    val filter by paragraphViewModel.filter.collectAsStateWithLifecycle()
    val highlightKeywords = remember(filter.keyword) { filter.keywords }

    // 进入界面时的初始位置滚动
    var didInitialScroll by rememberSaveable { mutableStateOf(false) }  // 是否已经做过一次初始滚动
    LaunchedEffect(isLoading, entries.size) {
        if (didInitialScroll || isLoading || entries.isEmpty()) return@LaunchedEffect
        val index = entries.indexOfFirst {
            it is ParagraphListEntry.Separator && !it.date.isBefore(enterDate)
        }
        listState.scrollToItem(if (index >= 0) index else entries.lastIndex)
        didInitialScroll = true
    }

    // 段落跳转相关的变量
    var currentMatchIndex by remember { mutableIntStateOf(-1) }         // 匹配项跳转的下标
    var flashParagraphId by remember { mutableStateOf<Long?>(null) }    // 需要闪烁的段落 id；null 表示没有

    // 各条匹配段落在列表里的下标（含日期分隔项），用于按视口位置推算「当前」匹配项
    val matchEntryIndexes = remember(entries, filterMatchedParagraphIds) {
        val indexOfParagraph = HashMap<Long, Int>(entries.size)
        entries.forEachIndexed { index, entry ->
            if (entry is ParagraphListEntry.Item) {
                indexOfParagraph[entry.model.paragraph.paragraphId] = index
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

    /**
     * 把指定段落滚动到可见位置。
     */
    val scrollToParagraph: (Long) -> Unit = { paragraphId ->
        val index = entries.indexOfFirst {
            it is ParagraphListEntry.Item && it.model.paragraph.paragraphId == paragraphId
        }
        if (index >= 0) {
            scope.launch {
                val firstVisible = listState.firstVisibleItemIndex
                if (firstVisible < index - 5) {
                    listState.scrollToItem(index - 5)
                } else if (firstVisible > index + 5) {
                    listState.scrollToItem(index + 5)
                }
                listState.animateScrollToItem(index)
                flashParagraphId = paragraphId
            }
        }
    }

    // 切换模式时收起键盘；切到写日记模式后自动聚焦输入框
    LaunchedEffect(mode, showAttachmentSheet, showRoleSheet) {
        if (mode.isWrite && !showAttachmentSheet && !showRoleSheet) {
            focusRequester.requestFocus()
        } else if (mode.isRead) {
            keyboard?.hide()
            showFilterSheet = false
            showAttachmentSheet = false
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

                // 修改文本框内容
                modifyingTargetId = model.paragraph.paragraphId
                draft = TextFieldValue(
                    text = model.paragraph.content,
                    selection = TextRange(model.paragraph.content.length)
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
                attachment = ParagraphAttachment(
                    mediaUris = model.mediaList.map { media -> media.fileUri },
                    emotions = emotions,
                    privacyType = model.paragraph.privacyType,
                    date = model.date,
                    time = model.paragraph.createTime,
                    location = locationPair
                )

                // 申请焦点
                scope.launch {
                    focusRequester.requestFocus()
                    keyboard?.show()
                }
            }

            is ParagraphAction.Copy -> {
                scope.launch {
                    val clipData =
                        ClipData.newPlainText("[Wanderer]Paragraph", it.model.paragraph.content)
                    val clipEntry = ClipEntry(clipData)
                    clipboard.setClipEntry(clipEntry)
                }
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

    // TODO:尝试为日期分隔胶囊添加半透明粘性头部效果

    // 返回时若为写模式则先退出编辑，若为读模式则先清空筛选条件
    val readModeHasFilter = mode.isRead && filter.hasFilter
    val writeModeIsModifying = mode.isWrite && modifyingTargetId != null
    NavBackHandler(
        enabled = isMutiChoice || readModeHasFilter || writeModeIsModifying
    ) {
        if (isMutiChoice) {
            isMutiChoice = false
            selectedIds.clear()
        } else if (readModeHasFilter) {
            paragraphViewModel.setFilter(ParagraphFilter())
        } else if (writeModeIsModifying) {
            modifyingTargetId = null
            attachment = ParagraphAttachment(date = enterDate)
            draft = TextFieldValue()    // 不影响已保存的草稿
        }
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackHostState) },
        topBar = {
            ParagraphTopBar(
                mode = mode,
                date = enterDate,
                filterCount = filter.conditionCount,
                onNavigateBack = onNavigateBack,
                onToggleMode = {
                    mode = if (mode.isRead) ParagraphMode.WRITE else ParagraphMode.READ
                },
                onOpenFilter = { showFilterSheet = true },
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
            if (mode.isWrite) {
                // 补偿位移 = 保持高度 - 系统键盘高度。平时不读键盘高度，全部交给 imePadding()
                val heldPx = heldLiftPx.value
                val heldResidualPx = if (heldPx > 0f) {
                    (heldPx - imeInsets.getBottom(density)).coerceAtLeast(0f).roundToInt()
                } else {
                    0
                }

                /**
                 * 输入内容变更，输入「@」时呼出角色选择对话框。
                 */
                val onDraftChange: (TextFieldValue) -> Unit = { newValue ->
                    val added = detectAddedChar(newValue.text, draft.text)
                    // 删到角色引用上时整条删掉，避免露出「[role_ref:…]」的原始标记
                    setDraftAndSave(
                        removeBrokenToken(draft.text, newValue, RoleRichText) ?: newValue
                    )

                    if (added == '@') {
                        val caretIndex = newValue.selection.start - 1
                        mentionAtIndex = if (caretIndex in newValue.text.indices &&
                            newValue.text[caretIndex] == '@'
                        ) {
                            caretIndex
                        } else {
                            newValue.text.lastIndexOf('@')
                        }
                        // 记下此刻的键盘高度：角色对话框弹出后键盘会瞬间收起
                        keyboardLiftAtOpenPx = imeInsets.getBottom(density)
                        showRoleSheet = true
                    }
                }

                ParagraphInputBar(
                    draft = draft,
                    onDraftChange = onDraftChange,
                    focusRequester = focusRequester,
                    showModifyHeader = modifyingTargetId != null,
                    onExitModify = {
                        modifyingTargetId = null
                        attachment = ParagraphAttachment(date = enterDate)
                        draft = TextFieldValue()    // 不影响已保存的草稿
                    },
                    attachment = attachment,
                    onOpenAttachment = {
                        // 记下此刻的键盘高度：对话框弹出后键盘会瞬间收起
                        keyboardLiftAtOpenPx = imeInsets.getBottom(density)
                        showAttachmentSheet = true
                    },
                    onSend = {
                        scope.launch {
                            val content = draft.text.trim()
                            if (content.isNotEmpty()) {
                                // 保存数据
                                paragraphViewModel.sendParagraph(
                                    paragraphId = modifyingTargetId,
                                    content = content,
                                    attachment = attachment,
                                    context = context
                                )

                                // 清空输入框和附属数据，重置正在修改的段落编号
                                setDraftAndSave(TextFieldValue())
                                attachment = ParagraphAttachment(date = attachment.date)
                                modifyingTargetId = null
                            }
                        }
                    },
                    onRemoveMedia = { index ->
                        attachment = attachment.copy(
                            mediaUris = attachment.mediaUris.filterIndexed { i, _ -> i != index }
                        )
                    },
                    onHeightChanged = { inputBarHeightPx = it },
                    modifier = Modifier
                        .offset { IntOffset(0, -heldResidualPx) }
                        .imePadding()
                )
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(top = innerPadding.calculateTopPadding())
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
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
                                listState = listState,
                                contentPadding = PaddingValues(
                                    top = 8.dp,
                                    // 筛选时右下角会显示跳转面板，底部需要额外避让
                                    bottom = navigationBarsDp + if (filter.hasFilter) 176.dp else 24.dp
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
                                onOpenMedia = openMedia,
                            )
                        }

                        /**
                         * 在匹配项之间循环跳转。
                         */
                        val jumpToMatch: (Int) -> Unit = { step ->
                            if (filterMatchedParagraphIds.isNotEmpty()) {
                                val size = filterMatchedParagraphIds.size
                                val next = ((currentMatchIndex + step) % size + size) % size
                                currentMatchIndex = next
                                scrollToParagraph(filterMatchedParagraphIds[next])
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
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            // 列表可用区域与键盘同步收缩（直接使用系统 insets，无自定义动画）
                            .imePadding()
                    ) {
                        if (isLoading) {
                            ParagraphLoadingState(bottomPadding = inputBarHeightDp)
                        } else if (entries.isEmpty()) {
                            ParagraphEmptyState(bottomPadding = inputBarHeightDp)
                        } else {
                            ParagraphLazyList(
                                entries = entries,
                                listState = listState,
                                contentPadding = PaddingValues(
                                    top = 8.dp,
                                    bottom = inputBarHeightDp + 8.dp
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
                                onOpenMedia = openMedia,
                            )
                        }
                    }
                }
            }
        }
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

    // 段落删除对话框
    if (showDeleteDialog) {
        MessageDialog(
            onDismiss = { showDeleteDialog = false },
            title = stringResource(R.string.delete_paragraph),
            message = stringResource(R.string.delete_paragraph_dialog_message),
            onConfirm = {
                paragraphViewModel.deleteParagraph(
                    ids = selectedIds.toSet(),  // 复制一份，防止被后续的 clear 清空
                    context = context
                )
                selectedIds.clear()
                snackMessage = deleteMessage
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
            attachment = attachment,
            emotionTags = emotionTags,
            onAddEmotionTag = onAddEmotionTag,
            onDismiss = {
                showAttachmentSheet = false
                attachment = it
            }
        )
    }

    // 角色对话框
    if (showRoleSheet) {
        RoleSelectSheet(
            commonRoles = commonRoles,
            roleGroups = roleGroups,
            searchKeyword = roleSearchKeyword,
            searchResult = roleSearchResult,
            onSearchKeywordChange = onRoleSearchKeywordChange,
            onRoleSelected = { role ->
                val newDraft = if (mentionAtIndex >= 0) {
                    replaceMention(
                        draft = draft,
                        atIndex = mentionAtIndex,
                        role = role,
                    )
                } else {
                    // 找不到「@」时把引用插在光标处，格式与 replaceMention 保持一致
                    val mention = RoleRichText.mention(role)
                    val caret = draft.selection.min.coerceIn(0, draft.text.length)
                    TextFieldValue(
                        text = draft.text.substring(0, caret) + mention +
                                draft.text.substring(caret),
                        selection = TextRange(caret + mention.length)
                    )
                }
                setDraftAndSave(newDraft)
                mentionAtIndex = -1
                showRoleSheet = false
                onRoleSearchKeywordChange("")

                // 增加一次角色使用次数并修改最近使用时间
                paragraphViewModel.onRoleUsed(role.roleId)

            },
            onAddRole = {
                onRoleSearchKeywordChange("")
                onAddRole()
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
                    ?.let { scrollToParagraph(it) }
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
                Spacer(modifier = Modifier.width(Interval.IconTextPadding))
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
                    Spacer(modifier = Modifier.width(Interval.IconTextPadding))
                    Text(text = stringResource(R.string.save_to_album))
                } else {
                    Icon(imageVector = Icons.Default.Check, contentDescription = null)
                    Spacer(modifier = Modifier.width(Interval.IconTextPadding))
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
 * @param date 当前日记日期
 * @param filterCount 已启用的筛选条件数量
 * @param onNavigateBack 返回回调
 * @param onToggleMode 切换读/写模式
 * @param onOpenFilter 打开筛选对话框
 */
@Composable
private fun ParagraphTopBar(
    mode: ParagraphMode,
    date: LocalDate,
    filterCount: Int,
    onNavigateBack: () -> Unit,
    onToggleMode: () -> Unit,
    onOpenFilter: () -> Unit,
    paragraphFilter: ParagraphFilter,
    onToggleParagraphVisibility: (visible: Boolean) -> Unit,
) {
    val colorScheme = MaterialTheme.colorScheme

    Surface(color = colorScheme.surface) {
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
                    if (mode.isWrite) {
                        Text(
                            text = date.format(CustomDateTimeFormatter.DateWithWeek),
                            style = MaterialTheme.typography.labelMedium,
                            color = colorScheme.outline
                        )
                    }
                }

                // 读日记模式：筛选入口
                if (mode.isRead) {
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
