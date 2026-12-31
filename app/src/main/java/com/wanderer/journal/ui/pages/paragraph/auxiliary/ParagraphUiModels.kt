package com.wanderer.journal.ui.pages.paragraph.auxiliary

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.entities.DiaryEntity
import com.wanderer.journal.data.save.db.entities.composite.ParagraphUnionModel
import com.wanderer.journal.helpers.text.toRoman
import java.time.LocalDate
import java.time.LocalTime

/**
 * 段落界面的两种模式。
 *
 * 读日记模式提供搜索、按情绪标签/媒体/位置筛选以及匹配项跳转；
 * 写日记模式提供贴在键盘上方的输入框以及段落附属数据对话框。
 */
enum class ParagraphMode {
    READ,       // 读日记
    WRITE;      // 写日记

    val isRead: Boolean get() = this == READ
    val isWrite: Boolean get() = this == WRITE
}

/**
 * 段落上显示的情绪标签。
 *
 * @property emotionId 情绪标签编号
 * @property name 情绪标签名称
 * @property degree 情绪强度等级（1 ~ 5）
 */
@Immutable
data class ParagraphEmotion(
    val emotionId: Long,
    val name: String,
    val degree: Int = 1
)

/** 情绪强度等级的最小值 */
const val MIN_EMOTION_DEGREE: Int = 1

/** 情绪强度等级的最大值 */
const val MAX_EMOTION_DEGREE: Int = 5

/**
 * 情绪标签默认的等级范围：覆盖全部等级。
 *
 * 新建白名单条目时使用，用户可在筛选对话框中用悬浮滑条收窄。
 */
val DefaultEmotionDegreeRange: IntRange = MIN_EMOTION_DEGREE..MAX_EMOTION_DEGREE

/**
 * 将情绪等级范围规范化为「下限不大于上限」的闭区间。
 *
 * 正常情况下范围的 `first` 不会大于 `last`，这里兜底处理反向构造出的空区间
 * （例如 `5..1`），避免查询时把上下限写反。
 *
 * @return 规范化后的等级范围
 */
fun IntRange.normalizedDegreeRange(): IntRange =
    if (first <= last) this else last..first

/**
 * 情绪等级范围的可读文本。
 *
 * 上下限相同时表示「只保留某一个等级」，直接用单个等级表示（如「V」）；
 * 上下限不同时才写成区间（如「II ~ V」）。
 *
 * @return 等级范围的文本
 */
fun IntRange.toRomanRangeText(): String =
    if (first == last) first.toRoman()
    else "${first.toRoman()} ~ ${last.toRoman()}"

/**
 * 段落列表中的一个分组：同一篇日记下的全部段落。
 *
 * 列表以日记为单位分组，每组顶部是粘性的日期头部，下面是该日记的段落。
 *
 * @property diary 所属日记
 * @property paragraphs 该日记下的段落（按记录时间升序排列）
 */
data class ParagraphListEntry(
    val diary: DiaryEntity,
    val paragraphs: List<ParagraphUnionModel>,
) {
    /** 列表项的唯一键 */
    val key: String get() = "diary-${diary.diaryId}"

    /** 该组所属日记的日期 */
    val date: LocalDate get() = diary.diaryDate
}

/**
 * 把段落按所属日记分组。
 *
 * 分组按日记日期升序排列，组内段落按记录时间（空时刻按当日零时）升序排列，
 * 序号作为同一时刻的兜底排序键，保证顺序稳定。
 *
 * @return 按日记分组后的列表内容
 */
fun List<ParagraphUnionModel>.groupByDiary(): List<ParagraphListEntry> =
    groupBy { it.diary.diaryId }
        .values
        .map { paragraphs ->
            val sorted = paragraphs.sortedWith(
                compareBy(
                    { it.paragraph.createTime ?: LocalTime.MIDNIGHT },
                    { it.paragraph.paragraphId }
                )
            )
            ParagraphListEntry(diary = sorted.first().diary, paragraphs = sorted)
        }
        .sortedWith(compareBy({ it.diary.diaryDate }, { it.diary.diaryId }))

/**
 * 获取带有日期分隔符的段落列表的下标范围
 *
 * @return 带有日期的段落列表的下标可选范围
 */
fun List<ParagraphUnionModel>.getIndexRange(): IntRange {
    // 获取日记编号集合
    val diaryIds = mutableSetOf<Long>()
    this.mapTo(diaryIds) { it.diary.diaryId }

    // 获取段落编号集合
    val paragraphIds = mutableSetOf<Long>()
    this.mapTo(paragraphIds) { it.paragraph.paragraphId }

    return 0..<diaryIds.size + paragraphIds.size
}

/**
 * 通过下标获取日期
 *
 * @param targetIndex 段落列表中的下标
 * @return 该下标对应的元素的日期
 */
fun List<ParagraphListEntry>.getDate(targetIndex: Int): LocalDate {
    var count = 0
    for ([diary, paragraphs] in this) {
        val offset = paragraphs.size + 1
        val entryRange = count..<count + offset

        // 判断目标下标是否落在该 entry 的范围内
        if (targetIndex in entryRange) {
            return diary.diaryDate
        }

        count += offset
    }

    return this.last().date
}

/**
 * 段落附属数据对话框中的分页。
 *
 * @property titleRes 分页标题
 * @property iconRes 分页图标
 */
enum class ParagraphAttachmentTab(
    @StringRes val titleRes: Int,
    @DrawableRes val iconRes: Int
) {
    MEDIA(R.string.media_title, R.drawable.outline_perm_media_24),
    EMOTION(R.string.emotion_tag_title, R.drawable.outline_mood_24),
    LOCATION(R.string.location_title, R.drawable.outline_location_on_24),
    PRIVACY(R.string.paragraph_privacy_type_title, R.drawable.outline_security_24),
    DATE_TIME(R.string.paragraph_date_time_title, R.drawable.outline_date_range_24)
}

// ---------------------------------------------------------------------------------------------
// 预览用的占位数据（数据读写逻辑迁移完成后删除）
// ---------------------------------------------------------------------------------------------

internal val previewEmotionTags: List<ParagraphEmotion> = listOf(
    ParagraphEmotion(1, "开心"),
    ParagraphEmotion(2, "平静"),
    ParagraphEmotion(3, "疲惫"),
    ParagraphEmotion(4, "焦虑"),
    ParagraphEmotion(5, "期待")
)
