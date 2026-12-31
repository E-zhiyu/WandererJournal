package com.wanderer.journal.ui.pages.statistics

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphEmotionTagStatistics
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphStatistics
import com.wanderer.journal.auxiliary.enums.types.EmotionType
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.DiaryLengthUnionModel
import com.wanderer.journal.data.save.db.entities.composite.UsedEmotionTagUnionModel
import com.wanderer.journal.data.save.db.services.DiaryService
import com.wanderer.journal.data.save.db.services.EmotionTagService
import com.wanderer.journal.data.save.db.services.ParagraphService
import com.wanderer.journal.data.save.db.services.RoleService
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.temporal.ChronoUnit

/**
 * 常用角色的使用次数。
 *
 * @param name 角色名称
 * @param displayName 用户设置的显示名称
 * @param useCount 使用次数
 */
data class RoleUsage(
    val name: String,
    val useCount: Int,
    val displayName: String = "",
)

/**
 * 某一种角色关系下的角色数量。
 *
 * @param relationship 角色关系
 * @param count 角色数量
 */
data class RelationshipCount(
    val relationship: RoleRelationship,
    val count: Long,
)

/**
 * 角色统计卡片的数据。
 *
 * @param commonRoles 常用角色（按使用次数降序，最多 5 个）
 * @param relationshipCounts 各角色关系的角色数量
 */
data class RoleStatistics(
    val commonRoles: List<RoleUsage>,
    val relationshipCounts: List<RelationshipCount>,
)

/**
 * 常用情绪标签的使用次数。
 *
 * @param name 标签名称
 * @param useCount 使用次数
 */
data class EmotionTagUsage(
    val name: String,
    val useCount: Int,
)

/**
 * 某一种情绪类型下的标签使用总次数。
 *
 * @param type 情绪类型
 * @param count 使用总次数
 */
data class EmotionTypeCount(
    val type: EmotionType,
    val count: Int,
)

/**
 * 情绪标签统计卡片的数据。
 *
 * @param commonTags 常用情绪标签（按使用次数降序，最多 5 个）
 * @param typeCounts 各情绪类型下的标签使用总次数
 * @param paragraphStatistics 段落与情绪标签映射表的统计数据
 */
data class EmotionStatistics(
    val commonTags: List<EmotionTagUsage>,
    val typeCounts: List<EmotionTypeCount>,
    val paragraphStatistics: ParagraphEmotionTagStatistics,
)

/**
 * 数据统计界面状态。
 *
 * @param currentContinuousDays 当前连续记日记天数
 * @param maxContinuousDays 最大连续记日记天数
 * @param maxDiaryLength 最大日记长度，null 表示尚未加载
 * @param averageDiaryLength 平均日记长度，null 表示尚未加载
 * @param memoryPixels 记忆像素数据，null 为对齐星期用的占位项
 * @param pixelAverageLength 记忆像素颜色分级所依据的平均日记长度
 * @param roleStatistics 角色统计数据，null 表示不显示角色统计卡片
 * @param emotionStatistics 情绪标签统计数据，null 表示不显示情绪标签统计卡片
 * @param paragraphStatistics 段落统计数据，null 表示尚未加载
 * @param errorMessage 读取数据时发生的错误信息
 */
data class StatisticsUiState(
    val currentContinuousDays: Int = 0,
    val maxContinuousDays: Int = 0,
    val maxDiaryLength: Int? = null,
    val averageDiaryLength: Int? = null,
    val memoryPixels: List<DiaryLengthUnionModel?> = emptyList(),
    val pixelAverageLength: Int = 0,
    val roleStatistics: RoleStatistics? = null,
    val emotionStatistics: EmotionStatistics? = null,
    val paragraphStatistics: ParagraphStatistics? = null,
    val errorMessage: String? = null,
)

/** 连续记日记天数统计 */
private data class ContinuousDays(
    val current: Int = 0,
    val max: Int = 0,
)

