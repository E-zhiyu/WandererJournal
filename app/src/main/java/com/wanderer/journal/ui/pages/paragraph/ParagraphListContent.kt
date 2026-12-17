package com.wanderer.journal.ui.pages.paragraph

import android.content.Intent
import android.net.Uri
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshots.SnapshotStateSet
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.data.save.db.entities.composite.union.EmotionTagRefUnionModel
import com.wanderer.journal.data.save.db.entities.composite.union.ParagraphUnionModel
import com.wanderer.journal.helpers.LocationHelper
import com.wanderer.journal.helpers.text.rememberRichText
import com.wanderer.journal.helpers.text.rich.RoleRichText
import com.wanderer.journal.helpers.text.toRoman
import com.wanderer.journal.ui.components.LargeRadiusDropdownMenu
import com.wanderer.journal.ui.components.PressableCard
import com.wanderer.journal.ui.navigation.SharedElementTransition
import com.wanderer.journal.ui.pages.role.RoleInputActivity
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.HazeBlurStyle
import dev.chrisbanes.haze.blur.HazeColorEffect
import dev.chrisbanes.haze.blur.hazeBlur
import dev.chrisbanes.haze.hazeSource
import java.time.LocalDate
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 段落列表。
 *
 * 读日记与写日记两种模式共用同一个列表，仅底部内边距不同：
 * 写日记模式需要为贴在键盘上方的输入框留出空间。
 *
 * @param entries 列表内容（按日记分组）
 * @param hazeState 与顶栏、日期头部共用的 Haze 状态
 * @param modifier 布局修饰符
 * @param listState 列表滚动状态
 * @param contentPadding 列表内容的内边距
 * @param revealedParagraphIds 已展开内容的「不显示内容」段落编号
 * @param highlightKeywords 需要在段落内容中高亮的关键词（搜索时传入）
 * @param flashParagraphId 需要闪烁的段落编号
 * @param isMutiChoice 是否为多选状态
 * @param selectedIds 选中的段落的编号
 * @param onRevealContent 请求展开某个段落内容的回调
 * @param onDoAction 段落操作回调
 * @param onOpenMedia 点开某段落缩略图的回调：序号、该段落的全部媒体、转场描述
 */
@Composable
fun ParagraphLazyList(
    entries: List<ParagraphListEntry>,
    hazeState: HazeState,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    revealedParagraphIds: Set<Long> = emptySet(),
    highlightKeywords: List<String> = emptyList(),
    flashParagraphId: Long?,
    isMutiChoice: Boolean = false,
    selectedIds: SnapshotStateSet<Long>,
    onFlashFinished: () -> Unit,
    onRevealContent: (Long) -> Unit = {},
    onDoAction: (ParagraphAction) -> Unit,
    onOpenMedia: (Int, List<Uri>, SharedElementTransition) -> Unit = { _, _, _ -> },
) {
    // 缩略图的位置由各格子自己登记，点开时据此构造共享元素转场。
    // 放在列表这一层：格子被回收时只丢这一格，段落重新组合后仍能找到别的格子当基准。
    val mediaGeometry = rememberParagraphMediaGeometry(spacing = Interval.AdjacentPadding)

    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.Top
    ) {
        entries.forEach { group ->
            // 粘性日期头部：滚动时停留在列表顶部
            stickyHeader(key = group.key) {
                ParagraphDateSeparator(
                    date = group.diary.diaryDate,
                    hazeState = hazeState,
                )
            }

            itemsIndexed(
                items = group.paragraphs,
                key = { _, model -> "paragraph-${model.paragraph.paragraphId}" }
            ) { index, model ->
                val atTop = index == 0
                val atBottom = index == group.paragraphs.lastIndex
                val normalRadius =
                    if (atTop && atBottom) {
                        Radius.SingleArray
                    } else if (atTop) {
                        Radius.TopArray
                    } else if (atBottom) {
                        Radius.BottomArray
                    } else {
                        Radius.MiddleArray
                    }

                ParagraphCard(
                    modifier = Modifier.hazeSource(hazeState),
                    model = model,
                    contentVisible = model.paragraph.privacyType != ParagraphPrivacyType.HIDE_CONTENT.ordinal ||
                            revealedParagraphIds.contains(model.paragraph.paragraphId),
                    highlightKeywords = highlightKeywords,
                    shouldFlash = model.paragraph.paragraphId == flashParagraphId,
                    onFlashFinished = onFlashFinished,
                    isMutiChoice = isMutiChoice,
                    isSelected = selectedIds.contains(model.paragraph.paragraphId),
                    onSelected = { selected, id ->
                        if (selected) {
                            selectedIds.add(id)
                        } else {
                            selectedIds.remove(id)
                        }
                    },
                    normalRadius = normalRadius,
                    mediaGeometry = mediaGeometry,
                    onRevealContent = { onRevealContent(model.paragraph.paragraphId) },
                    onDoAction = onDoAction,
                    onOpenMedia = onOpenMedia,
                )
            }
        }
    }
}

