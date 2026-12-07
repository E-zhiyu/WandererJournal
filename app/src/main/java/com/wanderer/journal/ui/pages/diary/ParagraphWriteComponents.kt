package com.wanderer.journal.ui.pages.diary

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerDefaults
import androidx.compose.foundation.pager.PagerSnapDistance
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.BottomSheetDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.PrimaryScrollableTabRow
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Slider
import androidx.compose.material3.SuggestionChip
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.ui.components.dialogs.DatePickerDialogWithFilter
import kotlinx.coroutines.launch
import java.time.LocalTime

// ---------------------------------------------------------------------------------------------
// 输入框
// ---------------------------------------------------------------------------------------------

/**
 * 贴在键盘上方的段落输入框。
 *
 * @param draft 当前输入的文本
 * @param onDraftChange 文本变更回调
 * @param focusRequester 焦点请求器，用于切换模式时自动弹出键盘
 * @param editingContent 正在编辑的段落原文，为 null 表示新增段落
 * @param onExitEdit 退出编辑模式回调
 * @param attachment 当前段落的附属数据
 * @param onOpenAttachment 打开段落附属数据对话框
 * @param onSend 发送段落
 * @param onRemoveMedia 移除指定媒体
 * @param onHeightChanged 输入框高度变更回调（像素）
 */
@Composable
fun ParagraphInputBar(
    draft: TextFieldValue,
    onDraftChange: (TextFieldValue) -> Unit,
    focusRequester: FocusRequester,
    editingContent: String?,
    onExitEdit: () -> Unit,
    attachment: ParagraphAttachment,
    onOpenAttachment: () -> Unit,
    onSend: () -> Unit,
    onRemoveMedia: (Int) -> Unit,
    onHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colorScheme = MaterialTheme.colorScheme
    val summary = attachmentSummaryText(attachment)

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightChanged(it.height) }
    ) {
        // 编辑已有段落时的提示卡片
        if (editingContent != null) {
            EditModeHeader(originalContent = editingContent, onExitEdit = onExitEdit)
        }

        // 待发送的媒体预览
        if (attachment.mediaUris.isNotEmpty()) {
            AttachmentMediaStrip(uris = attachment.mediaUris, onRemoveMedia = onRemoveMedia)
        }

        Surface(
            color = colorScheme.surfaceContainer,
            shape = RoundedCornerShape(topStart = Radius.Large, topEnd = Radius.Large),
            tonalElevation = 3.dp,
            shadowElevation = 8.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, top = 10.dp, end = 10.dp, bottom = 10.dp)
            ) {
                // 附属数据摘要
                if (summary != null) {
                    Text(
                        text = summary,
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.outline,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(start = 4.dp, bottom = 6.dp)
                    )
                }

                Row(verticalAlignment = Alignment.Bottom) {
                    BasicTextField(
                        value = draft,
                        onValueChange = onDraftChange,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .heightIn(min = 44.dp, max = 140.dp),
                        textStyle = MaterialTheme.typography.bodyMedium.copy(
                            color = colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(colorScheme.primary),
                        maxLines = 5,
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(Radius.Large))
                                    .background(colorScheme.surfaceContainerHighest)
                                    .padding(horizontal = 16.dp, vertical = 12.dp)
                            ) {
                                if (draft.text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.paragraph_input_hint),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colorScheme.outline
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )

                    // 段落附属数据入口（发送按钮左侧的链接按钮）
                    IconButton(
                        onClick = onOpenAttachment,
                        modifier = Modifier.padding(start = 2.dp)
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.link_btn)
                            )
                            if (!attachment.isEmpty) {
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

                    FilledIconButton(
                        onClick = onSend,
                        enabled = draft.text.isNotBlank(),
                        modifier = Modifier.padding(start = 2.dp)
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.Send,
                            contentDescription = stringResource(R.string.send_btn)
                        )
                    }
                }
            }
        }
    }
}

/**
 * 计算附属数据摘要文本。
 *
 * @param attachment 段落附属数据
 * @return 摘要文本，没有附属数据时返回 null
 */
