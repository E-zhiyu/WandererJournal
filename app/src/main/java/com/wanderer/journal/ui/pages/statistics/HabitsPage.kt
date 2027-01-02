package com.wanderer.journal.ui.pages.statistics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.services.Metric
import com.wanderer.journal.data.save.db.services.Period
import com.wanderer.journal.data.save.db.services.YearStatistics
import java.time.DayOfWeek
import java.time.format.TextStyle

internal fun LazyListScope.habitCards(report: YearStatistics) {
    if (report.history.first == null) {
        item { StatCard(stringResource(R.string.jstat_habits)) { Text(stringResource(R.string.jstat_no_year)) } }
        return
    }
    item("rate") { Rate(report) }
    if (report.days.isEmpty()) {
        item { Caption(stringResource(R.string.jstat_no_year)) }
        return
    }
    item("week") { Week(report) }
    item("hours") { Hours(report) }
    item("bins") { Distribution(report) }
    item("parts") {
        StatCard(stringResource(R.string.stats_paragraph_title)) {
            Fact(stringResource(R.string.jstat_paragraph_count), parts(report.parts.size))
            Fact(stringResource(R.string.jstat_daily_parts), number(report.period.meanParts!!, 1))
            HorizontalDivider()
            Fact(stringResource(R.string.jstat_short), chars(report.habits.min))
            Fact(stringResource(R.string.jstat_mean), chars(report.habits.average))
            Fact(stringResource(R.string.jstat_long), chars(report.habits.max))
        }
    }
}

@Composable
private fun Rate(report: YearStatistics) {
    val period = report.period
    val end = report.end
    val title = when {
        end == report.history.today -> stringResource(R.string.jstat_so_far, end.label())
        report.start.dayOfYear > 1 -> stringResource(R.string.jstat_since_first)
        else -> stringResource(R.string.jstat_full_rate)
    }
    StatCard(title, emphasized = true) {
        val reveal by chartProgress(320)
        val progress by animateFloatAsState(
            (period.rate ?: 0.0).toFloat() / 100,
            tween(240),
            label = "Rate"
        )
        val large = LocalDensity.current.fontScale > 1.3f
        val ink = LocalContentColor.current
        FlowRow(
            Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(Modifier.size(if (large) 132.dp else 96.dp), contentAlignment = Alignment.Center) {
                Canvas(Modifier
                    .fillMaxSize()
                    .padding(5.dp)) {
                    val stroke = Stroke(8.dp.toPx(), cap = StrokeCap.Round)
                    drawCircle(ink.copy(alpha = .12f), style = stroke)
                    if (progress > 0) drawArc(
                        ink,
                        -90f,
                        360 * progress * reveal,
                        false,
                        style = stroke
                    )
                }
                Text(percent(period.rate), style = MaterialTheme.typography.labelLarge)
            }
            Column(
                if (large) Modifier.fillMaxWidth() else Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(eligible(period), style = MaterialTheme.typography.titleLarge)
                Caption(span(report.start, end))
                if (report.previous.days.isNotEmpty()) {
                    Caption(
                        difference(
                            Metric.ENTRIES,
                            period.days.size.toDouble(),
                            report.previous.days.size.toDouble()
                        )
                    )
                }
            }
        }
    }
}