/**
 * 日期分隔项（模仿旧界面的居中胶囊样式）。
 *
 * 全屏宽度的 Box 完全透明，只让居中的胶囊 Surface 应用毛玻璃效果：
 * 通过 Haze 把胶囊下方滚过的段落卡片内容模糊后透出，再叠加一层半透明的主题表面色。
 *
 * @param date 分隔的日期
 * @param hazeState Haze 状态，与段落卡片上的模糊源共用
 */
@Composable
fun ParagraphDateSeparator(
    date: LocalDate,
    hazeState: HazeState,
) {
    val surfaceColor = MaterialTheme.colorScheme.surface
    val blurStyle = remember(surfaceColor) {
        HazeBlurStyle {
            blurRadius(15.dp)
            noiseFactor(0f)
            backgroundColor(surfaceColor)
            colorEffects(
                listOf(HazeColorEffect.tint(surfaceColor.copy(alpha = 0.2f)))
            )
        }
    }
    val pillShape = RoundedCornerShape(Radius.Large)

    val semiTransparentSurface =
        MaterialTheme.colorScheme.surfaceContainerHighest.copy(alpha = 0.5f)

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 15.dp, bottom = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            modifier = Modifier
                .clip(pillShape)
                .hazeBlur(
                    input = HazeInput.Sources(hazeState),
                    style = blurStyle,
                ),
            shape = pillShape,
            color = semiTransparentSurface,
            contentColor = MaterialTheme.colorScheme.onSurface,
        ) {
            Text(
                text = date.format(CustomDateTimeFormatter.DateWithWeek),
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
            )
        }
    }
}

/**
 * 单个段落的卡片。
 *
 * @param model 段落数据
 * @param contentVisible 是否显示段落内容（隐私类别为「不显示内容」时默认不显示）
 * @param highlightKeywords 需要高亮的关键词
 * @param shouldFlash 是否需要闪烁
 * @param onFlashFinished 闪烁完成后的回调
 * @param isMutiChoice 是否为多选状态
 * @param isSelected 是否被选中了
 * @param onSelected 选择回调，第一个形参表示选择后某项的状态
 * @param normalRadius 没有按下时的圆角大小
 * @param mediaGeometry 缩略图位置的登记表（供共享元素转场找落点）
 * @param onRevealContent 请求显示内容的回调
 * @param onOpenMedia 点开缩略图的回调：序号、该段落的全部媒体、转场描述
 * @param modifier 布局修饰符
 */
