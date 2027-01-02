package com.wanderer.journal.ui.pages.statistics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.data.save.db.services.JournalDay
import com.wanderer.journal.data.save.db.services.JournalHistory
import com.wanderer.journal.data.save.db.services.Metric
import com.wanderer.journal.data.save.db.services.Period
import com.wanderer.journal.data.save.db.services.Streak
import com.wanderer.journal.data.save.db.services.YearStatistics
import kotlin.math.abs
import kotlin.math.roundToLong

internal fun overviewYearIndex(report: YearStatistics) = if (report.history.first == null) 1 else 2

internal fun LazyListScope.overviewHeader(report: YearStatistics) {
    item("creation") { Creation(report.history) }
    if (report.history.first != null) item("totals") { Totals(report.history) }
}

internal fun LazyListScope.overviewCards(report: YearStatistics, list: LazyListState) {
    item("pixels") { MemoryCard(report, list) }
    if (report.history.first == null) return
    item("trend") { MonthlyTrend(report) }
    item("comparison") { Comparison(report) }
    item("records") { Records(report.history) }
}

@Composable
private fun Creation(history: JournalHistory) {
    val totals = history.total
    val first = history.first
    StatCard(
        stringResource(R.string.jstat_creation),
        stringResource(R.string.jstat_as_of),
        emphasized = true
    ) {
        if (first == null) {
            Text(stringResource(R.string.jstat_start_writing))
            return@StatCard
        }
        val message = if (first == history.today) {
            stringResource(
                R.string.jstat_first_today,
                chars(totals.characters),
                parts(totals.paragraphs)
            )
        } else {
            stringResource(R.string.jstat_together, first.label(), number(totals.eligible)) + "\n" +
                    stringResource(
                        R.string.jstat_written,
                        number(history.days.size),
                        number(totals.characters),
                        number(totals.paragraphs)
                    )
        }
        Text(buildAnnotatedString {
            append(message)
            for (match in Regex("""\p{Nd}+(?:[,，.]\p{Nd}+)*""").findAll(message)) {
                addStyle(
                    SpanStyle(fontWeight = FontWeight.SemiBold),
                    match.range.first,
                    match.range.last + 1
                )
            }
        }, style = MaterialTheme.typography.bodyLarge)
        Expandable {
            Fact(stringResource(R.string.jstat_attachments), media(totals.attachments))
            Fact(stringResource(R.string.jstat_daily_parts), number(totals.meanParts ?: 0, 1))
        }
    }
}

