package com.wanderer.journal.ui.pages.paragraph

import android.Manifest
import android.location.Location
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.LocalOverscrollFactory
import androidx.compose.foundation.OverscrollEffect
import androidx.compose.foundation.OverscrollFactory
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.PagerState
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.rememberOverscrollEffect
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Search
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
import androidx.compose.material3.SuggestionChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.material3.rememberSliderState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import androidx.core.content.FileProvider
import coil3.compose.AsyncImage
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.classes.Size
import com.wanderer.journal.auxiliary.enums.DirectoryPaths
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.data.save.db.TypeConverter
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.helpers.LocationHelper
import com.wanderer.journal.helpers.file.rememberPickMultipleVisualMediaLauncher
import com.wanderer.journal.helpers.file.rememberTakePictureLauncher
import com.wanderer.journal.helpers.requestPermission
import com.wanderer.journal.helpers.text.emotionTagLabel
import com.wanderer.journal.helpers.text.rememberRichText
import com.wanderer.journal.helpers.text.rich.RoleRichText
import com.wanderer.journal.helpers.text.rich.protectRichTextTokens
import com.wanderer.journal.helpers.text.roleDisplayName
import com.wanderer.journal.helpers.text.toRoman
import com.wanderer.journal.ui.components.input.FilledTextField
import com.wanderer.journal.ui.components.PressableCard
import com.wanderer.journal.ui.components.dialogs.DatePickerDialogWithFilter
import com.wanderer.journal.ui.components.dialogs.TimePickerDialog
import com.wanderer.journal.ui.components.immersiveSheetBottomInset
import com.wanderer.journal.ui.components.immersiveSheetContentWindowInsets
import com.wanderer.journal.ui.components.rememberBlurStyle
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import com.wanderer.journal.ui.pages.paragraph.auxiliary.ParagraphAttachment
import com.wanderer.journal.ui.pages.paragraph.auxiliary.ParagraphAttachmentTab
import com.wanderer.journal.ui.pages.paragraph.auxiliary.ParagraphEmotion
import com.wanderer.journal.ui.pages.paragraph.auxiliary.ParagraphLocationMode
import com.wanderer.journal.ui.theme.LocalDateTimeFormats
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur
import kotlinx.coroutines.launch
import java.io.File
import java.time.LocalDate
import java.time.LocalTime

// ---------------------------------------------------------------------------------------------
// 输入框
// ---------------------------------------------------------------------------------------------

/**
 * 贴在键盘上方的段落输入框。
 *
 * @param draft 当前草稿的编辑状态
 * @param focusRequester 焦点请求器，用于切换模式时自动弹出键盘
 * @param originalContent 编辑模式抬头中显示的段落原文（固定为进入编辑模式时的内容）
 * @param onExitModify 退出编辑模式回调
 * @param attachment 当前段落的附属数据
 * @param onOpenAttachment 打开段落附属数据对话框
 * @param onSend 发送段落
 * @param onRemoveMedia 移除指定媒体
 * @param onHeightChanged 输入框高度变更回调（像素）
 */
@Composable
fun ParagraphInputBar(
    draft: TextFieldState,
    focusRequester: FocusRequester,
    originalContent: String?,
    onExitModify: () -> Unit,
    attachment: ParagraphAttachment,
    onOpenAttachment: () -> Unit,
    onSend: () -> Unit,
    onRemoveMedia: (Int) -> Unit,
    onHeightChanged: (Int) -> Unit,
    modifier: Modifier = Modifier,
    hazeState: HazeState,
) {
    val colorScheme = MaterialTheme.colorScheme

    // 输入框里的角色引用同样按富文本显示：内容仍然是角色引用的原文，但界面上只看得到「@名字」
    val tokenProtection = remember { protectRichTextTokens(RoleRichText) }
    val richTextOutput = remember(colorScheme.primary) {
        RoleRichText.outputTransformation(colorScheme.primary)
    }

    // 定义模糊样式和颜色
    val backgroundColor = colorScheme.surfaceContainer.copy(alpha = 0.5f)
    val blurStyle = rememberBlurStyle(
        backgroundColor = backgroundColor
    )

    Column(
        modifier = modifier
            .fillMaxWidth()
            .onSizeChanged { onHeightChanged(it.height) }
    ) {
        // 编辑已有段落时的提示卡片，显示进入编辑模式时的原始文本
        val isModifyMode = originalContent != null
        AnimatedVisibility(
            visible = isModifyMode,
            enter = fadeIn() + slideInVertically { it },
            exit = fadeOut() + slideOutVertically { it }
        ) {
            ModifyModeHeader(
                originalContent = originalContent.orEmpty(),
                onExitModify = onExitModify,
                hazeState = hazeState
            )
        }

        // 根据是否有修改原始文本动态调整形状
        val shape = if (isModifyMode) RectangleShape else Radius.Top

        Surface(
            color = backgroundColor,
            shape = shape,
            modifier = Modifier
                .clip(shape)
                .hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = blurStyle,
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .navigationBarsPadding()
                    .padding(start = 20.dp, top = 10.dp, end = 10.dp, bottom = 10.dp)
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    FilledTextField(
                        state = draft,
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester),
                        placeholder = stringResource(R.string.paragraph_input_hint),
                        lineLimits = TextFieldLineLimits.MultiLine(maxHeightInLines = 5),
                        maxHeight = 140.dp,
                        textStyle = MaterialTheme.typography.bodyMedium,
                        hazeState = hazeState,
                        inputTransformation = tokenProtection,
                        outputTransformation = richTextOutput,
                    )

                    // 同步向读屏服务提供附属数据角标的状态。
                    val attachmentState = if (!attachment.isEmpty) {
                        stringResource(R.string.a11y_attachment_configured)
                    } else null
                    IconButton(
                        onClick = onOpenAttachment,
                        modifier = Modifier.padding(start = 2.dp).semantics {
                            if (attachmentState != null) stateDescription = attachmentState
                        }
                    ) {
                        Box {
                            Icon(
                                imageVector = Icons.Default.MoreVert,
                                contentDescription = stringResource(R.string.paragraph_attachment_button)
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
                            contentDescription = stringResource(
                                if (isModifyMode) R.string.a11y_save_paragraph_changes else R.string.paragraph_send_button
                            )
                        )
                    }
                }
            }
        }
    }
}

