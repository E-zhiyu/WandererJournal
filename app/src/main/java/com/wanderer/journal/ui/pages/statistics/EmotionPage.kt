package com.wanderer.journal.ui.pages.statistics

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.types.EmotionType
import com.wanderer.journal.data.save.db.services.Emotions
import com.wanderer.journal.data.save.db.services.TagPair
import com.wanderer.journal.data.save.db.services.YearStatistics

internal fun LazyListScope.emotionCards(report: YearStatistics) {
    val data = report.emotions
    if (data.count == 0) {
        item { StatCard(stringResource(R.string.jstat_emotions)) { Text(stringResource(R.string.jstat_empty_mood)) } }
        return
    }
    item("monthly_mood") { MonthlyMood(report) }
    item("ranking") { Ranking(data) }
    item("pairs") {
        StatCard(stringResource(R.string.jstat_pairs)) {
            Caption(stringResource(R.string.jstat_together_tags))
            @Composable
            fun pairRow(pair: TagPair) {
                Fact(pair.first + " + " + pair.second, uses(pair.count))
            }
            if (data.pairs.isEmpty()) Caption(stringResource(R.string.jstat_no_pairs))
            data.pairs.take(3).forEach { pairRow(it) }
            if (data.pairs.size > 3) Expandable(stringResource(R.string.jstat_expand_all)) {
                data.pairs.drop(3).forEach { pairRow(it) }
            }
        }
    }
    item("levels") {
        StatCard(stringResource(R.string.jstat_strength)) {
            Caption(stringResource(R.string.jstat_mood_count, number(data.count)))
            Expandable(stringResource(R.string.jstat_levels)) {
                for (level in 1..5) {
                    val n = data.degrees[level] ?: 0
                    RankBar(
                        stringResource(R.string.jstat_level, number(level)),
                        uses(n) + " · " + percent(n * 100.0 / data.count),
                        n.toFloat() / data.count
                    )
                }
            }
            HorizontalDivider()
            data.busiestSlot?.let { Fact(slotName(it.key), uses(it.value)) }
            Expandable(stringResource(R.string.jstat_mood_time)) {
                for (slot in 0..6) {
                    val top = data.time[slot]
                    Fact(
                        timeLabel(slot),
                        if (top != null) top.name + " · " + uses(top.count) else "—"
                    )
                }
            }
        }
    }
    item("detail") {
        StatCard(stringResource(R.string.jstat_mood_details)) {
            Fact(
                stringResource(
                    R.string.jstat_coverage,
                    number(data.markedCount),
                    number(report.parts.size)
                ),
                percent(data.markedCount * 100.0 / report.parts.size)
            )
            Expandable {
                Caption(stringResource(R.string.jstat_tagged_only))
                Fact(
                    stringResource(R.string.jstat_mean_tags),
                    number(data.count.toDouble() / data.markedCount, 1)
                )
                Fact(stringResource(R.string.jstat_max_tags), number(data.maxTags))
                Fact(stringResource(R.string.jstat_mean_sum), number(data.meanDegree, 1))
                Fact(stringResource(R.string.jstat_max_sum), number(data.maxDegree))
                Fact(stringResource(R.string.jstat_above), parts(data.aboveMean))
            }
        }
    }
}

@Composable
internal fun MoodLegend(palette: List<Color>, extra: Boolean = false) {
    val names = EmotionType.entries.map { stringResource(it.titleRes) } +
            if (extra) listOf(
                stringResource(R.string.jstat_mixed),
                stringResource(R.string.jstat_untagged)
            ) else emptyList()
    FlowRow(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        names.forEachIndexed { i, name ->
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                Text(listOf("●", "◆", "▲", "■", "○")[i], color = palette[i])
                Caption(name)
            }
        }
    }
}

@Composable
internal fun moodDetails(counts: List<Int>): String {
    val total = counts.sum()
    if (total == 0) return stringResource(R.string.jstat_untagged)
    return EmotionType.entries.map { type ->
        val n = counts[type.ordinal]
        stringResource(type.titleRes) + " " + number(n) + " (" + percent(n * 100.0 / total) + ")"
    }.joinToString(" · ")
}

@Composable
private fun MonthlyMood(report: YearStatistics) {
    val monthly = report.emotions.monthly
    var index by rememberSaveable(report.year) { mutableIntStateOf(monthly.indexOfLast { it.sum() > 0 }) }
    val title = stringResource(R.string.jstat_mood_months)
    val names = (1..12).map { monthName(it) }
    val details = monthly.mapIndexed { i, counts ->
        if (i >= report.end.monthValue) stringResource(R.string.jstat_future) else moodDetails(
            counts
        )
    }
    val current = report.months[index]
    StatCard(title) {
        MoodLegend(moodColors())
        Columns(
            (1..12).map { number(it) }, monthly.map { if (it.sum() == 0) null else 100.0 },
            100.0, index, { index = it }, monthly, enabled = { it < report.end.monthValue })
        Fact(names[index], stringResource(R.string.jstat_mood_count, number(monthly[index].sum())))
        Crossfade(details[index], animationSpec = tween(140), label = "Mood month") { Text(it) }
        Caption(
            stringResource(
                R.string.jstat_coverage,
                number(current.days.sumOf { day -> day.parts.count { it.tags.isNotEmpty() } }),
                number(current.paragraphs)
            )
        )
        ChartDetails(title, names, details, index, { it < report.end.monthValue }) { index = it }
    }
}

@Composable
private fun Ranking(data: Emotions) {
    val title = stringResource(R.string.jstat_common_mood)
    val actions = LocalStats.current
    StatCard(title) {
        Caption(stringResource(R.string.jstat_mood_count, number(data.count)))
        data.totals.take(5).forEach { tag ->
            RankBar(
                tag.name,
                uses(tag.count) + " · " + stringResource(
                    R.string.jstat_avg_degree,
                    number(tag.mean, 1)
                ),
                tag.count.toFloat() / data.totals.first().count
            )
        }
        HorizontalDivider()
        Text(moodDetails(data.types), style = MaterialTheme.typography.bodyMedium)
        if (data.totals.size > 5) {
            TextButton(onClick = {
                actions.open(StatSheet(title, data.totals.size) { i ->
                    val tag = data.totals[i]
                    StatLink(
                        tag.name,
                        uses(tag.count) + " · " + stringResource(
                            R.string.jstat_avg_degree,
                            number(tag.mean, 1)
                        ),
                        onClick = null
                    )
                })
            }) { Text(stringResource(R.string.jstat_expand_all)) }
        }
    }
}
