package com.wanderer.journal.ui.pages.diary

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.ime
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Create
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.time.LocalDate
import kotlin.math.roundToInt
import kotlin.time.Duration.Companion.milliseconds

/**
 * 段落界面。
 *
 * 读日记与写日记两种模式合并到同一个界面中：
 * - 读日记模式：搜索日记内容，并按情绪标签、媒体与地理位置筛选段落后跳转；
 * - 写日记模式：显示贴在键盘上方的输入框，段落附属数据（媒体、情绪标签、隐私类别、
 *   日期与时间）收纳在通过输入框左侧「链接」按钮呼出的底部对话框中。
 *
 * 说明：本次仅完成界面布局，数据读写逻辑尚未迁移。下方参数中与数据相关的部分
 * 只是为后续接入 Paging / Room 预留的入口。
 *
 * @param onNavigateBack 返回回调
 * @param enterDate 进入界面时对应的日记日期
 * @param initialMode 初始模式
 * @param paragraphs 待显示的段落（后续由分页数据提供）
 * @param emotionTags 全量情绪标签
 * @param searchHistory 搜索历史
 * @param commonRoles 常用角色
 * @param roleGroups 角色分组
 * @param onSendParagraph 发送段落回调
 * @param onTakePicture 拍照回调
 * @param onPickFromAlbum 从相册中选择媒体回调
 * @param onAddEmotionTag 新建情绪标签回调
 * @param onAddRole 新建角色回调
 * @param onClearSearchHistory 清除搜索历史回调
 */