@Composable
private fun attachmentSummaryText(attachment: ParagraphAttachment): String? {
    if (attachment.isEmpty) return null

    val mediaLabel = stringResource(R.string.media)
    val emotionLabel = stringResource(R.string.emotion_tag)

    val parts = ArrayList<String>(5)
    if (attachment.mediaUris.isNotEmpty()) {
        parts.add("$mediaLabel ${attachment.mediaUris.size}")
    }
    if (attachment.emotions.isNotEmpty()) {
        parts.add("$emotionLabel ${attachment.emotions.size}")
    }
    if (attachment.privacyType != ParagraphPrivacyType.PUBLIC) {
        parts.add(attachment.privacyType.title)
    }
    attachment.date?.let { parts.add(it.format(CustomDateTimeFormatter.LocalDate)) }
    attachment.time?.let { parts.add(it.format(CustomDateTimeFormatter.Time)) }

    return stringResource(R.string.paragraph_attachments_summary, parts.joinToString(" · "))
}

/**
 * 编辑已有段落时的提示卡片。
 *
 * @param originalContent 段落原文
 * @param onExitEdit 退出编辑模式回调
 */
@Composable
private fun EditModeHeader(originalContent: String, onExitEdit: () -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.modify_content),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = originalContent,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onExitEdit) {
                Icon(
                    painter = painterResource(R.drawable.outline_close_small_24),
                    contentDescription = stringResource(R.string.close_btn)
                )
            }
        }
    }
}

/**
 * 待发送媒体的横向预览条。
 *
 * @param uris 媒体 Uri 列表
 * @param onRemoveMedia 移除指定媒体回调
 */
@Composable
private fun AttachmentMediaStrip(uris: List<String>, onRemoveMedia: (Int) -> Unit) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        LazyRow(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            itemsIndexed(items = uris) { index, uri ->
                MediaThumbnail(
                    uri = uri,
                    size = 80.dp,
                    onRemove = { onRemoveMedia(index) }
                )
            }
        }
    }
}

/**
 * 媒体缩略图，右上角带有移除按钮。
 *
 * @param uri 媒体 Uri，空字符串表示占位预览
 * @param size 缩略图边长
 * @param onRemove 移除回调，为 null 时不显示移除按钮
 */
@Composable
fun MediaThumbnail(
    uri: String,
    size: Dp,
    onRemove: (() -> Unit)? = null
) {
    Box(modifier = Modifier.size(size)) {
        Box(
            modifier = Modifier
                .matchParentSize()
                .clip(RoundedCornerShape(Radius.Medium))
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
            contentAlignment = Alignment.Center
        ) {
            if (uri.isBlank()) {
                Icon(
                    painter = painterResource(R.drawable.outline_perm_media_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.outline
                )
            } else {
                AsyncImage(
                    model = uri,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.close_btn),
                    modifier = Modifier.size(14.dp)
                )
            }
        }
    }
}

// ---------------------------------------------------------------------------------------------
// 段落附属数据对话框
// ---------------------------------------------------------------------------------------------

