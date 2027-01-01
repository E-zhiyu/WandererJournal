package com.wanderer.journal.ui.pages.paragraph.auxiliary

import android.net.Uri
import androidx.compose.runtime.Immutable
import com.wanderer.journal.auxiliary.enums.types.ParagraphPrivacyType
import com.wanderer.journal.data.save.db.entities.LocationEntity
import java.time.LocalDate
import java.time.LocalTime

/** 关键词之间的分隔符号：任意空白字符，可以连续出现 */
private val KeywordSeparators = "\\s+".toRegex()

/**
 * 读日记模式下的搜索与筛选条件。
 *
 * @property keyword 搜索关键词（多个关键词用空格隔开）
 * @property andMode 多词搜索是否为「同时出现」模式
 * @property emotionWhiteList 情绪标签白名单（k：标签编号；v：要求的等级范围，闭区间 `first..last`）
 * @property mediaRequired 是否只显示带有媒体的段落
 * @property locationRequired 是否只显示带有位置的段落
 * @property showHiddenParagraph 是否显示被隐藏的段落
 */
@Immutable
data class ParagraphFilter(
    val keyword: String = "",
    val andMode: Boolean = true,
    val emotionWhiteList: Map<Long, IntRange> = emptyMap(),
    val mediaRequired: Boolean = false,
    val locationRequired: Boolean = false,
    val showHiddenParagraph: Boolean = false,
) {
    /** 关键词集合：把 [keyword] 按空白符号切分后的结果 */
    val keywords: List<String>
        get() = if (keyword.isBlank()) {
            emptyList()
        } else {
            keyword.trim().split(KeywordSeparators).filter { it.isNotEmpty() }
        }

    /** 是否设置了任意筛选条件 */
    val hasFilter: Boolean
        get() = keyword.isNotBlank() ||
                emotionWhiteList.isNotEmpty() ||
                mediaRequired ||
                locationRequired

    /** 阅读工具栏上已启用的筛选条件数量。 */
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
 * @property date 段落所属的日记日期，为 null 时使用发送时的日期（处理接近0点时发送的情景）
 * @property time 段落的记录时间，为 null 时使用发送时的时间
 * @property location 段落要保存的位置，缺少海拔时仅海拔字段为 null，来源见 [locationMode]
 * @property locationMode 位置来源。修改段落时它初始为 [ParagraphLocationMode.ORIGINAL]（段落本来
 * 就有位置）或 [ParagraphLocationMode.NONE]，不会自动开始记录当前位置
 */
@Immutable
data class ParagraphAttachment(
    val mediaUris: List<Uri> = emptyList(),
    val emotions: Map<Long, Int> = emptyMap(),
    val privacyType: Int = ParagraphPrivacyType.PUBLIC.ordinal,
    val date: LocalDate? = null,
    val time: LocalTime? = null,
    val location: LocationEntity? = null,
    val locationMode: ParagraphLocationMode =
        if (location != null) ParagraphLocationMode.ORIGINAL else ParagraphLocationMode.NONE,
) {
    /** 是否正在记录当前位置。只有位置来源为 [ParagraphLocationMode.CURRENT] 时才会监听 */
    val isLocationRecording: Boolean
        get() = locationMode == ParagraphLocationMode.CURRENT

    /** 只有切入当前位置时才检查定位条件并清空旧坐标。等待授权时保留原选择。 */
    internal fun selectLocationMode(
        mode: ParagraphLocationMode,
        originalLocation: LocationEntity?,
        canStartRecording: () -> Boolean
    ): ParagraphAttachment {
        if (mode == locationMode) return this
        if (mode == ParagraphLocationMode.CURRENT && !canStartRecording()) return this
        return copy(
            locationMode = mode,
            location = if (mode == ParagraphLocationMode.ORIGINAL) originalLocation else null
        )
    }

    /** 是否没有设置任何附属数据 */
    val isEmpty: Boolean
        get() = mediaUris.isEmpty() &&
                emotions.isEmpty() &&
                privacyType == ParagraphPrivacyType.PUBLIC.ordinal &&
                location == null
}

/**
 * 段落位置的来源。
 *
 * @property CURRENT 在附属数据面板打开期间监听当前位置
 * @property ORIGINAL 沿用段落原有的位置，只有段落本来就有位置时才可选
 * @property NONE 不记录位置
 */
enum class ParagraphLocationMode {
    CURRENT,
    ORIGINAL,
    NONE
}
