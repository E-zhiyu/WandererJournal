package com.wanderer.journal.ui.pages.diary

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.runtime.Immutable
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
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
) {
    /** 与旧界面保持一致：名称 + 罗马数字表示的等级 */
    val displayText: String get() = "$name ${degreeToRoman(degree)}"
}

/**
 * 将情绪强度等级转换为罗马数字。
 *
 * @param degree 情绪强度等级
 * @return 罗马数字文本
 */
fun degreeToRoman(degree: Int): String = when (degree) {
    1 -> "I"
    2 -> "II"
    3 -> "III"
    4 -> "IV"
    5 -> "V"
    else -> degree.toString()
}

/**
 * 段落列表中显示一个段落所需的全部数据。
 *
 * 由数据库中的 [com.wanderer.journal.data.save.db.entities.composite.union.ParagraphUnionModel]
 * 映射而来（见 [com.wanderer.journal.ui.pages.diary.toDisplay]）。
 *
 * @property time 段落记录的时刻，数据库中没有记录时刻时为 null
 */
@Immutable
data class ParagraphDisplay(
    val paragraphId: Long,
    val date: LocalDate,
    val time: LocalTime?,
    val content: String,
    val emotions: List<ParagraphEmotion> = emptyList(),
    val mediaUris: List<String> = emptyList(),
    val privacyType: ParagraphPrivacyType = ParagraphPrivacyType.PUBLIC,
    val location: String? = null,
)

/**
 * 段落列表中的元素：日期分隔项或段落项。
 */
sealed interface ParagraphListEntry {
    val key: String

    /** 日期分隔项 */
    data class Separator(val date: LocalDate) : ParagraphListEntry {
        override val key: String get() = "separator-$date"
    }

    /** 段落项 */
    data class Item(val paragraph: ParagraphDisplay) : ParagraphListEntry {
        override val key: String get() = "paragraph-${paragraph.paragraphId}"
    }
}

/**
 * 为不同日期的段落之间插入日期分隔项。
 *
 * @return 带日期分隔项的列表内容
 */
fun List<ParagraphDisplay>.withDateSeparators(): List<ParagraphListEntry> {
    val result = ArrayList<ParagraphListEntry>(size + 8)
    var lastDate: LocalDate? = null
    forEach { paragraph ->
        if (paragraph.date != lastDate) {
            result.add(ParagraphListEntry.Separator(paragraph.date))
            lastDate = paragraph.date
        }
        result.add(ParagraphListEntry.Item(paragraph))
    }
    return result
}

/**
 * 读日记模式下的搜索与筛选条件。
 *
 * 与数据层的 `FilterConditions` 对应，但只描述界面状态。
 *
 * @property keyword 搜索关键词（多个关键词用空格隔开）
 * @property andMode 多词搜索是否为「同时出现」模式
 * @property emotionWhiteList 情绪标签白名单（k：标签编号；v：要求的最低等级）
 * @property mediaRequired 是否只显示带有媒体的段落
 * @property locationRequired 是否只显示带有位置的段落
 * @property showHiddenParagraph 是否显示被隐藏的段落
 */
@Immutable
data class ParagraphFilter(
    val keyword: String = "",
    val andMode: Boolean = true,
    val emotionWhiteList: Map<Long, Int> = emptyMap(),
    val mediaRequired: Boolean = false,
    val locationRequired: Boolean = false,
    val showHiddenParagraph: Boolean = false,
) {
    /** 是否设置了任意筛选条件 */
    val hasFilter: Boolean
        get() = keyword.isNotBlank() ||
                emotionWhiteList.isNotEmpty() ||
                mediaRequired ||
                locationRequired

    /** 已启用的筛选条件数量（用于标题栏角标） */
    val conditionCount: Int
        get() = (if (keyword.isNotBlank()) 1 else 0) +
                emotionWhiteList.size +
                (if (mediaRequired) 1 else 0) +
                (if (locationRequired) 1 else 0)
}

/**
 * 写日记模式下段落的附属数据。
 *
 * @property mediaUris 待发送的媒体文件 Uri 列表
 * @property emotions 情绪标签与强度等级的对应关系
 * @property privacyType 段落的隐私类别
 * @property date 段落所属日期，为 null 时使用当前日记的日期
 * @property time 段落的记录时间，为 null 时使用发送时的时间
 */
