package com.wanderer.journal.ui.pages.diary

import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.colorResource
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.CustomDateTimeFormatter
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.ui.components.PressableCard
import java.time.LocalDate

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
    onRevealContent: (Long) -> Unit = {},
    onParagraphClick: (ParagraphDisplay) -> Unit = {}
) {
    LazyColumn(
        state = listState,
        modifier = modifier.fillMaxSize(),
        contentPadding = contentPadding,
        verticalArrangement = Arrangement.Top
    ) {
        items(
            items = entries,
            key = { entry -> entry.key }
        ) { entry ->
            when (entry) {
                is ParagraphListEntry.Separator -> ParagraphDateSeparator(entry.date)
                is ParagraphListEntry.Item -> ParagraphCard(
                    paragraph = entry.paragraph,
                    contentVisible = entry.paragraph.privacyType != ParagraphPrivacyType.HIDE_CONTENT ||
                            revealedParagraphIds.contains(entry.paragraph.paragraphId),
                    onClick = { onParagraphClick(entry.paragraph) },
                    onRevealContent = { onRevealContent(entry.paragraph.paragraphId) }
                )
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
 * @param paragraph 段落数据
 * @param contentVisible 是否显示段落内容（隐私类别为「不显示内容」时默认不显示）
 * @param onClick 点击回调
 * @param onRevealContent 请求显示内容的回调
 */
@Composable
fun ParagraphCard(
    paragraph: ParagraphDisplay,
    contentVisible: Boolean,
    onClick: () -> Unit,
    onRevealContent: () -> Unit
) {
    val colorScheme = MaterialTheme.colorScheme

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(
                horizontal = Interval.SidePadding,
                vertical = Interval.AdjacentPadding
            )
    ) {
        PressableCard(
            normalRadius = Radius.SingleArray,
            colors = androidx.compose.material3.CardDefaults.cardColors(
                containerColor = colorScheme.surfaceContainerHighest
            ),
            onClick = {
                if (!contentVisible) onRevealContent() else onClick()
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
                        paragraph.content
                    } else {
                        stringResource(R.string.paragraph_content_hidden)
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
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    ParagraphPrivacyDot(paragraph.privacyType)
                    Spacer(modifier = Modifier.width(10.dp))
                    Text(
                        text = paragraph.time.format(CustomDateTimeFormatter.Time),
                        style = MaterialTheme.typography.labelSmall,
                        color = colorScheme.outline
                    )
                }
            }
        }
    }
}

/**
 * 段落的媒体预览列表。
 *
 * @param uris 媒体文件的 Uri 列表，空字符串表示占位预览
 */
@Composable
private fun ParagraphMediaPreview(uris: List<String>) {
    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        items(count = uris.size) { index ->
            val uri = uris[index]
            Box(
                modifier = Modifier
                    .size(96.dp)
                    .clip(RoundedCornerShape(Radius.Medium))
                    .background(MaterialTheme.colorScheme.surfaceContainerLow),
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
 * 记住列表内容（避免每次重组都重新插入分隔项）。
 *
 * @param paragraphs 段落列表
 * @return 带日期分隔项的列表内容
 */
@Composable
fun rememberParagraphEntries(paragraphs: List<ParagraphDisplay>): List<ParagraphListEntry> =
    remember(paragraphs) { paragraphs.withDateSeparators() }