@Composable
fun ParagraphScreen(
    onNavigateBack: () -> Unit,
    enterDate: LocalDate,
    initialMode: ParagraphMode = ParagraphMode.WRITE,
    paragraphs: List<ParagraphDisplay> = emptyList(),
    emotionTags: List<ParagraphEmotion> = emptyList(),
    searchHistory: List<String> = emptyList(),
    commonRoles: List<String> = emptyList(),
    roleGroups: List<Pair<String, List<String>>> = emptyList(),
    onSendParagraph: (content: String, attachment: ParagraphAttachment) -> Unit = { _, _ -> },
    onTakePicture: () -> Unit = {},
    onPickFromAlbum: () -> Unit = {},
    onAddEmotionTag: () -> Unit = {},
    onAddRole: () -> Unit = {},
    onClearSearchHistory: () -> Unit = {}
) {
    val colorScheme = MaterialTheme.colorScheme
    val scope = rememberCoroutineScope()
    val keyboard = LocalSoftwareKeyboardController.current
    val focusRequester = remember { FocusRequester() }
    val listState = rememberLazyListState()

    // ---- 界面状态 ----
    var mode by remember { mutableStateOf(initialMode) }
    var filter by remember { mutableStateOf(ParagraphFilter()) }
    var attachment by remember { mutableStateOf(ParagraphAttachment(date = enterDate)) }
    var draft by remember { mutableStateOf(TextFieldValue("")) }
    var editingContent by remember { mutableStateOf<String?>(null) }
    var revealedParagraphIds by remember { mutableStateOf(emptySet<Long>()) }

    // ---- 对话框与底部弹窗状态 ----
    var showFilterSheet by remember { mutableStateOf(false) }
    var showAttachmentSheet by remember { mutableStateOf(false) }
    var showRoleSheet by remember { mutableStateOf(false) }
    var showJumpDialog by remember { mutableStateOf(false) }

    // 「@」在输入文本中的位置，用于选择角色后替换
    var mentionAtIndex by remember { mutableIntStateOf(-1) }

    // ---- 输入框高度与导航栏高度 ----
    // 键盘高度交由 Modifier.imePadding() 在布局阶段读取系统逐帧上报的 insets，
    // 不再使用自定义动画：键盘弹出的每一帧输入框都严格贴在键盘上沿。
    val density = LocalDensity.current
    // WindowInsets.ime 的取值依赖组合上下文，这里先取出对象，
    // 之后在点击回调、snapshotFlow 里用它的 getBottom() 读取实时值
    val imeInsets = WindowInsets.ime
    val navigationBarsDp = with(density) {
        WindowInsets.navigationBars.getBottom(density).toDp()
    }

    var inputBarHeightPx by remember { mutableIntStateOf(0) }
    val inputBarHeightDp = with(density) { inputBarHeightPx.toDp() }

    // 底部对话框会另开窗口并抢走焦点，此时键盘是「瞬间消失」的：系统不发动画，
    // imePadding() 会在一帧内归零，输入框就会突然掉到屏幕底部。
    // heldLiftPx 用来在那一刻把输入框暂时托在原位，再补一段下滑动画。
    val sheetOpen = showAttachmentSheet || showRoleSheet
    val heldLiftPx = remember { Animatable(0f) }

    // 呼出对话框那一刻的键盘高度：在点击回调里读取并记下来，
    // 免得等对话框窗口开出来、键盘已经归零之后才去读（那样只能读到 0）。
    var keyboardLiftAtOpenPx by remember { mutableIntStateOf(0) }

    LaunchedEffect(sheetOpen) {
        if (!sheetOpen) {
            // 对话框关闭、键盘重新弹出：交还给 imePadding()，由系统动画逐帧跟随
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

    // 补偿位移 = 保持高度 - 系统键盘高度。平时不读键盘高度，全部交给 imePadding()；
    // 只有「保持」动画进行的那 200 多毫秒才会在这里读取（也只重组这段时间）。
    val heldPx = heldLiftPx.value
    val heldResidualPx = if (heldPx > 0f) {
        (heldPx - imeInsets.getBottom(density)).coerceAtLeast(0f).roundToInt()
    } else {
        0
    }

    // ---- 列表内容 ----
    // 布局阶段使用内存过滤演示筛选效果，正式实现应由数据库查询完成
    val visibleParagraphs = remember(paragraphs, filter) {
        if (!filter.hasFilter) paragraphs else paragraphs.filter { it.matches(filter) }
    }
    val entries = rememberParagraphEntries(visibleParagraphs)

    var currentMatchIndex by remember { mutableIntStateOf(-1) }
    LaunchedEffect(visibleParagraphs.size) {
        currentMatchIndex = visibleParagraphs.lastIndex
    }

    /**
     * 把指定段落滚动到可见位置。
     */
    val scrollToParagraph: (Long) -> Unit = { paragraphId ->
        val index = entries.indexOfFirst {
            it is ParagraphListEntry.Item && it.paragraph.paragraphId == paragraphId
        }
        if (index >= 0) {
            scope.launch { listState.animateScrollToItem(index) }
        }
    }

    /**
     * 在匹配项之间循环跳转。
     */
    val jumpToMatch: (Int) -> Unit = { step ->
        if (visibleParagraphs.isNotEmpty()) {
            val size = visibleParagraphs.size
            val next = ((currentMatchIndex + step) % size + size) % size
            currentMatchIndex = next
            scrollToParagraph(visibleParagraphs[next].paragraphId)
        }
    }

    // 切换模式时收起键盘；切到写日记模式后自动聚焦输入框
    LaunchedEffect(mode) {
        if (mode.isRead) {
            keyboard?.hide()
            showFilterSheet = false
            showAttachmentSheet = false
        }
    }
    LaunchedEffect(mode, showAttachmentSheet, showRoleSheet) {
        if (mode.isWrite && !showAttachmentSheet && !showRoleSheet) {
            // 等待输入框完成布局后再请求焦点
            delay(80.milliseconds)
            focusRequester.requestFocus()
        }
    }

    /**
     * 输入内容变更，输入「@」时呼出角色选择对话框。
     */
    val onDraftChange: (TextFieldValue) -> Unit = { newValue ->
        val added = detectAddedChar(newValue.text, draft.text)
        draft = newValue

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

    Scaffold(
        modifier = Modifier
            .fillMaxSize()
            // 空白处的点击也要在这里消费掉：纯布局节点不参与命中测试，
            // 否则事件会继续向下派发给叠在下面的上一级界面
            .pointerInput(Unit) { detectTapGestures { } },
        containerColor = colorScheme.background,
        // 系统栏留白由各区自己处理：顶栏用 statusBarsPadding()，列表用 navigationBarsDp
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            ParagraphTopBar(
                mode = mode,
                date = enterDate,
                filterCount = filter.conditionCount,
                onNavigateBack = onNavigateBack,
                onToggleMode = {
                    mode = if (mode.isRead) ParagraphMode.WRITE else ParagraphMode.READ
                },
                onOpenFilter = { showFilterSheet = true }
            )
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            Column(modifier = Modifier.fillMaxSize()) {
                if (mode.isRead) {
                    // ---------------- 读日记模式 ----------------
                    ParagraphSearchHeader(
                        filter = filter,
                        onFilterChange = { filter = it },
                        searchHistory = searchHistory,
                        onClearHistory = onClearSearchHistory
                    )

                    ParagraphFilterSummary(
                        filter = filter,
                        emotionTags = emotionTags,
                        onFilterChange = { filter = it }
                    )

                    Box(modifier = Modifier.weight(1f)) {
                        if (entries.isEmpty()) {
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
                                revealedParagraphIds = revealedParagraphIds,
                                onRevealContent = { paragraphId ->
                                    revealedParagraphIds = revealedParagraphIds + paragraphId
                                },
                                onParagraphClick = { paragraph ->
                                    // 旧界面中通过段落菜单的「修改内容」进入编辑，这里直接切换模式
                                    mode = ParagraphMode.WRITE
                                    editingContent = paragraph.content
                                    draft = TextFieldValue(
                                        text = paragraph.content,
                                        selection = TextRange(paragraph.content.length)
                                    )
                                    attachment = ParagraphAttachment(
                                        mediaUris = paragraph.mediaUris,
                                        emotions = paragraph.emotions.associate {
                                            it.emotionId to it.degree
                                        },
                                        privacyType = paragraph.privacyType
                                    )
                                }
                            )
                        }

                        if (filter.hasFilter) {
                            ParagraphJumpPanel(
                                modifier = Modifier.align(Alignment.BottomEnd),
                                currentIndex = currentMatchIndex,
                                totalCount = visibleParagraphs.size,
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
                        if (entries.isEmpty()) {
                            ParagraphEmptyState(bottomPadding = inputBarHeightDp)
                        } else {
                            ParagraphLazyList(
                                entries = entries,
                                listState = listState,
                                contentPadding = PaddingValues(
                                    top = 8.dp,
                                    bottom = inputBarHeightDp + 8.dp
                                ),
                                revealedParagraphIds = revealedParagraphIds,
                                onRevealContent = { paragraphId ->
                                    revealedParagraphIds = revealedParagraphIds + paragraphId
                                }
                            )
                        }
                    }
                }
            }

            // 贴在键盘上方的输入框
            if (mode.isWrite) {
                ParagraphInputBar(
                    draft = draft,
                    onDraftChange = onDraftChange,
                    focusRequester = focusRequester,
                    editingContent = editingContent,
                    onExitEdit = {
                        editingContent = null
                        draft = TextFieldValue("")
                    },
                    attachment = attachment,
                    onOpenAttachment = {
                        // 记下此刻的键盘高度：对话框弹出后键盘会瞬间收起
                        keyboardLiftAtOpenPx = imeInsets.getBottom(density)
                        showAttachmentSheet = true
                    },
                    onSend = {
                        val content = draft.text.trim()
                        if (content.isNotEmpty()) {
                            onSendParagraph(content, attachment)
                            // TODO(数据层)：保存段落、移动媒体文件、写入情绪标签与隐私类别
                            draft = TextFieldValue("")
                            attachment = ParagraphAttachment(date = enterDate)
                            editingContent = null
                        }
                    },
                    onRemoveMedia = { index ->
                        attachment = attachment.copy(
                            mediaUris = attachment.mediaUris.filterIndexed { i, _ -> i != index }
                        )
                    },
                    onHeightChanged = { inputBarHeightPx = it },
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        // 键盘被对话框瞬间夺走焦点时，把输入框托在原地（平时恒为 0）
                        .offset { IntOffset(0, -heldResidualPx) }
                        // 键盘高度由系统逐帧上报，imePadding() 在布局阶段直接使用该值，
                        // 因此键盘弹出动画的每一帧输入框都严格贴在键盘上沿
                        .imePadding()
                )
            }
        }
    }

    // ---------------- 底部弹窗与对话框 ----------------

    if (showFilterSheet) {
        ParagraphFilterSheet(
            filter = filter,
            emotionTags = emotionTags,
            onFilterChange = { filter = it },
            onDismiss = { showFilterSheet = false }
        )
    }

    if (showAttachmentSheet) {
        ParagraphAttachmentSheet(
            attachment = attachment,
            emotionTags = emotionTags,
            onAttachmentChange = { attachment = it },
            onTakePicture = onTakePicture,
            onPickFromAlbum = onPickFromAlbum,
            onAddEmotionTag = onAddEmotionTag,
            onDismiss = { showAttachmentSheet = false }
        )
    }

    if (showRoleSheet) {
        RoleSelectSheet(
            commonRoles = commonRoles,
            roleGroups = roleGroups,
            onRoleSelected = { role ->
                draft = if (mentionAtIndex >= 0) {
                    replaceMention(draft, mentionAtIndex, role)
                } else {
                    TextFieldValue(
                        text = "${draft.text}@$role ",
                        selection = TextRange(draft.text.length + role.length + 2)
                    )
                }
                mentionAtIndex = -1
                showRoleSheet = false
            },
            onAddRole = onAddRole,
            onDismiss = {
                mentionAtIndex = -1
                showRoleSheet = false
            }
        )
    }

    if (showJumpDialog) {
        JumpPositionDialog(
            maxCount = visibleParagraphs.size,
            onDismiss = { showJumpDialog = false },
            onConfirm = { position ->
                currentMatchIndex = position - 1
                visibleParagraphs.getOrNull(position - 1)?.let { scrollToParagraph(it.paragraphId) }
            }
        )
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
    onOpenFilter: () -> Unit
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

                // 读/写模式切换
                IconButton(onClick = onToggleMode) {
                    if (mode.isRead) {
                        Icon(
                            imageVector = Icons.Default.Create,
                            contentDescription = stringResource(R.string.toggle_write_mode)
                        )
                    } else {
                        Icon(
                            painter = painterResource(R.drawable.baseline_menu_book_24),
                            contentDescription = stringResource(R.string.toggle_read_mode)
                        )
                    }
                }
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 预览
// ---------------------------------------------------------------------------------------------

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
            paragraphs = previewParagraphs,
            emotionTags = previewEmotionTags,
            searchHistory = listOf("雨", "同学", "做完"),
            commonRoles = previewCommonRoles,
            roleGroups = previewRoleGroups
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
            paragraphs = previewParagraphs,
            emotionTags = previewEmotionTags,
            commonRoles = previewCommonRoles,
            roleGroups = previewRoleGroups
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
    mediaUris = listOf("", ""),
    emotions = mapOf(1L to 3, 3L to 2),
    privacyType = ParagraphPrivacyType.HIDE_CONTENT,
    date = LocalDate.now(),
    time = java.time.LocalTime.of(21, 30)
)

@Preview(
    name = "Role Select",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Role Select Dark",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun RoleSelectContentPreview() {
    MaterialAppTheme {
        Surface {
            RoleSelectContent(
                commonRoles = previewCommonRoles,
                roleGroups = previewRoleGroups,
                onRoleSelected = {},
                onAddRole = {}
            )
        }
    }
}
