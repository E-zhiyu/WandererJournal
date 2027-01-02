package com.wanderer.journal.data.save.db.services

import com.wanderer.journal.auxiliary.classes.statistics.MemoryPixels
import com.wanderer.journal.auxiliary.enums.types.EmotionType
import com.wanderer.journal.data.save.db.daos.StatisticsRow
import com.wanderer.journal.data.save.db.entities.composite.DiaryLengthUnionModel
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.roundToInt

internal data class Tag(val id: Long, val name: String, val type: EmotionType, val degree: Int)
internal data class TagTotal(val name: String, val count: Int, val mean: Double)
internal data class TagPair(val first: String, val second: String, val count: Int)

internal class ParagraphCount(rows: List<StatisticsRow>) {
    val length = rows.first().length
    val hour = rows.first().time?.hour
    val attachments = rows.first().attachments
    val located = rows.first().located
    val tags = rows.mapNotNull { row ->
        val id = row.emotionId ?: return@mapNotNull null
        Tag(id, row.name.orEmpty(), EmotionType.fromOrdinal(row.type ?: 1), row.degree ?: 0)
    }

    // 半夜、凌晨、上午、中午、下午、晚上、未知，与段落统计的时段定义一致。
    val slot = when (hour) {
        null -> 6
        23, 0 -> 0
        in 1..4 -> 1
        in 5..10 -> 2
        in 11..13 -> 3
        in 14..17 -> 4
        else -> 5
    }
}

private fun List<Tag>.totals() = groupBy { it.id }.values.map { uses ->
    TagTotal(uses.first().name, uses.size, uses.sumOf { it.degree }.toDouble() / uses.size)
}.sortedWith(compareByDescending<TagTotal> { it.count }.thenBy { it.name })

private fun List<Tag>.typeCounts() = EmotionType.entries.map { type -> count { it.type == type } }

internal class JournalDay(val date: LocalDate, val parts: List<ParagraphCount>) {
    val length = parts.sumOf { it.length }
    val attachments = parts.sumOf { it.attachments }
    val locations = parts.count { it.located }
    private val tags = parts.flatMap { it.tags }
    val types = tags.typeCounts()
    val labels = tags.totals()
    // 0..2 对应 EmotionType，3 为并列，4 为未标记。
    val mood = when {
        tags.isEmpty() -> 4
        else -> types.indices.singleOrNull { types[it] == types.max() } ?: 3
    }
}

internal data class Streak(val start: LocalDate, val end: LocalDate) {
    val length = ChronoUnit.DAYS.between(start, end).toInt() + 1
}

internal enum class MilestoneKind { ENTRIES, CHARACTERS, STREAK }
internal data class Milestone(val kind: MilestoneKind, val threshold: Int)

internal enum class Metric { ENTRIES, CHARACTERS, AVERAGE, PARAGRAPHS, RATE }

internal class Period(val days: List<JournalDay>, val eligible: Int) {
    val characters = days.sumOf { it.length.toLong() }
    val paragraphs = days.sumOf { it.parts.size }
    val attachments = days.sumOf { it.attachments }
    val average = if (days.isEmpty()) null else characters.toDouble() / days.size
    val meanParts = if (days.isEmpty()) null else paragraphs.toDouble() / days.size
    val rate = if (eligible == 0) null else days.size * 100.0 / eligible

    fun value(metric: Metric): Double? = when (metric) {
        Metric.ENTRIES -> days.size.toDouble()
        Metric.CHARACTERS -> characters.toDouble()
        Metric.AVERAGE -> average
        Metric.PARAGRAPHS -> paragraphs.toDouble()
        Metric.RATE -> rate
    }
}

/** 一次 Room 发射建立一个快照。只在记录或权限变化时重建历史统计。 */
internal class JournalHistory(rows: List<StatisticsRow>, val today: LocalDate) {
    val days = rows.groupBy { it.date }.mapNotNull { [date, values] ->
        if (date > today) return@mapNotNull null
        val parts = values.groupBy { it.paragraphId }.values.map(::ParagraphCount)
        JournalDay(date, parts).takeIf { it.length > 0 }
    }.sortedBy { it.date }
    private val byYear = days.groupBy { it.date.year }
    val first = days.firstOrNull()?.date
    val total = Period(days, first?.let { ChronoUnit.DAYS.between(it, today).toInt() + 1 } ?: 0)
    private val calendar = MemoryPixelCalendar(days.map { DiaryLengthUnionModel(it.date, it.length) }, today)
    val milestones: Map<LocalDate, List<Milestone>>
    val longest: List<Streak>
    val current: Int
    val records: List<List<JournalDay>>

    init {
        val events = sortedMapOf<LocalDate, MutableList<Milestone>>(reverseOrder())
        val runs = mutableListOf<Streak>()
        var characters = 0L
        var best = 0
        days.forEachIndexed { index, day ->
            val previous = runs.lastOrNull()
            val run = if (previous != null && previous.end.plusDays(1) == day.date) {
                runs.removeAt(runs.lastIndex)
                Streak(previous.start, day.date)
            } else Streak(day.date, day.date)
            runs.add(run)
            fun record(kind: MilestoneKind, value: Int) {
                events.getOrPut(day.date) { mutableListOf() }.add(Milestone(kind, value))
            }
            when (index + 1) {
                1, 100, 365, 500, 1000 -> record(MilestoneKind.ENTRIES, index + 1)
            }
            for (limit in characterGoals) {
                if (characters < limit && characters + day.length >= limit) record(MilestoneKind.CHARACTERS, limit)
            }
            characters += day.length
            if (run.length > best) {
                best = run.length
                when (best) {
                    7, 30, 100, 365 -> record(MilestoneKind.STREAK, best)
                }
            }
        }
        milestones = events
        current = runs.lastOrNull()?.takeIf { it.end >= today.minusDays(1) }?.length ?: 0
        longest = runs.asReversed().filter { it.length == best }
        fun leaders(value: (JournalDay) -> Int): List<JournalDay> {
            val max = days.maxOfOrNull(value) ?: 0
            return if (max == 0) emptyList() else days.asReversed().filter { value(it) == max }
        }
        records = listOf(
            leaders { it.length }, leaders { it.parts.size },
            leaders { it.attachments }, leaders { it.labels.size },
        )
    }