@Composable
private fun Totals(history: JournalHistory) {
    val entries = listOf(
        stringResource(R.string.stats_diary_continuous_count) to days(history.current),
        stringResource(R.string.jstat_streak) to days(history.longest.first().length),
        stringResource(R.string.stats_max_character_count) to chars(
            history.records.first().first().length
        ),
        stringResource(R.string.stats_average_character_count) to chars(history.total.average!!.roundToLong()),
    )
    BoxWithConstraints {
        val single = LocalDensity.current.fontScale > 1.35f || maxWidth < 300.dp
        Column(verticalArrangement = Arrangement.spacedBy(Interval.AdjacentPadding)) {
            entries.chunked(if (single) 1 else 2).forEachIndexed { i, row ->
                Row(
                    Modifier.height(IntrinsicSize.Min),
                    horizontalArrangement = Arrangement.spacedBy(Interval.AdjacentPadding)
                ) {
                    row.forEachIndexed { j, entry ->
                        fun corner(top: Boolean, left: Boolean) =
                            if (top && left) Radius.Large else Radius.Small

                        val last = i == (if (single) 3 else 1)
                        val shape = RoundedCornerShape(
                            corner(i == 0, j == 0), corner(i == 0, single || j == 1),
                            corner(last, single || j == 1), corner(last, j == 0),
                        )
                        Card(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxHeight()
                                .semantics(mergeDescendants = true) {},
                            shape = shape,
                        ) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(
                                    4.dp,
                                    Alignment.CenterVertically
                                ),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = entry.second,
                                    style = MaterialTheme.typography.titleLarge,
                                )
                                Caption(entry.first)
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
internal fun eligible(period: Period) =
    stringResource(R.string.jstat_eligible, number(period.days.size), number(period.eligible))

@Composable
private fun MonthlyTrend(report: YearStatistics) {
    val actions = LocalStats.current
    var metricIndex by rememberSaveable { mutableIntStateOf(0) }
    var chosen by rememberSaveable(report.year) { mutableIntStateOf(-1) }
    val metric = Metric.entries[metricIndex]
    val months = report.months
    val values = months.mapIndexed { i, month ->
        if (i >= report.end.monthValue) null else month.value(metric)
    }
    val peak = values.filterNotNull().maxOrNull() ?: 0.0
    val leaders = values.indices.filter { values[it] == peak }
    val best = leaders.lastOrNull() ?: 0
    val selected = chosen.takeIf { it in 0 until report.end.monthValue } ?: best
    val current = months[selected]
    val title = stringResource(R.string.jstat_trend)
    val monthLabels = (1..12).map { monthName(it) }
    val details = values.indices.map { i ->
        when {
            i >= report.end.monthValue -> stringResource(R.string.jstat_future)
            values[i] == null -> stringResource(R.string.jstat_no_base)
            else -> metric.display(values[i])
        }
    }
    StatCard(title) {
        Choices(Metric.entries.map { it.labelId }, metricIndex) { metricIndex = it }
        if (report.days.isEmpty()) {
            Text(stringResource(R.string.jstat_no_year))
            return@StatCard
        }
        Fact(monthLabels[selected], details[selected])
        AnimatedContent(metric, transitionSpec = {
            fadeIn(tween(220, 90)) togetherWith fadeOut(tween(90))
        }, label = "Month metric") { mode ->
            val data =
                months.mapIndexed { i, month -> if (i < report.end.monthValue) month.value(mode) else null }
            val limit = when (mode) {
                Metric.RATE -> 100.0
                Metric.ENTRIES -> 31.0
                else -> scaleLimit(data)
            }
            Columns(
                (1..12).map { number(it) }, data, limit, selected, { chosen = it },
                asPercent = mode == Metric.RATE, enabled = { it < report.end.monthValue })
        }
        val label = monthLabels[best]
        val month = months[best]
        val summary = when {
            months.count { it.days.isNotEmpty() } == 1 -> stringResource(
                R.string.jstat_one_month,
                label
            )

            leaders.size > 1 -> stringResource(R.string.jstat_tied_months, number(leaders.size))
            metric == Metric.ENTRIES -> stringResource(
                R.string.jstat_peak_days,
                label,
                days(month.days.size),
                chars(month.characters)
            )

            metric == Metric.RATE -> stringResource(
                R.string.jstat_peak_rate,
                label,
                eligible(month),
                percent(month.rate)
            )

            metric == Metric.AVERAGE -> stringResource(
                R.string.jstat_peak_average,
                label,
                stringResource(R.string.jstat_entries, number(month.days.size)),
                metric.display(peak)
            )

            else -> stringResource(
                R.string.jstat_peak,
                label,
                stringResource(metric.labelId),
                metric.display(peak)
            )
        }
        Crossfade(summary, animationSpec = tween(140), label = "Peak") { Caption(it) }
        val name = monthLabels[selected]
        val info = if (current.days.isEmpty()) stringResource(R.string.jstat_month_empty) else
            listOf(
                stringResource(R.string.jstat_entries, number(current.days.size)),
                chars(current.characters),
                parts(current.paragraphs)
            ).joinToString(" · ")
        StatLink(
            name, info, onClick = if (current.days.isEmpty()) null else {
                { actions.open(monthSheet(name, current, actions)) }
            })
        ChartDetails(
            title,
            monthLabels,
            details,
            selected,
            { it < report.end.monthValue }) { chosen = it }
    }
}

private fun monthSheet(name: String, period: Period, actions: StatActions) =
    StatSheet(name, period.days.size + 1) { i ->
        if (i == 0) {
            Column(
                Modifier.padding(vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Metric.entries.forEach {
                    Fact(
                        stringResource(it.labelId),
                        it.display(period.value(it))
                    )
                }
                Caption(eligible(period))
            }
        } else {
            val day = period.days[period.days.size - i]
            StatLink(day.date.label(), daySummary(day)) { actions.read(day.date) }
        }
    }

@Composable
internal fun difference(metric: Metric, current: Double?, before: Double?): String {
    if (current == null || before == null) return "—"
    val delta = if (metric == Metric.RATE) ((current - before) * 10).roundToLong() / 10.0
    else (current.roundToLong() - before.roundToLong()).toDouble()
    if (delta == 0.0) return stringResource(R.string.jstat_same)
    val amount = if (metric == Metric.RATE) stringResource(
        R.string.jstat_pts,
        number(abs(delta), 1)
    ) else metric.display(abs(delta))
    return if (delta > 0) stringResource(
        R.string.jstat_more_by,
        amount
    ) else stringResource(R.string.jstat_less_by, amount)
}

@Composable
private fun Comparison(report: YearStatistics) {
    val now = report.period
    val previous = report.previous
    StatCard(stringResource(R.string.jstat_compare)) {
        if (previous.days.isEmpty()) Caption(stringResource(R.string.jstat_no_previous))
        else Caption(span(report.previousStart, report.previousEnd))
        if (report.start <= report.end) Caption(span(report.start, report.end))
        @Composable
        fun row(metric: Metric) {
            val current = now.value(metric)
            val before = previous.value(metric).takeIf { previous.days.isNotEmpty() }
            Fact(
                stringResource(metric.labelId),
                stringResource(
                    R.string.jstat_compare_row,
                    metric.display(before),
                    metric.display(current)
                )
            )
            if (before != null && current != null) Caption(difference(metric, current, before))
        }
        row(Metric.ENTRIES)
        row(Metric.CHARACTERS)
        Expandable {
            row(Metric.AVERAGE)
            row(Metric.PARAGRAPHS)
            row(Metric.RATE)
        }
    }
}

@Composable
private fun recordValue(i: Int, day: JournalDay) = when (i) {
    0 -> chars(day.length)
    1 -> parts(day.parts.size)
    2 -> media(day.attachments)
    else -> stringResource(R.string.jstat_types, number(day.labels.size))
}

@Composable
private fun Records(history: JournalHistory) {
    val actions = LocalStats.current
    val labels = listOf(
        R.string.jstat_longest,
        R.string.jstat_most_parts,
        R.string.jstat_most_media,
        R.string.jstat_most_tags
    )
    val icons = listOf(
        R.drawable.outline_text_ad_24, R.drawable.outline_checklist_24,
        R.drawable.outline_photo_camera_24, R.drawable.outline_mood_24
    )
    StatCard(stringResource(R.string.jstat_bests), stringResource(R.string.jstat_all)) {
        history.records.forEachIndexed { i, leaders ->
            val title = stringResource(labels[i])
            val day = leaders.firstOrNull()
            if (day == null) StatLink(title, stringResource(R.string.jstat_none), icons[i], null)
            else {
                val tie = if (leaders.size > 1) " · " + stringResource(
                    R.string.jstat_tie_days,
                    number(leaders.size - 1)
                ) else ""
                StatLink(title, day.date.label() + " · " + recordValue(i, day) + tie, icons[i]) {
                    if (leaders.size == 1) actions.read(day.date)
                    else actions.open(StatSheet(title, leaders.size) { index ->
                        val item = leaders[index]
                        StatLink(
                            item.date.label(),
                            recordValue(i, item)
                        ) { actions.read(item.date) }
                    })
                }
            }
            HorizontalDivider()
        }
        val runs = history.longest
        val first = runs.first()
        val title = stringResource(R.string.jstat_streak)
        val tie = if (runs.size > 1) " · " + stringResource(
            R.string.jstat_tie_runs,
            number(runs.size - 1)
        ) else ""

        fun openRun(run: Streak) {
            if (run.length == 1) actions.read(run.start)
            else actions.open(StatSheet(title, run.length + 1) { i ->
                if (i == 0) {
                    FlowRow {
                        TextButton(onClick = { actions.read(run.start) }) { Text(stringResource(R.string.jstat_first_day)) }
                        TextButton(onClick = { actions.read(run.end) }) { Text(stringResource(R.string.jstat_last_day)) }
                    }
                } else {
                    val date = run.start.plusDays(i - 1L)
                    StatLink(date.label()) { actions.read(date) }
                }
            })
        }
        StatLink(
            title, span(first.start, first.end) + " · " + days(first.length) + tie,
            R.drawable.outline_calendar_month_24
        ) {
            if (runs.size == 1) openRun(first)
            else actions.open(StatSheet(title, runs.size) { i ->
                val run = runs[i]
                StatLink(span(run.start, run.end), days(run.length)) { openRun(run) }
            })
        }
        HorizontalDivider()
        history.first?.let { date ->
            StatLink(
                stringResource(R.string.jstat_first),
                date.label(),
                R.drawable.baseline_menu_book_24
            ) { actions.read(date) }
        }
    }
}