/** 日记长度统计 */
private data class DiaryLengthSummary(
    val maxLength: Int? = null,
    val averageLength: Int? = null,
)

/** 记忆像素区域数据 */
private data class MemoryPixelSection(
    val pixels: List<DiaryLengthUnionModel?> = emptyList(),
    val averageLength: Int = 0,
)

/** 顶部概览区域数据 */
private data class OverviewStatistics(
    val continuousDays: ContinuousDays = ContinuousDays(),
    val diaryLength: DiaryLengthSummary = DiaryLengthSummary(),
    val memoryPixels: MemoryPixelSection = MemoryPixelSection(),
)

/** 由日记日期与长度数据一次性汇总出的概览数据（像素颜色分级的平均长度另行查询） */
private data class DiaryOverview(
    val continuousDays: ContinuousDays = ContinuousDays(),
    val diaryLength: DiaryLengthSummary = DiaryLengthSummary(),
    val memoryPixels: List<DiaryLengthUnionModel?> = emptyList(),
)

/**
 * 数据统计界面的 ViewModel。
 *
 * 组合日记、段落、角色和情绪标签的数据流，数据变化时重新计算界面状态。
 *
 * 为了缩短进入界面时的主线程阻塞时间，日记日期与长度只查询一次，
 * 连续天数、最大/平均长度与记忆像素都在后台由同一份查询结果计算得出。
 */
class StatisticsViewModel(context: Context) : ViewModel() {
    private val db = DiaryDb.getInstance(context)
    private val diaryService = DiaryService(context, db)
    private val emotionTagService = EmotionTagService(db)
    private val paragraphService = ParagraphService(context, db)
    private val roleService = RoleService(context)

    private val _errorMessage = MutableStateFlow<String?>(null)

    /**
     * 捕获数据流中的异常，把错误信息交给界面展示并回退到默认数据，
     * 避免某一路查询失败导致整个界面状态流终止。
     */
    private fun <T> Flow<T>.catchError(fallback: T): Flow<T> = catch { e ->
        _errorMessage.value = e.message ?: e.toString()
        emit(fallback)
    }

    /** 今天的日期，用于过滤未来的日记以及确定记忆像素的时间范围 */
    private val today: LocalDate = LocalDate.now()

    /** 记忆像素的起止日期（包含） */
    private val pixelStart: LocalDate = today.minusYears(1).plusDays(1)
    private val pixelEnd: LocalDate = today

    /**
     * 连续记日记天数、最大/平均日记长度与记忆像素数据。
     *
     * 只发起一次数据库查询，三项统计共享同一份日记日期与长度数据，
     * 避免在进入界面时并发执行多条重复扫描日记与段落表的查询。
     */
    private val diaryOverviewFlow: Flow<DiaryOverview> =
        diaryService.lengths()
            .map { diaryList ->
                val existedDates = diaryList
                    .asSequence()
                    .map { it.diaryDate }
                    .filter { !it.isAfter(today) }
                    .toList()
                val lengths = diaryList.map { it.diaryLength }

                DiaryOverview(
                    continuousDays = calculateContinuousDays(existedDates),
                    diaryLength = if (lengths.isEmpty()) {
                        DiaryLengthSummary(maxLength = 0, averageLength = 0)
                    } else {
                        DiaryLengthSummary(
                            maxLength = lengths.maxOf { it },
                            averageLength = lengths.sum() / lengths.size,
                        )
                    },
                    memoryPixels = buildMemoryPixels(pixelStart, pixelEnd, diaryList),
                )
            }
            .flowOn(Dispatchers.Default)
            .catchError(DiaryOverview())

    /** 记忆像素颜色分级所依据的近一年平均日记长度 */
    private val pixelAverageLengthFlow: Flow<Int> = run {
        val now: LocalDateTime = LocalDateTime.now()
        val lastYear: LocalDateTime = now.minusYears(1)
        diaryService.averageLength(lastYear, now)
            .flowOn(Dispatchers.IO)
            .catchError(0)
    }