/**
 * 编辑已有段落时的提示卡片。
 *
 * @param originalContent 段落原文
 * @param onExitModify 退出编辑模式回调
 */
@Composable
private fun ModifyModeHeader(
    originalContent: String,
    onExitModify: () -> Unit,
    hazeState: HazeState? = null
) {
    // 抬头里的原文同样按富文本显示，避免露出角色引用的标记
    val colorScheme = MaterialTheme.colorScheme
    val contentColor = colorScheme.outline
    val rules = remember(contentColor) { RoleRichText.rules(contentColor) }
    val annotatedContent = rememberRichText(text = originalContent, rules = rules)

    val backgroundColor = colorScheme.surfaceContainer.copy(alpha = 0.5f)
    val blurStyle = rememberBlurStyle(
        backgroundColor = backgroundColor
    )
    val shape = Radius.Top

    Surface(
        modifier = if (hazeState != null) {
            Modifier
                .clip(shape)
                .hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = blurStyle,
                )
        } else {
            Modifier
        },
        color = backgroundColor,
        shape = shape
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 20.dp, end = 10.dp, top = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.paragraph_modify_content_title),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = annotatedContent,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onExitModify) {
                Icon(
                    painter = painterResource(R.drawable.outline_close_small_24),
                    contentDescription = stringResource(R.string.a11y_cancel_paragraph_edit)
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
 * @param index 媒体在已选附件中的下标
 * @param onRemove 移除回调，为 null 时不显示移除按钮
 */
@Composable
fun MediaThumbnail(
    uri: Uri,
    size: Dp,
    index: Int,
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
            AsyncImage(
                model = uri,
                contentDescription = null,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize(),
                error = painterResource(R.drawable.outline_perm_media_24)
            )
        }

        if (onRemove != null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(4.dp)
                    .size(20.dp)
                    .clip(CircleShape)
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .clickable(role = Role.Button, onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Filled.Close,
                    contentDescription = stringResource(R.string.a11y_remove_attachment, index + 1),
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
 * @param attachment 当前的附属数据
 * @param emotionTags 全量情绪标签
 * @param onAddEmotionTag 新建情绪标签
 * @param onDismiss 对话框消失回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ParagraphAttachmentSheet(
    attachment: ParagraphAttachment,
    emotionTags: List<ParagraphEmotion>,
    onAddEmotionTag: () -> Unit,
    onDismiss: (ParagraphAttachment) -> Unit
) {
    var attachment by remember { mutableStateOf(attachment) }
    val originalLocation = remember { attachment.location }
    val pagerState = rememberAttachmentPagerState()

    // 新建情绪标签时保留本次编辑和分页，但移除弹窗窗口，让新页面接收输入和返回手势。
    if (!LocalIsTopNavScreen.current) return

    val sheetState = rememberBottomSheetState(
        initialValue = SheetValue.Hidden,
        enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
    )
    var showDatePicker by remember { mutableStateOf(false) }
    var showTimePicker by remember { mutableStateOf(false) }

    val context = LocalContext.current

    // 切到「当前位置」前先确认真的能定位，否则开关会先亮起来、再被失败回调灭回去。
    // 检查放在这里而不是监听回调里，开关在视觉上就不会出现「开了又关」的闪动。
    fun startLocationRecording() {
        val problemRes = LocationHelper.checkLocationAvailable(context)
        if (problemRes == null) {
            // 先清掉手上的位置，等第一帧定位结果，否则原有位置会被当成当前位置显示
            attachment = attachment.copy(
                locationMode = ParagraphLocationMode.CURRENT,
                location = null
            )
            return
        }

        Toast.makeText(context, problemRes, Toast.LENGTH_SHORT).show()
        if (problemRes == R.string.location_service_disabled) {
            LocationHelper.openLocationServiceSettings(context)
        }
    }

    // 停止记录并切到不需要定位的来源
    fun stopLocationRecording(target: ParagraphLocationMode) {
        attachment = attachment.copy(
            locationMode = target,
            location = if (target == ParagraphLocationMode.ORIGINAL) originalLocation else null
        )
    }

    // 关闭开关后「当前位置」不再可选，退回到段落原有的位置（有的话）或干脆不记录
    fun cancelLocationRecording() {
        stopLocationRecording(
            if (originalLocation != null) {
                ParagraphLocationMode.ORIGINAL
            } else {
                ParagraphLocationMode.NONE
            }
        )
    }

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions()
    ) { grants ->
        if (grants.values.any { it }) {
            // 授权后同样先确认定位服务是否开启，再切到当前位置
            startLocationRecording()
        } else {
            Toast.makeText(
                context,
                R.string.location_permission_required,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    fun setLocationRecording(open: Boolean) {
        if (!open) {
            cancelLocationRecording()
        } else if (XXPermissions.isGrantedPermission(
                context,
                PermissionLists.getAccessCoarseLocationPermission()
            )
        ) {
            startLocationRecording()
        } else {
            locationPermissionLauncher.launch(LocationPermissions)
        }
    }

    // 关闭对话框时如果还在等第一次定位结果，就把段落原有的位置留下，
    // 免得开关一开一关、定位又迟迟没有回调，原有位置就这么丢了
    fun settleLocation(): ParagraphAttachment {
        if (!attachment.isLocationRecording || attachment.location != null) {
            return attachment
        }
        return attachment.copy(
            locationMode = if (originalLocation != null) {
                ParagraphLocationMode.ORIGINAL
            } else {
                ParagraphLocationMode.NONE
            },
            location = originalLocation
        )
    }

    LocationTrackingEffect(
        enabled = attachment.isLocationRecording,
        onLocation = { location ->
            attachment = attachment.copy(
                location = Pair(
                    XXPermissions.isGrantedPermission(
                        context,
                        PermissionLists.getAccessFineLocationPermission()
                    ), location
                )
            )
        },
        onFailed = { message ->
            // 记录途中定位服务被关掉：开关退回关闭状态，不能停留在「当前位置」上
            cancelLocationRecording()
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
        }
    )

    // 拍照函数
    val takePicture = rememberTakePictureLauncher { isShot, pictureUri ->
        if (isShot) {
            attachment = attachment.copy(mediaUris = attachment.mediaUris + pictureUri)
        }
    }

    // 相片选择函数
    val pickFromAlbum = rememberPickMultipleVisualMediaLauncher { uris ->
        attachment = attachment.copy(mediaUris = attachment.mediaUris + uris)
    }

    ModalBottomSheet(
        onDismissRequest = { onDismiss(settleLocation()) },
        sheetState = sheetState,
        contentWindowInsets = { immersiveSheetContentWindowInsets() },
        dragHandle = { BottomSheetDefaults.DragHandle() },
    ) {
        val cameraNotGrantedMessage = stringResource(R.string.permission_camera_not_granted_message)
        ParagraphAttachmentContent(
            attachment = attachment,
            emotionTags = emotionTags,
            pagerState = pagerState,
            onAttachmentChange = { attachment = it },
            onTakePicture = {
                fun openCamera() {
                    //在缓存目录下创建一个临时文件
                    val photoFile = File.createTempFile(
                        "IMG_",
                        ".jpg",
                        DirectoryPaths.MEDIA_TEMP.getDir(context)
                    )

                    //通过 FileProvider 获取 Content URI
                    val contentUri = FileProvider.getUriForFile(
                        context,
                        context.packageName + ".fileprovider",
                        photoFile
                    )

                    // 启动相机
                    takePicture(contentUri)
                }

                requestPermission(
                    context = context,
                    activity = null,
                    onAllGranted = {
                        openCamera()
                    },
                    onRequested = { granted, _ ->
                        if (granted.isNotEmpty()) {
                            openCamera()
                        } else {
                            Toast.makeText(context, cameraNotGrantedMessage, Toast.LENGTH_SHORT)
                                .show()
                        }
                    },
                    permissions = listOf(PermissionLists.getCameraPermission())
                )
            },
            onPickFromAlbum = {
                pickFromAlbum(
                    PickVisualMediaRequest.Builder()
                        .setMediaType(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        .build()
                )
            },
            onAddEmotionTag = onAddEmotionTag,
            onPickDate = { showDatePicker = true },
            onPickTime = { showTimePicker = true },
            originalLocation = originalLocation,
            onLocationRecordingChange = { open -> setLocationRecording(open) },
            onLocationModeChange = { mode ->
                if (mode == ParagraphLocationMode.CURRENT) {
                    setLocationRecording(true)
                } else {
                    stopLocationRecording(mode)
                }
            },
            modifier = Modifier.fillMaxWidth()
        )
    }

    if (showDatePicker) {
        val currentDate = LocalDate.now()
        DatePickerDialogWithFilter(
            initialDate = attachment.date,
            selectableDates = { timeMillis ->
                val pickerDate = TypeConverter.toLocalDate(timeMillis)
                pickerDate != null && !pickerDate.isAfter(currentDate)
            },
            yearRange = currentDate.year - 100..currentDate.year,
            onDismiss = { showDatePicker = false },
            onConfirm = { date ->
                attachment = attachment.copy(date = date)
                showDatePicker = false
            }
        ) {
            TextButton(onClick = {
                attachment = attachment.copy(date = null)
                showDatePicker = false
            }) { Text(text = stringResource(R.string.common_action_clear)) }
        }
    }

    if (showTimePicker) {
        TimePickerDialog(
            initialTime = attachment.time ?: LocalTime.now(),
            onDismiss = { showTimePicker = false },
            onConfirm = { time ->
                attachment = attachment.copy(time = time)
                showTimePicker = false
            }
        ) {
            TextButton(onClick = {
                attachment = attachment.copy(time = null)
                showTimePicker = false
            }) { Text(text = stringResource(R.string.common_action_clear)) }
        }
    }
}

@Composable
internal fun rememberAttachmentPagerState(
    initialTab: ParagraphAttachmentTab = ParagraphAttachmentTab.MEDIA
): PagerState = rememberPagerState(initialPage = initialTab.ordinal) { ParagraphAttachmentTab.entries.size }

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
 * @param pagerState 附属数据分页状态
 * @param originalLocation 打开对话框时段落原有的位置，为 null 时没有「原始位置」选项
 * @param onLocationRecordingChange 位置记录开关变更回调
 * @param onLocationModeChange 位置来源变更回调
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
    pagerState: PagerState = rememberAttachmentPagerState(),
    originalLocation: Pair<Boolean, Location>? = null,
    onLocationRecordingChange: (Boolean) -> Unit = {},
    onLocationModeChange: (ParagraphLocationMode) -> Unit = {}
) {
    val tabs = ParagraphAttachmentTab.entries
    val scope = rememberCoroutineScope()

    // 底部导航栏由各分页的滚动内容自己让出，见 AttachmentXxxPage
    Column(modifier = modifier) {
        Text(
            text = stringResource(R.string.paragraph_attachment),
            style = MaterialTheme.typography.titleLarge,
            textAlign = TextAlign.Center,
            modifier = Modifier
                .fillMaxWidth()
                .padding(bottom = 8.dp)
        )

        SheetScrollableTabRow(selectedTabIndex = pagerState.currentPage) {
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
                .height(500.dp),
            overscrollEffect = null
        ) { pageIndex ->
            when (tabs[pageIndex]) {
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

                ParagraphAttachmentTab.LOCATION -> AttachmentLocationPage(
                    attachment = attachment,
                    originalLocation = originalLocation,
                    onRecordingChange = onLocationRecordingChange,
                    onLocationModeChange = onLocationModeChange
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
    uris: List<Uri>,
    onTakePicture: () -> Unit,
    onPickFromAlbum: () -> Unit,
    onRemoveMedia: (Int) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = Interval.DefaultPadding,
                end = Interval.DefaultPadding,
                bottom = immersiveSheetBottomInset()
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Interval.DefaultPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            MediaSourceButton(
                iconRes = R.drawable.outline_photo_camera_24,
                labelRes = R.string.media_take_picture,
                onClick = onTakePicture,
                modifier = Modifier.weight(1f)
            )
            MediaSourceButton(
                iconRes = R.drawable.baseline_photo_24,
                labelRes = R.string.media_select_from_album,
                onClick = onPickFromAlbum,
                modifier = Modifier.weight(1f)
            )
        }

        Text(
            text = if (uris.isEmpty()) {
                stringResource(R.string.paragraph_no_media_selected)
            } else {
                stringResource(R.string.paragraph_media_selected_count, uris.size)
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
                        index = index,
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
                .clickable(role = Role.Button, onClick = onClick)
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
            .padding(
                start = Interval.DefaultPadding,
                end = Interval.DefaultPadding,
                bottom = immersiveSheetBottomInset()
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Interval.DefaultPadding),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.emotion_tag_select_title),
                style = MaterialTheme.typography.bodyLarge
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onAddEmotionTag) {
                Icon(
                    painter = painterResource(R.drawable.outline_add_24),
                    contentDescription = stringResource(R.string.emotion_tag_add_title)
                )
            }
        }

        if (emotionTags.isEmpty()) {
            Text(
                text = stringResource(R.string.paragraph_no_emotion_tag_selected),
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
                                modifier = Modifier.animateContentSize(
                                    animationSpec = spring(
                                        dampingRatio = Spring.DampingRatioMediumBouncy,
                                        stiffness = Spring.StiffnessMediumLow
                                    )
                                ),
                                text = if (degree == null) {
                                    emotion.name
                                } else {
                                    LocalResources.current.emotionTagLabel(emotion.name, degree)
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
                        text = stringResource(R.string.filter_emotion_degree_title),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.outline
                    )
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = degree.toRoman(),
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
 * 地理位置类别分页。
 *
 * 上半部分是「位置记录」开关，下半部分是三选一的位置来源：「当前位置」只有在开关开启时
 * 才能选中，「原始位置」只有段落本来就有位置时才会出现。
 *
 * @param attachment 当前的附属数据，位置来源见 [ParagraphAttachment.locationMode]
 * @param originalLocation 段落原有的位置，为 null 时没有「原始位置」选项
 * @param onRecordingChange 位置记录开关变更回调
 * @param onLocationModeChange 位置来源变更回调。「当前位置」只能通过开关进入，因此这里只会
 * 收到 [ParagraphLocationMode.ORIGINAL] 与 [ParagraphLocationMode.NONE]
 */
@Composable
private fun AttachmentLocationPage(
    attachment: ParagraphAttachment,
    originalLocation: Pair<Boolean, Location>?,
    onRecordingChange: (Boolean) -> Unit,
    onLocationModeChange: (ParagraphLocationMode) -> Unit
) {
    val mode = attachment.locationMode
    val recording = attachment.isLocationRecording

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(
                start = Interval.DefaultPadding,
                end = Interval.DefaultPadding,
                bottom = immersiveSheetBottomInset()
            )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(top = Interval.DefaultPadding)
                .clip(RoundedCornerShape(Radius.Medium))
                .toggleable(
                    value = recording,
                    role = Role.Switch,
                    onValueChange = onRecordingChange
                )
                .padding(horizontal = 8.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = stringResource(R.string.location_record),
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = stringResource(R.string.location_record_subtitle),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.outline
                )
            }
            Spacer(modifier = Modifier.width(8.dp))
            Switch(
                modifier = Modifier.clearAndSetSemantics {},
                checked = recording,
                onCheckedChange = onRecordingChange
            )
        }

        Text(
            text = stringResource(R.string.location_source),
            style = MaterialTheme.typography.labelLarge,
            color = MaterialTheme.colorScheme.outline,
            modifier = Modifier.padding(
                top = Interval.AdjacentPadding,
                start = 8.dp,
                bottom = 4.dp
            )
        )

        // 当前位置：开关开启后才可选
        LocationOptionRow(
            title = stringResource(R.string.location_current),
            description = when {
                !recording -> stringResource(R.string.location_current_unavailable)
                attachment.location != null -> formatLocation(attachment.location)
                else -> stringResource(R.string.location_locating)
            },
            selected = mode == ParagraphLocationMode.CURRENT,
            enabled = recording,
            onClick = { onRecordingChange(true) }
        )

        // 原始位置：只有段落本来就有位置时才出现
        if (originalLocation != null) {
            LocationOptionRow(
                title = stringResource(R.string.location_original),
                description = formatLocation(originalLocation),
                selected = mode == ParagraphLocationMode.ORIGINAL,
                onClick = { onLocationModeChange(ParagraphLocationMode.ORIGINAL) }
            )
        }

        LocationOptionRow(
            title = stringResource(R.string.location_none),
            description = stringResource(R.string.location_none_desc),
            selected = mode == ParagraphLocationMode.NONE,
            onClick = { onLocationModeChange(ParagraphLocationMode.NONE) }
        )

        Row(
            modifier = Modifier.fillMaxWidth()
                .padding(vertical = Interval.DefaultPadding),
            horizontalArrangement = Arrangement.Center
        ) {
            Icon(
                modifier = Modifier.size(Size.bodySmallIcon),
                painter = painterResource(R.drawable.outline_info_24),
                tint = MaterialTheme.colorScheme.outline,
                contentDescription = null
            )
            Spacer(modifier = Modifier.width(Interval.TipTextIconPadding))
            Text(
                text = stringResource(R.string.location_do_not_need_network),
                color = MaterialTheme.colorScheme.outline,
                style = MaterialTheme.typography.bodySmall
            )
        }
    }
}

/**
 * 位置来源的单选项。
 *
 * @param title 选项标题
 * @param description 选项说明，位置选项为坐标文本
 * @param selected 是否选中
 * @param enabled 是否可选，不可选时置灰且不响应点击
 * @param onClick 点击回调
 */
@Composable
private fun LocationOptionRow(
    title: String,
    description: String,
    selected: Boolean,
    enabled: Boolean = true,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Radius.Medium))
            .selectable(
                selected = selected,
                enabled = enabled,
                role = Role.RadioButton,
                onClick = onClick
            )
            .padding(horizontal = 8.dp, vertical = 10.dp),
        verticalAlignment = Alignment.Top
    ) {
        RadioButton(
            selected = selected,
            onClick = null,
            enabled = enabled
        )
        Column(modifier = Modifier.padding(start = 8.dp)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (enabled) {
                    MaterialTheme.colorScheme.onSurface
                } else {
                    MaterialTheme.colorScheme.outline
                }
            )
            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

/**
 * 把坐标格式化成便于阅读的度分秒文本。
 *
 * @param location 位置，前半部分表示是否为精确位置
 */
@Composable
private fun formatLocation(location: Pair<Boolean, Location>): String {
    val [isFineLocation, value] = location
    return LocationHelper.locationToString(
        resources = LocalResources.current,
        latitude = value.latitude,
        longitude = value.longitude,
        altitude = value.altitude.takeIf { value.hasAltitude() },
        isFineLocation = isFineLocation
    )
}

/**
 * 持续获取当前位置。
 *
 * 监听的生命周期跟随调用处的组合：只要 [enabled] 为 true 就注册监听，离开组合或关闭开关时自动注销。
 *
 * @param enabled 是否开启位置记录
 * @param onLocation 位置更新回调
 * @param onFailed 获取失败回调（定位服务被关闭等），参数为提示文本
 */
@Composable
private fun LocationTrackingEffect(
    enabled: Boolean,
    onLocation: (Location) -> Unit,
    onFailed: (String) -> Unit
) {
    val context = LocalContext.current
    val currentOnLocation by rememberUpdatedState(onLocation)
    val currentOnFailed by rememberUpdatedState(onFailed)

    val locationServiceDisabledMessage = stringResource(R.string.location_service_disabled)
    DisposableEffect(enabled, context) {
        if (!enabled) return@DisposableEffect onDispose {}

        val result = LocationHelper.requestCurrentLocation(
            context,
            object : LocationHelper.CurrentLocationListener {
                override fun onUpdated(location: Location) {
                    currentOnLocation(location)
                }

                override fun onProviderDisabled(provider: String) {
                    currentOnFailed(locationServiceDisabledMessage)
                }
            }
        )

        // 正常情况下开关打开前已经检查过，这里只会拦住检查之后才发生的变化
        result.message(context)?.let { currentOnFailed(it) }

        onDispose {
            // 【要点】这里必须用返回的列表注销，不能依赖 Provider 关闭时的自动清理
            LocationHelper.removeLocationListeners(context, result.listeners)
        }
    }
}

/** 申请定位权限时一并申请的权限 */
private val LocationPermissions = arrayOf(
    Manifest.permission.ACCESS_FINE_LOCATION,
    Manifest.permission.ACCESS_COARSE_LOCATION
)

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
            .padding(
                start = Interval.DefaultPadding,
                end = Interval.DefaultPadding,
                bottom = immersiveSheetBottomInset()
            )
    ) {
        Text(
            text = stringResource(R.string.paragraph_privacy_type_title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = Interval.DefaultPadding, bottom = 8.dp)
        )

        ParagraphPrivacyType.entries.forEach { type ->
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(Radius.Medium))
                    .selectable(
                        selected = attachment.privacyType == type.ordinal,
                        role = Role.RadioButton,
                        onClick = { onAttachmentChange(attachment.copy(privacyType = type.ordinal)) }
                    )
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                RadioButton(
                    selected = attachment.privacyType == type.ordinal,
                    onClick = null
                )
                Column(modifier = Modifier.padding(start = 8.dp)) {
                    Text(
                        text = stringResource(type.titleRes),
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
    ParagraphPrivacyType.PUBLIC -> stringResource(R.string.paragraph_privacy_desc_public)
    ParagraphPrivacyType.HIDE_CONTENT -> stringResource(R.string.paragraph_privacy_desc_hide_content)
    ParagraphPrivacyType.HIDE_FROM_LIST -> stringResource(R.string.paragraph_privacy_desc_hide_from_list)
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
            .padding(
                start = Interval.DefaultPadding,
                end = Interval.DefaultPadding,
                bottom = immersiveSheetBottomInset()
            )
    ) {
        Text(
            text = stringResource(R.string.paragraph_date_time_title),
            style = MaterialTheme.typography.bodyLarge,
            modifier = Modifier.padding(top = Interval.DefaultPadding, bottom = 8.dp)
        )

        AttachmentValueRow(
            normalRadius = Radius.TopArray,
            title = stringResource(R.string.common_label_date),
            value = attachment.date?.format(LocalDateTimeFormats.current.date)
                ?: stringResource(R.string.diary_use_send_date),
            onClick = onPickDate
        )

        Spacer(modifier = Modifier.height(Interval.AdjacentPadding))

        AttachmentValueRow(
            normalRadius = Radius.BottomArray,
            title = stringResource(R.string.common_label_time),
            value = attachment.time?.format(LocalDateTimeFormats.current.time)
                ?: stringResource(R.string.diary_use_send_time),
            onClick = onPickTime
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
private fun AttachmentValueRow(normalRadius: Array<Dp>, title: String, value: String, onClick: () -> Unit) {
    PressableCard(
        normalRadius = normalRadius,
        onClick = { onClick() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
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

// ---------------------------------------------------------------------------------------------
// 角色选择对话框
// ---------------------------------------------------------------------------------------------

/**
 * 角色选择对话框。
 *
 * 与旧逻辑保持一致：输入「@」时由外层呼出该对话框，选择角色后把「@」替换为角色引用。
 * 顶部的搜索框按名称、显示名称、别名过滤角色，输入关键词时下方内容换成搜索结果，
 * 关键词为空时恢复「常用角色 + 角色分组」。
 *
 * @param commonRoles 常用角色
 * @param roleGroups 角色分组（分组名称 to 角色列表）
 * @param searchQuery 搜索框编辑状态
 * @param searchResult 搜索命中的角色（带其对应的关键词）
 * @param onRoleSelected 选择角色回调
 * @param onAddRole 新建角色回调
 * @param onDismiss 对话框消失回调
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun RoleSelectSheet(
    commonRoles: List<RoleEntity>,
    roleGroups: List<Pair<String, List<RoleEntity>>>,
    searchQuery: TextFieldState,
    searchResult: RoleSearchResult,
    onRoleSelected: (RoleEntity) -> Unit,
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
        contentWindowInsets = { immersiveSheetContentWindowInsets() },
        dragHandle = { BottomSheetDefaults.DragHandle() }
    ) {
        RoleSelectContent(
            commonRoles = commonRoles,
            roleGroups = roleGroups,
            searchQuery = searchQuery,
            searchResult = searchResult,
            onRoleSelected = onRoleSelected,
            onAddRole = onAddRole
        )
    }
}

/**
 * Material3 1.5.0 的竖向 Sheet 在 onPostFling 中又返回了子项已消耗的 consumed.x。
 * 在速度传给 Sheet 前记录横向余量，让系统回弹只处理真正到达边界时剩下的速度。
 * 每个横向容器单独持有自己的回弹效果，竖向嵌套滚动仍交给 Sheet。
 */
internal class SheetHorizontalScroll : NestedScrollConnection {
    private var remainingX: Float? = null

    override suspend fun onPostFling(consumed: Velocity, available: Velocity): Velocity {
        if (consumed.x != 0f || available.x != 0f) remainingX = available.x
        return Velocity.Zero
    }

    @Composable
    fun rememberEffect(): OverscrollEffect? {
        val effect = rememberOverscrollEffect()
        return remember(this, effect) { effect?.let(::wrap) }
    }

    private fun wrap(delegate: OverscrollEffect): OverscrollEffect =
        object : OverscrollEffect by delegate {
            override suspend fun applyToFling(
                velocity: Velocity,
                performFling: suspend (Velocity) -> Velocity
            ) {
                delegate.applyToFling(velocity) { available ->
                    remainingX = null
                    val consumed = performFling(available)
                    remainingX?.let { consumed.copy(x = available.x - it) } ?: consumed
                }
            }
        }

    data class Factory(
        val parent: OverscrollFactory,
        val scroll: SheetHorizontalScroll
    ) : OverscrollFactory {
        override fun createOverscrollEffect(): OverscrollEffect =
            scroll.wrap(parent.createOverscrollEffect())
    }
}

// PrimaryScrollableTabRow 内部的 horizontalScroll 从局部工厂创建回弹效果。
// 只在当前标签栏中替换工厂，避免和下方的分页器共用横向余量。
@Composable
private fun SheetScrollableTabRow(selectedTabIndex: Int, tabs: @Composable () -> Unit) {
    val scroll = remember { SheetHorizontalScroll() }
    val parent = LocalOverscrollFactory.current
    val factory = remember(parent, scroll) { parent?.let { SheetHorizontalScroll.Factory(it, scroll) } }
    CompositionLocalProvider(LocalOverscrollFactory provides factory) {
        PrimaryScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            modifier = Modifier.nestedScroll(scroll),
            edgePadding = 8.dp,
            containerColor = Color.Transparent,
            divider = {},
            tabs = tabs
        )
    }
}

/**
 * 角色选择对话框的内容。
 *
 * 抽出来是为了让对话框的外观与内容解耦，方便单独预览。
 *
 * @param commonRoles 常用角色
 * @param roleGroups 角色分组（分组名称 to 角色列表）
 * @param searchQuery 搜索框编辑状态
 * @param searchResult 搜索命中的角色（带其对应的关键词）
 * @param onRoleSelected 选择角色回调
 * @param onAddRole 新建角色回调
 */
@Composable
internal fun RoleSelectContent(
    commonRoles: List<RoleEntity>,
    roleGroups: List<Pair<String, List<RoleEntity>>>,
    searchQuery: TextFieldState,
    searchResult: RoleSearchResult,
    onRoleSelected: (RoleEntity) -> Unit,
    onAddRole: () -> Unit,
) {
    val pageCount = roleGroups.size.coerceAtLeast(1)
    val pagerState = rememberPagerState(pageCount = { pageCount })
    val scope = rememberCoroutineScope()
    val searchKeyword = searchQuery.text.toString()
    val searching = searchKeyword.isNotBlank()

    Column(modifier = Modifier.imePadding()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = Interval.DefaultPadding, end = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = stringResource(R.string.role_select_title),
                style = MaterialTheme.typography.titleLarge
            )
            Spacer(modifier = Modifier.weight(1f))
            IconButton(onClick = onAddRole) {
                Icon(
                    painter = painterResource(R.drawable.outline_add_24),
                    contentDescription = stringResource(R.string.role_add_title)
                )
            }
        }

        RoleSearchField(searchQuery)

        if (searching) {
            // 搜索态只展示命中结果，避免与下方的常用角色、分组混在一起
            RoleSearchResults(
                results = searchResult.roles,
                // 结果的关键词与当前输入对不上，说明还在等防抖或查询，先不急着说「没有匹配」
                keywordSettled = searchResult.keyword == searchKeyword.trim(),
                maxHeight = 400.dp,
                onRoleSelected = onRoleSelected
            )
        } else {
            // 常用角色
            if (commonRoles.isNotEmpty()) {
                val commonScroll = remember { SheetHorizontalScroll() }
                Text(
                    text = stringResource(R.string.role_common_title),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier.padding(start = Interval.DefaultPadding, top = 4.dp)
                )
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .nestedScroll(commonScroll)
                        .padding(vertical = 6.dp),
                    overscrollEffect = commonScroll.rememberEffect(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    contentPadding = PaddingValues(horizontal = Interval.DefaultPadding)
                ) {
                    items(items = commonRoles) { role ->
                        RoleChoiceChip(role, onRoleSelected)
                    }
                }
            }

            // 角色分组
            if (roleGroups.isNotEmpty()) {
                SheetScrollableTabRow(selectedTabIndex = pagerState.currentPage) {
                    roleGroups.forEachIndexed { index, group ->
                        Tab(
                            selected = pagerState.currentPage == index,
                            onClick = { scope.launch { pagerState.animateScrollToPage(index) } },
                            text = { Text(text = group.first) }
                        )
                    }
                }

                val groupScroll = remember { SheetHorizontalScroll() }
                HorizontalPager(
                    state = pagerState,
                    modifier = Modifier
                        .fillMaxWidth()
                        .nestedScroll(groupScroll)
                        .height(400.dp)
                        .padding(top = 8.dp),
                    overscrollEffect = groupScroll.rememberEffect()
                ) { page ->
                    RoleChoices(
                        roles = roleGroups[page].second,
                        onRoleSelected = onRoleSelected,
                        modifier = Modifier.fillMaxSize()
                    )
                }
            } else {
                Spacer(modifier = Modifier.height(50.dp))
                Text(
                    text = stringResource(R.string.role_empty),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = Modifier
                        .padding(
                            top = Interval.DefaultPadding,
                            bottom = Interval.DefaultPadding
                        )
                        .fillMaxWidth(),
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(50.dp))
            }
        }
    }
}

/**
 * 角色搜索框。
 *
 * @param search 搜索框编辑状态
 */
@Composable
private fun RoleSearchField(search: TextFieldState) {
    FilledTextField(
        state = search,
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Interval.DefaultPadding, vertical = 4.dp),
        placeholder = stringResource(R.string.role_search_hint),
        leadingIcon = {
            Icon(imageVector = Icons.Filled.Search, contentDescription = null)
        },
        trailingIcon = {
            if (search.text.isNotEmpty()) {
                IconButton(onClick = search::clearText) {
                    Icon(
                        imageVector = Icons.Filled.Close,
                        contentDescription = stringResource(R.string.a11y_clear_search)
                    )
                }
            }
        },
        shape = CircleShape,
        verticalPadding = 16.dp,
        textStyle = MaterialTheme.typography.bodyLarge
    )
}

/**
 * 角色搜索结果。
 *
 * 结果以角色 Chip 展示，选中即回填；内容超过一屏时可滚动，底部留出系统导航栏的高度，
 * 让结果能滚到导航栏之下（与分组区一致）。
 *
 * @param results 命中的角色
 * @param keywordSettled 结果是否已经与当前输入对齐（未对齐时说明仍在查询中）
 * @param maxHeight 结果区最大高度（键盘弹出时由调用处收矮）
 * @param onRoleSelected 选择角色回调
 */
@Composable
private fun RoleSearchResults(
    results: List<RoleEntity>,
    keywordSettled: Boolean,
    maxHeight: Dp,
    onRoleSelected: (RoleEntity) -> Unit
) {
    if (results.isEmpty()) {
        if (keywordSettled) {
            Text(
                text = stringResource(R.string.role_search_no_result),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.outline,
                modifier = Modifier.padding(
                    start = Interval.DefaultPadding,
                    top = Interval.DefaultPadding,
                    bottom = Interval.DefaultPadding
                )
            )
        }
        return
    }

    RoleChoices(
        roles = results,
        onRoleSelected = onRoleSelected,
        modifier = Modifier.fillMaxWidth().heightIn(max = maxHeight).padding(top = 8.dp)
    )
}

// 分批保留标签的自然宽度和换行，避免打开弹窗时组合、测量整组角色。
private const val RolesPerBatch = 12

@Composable
private fun RoleChoices(
    roles: List<RoleEntity>,
    onRoleSelected: (RoleEntity) -> Unit,
    modifier: Modifier
) {
    LazyColumn(
        modifier = modifier,
        contentPadding = PaddingValues(
            start = Interval.DefaultPadding,
            end = Interval.DefaultPadding,
            bottom = immersiveSheetBottomInset()
        ),
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        items(count = (roles.size + RolesPerBatch - 1) / RolesPerBatch) { batch ->
            val start = batch * RolesPerBatch
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                for (index in start until minOf(start + RolesPerBatch, roles.size)) {
                    RoleChoiceChip(roles[index], onRoleSelected)
                }
            }
        }
    }
}

@Composable
private fun RoleChoiceChip(role: RoleEntity, onRoleSelected: (RoleEntity) -> Unit) {
    val label = roleDisplayName(role.name, role.displayName)
    // 纯文字标签直接按文本宽度排版，省去通用 Chip 的固有宽度测量及图标布局。
    val shape = SuggestionChipDefaults.shape
    Text(
        text = label,
        style = MaterialTheme.typography.labelLarge,
        color = SuggestionChipDefaults.suggestionChipColors().labelColor,
        modifier = Modifier
            .minimumInteractiveComponentSize()
            .border(SuggestionChipDefaults.suggestionChipBorder(enabled = true), shape)
            .clip(shape)
            .clickable(role = Role.Button) { onRoleSelected(role) }
            .heightIn(min = SuggestionChipDefaults.Height)
            .wrapContentHeight()
            .padding(horizontal = 16.dp)
    )
}

/** 选择角色后替换触发弹窗的「@」，若该字符已不存在则插入到光标处。 */
internal fun replaceMention(draft: TextFieldState, atIndex: Int, role: RoleEntity) {
    val mention = RoleRichText.mention(role)
    draft.edit {
        val hasAt = atIndex in 0 until length && charAt(atIndex) == '@'
        val start = if (hasAt) atIndex else selection.min
        replace(start, if (hasAt) start + 1 else start, mention)
        selection = TextRange(start + mention.length)
    }
}