/**
 * 段落附属数据对话框。
 *
 * 媒体、情绪标签、隐私类别与日期时间分别放在不同的分页中，
 * 通过 [PrimaryScrollableTabRow] 切换分页，也可以左右滑动切换。
 *
 * @param attachment 当前的附属数据
 * @param emotionTags 全量情绪标签
 * @param onAttachmentChange 附属数据变更回调
 * @param onTakePicture 拍照
 * @param onPickFromAlbum 从相册中选择
 * @param onAddEmotionTag 新建情绪标签
 * @param onDismiss 对话框消失回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParagraphAttachmentSheet(
    attachment: ParagraphAttachment,
    emotionTags: List<ParagraphEmotion>,
    onAttachmentChange: (ParagraphAttachment) -> Unit,
    onTakePicture: () -> Unit,
    onPickFromAlbum: () -> Unit,
    onAddEmotionTag: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        ParagraphAttachmentContent(
            attachment = attachment,
            emotionTags = emotionTags,
            onAttachmentChange = onAttachmentChange,
            onTakePicture = onTakePicture,
            onPickFromAlbum = onPickFromAlbum,
            onAddEmotionTag = onAddEmotionTag,
            onPickDate = { showDatePicker = true },
            onPickTime = { showTimePicker = true },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showDatePicker) {
        DatePickerDialogWithFilter(
            initialDate = attachment.date,
            onDismiss = { showDatePicker = false },
            onConfirm = { date ->
                onAttachmentChange(attachment.copy(date = date))
                showDatePicker = false
            }
        )
    }

    if (showTimePicker) {
        ParagraphTimePickerDialog(
            initialTime = attachment.time ?: LocalTime.now(),
            onDismiss = { showTimePicker = false },
            onConfirm = { time ->
                onAttachmentChange(attachment.copy(time = time))
                showTimePicker = false
            }
        )
    }
}

/**
 * 段落附属数据对话框的内容。
 *
 * 抽出来是为了让对话框的外观与内容解耦，方便单独预览各个分页。
 *
 * @param attachment 当前的附属数据
 * @param emotionTags 全量情绪标签
 * @param onAttachmentChange 附属数据变更回调
 * @param onTakePicture 拍照
 * @param onPickFromAlbum 从相册中选择
 * @param onAddEmotionTag 新建情绪标签
 * @param onPickDate 选择日期
 * @param onPickTime 选择时间
 * @param initialTab 初始显示的分页
 */
@Composable
internal fun ParagraphAttachmentContent(
    attachment: ParagraphAttachment,
    emotionTags: List<ParagraphEmotion>,
    onAttachmentChange: (ParagraphAttachment) -> Unit,
    onTakePicture: () -> Unit,
    onPickFromAlbum: () -> Unit,
    onAddEmotionTag: () -> Unit,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit,
    modifier: Modifier = Modifier,
    initialTab: ParagraphAttachmentTab = ParagraphAttachmentTab.MEDIA
) {
    val tabs = ParagraphAttachmentTab.entries
    val pagerState = rememberPagerState(
        initialPage = tabs.indexOf(initialTab).coerceAtLeast(0),
        pageCount = { tabs.size }
    )
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier.navigationBarsPadding()
    ) {
        Text(
            text = stringResource(R.string.paragraph_attachment),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        )

        PrimaryScrollableTabRow(
            selectedTabIndex = pagerState.currentPage,
            edgePadding = 8.dp,
            containerColor = Color.Transparent,
            divider = {}
        ) {
            tabs.forEachIndexed { index, tab ->
                Tab(
                    selected = pagerState.currentPage == index,
                    onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                    icon = {
                        Icon(
                            painter = painterResource(tab.iconRes),
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    text = { Text(text = stringResource(tab.titleRes)) }
                )
            }
        }

        HorizontalPager(
            state = pagerState,
            modifier = Modifier
                .fillMaxWidth()
                .height(340.dp)
        ) { page ->
            when (tabs[page]) {
                ParagraphAttachmentTab.MEDIA -> AttachmentMediaPage(
                    uris = attachment.mediaUris,
                    onTakePicture = onTakePicture,
                    onPickFromAlbum = onPickFromAlbum,
                    onRemoveMedia = { index ->
                        onAttachmentChange(
                            attachment.copy(
                                mediaUris = attachment.mediaUris.filterIndexed { i, _ ->
                                    i != index
                                }
                            )
                        )
                    }
                )

                ParagraphAttachmentTab.EMOTION -> AttachmentEmotionPage(
                    attachment = attachment,
                    emotionTags = emotionTags,
                    onAttachmentChange = onAttachmentChange,
                    onAddEmotionTag = onAddEmotionTag
                )

                ParagraphAttachmentTab.PRIVACY -> AttachmentPrivacyPage(
                    attachment = attachment,
                    onAttachmentChange = onAttachmentChange
                )

                ParagraphAttachmentTab.DATE_TIME -> AttachmentDateTimePage(
                    attachment = attachment,
                    onPickDate = onPickDate,
                    onPickTime = onPickTime
                )
            }
        }
    }
}

/**
 * 媒体选择分页：拍照与从相册中选择两种方式，并展示已选择的媒体。
 */
@Composable
private fun AttachmentMediaPage(
    uris: List<String>,
    onTakePicture: () -> Unit,
    onPickFromAlbum: () -> Unit,
    onRemoveMedia: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Interval.DefaultPadding)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Interval.DefaultPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MediaSourceButton(
                iconRes = R.drawable.outline_photo_camera_24,
                labelRes = R.string.take_picture,
                onClick = onTakePicture,
                modifier = Modifier.weight(1f)
            )
            MediaSourceButton(
                iconRes = R.drawable.baseline_photo_24,
                labelRes = R.string.select_from_album,
                onClick = onPickFromAlbum,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = if (uris.isEmpty()) {
                stringResource(R.string.no_media_selected)
            } else {
                stringResource(R.string.media_selected_count, uris.size)
            },
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = Interval.DefaultPadding, bottom = 8.dp)
        )

        if (uris.isNotEmpty()) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                uris.forEachIndexed { index, uri ->
                    MediaThumbnail(
                        uri = uri,
                        size = 84.dp,
                        onRemove = { onRemoveMedia(index) }
                    )
                }
            }
        }
    }
}