@Immutable
data class ParagraphAttachment(
    val mediaUris: List<String> = emptyList(),
    val emotions: Map<Long, Int> = emptyMap(),
    val privacyType: ParagraphPrivacyType = ParagraphPrivacyType.PUBLIC,
    val date: LocalDate? = null,
    val time: LocalTime? = null
) {
    /** 是否没有设置任何附属数据 */
    val isEmpty: Boolean
        get() = mediaUris.isEmpty() &&
                emotions.isEmpty() &&
                privacyType == ParagraphPrivacyType.PUBLIC &&
                date == null &&
                time == null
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
    MEDIA(R.string.media, R.drawable.outline_perm_media_24),
    EMOTION(R.string.emotion_tag, R.drawable.outline_mood_24),
    PRIVACY(R.string.privacy_type, R.drawable.outline_security_24),
    DATE_TIME(R.string.date_time, R.drawable.outline_date_range_24)
}

/**
 * 判断段落是否符合筛选条件。
 *
 * 说明：这是在已加载的段落上做的内存过滤，属于过渡实现。段落数量很多时会有性能开销，
 * 正式版本应改为数据库查询（参见 `ParagraphService` 中的搜索位置查询）。
 *
 * @param filter 筛选条件
 * @return 是否符合筛选条件
 */
internal fun ParagraphDisplay.matches(filter: ParagraphFilter): Boolean {
    // 关键词（多词搜索）
    if (filter.keyword.isNotBlank()) {
        val keywords = filter.keyword.split("\\s+".toRegex()).filter { it.isNotEmpty() }
        if (keywords.isNotEmpty()) {
            val matched = keywords.map { keyword -> content.contains(keyword, ignoreCase = true) }
            val keywordMatched = if (filter.andMode) matched.all { it } else matched.any { it }
            if (!keywordMatched) return false
        }
    }

    // 情绪标签
    if (filter.emotionWhiteList.isNotEmpty()) {
        val emotionMatched = this.emotions.any { emotion ->
            val requiredDegree = filter.emotionWhiteList[emotion.emotionId] ?: return@any false
            emotion.degree >= requiredDegree
        }
        if (!emotionMatched) return false
    }

    // 媒体与位置
    if (filter.mediaRequired && mediaUris.isEmpty()) return false
    if (filter.locationRequired && location == null) return false

    return true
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

internal val previewParagraphs: List<ParagraphDisplay> = run {
    val today = LocalDate.now()
    val yesterday = today.minusDays(1)
    listOf(
        ParagraphDisplay(
            paragraphId = 1,
            date = today,
            time = LocalTime.of(8, 12),
            content = "早上的雾还没有散，走到楼下才发现自行车座上落了一层水汽。",
            emotions = listOf(
                ParagraphEmotion(2, "平静", 3),
                ParagraphEmotion(5, "期待", 2)
            ),
            location = "北京市朝阳区"
        ),
        ParagraphDisplay(
            paragraphId = 2,
            date = today,
            time = LocalTime.of(12, 36),
            content = "中午和许久没见的同学吃了顿饭，聊了很多以前的事，笑着笑着就沉默了。",
            emotions = listOf(ParagraphEmotion(1, "开心", 4)),
            mediaUris = listOf("", "", ""),
            privacyType = ParagraphPrivacyType.HIDE_CONTENT
        ),
        ParagraphDisplay(
            paragraphId = 3,
            date = today,
            time = LocalTime.of(22, 5),
            content = "晚上终于把拖了很久的事情做完了，虽然很累，但心里松了一大截。",
            emotions = listOf(
                ParagraphEmotion(3, "疲惫", 3),
                ParagraphEmotion(1, "开心", 2)
            ),
            privacyType = ParagraphPrivacyType.HIDE_FROM_LIST
        ),
        ParagraphDisplay(
            paragraphId = 4,
            date = yesterday,
            time = LocalTime.of(9, 40),
            content = "一整天下雨，哪里也没去。窗外的雨声听久了有点像白噪音。",
            emotions = listOf(ParagraphEmotion(2, "平静", 2))
        ),
        ParagraphDisplay(
            paragraphId = 5,
            date = yesterday,
            time = LocalTime.of(23, 58),
            content = "睡前突然有点焦虑，明天的事情一件一件排下来，好像怎么也做不完。",
            emotions = listOf(ParagraphEmotion(4, "焦虑", 4)),
            location = "北京市海淀区"
        )
    )
}

internal val previewCommonRoles: List<String> = listOf("我", "母亲", "父亲", "室友")

internal val previewRoleGroups: List<Pair<String, List<String>>> = listOf(
    "家人" to listOf("母亲", "父亲", "外婆", "表姐"),
    "朋友" to listOf("室友", "小林", "阿哲", "老周"),
    "同事" to listOf("组长", "实习生", "隔壁工位")
)