@Composable
fun ParagraphCard(
    modifier: Modifier = Modifier,
    model: ParagraphUnionModel,
    contentVisible: Boolean,
    highlightKeywords: List<String> = emptyList(),
    shouldFlash: Boolean,
    onFlashFinished: () -> Unit,
    isMutiChoice: Boolean = false,
    isSelected: Boolean = false,
    onSelected: (isSelected: Boolean, id: Long) -> Unit,
    normalRadius: Array<Dp> = Radius.SingleArray,
    mediaGeometry: ParagraphMediaGeometry,
    onRevealContent: () -> Unit,
    onDoAction: (ParagraphAction) -> Unit,
    onOpenMedia: (Int, List<Uri>, SharedElementTransition) -> Unit = { _, _, _ -> },
) {
    val context = LocalContext.current
    val colorScheme = MaterialTheme.colorScheme
    val roleHighlightColor = colorScheme.primary
    val searchHighlightColor = colorScheme.error

    // 闪烁强度：0f = 正常，0.8f = 高亮峰值
    val flash = remember { Animatable(0f) }
    LaunchedEffect(shouldFlash, model.paragraph.paragraphId) {
        if (shouldFlash) {
            // 闪烁动画
            flash.animateTo(1f, tween(280))
            flash.animateTo(0f, tween(280))
            onFlashFinished()
        }
    }

    // 闪烁颜色
    val baseColor = MaterialTheme.colorScheme.surfaceContainerHighest
    val flashColor = MaterialTheme.colorScheme.secondaryContainer
    val animatedColor = lerp(baseColor, flashColor, flash.value)

    // 富文本渲染：角色引用显示为「@名字」，并保留其编号供后续点击跳转
    val roleRules = remember(context, roleHighlightColor) {
        RoleRichText.rules(roleHighlightColor) { roleId ->
            // TODO:角色输入界面重构后，修改此处的导航逻辑
            context.startActivity(
                Intent(context, RoleInputActivity::class.java).apply {
                    putExtra(RoleRichText.key, roleId.toLong())
                }
            )
        }
    }

    val annotatedContent = rememberRichText(
        text = model.paragraph.content,
        rules = roleRules,
        keywords = highlightKeywords,
        keywordColor = searchHighlightColor,
    )

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .then(modifier)
            .padding(
                start = Interval.SidePadding,
                end = Interval.SidePadding,
                top = Interval.AdjacentPadding
            )
    ) {
        var pointOffset by remember {
            mutableStateOf(Offset.Zero)
        }
        var expanded by remember { mutableStateOf(false) }

        PressableCard(
            normalRadius = normalRadius,
            colors = CardDefaults.cardColors(containerColor = animatedColor),
            onClick = {
                // 多选模式下，点击时优先触发多选逻辑
                if (isMutiChoice) {
                    val paragraphId = model.paragraph.paragraphId
                    onSelected(!isSelected, paragraphId)

                    return@PressableCard
                }

                if (!contentVisible) {
                    onRevealContent()
                } else {
                    expanded = true
                    pointOffset = it
                }
            },
            onLongClick = {
                expanded = true
                pointOffset = it
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(Interval.DefaultPadding)
                    .animateContentSize()
            ) {
                // 媒体预览
                if (model.mediaList.isNotEmpty() && contentVisible) {
                    ParagraphMediaPreview(
                        uris = model.mediaList.map { it.fileUri },
                        geometry = mediaGeometry,
                        onOpenMedia = onOpenMedia,
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // 段落内容
                Row(
                    modifier = Modifier.fillMaxWidth()
                ) {
                    // 多选模式下显示复选框
                    if (isMutiChoice) {
                        val paragraphId = model.paragraph.paragraphId
                        Checkbox(
                            checked = isSelected,
                            onCheckedChange = {
                                onSelected(it, paragraphId)
                            }
                        )
                    }

                    Text(
                        text = if (contentVisible) {
                            annotatedContent
                        } else {
                            AnnotatedString(stringResource(R.string.paragraph_content_hidden))
                        },
                        style = MaterialTheme.typography.bodyMedium,
                        color = if (contentVisible) colorScheme.onSurface else colorScheme.outline
                    )
                }

                // 情绪标签
                if (model.emotionModelList.isNotEmpty() && contentVisible) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ParagraphEmotionChips(model.emotionModelList)
                }

                // 位置、隐私类别色块与时间
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // 位置文本
                    model.location?.let {
                        val locationStr = LocationHelper.locationToString(
                            it.latitude,
                            it.longitude,
                            it.altitude,
                            it.isFineLocation
                        )

                        Text(
                            text = locationStr,
                            style = MaterialTheme.typography.labelSmall,
                            color = colorScheme.outline,
                            overflow = TextOverflow.Ellipsis,
                            maxLines = 1,
                            modifier = Modifier.weight(1f)
                        )
                    } ?: Spacer(Modifier.weight(1f))

                    // 右侧组
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.End
                    ) {
                        ParagraphPrivacyDot(model.paragraph.privacyType)
                        Spacer(modifier = Modifier.width(10.dp))
                        model.paragraph.createTime?.let {
                            Text(
                                text = it.format(CustomDateTimeFormatter.Time),
                                style = MaterialTheme.typography.labelSmall,
                                color = colorScheme.outline
                            )
                        }
                    }
                }
            }
        }

        // 段落下拉框
        if (expanded) {
            Box(
                modifier = Modifier
                    .offset {
                        IntOffset(
                            pointOffset.x.roundToInt(),
                            pointOffset.y.roundToInt()
                        )
                    }
                    .size(0.dp)
            ) {
                LargeRadiusDropdownMenu(
                    expanded = expanded,
                    onDismissRequest = { expanded = false }
                ) {
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(R.string.modify_content))
                        },
                        onClick = {
                            expanded = false
                            onDoAction(ParagraphAction.Modify(model))
                        },
                        shape = MenuDefaults.leadingItemShape
                    )
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(R.string.copy))
                        },
                        onClick = {
                            expanded = false
                            onDoAction(ParagraphAction.Copy(model))
                        },
                        shape = MenuDefaults.middleItemShape
                    )
                    DropdownMenuItem(
                        text = {
                            Text(stringResource(R.string.share))
                        },
                        onClick = {
                            expanded = false
                            onDoAction(ParagraphAction.Share(model))
                        },
                        shape = MenuDefaults.middleItemShape
                    )
                    DropdownMenuItem(
                        text = {
                            Text(
                                text = stringResource(R.string.delete),
                                color = MaterialTheme.colorScheme.error
                            )
                        },
                        onClick = {
                            expanded = false
                            onDoAction(ParagraphAction.Delete(model))
                        },
                        shape = MenuDefaults.trailingItemShape
                    )
                    if (!isMutiChoice) {
                        HorizontalDivider(modifier = Modifier.padding(vertical = Interval.DividerPadding))
                        DropdownMenuItem(
                            text = {
                                Text(text = stringResource(R.string.mutichoice))
                            },
                            onClick = {
                                expanded = false
                                onDoAction(ParagraphAction.MutiChoice(model))
                            },
                            shape = MenuDefaults.standaloneItemShape
                        )
                    }
                }
            }
        }
    }
}