/**
 * 选择媒体方式的图标按钮。
 *
 * @param iconRes 图标资源
 * @param labelRes 文本资源
 * @param onClick 点击回调
 */
@Composable
private fun MediaSourceButton(
    @DrawableRes iconRes: Int,
    @StringRes labelRes: Int,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        shape = RoundedCornerShape(Radius.Large),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = modifier.height(96.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .clickable(onClick = onClick)
                .padding(8.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(iconRes),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(32.dp)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = stringResource(labelRes),
                style = MaterialTheme.typography.labelLarge
            )
        }
    }
}

/**
 * 情绪标签分页：选择情绪标签并单独调整每个标签的强度。
 */
@Composable
private fun AttachmentEmotionPage(
    attachment: ParagraphAttachment,
    emotionTags: List<ParagraphEmotion>,
    onAttachmentChange: (ParagraphAttachment) -> Unit,
    onAddEmotionTag: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Interval.DefaultPadding)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Interval.DefaultPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.select_emotion_tag),
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onAddEmotionTag) {
                Icon(
                    painter = painterResource(R.drawable.outline_add_24),
                    contentDescription = stringResource(R.string.emotion_tag_add)
                )
            }
        }

        if (emotionTags.isEmpty()) {
            Text(
                text = stringResource(R.string.no_emotion_tag_selected),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.outline
            )
        } else {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                emotionTags.forEach { emotion ->
                    val degree = attachment.emotions[emotion.emotionId]
                    FilterChip(
                        selected = degree != null,
                        onClick = {
                            val emotions = attachment.emotions.toMutableMap()
                            if (degree == null) {
                                emotions[emotion.emotionId] = 1
                            } else {
                                emotions.remove(emotion.emotionId)
                            }
                            onAttachmentChange(attachment.copy(emotions = emotions))
                        },
                        label = {
                            Text(
                                text = if (degree == null) {
                                    emotion.name
                                } else {
                                    "${emotion.name} ${degreeToRoman(degree)}"
                                }
                            )
                        }
                    )
                }
            }
        }

        // 每个已选标签的强度
        attachment.emotions.forEach { [emotionId, degree] ->
            val name = emotionTags.firstOrNull { it.emotionId == emotionId }?.name
                ?: "#$emotionId"
            val sliderState = rememberSliderState(
                value = degree.toFloat(),
                steps = 3, trackRange = 1f..5f
            )

            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = name,
                        style = MaterialTheme.typography.bodyMedium
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = stringResource(R.string.emotion_degree),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = degreeToRoman(degree),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
                Slider(
                    state = sliderState,
                    onValueChange = { value ->
                        onAttachmentChange(
                            attachment.copy(
                                emotions = attachment.emotions +
                                        (emotionId to value.toInt().coerceIn(1, 5))
                            )
                        )
                        sliderState.value = value
                    },
                    modifier = Modifier.padding(vertical = 5.dp)
                )
            }
        }
    }
}

/**
 * 隐私类别分页。
 */
