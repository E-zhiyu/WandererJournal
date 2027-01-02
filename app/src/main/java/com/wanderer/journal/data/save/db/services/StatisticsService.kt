package com.wanderer.journal.data.save.db.services

import com.wanderer.journal.auxiliary.classes.statistics.MemoryPixels
import com.wanderer.journal.auxiliary.classes.statistics.RelationshipCount
import com.wanderer.journal.auxiliary.classes.statistics.RoleStatistics
import com.wanderer.journal.auxiliary.classes.statistics.RoleUsage
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.data.save.db.DiaryDb
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.DiaryLengthUnionModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import java.time.LocalDate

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

/** 数据统计页的查询与汇总。 */
internal class StatisticsService(private val db: DiaryDb) {
    fun history(today: LocalDate, includePrivate: Boolean): Flow<JournalHistory> =
        db.statisticsDao().observeRows(today, includePrivate)
            .map { JournalHistory(it, today) }
            .flowOn(Dispatchers.Default)

    suspend fun hasEntry(date: LocalDate, includePrivate: Boolean) =
        db.statisticsDao().hasEntry(date, includePrivate)

    fun roleStatistics(): Flow<RoleStatistics?> =
        db.roleDao().getAllRoleFlow()
            .map(::buildRoleStatistics)
            .flowOn(Dispatchers.Default)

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

}
