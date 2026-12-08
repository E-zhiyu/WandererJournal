package com.wanderer.journal.ui.pages.diary

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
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
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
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
import com.wanderer.journal.auxiliary.classes.text.RoleRefTextRule
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.helpers.text.hierarchicToAnnotatedString
import com.wanderer.journal.ui.components.LargeRadiusDropdownMenu
import com.wanderer.journal.ui.components.PressableCard
import java.time.LocalDate
import kotlin.math.min
import kotlin.math.roundToInt

/**
 * 段落列表。
 *
 * 读日记与写日记两种模式共用同一个列表，仅底部内边距不同：
 * 写日记模式需要为贴在键盘上方的输入框留出空间。
 *
 * @param entries 列表内容（已插入日期分隔项）
 * @param modifier 布局修饰符
 * @param listState 列表滚动状态
 * @param contentPadding 列表内容的内边距
 * @param revealedParagraphIds 已展开内容的「不显示内容」段落编号
 * @param highlightKeywords 需要在段落内容中高亮的关键词（搜索时传入）
 * @param onRevealContent 请求展开某个段落内容的回调
 * @param onParagraphClick 段落点击回调
 */
@Composable
fun ParagraphLazyList(
    entries: List<ParagraphListEntry>,
    modifier: Modifier = Modifier,
    listState: LazyListState = rememberLazyListState(),
    contentPadding: PaddingValues = PaddingValues(0.dp),
    revealedParagraphIds: Set<Long> = emptySet(),
    highlightKeywords: List<String> = emptyList(),
    flashParagraphId: Long?,
    onFlashFinished: () -> Unit,
    onRevealContent: (Long) -> Unit = {},
    onParagraphClick: (ParagraphDisplay) -> Unit = {}   // TODO:可能需要删除这个回调
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.Top
    ) {
        itemsIndexed(
            items = entries,
            key = { _, entry -> entry.key }
        ) { index, entry ->
            when (entry) {
                is ParagraphListEntry.Separator -> ParagraphDateSeparator(entry.date)
                is ParagraphListEntry.Item -> {
                    val atTop = index == 0 || entries[index - 1] is ParagraphListEntry.Separator
                    val atBottom =
                        index == entries.lastIndex || entries[index + 1] is ParagraphListEntry.Separator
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

                    var pointOffset by remember {
                        mutableStateOf(Offset.Zero)
                    }
                    var expanded by remember { mutableStateOf(false) }

                    Box(
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        ParagraphCard(
                            paragraph = entry.paragraph,
                            contentVisible = entry.paragraph.privacyType != ParagraphPrivacyType.HIDE_CONTENT ||
                                    revealedParagraphIds.contains(entry.paragraph.paragraphId),
                            highlightKeywords = highlightKeywords,
                            shouldFlash = entry.paragraph.paragraphId == flashParagraphId,
                            onFlashFinished = onFlashFinished,
                            onClick = {
                                expanded = true
                                pointOffset = it
                            },
                            normalRadius = normalRadius,
                            onRevealContent = { onRevealContent(entry.paragraph.paragraphId) }
                        )

                        // TODO:段落下拉框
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
                                            // TODO:修改内容
                                        },
                                        shape = MenuDefaults.leadingItemShape
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(stringResource(R.string.copy))
                                        },
                                        onClick = {
                                            expanded = false
                                            // TODO:复制内容
                                        },
                                        shape = MenuDefaults.middleItemShape
                                    )
                                    DropdownMenuItem(
                                        text = {
                                            Text(stringResource(R.string.share))
                                        },
                                        onClick = {
                                            expanded = false
                                            // TODO:分享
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
                                            // TODO:删除
                                        },
                                        shape = MenuDefaults.trailingItemShape
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

/**
 * 日期分隔项（模仿旧界面的居中胶囊样式）。
 *
 * @param date 分隔的日期
 */
@Composable
fun ParagraphDateSeparator(date: LocalDate) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 15.dp, bottom = 15.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(Radius.Large),
            color = colorResource(R.color.chip_separator_background_color)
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
 * 段落内容中的角色引用会按 [com.wanderer.journal.auxiliary.classes.text.RoleRefTextRule]
 * 渲染为高亮链接，搜索关键词也会高亮显示。
 *
 * @param paragraph 段落数据
 * @param contentVisible 是否显示段落内容（隐私类别为「不显示内容」时默认不显示）
 * @param highlightKeywords 需要高亮的关键词
 * @param onClick 点击回调
 * @param normalRadius 没有按下时的圆角大小
 * @param onRevealContent 请求显示内容的回调
 */
@Composable
fun ParagraphCard(
    paragraph: ParagraphDisplay,
    contentVisible: Boolean,
    highlightKeywords: List<String> = emptyList(),
    shouldFlash: Boolean,
    onFlashFinished: () -> Unit,
    onClick: (Offset) -> Unit,
    normalRadius: Array<Dp> = Radius.SingleArray,
    onRevealContent: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme
    val roleHighlightColor = colorScheme.primary
    val searchHighlightColor = colorScheme.error

    // 闪烁强度：0f = 正常，0.8f = 高亮峰值
    val flash = remember { Animatable(0f) }
    LaunchedEffect(shouldFlash, paragraph.paragraphId) {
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
    val annotatedContent =
        remember(paragraph.content, highlightKeywords) {
            hierarchicToAnnotatedString(
                raw = paragraph.content,
                highlightedKeywords = highlightKeywords,
                roleHighlightColor = roleHighlightColor,
                searchHighlightColor = searchHighlightColor,
                rules = listOf(object : RoleRefTextRule() {
                    override fun onClick(clickData: String) {
                        // TODO(角色详情)：接入角色详情页后在这里跳转
                    }
                }),
                onLinkClick = { _, _ -> }
            )
        }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                start = Interval.SidePadding,
                end = Interval.SidePadding,
                top = Interval.AdjacentPadding
            )
    ) {
        PressableCard(
            normalRadius = normalRadius,
            colors = CardDefaults.cardColors(containerColor = animatedColor),
            onClick = {
                if (!contentVisible) onRevealContent() else onClick(it)
            }
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(15.dp)
            ) {
                // 媒体预览
                if (paragraph.mediaUris.isNotEmpty() && contentVisible) {
                    ParagraphMediaPreview(paragraph.mediaUris)
                    Spacer(modifier = Modifier.height(8.dp))
                }

                // 段落内容
                Text(
                    text = if (contentVisible) {
                        annotatedContent
                    } else {
                        AnnotatedString(stringResource(R.string.paragraph_content_hidden))
                    },
                    style = MaterialTheme.typography.bodyMedium,
                    color = if (contentVisible) colorScheme.onSurface else colorScheme.outline
                )

                // 情绪标签
                if (paragraph.emotions.isNotEmpty() && contentVisible) {
                    Spacer(modifier = Modifier.height(6.dp))
                    ParagraphEmotionChips(paragraph.emotions)
                }

                // 位置、隐私类别色块与时间
                Spacer(modifier = Modifier.height(6.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = paragraph.location ?: "",
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.outline,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    ParagraphPrivacyDot(paragraph.privacyType)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = paragraph.time?.format(CustomDateTimeFormatter.Time).orEmpty(),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.outline
                    )
                }
            }
        }
    }
}

/**
 * 段落的媒体预览网格。
 *
 * 说明：该网格位于 `LazyColumn` 的列表项内部，自身不参与滚动。垂直可滚动的组件
 * （`LazyVerticalGrid`、`LazyColumn` 等）放进列表项后会被以无限大的最大高度测量，
 * 从而抛出「measured with an infinity maximum height constraints」异常。
 *
 * 因此这里不再使用惰性网格，而是用 `Row`/`Column` 手动分行：
 * - 每行最多 3 个（媒体数量少于 3 时按实际数量分列）；
 * - 单元格用 `weight(1f)` 均分行宽，随卡片宽度自适应；
 * - 用 `aspectRatio(1f)` 让高度由宽度推导，得到正方形缩略图；
 * - 最后一行数量不足时补空位，保证单元格宽度与上方各行一致。
 *
 * @param uris 媒体文件的 Uri 列表，空字符串表示占位预览
 */
@Composable
private fun ParagraphMediaPreview(uris: List<String>) {
    if (uris.isEmpty()) return

    val columns = min(3, uris.size)
    val gap = Interval.AdjacentPadding

    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(gap)
    ) {
        uris.chunked(columns).forEach { rowUris ->
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(gap),
            ) {
                rowUris.forEachIndexed { index, uri ->
                    val shape = when (uris.size) {
                        1 -> RoundedCornerShape(Radius.Large)
                        2 -> {
                            if (index == 0) RoundedCornerShape(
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
                            val isFirst = index == 0
                            val isLast = index == rowUris.lastIndex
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
                    AsyncImage(
                        model = uri,
                        contentDescription = stringResource(R.string.preview_of_media_file),
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .weight(1f)
                            .aspectRatio(1f)
                            .clip(shape),
                        error = painterResource(R.drawable.outline_error_24)
                    )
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
fun ParagraphEmotionChips(emotions: List<ParagraphEmotion>) {
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        emotions.forEach { emotion ->
            Surface(
                shape = CircleShape,
                color = MaterialTheme.colorScheme.secondaryContainer,
                contentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ) {
                Text(
                    text = emotion.displayText,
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
fun ParagraphPrivacyDot(privacyType: ParagraphPrivacyType) {
    if (privacyType == ParagraphPrivacyType.PUBLIC) return

    val color = if (privacyType == ParagraphPrivacyType.HIDE_CONTENT) {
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

/**
 * 记住列表内容（避免每次重组都重新插入分隔项）。
 *
 * @param paragraphs 段落列表
 * @return 带日期分隔项的列表内容
 */
@Composable
fun rememberParagraphEntries(paragraphs: List<ParagraphDisplay>): List<ParagraphListEntry> =
    remember(paragraphs) { paragraphs.withDateSeparators() }