@Composable
private fun AttachmentPrivacyPage(
    attachment: ParagraphAttachment,
    onAttachmentChange: (ParagraphAttachment) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Interval.DefaultPadding)
    ) {
        Text(
            text = stringResource(R.string.privacy_type),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = Interval.DefaultPadding, bottom = 8.dp)
        )

        ParagraphPrivacyType.entries.forEach { type ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.Medium))
                    .clickable { onAttachmentChange(attachment.copy(privacyType = type)) }
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = attachment.privacyType == type,
                    onClick = null
                )
                Column(modifier = Modifier.padding(start = 8.dp)) {
                    Text(
                        text = type.title,
                        style = MaterialTheme.typography.bodyLarge
                    )
                    Text(
                        text = privacyTypeDescription(type),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                }
            }
        }
    }
}

/**
 * 隐私类别的说明文本。
 *
 * @param type 隐私类别
 */
@Composable
private fun privacyTypeDescription(type: ParagraphPrivacyType): String = when (type) {
    ParagraphPrivacyType.PUBLIC -> stringResource(R.string.privacy_desc_public)
    ParagraphPrivacyType.HIDE_CONTENT -> stringResource(R.string.privacy_desc_hide_content)
    ParagraphPrivacyType.HIDE_FROM_LIST -> stringResource(R.string.privacy_desc_hide_from_list)
}

/**
 * 日期与时间分页。
 */
@Composable
private fun AttachmentDateTimePage(
    attachment: ParagraphAttachment,
    onPickDate: () -> Unit,
    onPickTime: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = Interval.DefaultPadding)
    ) {
        Text(
            text = stringResource(R.string.date_time),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = Interval.DefaultPadding, bottom = 8.dp)
        )

        AttachmentValueRow(
            title = stringResource(R.string.date),
            value = attachment.date?.format(CustomDateTimeFormatter.LocalDate)
                ?: stringResource(R.string.follow_diary_date),
            onClick = onPickDate
        )

        Spacer(modifier = Modifier.height(8.dp))

        AttachmentValueRow(
            title = stringResource(R.string.time),
            value = attachment.time?.format(CustomDateTimeFormatter.Time)
                ?: stringResource(R.string.use_send_time),
            onClick = onPickTime
        )

        Text(
            text = stringResource(R.string.date_time_follow_hint),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(top = 10.dp)
        )
    }
}

/**
 * 带当前值的可点击行。
 *
 * @param title 行标题
 * @param value 当前值文本
 * @param onClick 点击回调
 */
@Composable
private fun AttachmentValueRow(title: String, value: String, onClick: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(Radius.Medium),
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = 16.dp, vertical = 14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            Spacer(modifier = Modifier.weight(1f))
            Text(
                text = value,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.primary
            )
            Icon(
                painter = painterResource(R.drawable.outline_keyboard_arrow_right_24),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

/**
 * 段落时间选择对话框。
 *
 * @param initialTime 初始时间
 * @param onDismiss 对话框消失回调
 * @param onConfirm 确认回调
 */
@Composable
fun ParagraphTimePickerDialog(
    initialTime: LocalTime,
    onDismiss: () -> Unit,
    onConfirm: (LocalTime) -> Unit
) {
    val timePickerState = rememberTimePickerState(
        initialHour = initialTime.hour,
        initialMinute = initialTime.minute,
        is24Hour = true
    )

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(text = stringResource(R.string.select_time)) },
        text = {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                TimePicker(state = timePickerState)
            }
        },
        confirmButton = {
            TextButton(onClick = {
                onConfirm(LocalTime.of(timePickerState.hour, timePickerState.minute))
                onDismiss()
            }) {
                Text(text = stringResource(R.string.confirm))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(text = stringResource(R.string.cancel))
            }
        }
    )
}

// ---------------------------------------------------------------------------------------------
// 角色选择对话框
// ---------------------------------------------------------------------------------------------