/**
 * 段落的媒体预览网格。
 *
 * @param uris 媒体文件的 Uri 列表，空字符串表示占位预览
 * @param geometry 缩略图位置的登记表
 * @param onOpenMedia 点开某一格的回调：序号、该段落的全部媒体、转场描述
 */
@Composable
private fun ParagraphMediaPreview(
    uris: List<Uri>,
    geometry: ParagraphMediaGeometry,
    onOpenMedia: (Int, List<Uri>, SharedElementTransition) -> Unit,
) {
    if (uris.isEmpty()) return

    val uriStrings = remember(uris) { uris.map(Uri::toString) }

    // 段落进入组合时把这一组媒体登记到几何里：退场要缩回的那一格可能不在屏上
    // （用户翻到别的张时），届时要靠同段落的其它格子按格距推算。
    DisposableEffect(uriStrings) {
        geometry.register(uriStrings)
        onDispose { geometry.unregister(uriStrings) }
    }

    val columns = min(PARAGRAPH_MEDIA_COLUMNS, uris.size)
    val gap = Interval.AdjacentPadding

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        uris.chunked(columns).forEachIndexed { rowIndex, rowUris ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                rowUris.forEachIndexed { columnIndex, uri ->
                    val position = rowIndex * columns + columnIndex
                    val uriString = uriStrings[position]
                    val shape = when (uris.size) {
                        1 -> RoundedCornerShape(Radius.Large)
                        2 -> {
                            if (columnIndex == 0) RoundedCornerShape(
                                topStart = Radius.Large,
                                topEnd = Radius.Small,
                                bottomStart = Radius.Large,
                                bottomEnd = Radius.Small
                            ) else RoundedCornerShape(
                                topStart = Radius.Small,
                                topEnd = Radius.Large,
                                bottomStart = Radius.Small,
                                bottomEnd = Radius.Large
                            )
                        }

                        else -> {
                            // 3 列及以上：按列位置决定左右两侧圆角
                            val isFirst = columnIndex == 0
                            val isLast = columnIndex == rowUris.lastIndex
                            val leftRadius = if (isFirst) Radius.Large else Radius.Small
                            val rightRadius = if (isLast) Radius.Large else Radius.Small
                            RoundedCornerShape(
                                topStart = leftRadius,
                                topEnd = rightRadius,
                                bottomStart = leftRadius,
                                bottomEnd = rightRadius
                            )
                        }
                    }

                    // 图片比例用来算「缩到多小刚好铺满这一格」，与缩略图的 Crop 对齐
                    var imageAspect by remember(uriString) { mutableFloatStateOf(0f) }

                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(shape)
                            // 位置随布局实时登记（滚动、编辑后都会重测），落点才不会算错
                            .onGloballyPositioned {
                                geometry.measure(uriString, it.boundsInRoot(), imageAspect)
                            }
                            // 点缩略图是「展开看图」，点卡片其它地方才是弹出操作菜单
                            .clickable {
                                onOpenMedia(position, uris, geometry.sharedElementFrom(uriString))
                            }
                    ) {
                        AsyncImage(
                            model = uri,
                            contentDescription = stringResource(R.string.preview_of_media_file),
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize(),
                            error = painterResource(R.drawable.outline_error_24),
                            onSuccess = { state ->
                                val image = state.result.image
                                if (image.height > 0) {
                                    val aspect = image.width.toFloat() / image.height
                                    imageAspect = aspect
                                    geometry.recordAspect(uriString, aspect)
                                }
                            }
                        )
                    }
                }
                // 最后一行不足 columns 个时用等宽空位占坑
                repeat(columns - rowUris.size) {
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * 段落的情绪标签列表。
 *
 * @param emotions 情绪标签列表
 */
@Composable
fun ParagraphEmotionChips(emotions: List<EmotionTagRefUnionModel>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        emotions.forEach { emotion ->
            Surface(
                modifier = Modifier
                    .padding()
                    .padding(2.dp),
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    text = "${emotion.emotionTag.name} ${emotion.ref.degree.toRoman()}",
                    style = MaterialTheme.typography.labelSmall,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                )
            }
        }
    }
}

/**
 * 段落隐私类别的色块，公开段落不显示。
 *
 * @param privacyType 隐私类别
 */
@Composable
fun ParagraphPrivacyDot(privacyType: Int) {
    if (privacyType == ParagraphPrivacyType.PUBLIC.ordinal) return

    val color = if (privacyType == ParagraphPrivacyType.HIDE_CONTENT.ordinal) {
        MaterialTheme.colorScheme.primary
    } else {
        MaterialTheme.colorScheme.secondary
    }

    Box(
        modifier = Modifier
            .size(10.dp)
            .clip(CircleShape)
            .background(color)
    )
}

/**
 * 列表的空状态。
 *
 * @param modifier 布局修饰符
 * @param bottomPadding 底部需要避让的高度（写日记模式下为输入框与键盘的高度）
 */
@Composable
fun ParagraphEmptyState(
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.no_paragraph),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.outline
        )
    }
}

/**
 * 列表的加载状态。
 *
 * @param modifier 布局修饰符
 * @param bottomPadding 底部需要避让的高度（写日记模式下为输入框与键盘的高度）
 */
@Composable
fun ParagraphLoadingState(
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp
) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding),
        contentAlignment = Alignment.Center
    ) {
        CircularProgressIndicator()
    }
}