@Composable
private fun Week(report: YearStatistics) {
    val title = stringResource(R.string.jstat_weekday)
    val habits = report.habits
    val locale = LocalConfiguration.current.locales[0]
    val short = DayOfWeek.entries.map { it.getDisplayName(TextStyle.NARROW, locale) }
    val full = DayOfWeek.entries.map { it.getDisplayName(TextStyle.FULL, locale) }
    var mode by rememberSaveable { mutableIntStateOf(0) }
    var picked by rememberSaveable(report.year, mode) { mutableIntStateOf(-1) }
    fun value(period: Period) = when (mode) {
        0 -> period.rate
        1 -> period.average
        else -> period.meanParts
    }

    @Composable
    fun display(period: Period): String {
        val n = value(period) ?: return "—"
        return when (mode) {
            0 -> percent(n)
            1 -> chars(n)
            else -> stringResource(R.string.jstat_parts, number(n, 1))
        }
    }

    val values = habits.weekdays.map(::value)
    val selected = if (picked >= 0) picked else values.indices.maxBy { values[it] ?: -1.0 }
    val details = habits.weekdays.map { display(it) + " · " + eligible(it) }
    StatCard(title) {
        Choices(
            listOf(R.string.jstat_rate, R.string.jstat_average, R.string.jstat_mean_parts),
            mode
        ) { mode = it }
        Columns(
            short, values, if (mode == 0) 100.0 else scaleLimit(values), selected, { picked = it },
            asPercent = mode == 0
        )
        Fact(full[selected], details[selected])
        if (value(habits.workdays) != null && value(habits.weekend) != null) {
            HorizontalDivider()
            Fact(stringResource(R.string.jstat_working), display(habits.workdays))
            Fact(stringResource(R.string.jstat_weekend), display(habits.weekend))
        }
        ChartDetails(title, full, details, selected) { picked = it }
    }
}

@Composable
internal fun timeLabel(i: Int): String {
    val times = listOf(
        "23:00–01:00", "01:00–05:00", "05:00–11:00", "11:00–14:00",
        "14:00–18:00", "18:00–23:00"
    )
    return if (i == 6) slotName(i) else slotName(i) + " · " + times[i]
}

@Composable
private fun Hours(report: YearStatistics) {
    val title = stringResource(R.string.jstat_hourly)
    val counts = (0..23).map { report.hours[it] ?: 0 }
    val peak = counts.indices.maxBy { counts[it] }
    val labels = counts.indices.map { stringResource(R.string.jstat_hour, number(it)) }
    var selected by rememberSaveable(report.year, peak) { mutableIntStateOf(peak) }
    StatCard(title) {
        if (counts[peak] > 0) {
            val data = counts.map { it.toDouble() }
            Columns(
                counts.indices.map { number(it) },
                data,
                scaleLimit(data),
                selected,
                { selected = it })
            Fact(labels[selected], parts(counts[selected]))
        }
        Expandable(stringResource(R.string.jstat_slots)) {
            (0..5).forEach { Fact(timeLabel(it), parts(report.slots[it] ?: 0)) }
            Fact(stringResource(R.string.jstat_unknown), parts(report.hours[null] ?: 0))
        }
    }
}

@Composable
private fun Distribution(report: YearStatistics) {
    val habits = report.habits
    val bins = habits.bins
    val labels = listOf(1..100, 101..300, 301..600, 601..1000).map {
        stringResource(R.string.jstat_bin, number(it.first), number(it.last))
    } + stringResource(R.string.jstat_bin_over, number(1001))
    // 横轴只保留数字区间，避免窄屏上单位与数字被拆行。
    val axis = listOf(1..100, 101..300, 301..600, 601..1000).map {
        stringResource(R.string.jstat_bin_axis, number(it.first), number(it.last))
    } + stringResource(R.string.jstat_bin_axis_over, number(1001))
    var selected by rememberSaveable(report.year) { mutableIntStateOf(bins.indices.maxBy { bins[it].days.size }) }
    StatCard(stringResource(R.string.jstat_distribution)) {
        Caption(stringResource(R.string.jstat_median, chars(habits.median!!)))
        val data = bins.map { it.days.size.toDouble() }
        Columns(
            axis, data, scaleLimit(data), selected, { selected = it },
            labelStyle = MaterialTheme.typography.labelSmall.copy(fontSize = 10.sp)
        )
        val current = bins[selected]
        Fact(
            labels[selected],
            stringResource(R.string.jstat_entries, number(current.days.size)) + " · " + percent(current.rate)
        )
    }
}