    private val overviewFlow: Flow<OverviewStatistics> = combine(
        diaryOverviewFlow,
        pixelAverageLengthFlow,
    ) { diaryOverview, pixelAverageLength ->
        OverviewStatistics(
            continuousDays = diaryOverview.continuousDays,
            diaryLength = diaryOverview.diaryLength,
            memoryPixels = MemoryPixelSection(
                pixels = diaryOverview.memoryPixels,
                averageLength = pixelAverageLength,
            ),
        )
    }

    /** 角色统计数据，没有任何角色时为 null（隐藏卡片） */
    private val roleStatisticsFlow: Flow<RoleStatistics?> =
        roleService.allRoles()
            .map { roles -> buildRoleStatistics(roles) }
            .flowOn(Dispatchers.Default)
            .catchError(null)

    /** 情绪标签统计数据，没有任何已使用标签时为 null（隐藏卡片） */
    private val emotionStatisticsFlow: Flow<EmotionStatistics?> =
        combine(
            emotionTagService.usedTags(),
            emotionTagService.paragraphStatistics(),
        ) { usedTags, paragraphStatistics ->
            buildEmotionStatistics(usedTags, paragraphStatistics)
        }
            .flowOn(Dispatchers.Default)
            .catchError(null)

    /** 段落统计数据 */
    private val paragraphStatisticsFlow: Flow<ParagraphStatistics?> =
        paragraphService.statistics()
            .flowOn(Dispatchers.IO)
            .catchError(null)