/**
 * 角色选择对话框。
 *
 * 与旧逻辑保持一致：输入「@」时由外层呼出该对话框，选择角色后把「@」替换为角色引用。
 *
 * @param commonRoles 常用角色名称
 * @param roleGroups 角色分组（分组名称 to 角色名称列表）
 * @param onRoleSelected 选择角色回调
 * @param onAddRole 新建角色回调
 * @param onDismiss 对话框消失回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleSelectSheet(
    commonRoles: List<String>,
    roleGroups: List<Pair<String, List<String>>>,
    onRoleSelected: (String) -> Unit,
    onAddRole: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        RoleSelectContent(
            commonRoles = commonRoles,
            roleGroups = roleGroups,
            onRoleSelected = onRoleSelected,
            onAddRole = onAddRole,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

/**
 * 角色选择对话框的内容。
 *
 * 抽出来是为了让对话框的外观与内容解耦，方便单独预览。
 *
 * @param commonRoles 常用角色名称
 * @param roleGroups 角色分组（分组名称 to 角色名称列表）
 * @param onRoleSelected 选择角色回调
 * @param onAddRole 新建角色回调
 */
@Composable
internal fun RoleSelectContent(
    commonRoles: List<String>,
    roleGroups: List<Pair<String, List<String>>>,
    onRoleSelected: (String) -> Unit,
    onAddRole: () -> Unit,
    modifier: Modifier = Modifier
) {
    val pageCount = roleGroups.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val scope = rememberCoroutineScope()

    Column(
        modifier = modifier
            .navigationBarsPadding()
            .padding(bottom = Interval.DefaultPadding)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Interval.DefaultPadding, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.select_role),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onAddRole) {
                Icon(
                    painter = painterResource(R.drawable.outline_add_24),
                    contentDescription = stringResource(R.string.btn_add)
                )
            }
        }

        // 常用角色
        if (commonRoles.isNotEmpty()) {
            Text(
                text = stringResource(R.string.common_role),
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(start = Interval.DefaultPadding, top = 4.dp)
            )
            LazyRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = Interval.DefaultPadding, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(items = commonRoles) { role ->
                    SuggestionChip(
                        onClick = { onRoleSelected(role) },
                        label = { Text(text = role) }
                    )
                }
            }
        }

        // 角色分组
        if (roleGroups.isNotEmpty()) {
            PrimaryScrollableTabRow(
                selectedTabIndex = pagerState.currentPage,
                edgePadding = 8.dp,
                containerColor = Color.Transparent,
                divider = {}
            ) {
                roleGroups.forEachIndexed { index, group ->
                    Tab(
                        selected = pagerState.currentPage == index,
                        onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                        text = { Text(text = group.first) }
                    )
                }
            }

            HorizontalPager(
                state = pagerState,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(200.dp),
                // 同段落附属数据对话框：一次滑动只切换一页，松手后不再多翻一次
                flingBehavior = PagerDefaults.flingBehavior(
                    state = pagerState,
                    pagerSnapDistance = PagerSnapDistance.atMost(0)
                )
            ) { page ->
                FlowRow(
                    modifier = Modifier
                        .fillMaxSize()
                        .verticalScroll(rememberScrollState())
                        .padding(Interval.DefaultPadding),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    roleGroups[page].second.forEach { role ->
                        SuggestionChip(
                            onClick = { onRoleSelected(role) },
                            label = { Text(text = role) }
                        )
                    }
                }
            }
        }
    }
}

/**
 * 判断一次文本变化里新增的单个字符（用于检测输入「@」）。
 *
 * @param newText 变化后的文本
 * @param oldText 变化前的文本
 * @return 新增的字符，不是「新增一个字符」的变化时返回 null
 */
internal fun detectAddedChar(newText: String, oldText: String): Char? {
    if (newText.length != oldText.length + 1) return null
    var index = 0
    while (index < oldText.length && newText[index] == oldText[index]) {
        index++
    }
    return newText[index]
}

/**
 * 把尚未被替换的「@」替换成角色引用文本，并返回新的输入内容。
 *
 * @param draft 当前输入内容
 * @param atIndex 「@」在文本中的下标
 * @param roleName 角色名称
 * @return 替换后的输入内容与光标位置
 */
internal fun replaceMention(draft: TextFieldValue, atIndex: Int, roleName: String): TextFieldValue {
    if (atIndex !in draft.text.indices) return draft
    val newText = draft.text.replaceRange(atIndex, atIndex + 1, "@$roleName ")
    val caret = atIndex + roleName.length + 2
    return TextFieldValue(text = newText, selection = TextRange(caret))
}