    fun yearDays(year: Int) = byYear[year].orEmpty()
    fun select(year: Int?) = YearStatistics(this, calendar.select(year))

    private companion object {
        val characterGoals = intArrayOf(10_000, 100_000, 200_000, 500_000, 1_000_000)
    }
}

internal class YearStatistics(
    val history: JournalHistory,
    val pixels: MemoryPixels,
) {
    val year = pixels.selectedYear
    val end: LocalDate = minOf(history.today, LocalDate.of(year, 12, 31))
    private val first = history.first ?: history.today.plusDays(1)
    val start: LocalDate = maxOf(first, LocalDate.of(year, 1, 1))
    val previousEnd: LocalDate = end.minusYears(1)
    val previousStart: LocalDate = maxOf(first, LocalDate.of(year - 1, 1, 1))
    val days = history.yearDays(year)
    val byDate = days.associateBy { it.date }
    val period = Period(days, countDays(start, end))
    val previous = Period(
        history.yearDays(year - 1).filter { it.date <= previousEnd },
        countDays(previousStart, previousEnd),
    )
    val months = (1..12).map { month ->
        val beginning = LocalDate.of(year, month, 1)
        val last = beginning.withDayOfMonth(beginning.lengthOfMonth())
        Period(days.filter { it.date.monthValue == month }, countDays(maxOf(first, beginning), minOf(last, end)))
    }
    val parts = days.flatMap { it.parts }
    val hours = parts.groupingBy { it.hour }.eachCount()
    val slots = parts.groupingBy { it.slot }.eachCount()
    val favoriteSlot = (0..5).filter { it in slots }.maxByOrNull { slots.getValue(it) }
    val topTag = parts.flatMap { it.tags }.totals().firstOrNull()

    private fun countDays(from: LocalDate, until: LocalDate) =
        (ChronoUnit.DAYS.between(from, until) + 1).coerceAtLeast(0).toInt()

    // 按需在后台构建，翻页或切换指标无需重新查询数据库。
    val habits by lazy { Habits(this) }
    val emotions by lazy { Emotions(this) }
}

internal class Habits(private val year: YearStatistics) {
    private val eligible = List(year.period.eligible) { year.start.plusDays(it.toLong()).dayOfWeek.value }
    private fun group(week: IntRange) = Period(
        year.days.filter { it.date.dayOfWeek.value in week }, eligible.count { it in week }
    )
    val weekdays = (1..7).map { group(it..it) }
    val workdays = group(1..5)
    val weekend = group(6..7)
    val bins = listOf(1..100, 101..300, 301..600, 601..1000, 1001..Int.MAX_VALUE).map { range ->
        val days = year.days.filter { it.length in range }
        Period(days, year.days.size)
    }
    val median = year.days.map { it.length }.sorted().let { lengths ->
        if (lengths.isEmpty()) null else
            (lengths[(lengths.size - 1) / 2].toDouble() + lengths[lengths.size / 2]) / 2
    }
    val min = year.parts.minOfOrNull { it.length } ?: 0
    val max = year.parts.maxOfOrNull { it.length } ?: 0
    val average = if (year.parts.isEmpty()) 0 else
        (year.period.characters.toDouble() / year.parts.size).roundToInt()
}

internal class Emotions(year: YearStatistics) {
    private val marked = year.parts.filter { it.tags.isNotEmpty() }
    private val tags = marked.flatMap { it.tags }
    val count = tags.size
    val totals = tags.totals()
    val types = tags.typeCounts()
    val monthly = year.months.map { month ->
        month.days.flatMap { it.parts }.flatMap { it.tags }.typeCounts()
    }
    val degrees = tags.groupingBy { it.degree }.eachCount()
    private val byTime = marked.groupBy { it.slot }
    val time = byTime.mapValues { it.value.flatMap { part -> part.tags }.totals().first() }
    val busiestSlot = byTime.filterKeys { it != 6 }.mapValues { it.value.sumOf { part -> part.tags.size } }
        .maxByOrNull { it.value }
    val markedCount = marked.size
    val maxTags = marked.maxOfOrNull { it.tags.size } ?: 0
    private val sums = marked.map { it.tags.sumOf { tag -> tag.degree } }
    val maxDegree = sums.maxOrNull() ?: 0
    val meanDegree = if (sums.isEmpty()) 0.0 else sums.average()
    val aboveMean = sums.count { it > meanDegree }

    val pairs: List<TagPair> = run {
        val names = tags.associate { it.id to it.name }
        val counts = mutableMapOf<Pair<Long, Long>, Int>()
        for (part in marked) {
            val ids = part.tags.map { it.id }.sorted()
            for (i in ids.indices) for (j in i + 1 until ids.size) {
                val key = ids[i] to ids[j]
                counts[key] = (counts[key] ?: 0) + 1
            }
        }
        counts.map { [pair, uses] -> TagPair(names.getValue(pair.first), names.getValue(pair.second), uses) }
            .sortedWith(compareByDescending<TagPair> { it.count }.thenBy { it.first }.thenBy { it.second })
            .take(10)
    }
}