    /** 数据统计界面状态 */
    val uiState: StateFlow<StatisticsUiState> = combine(
        overviewFlow,
        roleStatisticsFlow,
        emotionStatisticsFlow,
        paragraphStatisticsFlow,
        _errorMessage,
    ) { overview, roleStatistics, emotionStatistics, paragraphStatistics, errorMessage ->
        StatisticsUiState(
            currentContinuousDays = overview.continuousDays.current,
            maxContinuousDays = overview.continuousDays.max,
            maxDiaryLength = overview.diaryLength.maxLength,
            averageDiaryLength = overview.diaryLength.averageLength,
            memoryPixels = overview.memoryPixels.pixels,
            pixelAverageLength = overview.memoryPixels.averageLength,
            roleStatistics = roleStatistics,
            emotionStatistics = emotionStatistics,
            paragraphStatistics = paragraphStatistics,
            errorMessage = errorMessage,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = StatisticsUiState(),
    )

    /**
     * 消费并清除已展示过的错误信息。
     */
    fun consumeError() {
        _errorMessage.value = null
    }

    /**
     * 计算连续记日记天数和最大连续记日记天数。
     *
     * @param existedDateList 按日期升序排列的所有日记日期
     */
    private fun calculateContinuousDays(existedDateList: List<LocalDate>): ContinuousDays {
        var currentContinuous = 0
        var maxContinuous = 0

        for (i in 0 until existedDateList.size - 1) {
            val current = existedDateList[i]
            val next = existedDateList[i + 1]

            // 判断是否到了末尾，防止一直不写日记仍然有连续计数的情况
            if (i == existedDateList.size - 2) {
                val differenceToNow = ChronoUnit.DAYS.between(next, LocalDate.now())
                if (differenceToNow > 1) {
                    currentContinuous = 0
                    continue
                }
            }

            val difference = ChronoUnit.DAYS.between(current, next)
            if (difference == 1L) {
                currentContinuous = if (currentContinuous == 0) 2 else currentContinuous + 1
                maxContinuous = maxOf(maxContinuous, currentContinuous)
            } else if (difference > 1L) {
                currentContinuous = 0
            }
        }

        return ContinuousDays(current = currentContinuous, max = maxContinuous)
    }

    /**
     * 把数据库中的日记长度数据组装为按周排列的记忆像素数据。
     *
     * @param start 起始日期（包含）
     * @param end 截止日期（包含）
     * @param diaryLengthList 所有日记的长度数据（仅使用落入起止日期范围内的部分）
     * @return 可直接按每行 7 天切分为星期的像素数据列表
     */
    private fun buildMemoryPixels(
        start: LocalDate,
        end: LocalDate,
        diaryLengthList: List<DiaryLengthUnionModel>,
    ): List<DiaryLengthUnionModel?> {
        val dateMap = diaryLengthList.associate { it.diaryDate to it.diaryLength }
        val resultList = mutableListOf<DiaryLengthUnionModel?>()

        // 填充头部 null 占位项，使开始日期与星期对齐（例如：日期为周一时恰好对齐到每列的第一行）
        val nullCount = start.dayOfWeek.value - 1
        repeat(nullCount) {
            resultList.add(null)
        }

        // 逐日填充数据，没有写日记的日期长度记为 0
        val dateDiff = ChronoUnit.DAYS.between(start, end)
        for (i in 0..dateDiff) {
            val date = start.plusDays(i)
            resultList.add(DiaryLengthUnionModel(date, dateMap[date] ?: 0))
        }

        return resultList
    }

    /**
     * 组装角色统计数据。
     *
     * @param roles 所有角色（按关系由近到远排序）
     * @return 角色统计数据；没有任何角色时返回 null
     */
    private fun buildRoleStatistics(roles: List<RoleEntity>): RoleStatistics? {
        if (roles.isEmpty()) return null

        val relationships = RoleRelationship.entries

        // 常用角色：使用次数大于 0，按使用次数降序取前 5 个
        val commonRoles = roles
            .filter { it.useCount > 0 }
            .sortedByDescending { it.useCount }
            .take(5)
            .map { role -> RoleUsage(role.name, role.useCount, role.displayName) }

        // 各角色关系下的角色数量（保持角色列表中的关系顺序）
        val relationshipCounts = roles
            .groupBy { it.relationship }
            .map { [relationship, roleList] ->
                RelationshipCount(
                    relationship = relationships.getOrElse(relationship) { RoleRelationship.NORMAL },
                    count = roleList.size.toLong(),
                )
            }

        return RoleStatistics(
            commonRoles = commonRoles,
            relationshipCounts = relationshipCounts,
        )
    }

    /**
     * 组装情绪标签统计数据。
     *
     * @param usedTags 使用过的情绪标签及其使用次数（按使用次数降序）
     * @param paragraphStatistics 段落与情绪标签映射表的统计数据
     * @return 情绪标签统计数据；没有任何已使用标签时返回 null
     */
    private fun buildEmotionStatistics(
        usedTags: List<UsedEmotionTagUnionModel>,
        paragraphStatistics: ParagraphEmotionTagStatistics,
    ): EmotionStatistics? {
        if (usedTags.isEmpty()) return null

        // 常用情绪标签：按使用次数降序取前 5 个
        val commonTags = usedTags
            .sortedByDescending { it.useCount }
            .take(5)
            .map { model -> EmotionTagUsage(name = model.emotionTag.name, useCount = model.useCount) }

        // 按情绪类型汇总标签使用次数（保持标签列表中的出现顺序）
        val typeCounts = usedTags
            .groupBy { EmotionType.fromOrdinal(it.emotionTag.type) }
            .map { [type, modelList] ->
                EmotionTypeCount(
                    type = type,
                    count = modelList.sumOf { it.useCount },
                )
            }

        return EmotionStatistics(
            commonTags = commonTags,
            typeCounts = typeCounts,
            paragraphStatistics = paragraphStatistics,
        )
    }
}

/**
 * 获取数据统计界面的 [StatisticsViewModel]。
 */
@Composable
fun statisticsViewModel(): StatisticsViewModel {
    val context = LocalContext.current.applicationContext
    return viewModel(
        factory = viewModelFactory {
            initializer { StatisticsViewModel(context) }
        }
    )
}
