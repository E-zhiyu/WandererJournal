package com.wanderer.journal.ui.pages.statistics

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.services.JournalDay
import com.wanderer.journal.data.save.db.services.JournalHistory
import com.wanderer.journal.data.save.db.services.Metric
import com.wanderer.journal.data.save.db.services.MilestoneKind
import com.wanderer.journal.data.save.db.services.YearStatistics
import com.wanderer.journal.helpers.text.roleDisplayName

internal fun LazyListScope.memoryCards(report: YearStatistics, model: StatisticsViewModel) {
    item("review") { Review(report) }
    if (report.history.milestones.isNotEmpty()) item("events") { Timeline(report.history) }
    item("people") {
        val roles by model.roles.collectAsStateWithLifecycle()
        if (roles.failed) LoadError(model::retryRoles)
        roles.data?.let { data ->
            StatCard(stringResource(R.string.jstat_people), annual = false) {
                data.commonRoles.forEach { role ->
                    Fact(roleDisplayName(role.name, role.displayName), uses(role.useCount))
                }
                if (data.relationshipCounts.isNotEmpty()) {
                    HorizontalDivider()
                    Text(
                        stringResource(R.string.jstat_relations),
                        style = MaterialTheme.typography.titleSmall
                    )
                    data.relationshipCounts.forEach { group ->
                        Fact(stringResource(group.relationship.titleRes), number(group.count))
                    }
                }
            }
        }
    }
    if (report.history.first != null) item("footprints") { Footprints(report) }
}

@Composable
private fun Review(report: YearStatistics) {
    val actions = LocalStats.current
    val period = report.period
    val current = report.end == report.history.today
    StatCard(stringResource(R.string.jstat_review), emphasized = true) {
        if (report.days.isEmpty()) {
            Text(if (current) stringResource(R.string.jstat_new_memories) else stringResource(R.string.jstat_no_year))
            return@StatCard
        }
        Text(
            if (current) stringResource(R.string.jstat_cover_today) else stringResource(
                R.string.jstat_cover,
                report.year.toString()
            ),
            style = MaterialTheme.typography.headlineMedium
        )
        Text(
            stringResource(
                R.string.jstat_entries,
                number(report.days.size)
            ) + " · " + chars(period.characters)
        )
        val ink = LocalContentColor.current
        Canvas(Modifier
            .fillMaxWidth()
            .height(52.dp)) {
            val w = size.width
            val h = size.height
            drawCircle(ink.copy(alpha = .18f), h * .23f, Offset(w * .74f, h * .26f))
            for (layer in 0..1) {
                val y = if (layer == 0) .38f else .71f
                drawPath(Path().apply {
                    moveTo(0f, h)
                    cubicTo(w * .14f, h * y, w * .23f, h * (1 - y), w * .48f, h * (y + .08f))
                    cubicTo(w * .75f, h * 1.2f, w * .78f, h * (y - .36f), w, h * y)
                    lineTo(w, h)
                    close()
                }, ink.copy(alpha = if (layer == 0) .10f else .22f))
            }
        }
        Expandable(stringResource(R.string.jstat_open_review)) {
            Text(
                stringResource(
                    R.string.jstat_review_count,
                    number(report.days.size),
                    number(period.paragraphs)
                )
            )
            report.favoriteSlot?.let { slot ->
                Text(
                    stringResource(
                        R.string.jstat_review_hour,
                        slotName(slot),
                        number(report.slots.getValue(slot))
                    )
                )
            }
            report.topTag?.let { tag ->
                Text(
                    stringResource(
                        R.string.jstat_review_tag,
                        tag.name,
                        number(tag.count)
                    )
                )
            }
            if (period.attachments > 0) Text(
                stringResource(
                    R.string.jstat_review_media,
                    number(period.attachments)
                )
            )
            if (report.previous.days.isNotEmpty()) {
                Text(
                    stringResource(
                        R.string.jstat_review_compare, difference(
                            Metric.ENTRIES,
                            period.days.size.toDouble(), report.previous.days.size.toDouble()
                        )
                    )
                )
            }
            FilledTonalButton(onClick = { actions.read(report.days.first().date) }) {
                Text(
                    stringResource(R.string.jstat_read_first)
                )
            }
        }
    }
}

@Composable
private fun Timeline(history: JournalHistory) {
    val actions = LocalStats.current
    val events = remember(history) { history.milestones.entries.toList() }
    val color = MaterialTheme.colorScheme.primary
    @Composable
    fun event(i: Int) {
        val entry = events[i]
        val text = entry.value.map {
            val template = when (it.kind) {
                MilestoneKind.ENTRIES -> R.string.jstat_milestone_entry
                MilestoneKind.CHARACTERS -> R.string.jstat_milestone_chars
                MilestoneKind.STREAK -> R.string.jstat_milestone_run
            }
            stringResource(template, number(it.threshold))
        }.joinToString("\n")
        Box(Modifier
            .drawBehind {
                val center = Offset(6.dp.toPx(), size.height / 2)
                if (i > 0) drawLine(
                    color.copy(.45f),
                    Offset(center.x, -5.dp.toPx()),
                    center,
                    2.dp.toPx()
                )
                if (i < events.lastIndex) drawLine(
                    color.copy(.45f),
                    center,
                    Offset(center.x, size.height + 5.dp.toPx()),
                    2.dp.toPx()
                )
                drawCircle(color, 5.dp.toPx(), center)
            }
            .padding(start = 24.dp)) {
            StatLink(entry.key.label(), text) { actions.read(entry.key) }
        }
    }
    StatCard(stringResource(R.string.jstat_milestones), annual = false) {
        repeat(minOf(3, events.size)) { event(it) }
        if (events.size > 3) Expandable(stringResource(R.string.jstat_expand_all)) {
            for (i in 3 until events.size) event(i)
        }
    }
}

@Composable
private fun Footprints(report: YearStatistics) {
    val actions = LocalStats.current
    val places = remember(report) { report.days.asReversed().filter { it.locations > 0 } }
    val withMedia = remember(report) { report.days.asReversed().filter { it.attachments > 0 } }
    StatCard(stringResource(R.string.jstat_places_media)) {
        if (places.isEmpty() && withMedia.isEmpty()) {
            Caption(stringResource(R.string.jstat_none))
            return@StatCard
        }
        @Composable
        fun link(label: String, entries: List<JournalDay>, location: Boolean) {
            @Composable
            fun count(n: Int) = if (location) stringResource(
                R.string.jstat_locations_count,
                number(n)
            ) else media(n)

            val total = entries.sumOf { if (location) it.locations else it.attachments }
            val summary =
                if (entries.isEmpty()) stringResource(R.string.jstat_none) else stringResource(
                    R.string.jstat_date_count,
                    number(entries.size),
                    count(total)
                )
            StatLink(
                label, summary, onClick = if (entries.isEmpty()) null else {
                {
                    actions.open(StatSheet(label, entries.size) { i ->
                        val day = entries[i]
                        StatLink(
                            day.date.label(),
                            count(if (location) day.locations else day.attachments)
                        ) {
                            actions.read(day.date)
                        }
                    })
                }
            })
        }
        link(stringResource(R.string.jstat_places), places, true)
        HorizontalDivider()
        link(stringResource(R.string.jstat_with_media), withMedia, false)
    }
}
