package com.wanderer.journal.data.save.db.services

import com.wanderer.journal.auxiliary.classes.statistics.EmotionStatistics
import com.wanderer.journal.auxiliary.classes.statistics.EmotionTagUsage
import com.wanderer.journal.auxiliary.classes.statistics.EmotionTypeCount
import com.wanderer.journal.auxiliary.classes.statistics.MemoryPixels
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphEmotionTagStatistics
import com.wanderer.journal.auxiliary.classes.statistics.ParagraphStatistics
import com.wanderer.journal.auxiliary.classes.statistics.RelationshipCount
import com.wanderer.journal.auxiliary.classes.statistics.RoleStatistics
import com.wanderer.journal.auxiliary.classes.statistics.RoleUsage
import com.wanderer.journal.auxiliary.enums.types.EmotionType
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.DiaryLengthUnionModel
import com.wanderer.journal.data.save.db.entities.composite.UsedEmotionTagUnionModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDate
import java.time.temporal.ChronoUnit

internal data class DiaryOverview(
    val currentContinuousDays: Int = 0,
    val maxContinuousDays: Int = 0,
    val maxLength: Int? = null,
    val averageLength: Int? = null,
    val calendar: MemoryPixelCalendar? = null,
)

/** 日记更新时按年分组，切换年份时只需填充所选年份的日历。 */
internal class MemoryPixelCalendar(diaries: List<DiaryLengthUnionModel>, private val today: LocalDate) {
    private val byYear = diaries.asSequence()
        .filter { it.diaryLength > 0 && !it.diaryDate.isAfter(today) }
        .groupBy { it.diaryDate.year }
    private val years = (byYear.keys + today.year).sortedDescending()

    fun select(requestedYear: Int?): MemoryPixels {
        val year = requestedYear?.takeIf { it in years } ?: byYear.keys.maxOrNull() ?: today.year
        val entries = byYear[year].orEmpty().associateBy { it.diaryDate }
        val totalLength = entries.values.sumOf { it.diaryLength.toLong() }
        val start = LocalDate.of(year, 1, 1)
        val offset = start.dayOfWeek.value - 1
        val days = buildList {
            repeat(offset) { add(null) }
            repeat(start.lengthOfYear()) { index ->
                val date = start.plusDays(index.toLong())
                add(entries[date] ?: DiaryLengthUnionModel(date, 0))
            }
        }
        // 初次展示时让最近一篇日记可见，空白的今年则定位到今天。
        val focus = entries.keys.maxOrNull() ?: today
        return MemoryPixels(
            years = years,
            selectedYear = year,
            days = days,
            averageLength = if (entries.isEmpty()) 0 else (totalLength / entries.size).toInt(),
            focusWeek = (offset + focus.dayOfYear - 1) / 7,
            today = today,
        )
    }
}

private data class ContinuousDays(val current: Int, val max: Int)

/** 数据统计页的查询与汇总。 */
internal class StatisticsService(private val db: DiaryDb) {
    /** 连续天数、长度与记忆像素共享一次日记查询。 */
    fun diaryOverview(today: LocalDate): Flow<DiaryOverview> =
        db.diaryDao().getAllDiaryLengthFlow()
            .map { diaryList ->
                val dates = diaryList.map { it.diaryDate }.filter { !it.isAfter(today) }
                val days = calculateContinuousDays(dates)
                val lengths = diaryList.map { it.diaryLength }
                DiaryOverview(
                    currentContinuousDays = days.current,
                    maxContinuousDays = days.max,
                    maxLength = lengths.maxOrNull() ?: 0,
                    averageLength = if (lengths.isEmpty()) 0 else lengths.sum() / lengths.size,
                    calendar = MemoryPixelCalendar(diaryList, today),
                )
            }
            .flowOn(Dispatchers.Default)

    fun roleStatistics(): Flow<RoleStatistics?> =
        db.roleDao().getAllRoleFlow()
            .map(::buildRoleStatistics)
            .flowOn(Dispatchers.Default)

    fun emotionStatistics(): Flow<EmotionStatistics?> = combine(
        db.emotionTagDao().getUsedEmotionTagFlow(),
        db.emotionTagDao().getParagraphEmotionTagStatisticsFlow(),
        ::buildEmotionStatistics,
    ).flowOn(Dispatchers.Default)

    fun paragraphStatistics(): Flow<ParagraphStatistics> =
        db.paragraphDao().getParagraphStatisticsFlow()
            .flowOn(Dispatchers.IO)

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
