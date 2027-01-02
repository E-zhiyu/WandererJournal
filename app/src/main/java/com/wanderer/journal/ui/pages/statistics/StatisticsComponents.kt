package com.wanderer.journal.ui.pages.statistics

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.contentColorFor
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.nestedscroll.NestedScrollConnection
import androidx.compose.ui.input.nestedscroll.NestedScrollSource
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Velocity
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.data.save.db.services.JournalDay
import com.wanderer.journal.data.save.db.services.Metric
import com.wanderer.journal.ui.theme.LocalDateTimeFormats
import java.text.NumberFormat
import java.time.LocalDate
import java.time.Month
import java.time.format.TextStyle
import kotlin.math.roundToLong

internal class StatSheet(val title: String, val count: Int, val row: @Composable (Int) -> Unit)
internal class StatActions(
    val read: (LocalDate) -> Unit,
    val open: (StatSheet) -> Unit,
    val dismiss: () -> Unit,
)

internal val LocalStats =
    staticCompositionLocalOf<StatActions> { error("Missing statistics actions") }
internal val LocalYear = compositionLocalOf { 0 }
internal val LocalAnnualAlpha = compositionLocalOf<State<Float>> { mutableFloatStateOf(1f) }
internal val LocalChartsActive = compositionLocalOf { true }

@Composable
internal fun number(value: Number, digits: Int = 0): String {
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale, digits) {
        NumberFormat.getNumberInstance(locale).apply {
            maximumFractionDigits = digits
            minimumFractionDigits = digits
        }
    }.format(value)
}

@Composable
internal fun percent(value: Double?): String {
    if (value == null) return "—"
    val locale = LocalConfiguration.current.locales[0]
    return remember(locale) {
        NumberFormat.getPercentInstance(locale).apply {
            maximumFractionDigits = 1
            minimumFractionDigits = 1
        }
    }.format(value / 100)
}

@Composable
internal fun LocalDate.label(): String = format(LocalDateTimeFormats.current.date)

@Composable
internal fun yearLabel(year: Int = LocalYear.current) =
    stringResource(R.string.jstat_year, year.toString())

@Composable
internal fun monthName(month: Int): String =
    Month.of(month).getDisplayName(TextStyle.FULL, LocalConfiguration.current.locales[0])

@Composable
internal fun span(first: LocalDate, last: LocalDate) =
    stringResource(R.string.jstat_in_range, first.label(), last.label())

@Composable
internal fun chars(n: Number) = stringResource(R.string.jstat_chars, number(n))

@Composable
internal fun parts(n: Number) = stringResource(R.string.jstat_parts, number(n))

@Composable
internal fun days(n: Number) = stringResource(R.string.jstat_days, number(n))

@Composable
internal fun uses(n: Number) = stringResource(R.string.jstat_uses, number(n))

@Composable
internal fun media(n: Number) = stringResource(R.string.jstat_media, number(n))

@Composable
internal fun daySummary(day: JournalDay) =
    stringResource(R.string.jstat_day_summary, chars(day.length), parts(day.parts.size))

@Composable
internal fun slotName(slot: Int) =
    stringResource(
        listOf(
            R.string.jstat_slot0,
            R.string.jstat_slot1,
            R.string.jstat_slot2,
            R.string.jstat_slot3,
            R.string.jstat_slot4,
            R.string.jstat_slot5,
            R.string.jstat_slot6
        )[slot]
    )

internal val Metric.labelId
    get() = when (this) {
        Metric.ENTRIES -> R.string.jstat_count
        Metric.CHARACTERS -> R.string.jstat_characters
        Metric.AVERAGE -> R.string.jstat_average
        Metric.PARAGRAPHS -> R.string.jstat_paragraphs
        Metric.RATE -> R.string.jstat_rate
    }

@Composable
internal fun Metric.display(value: Double?): String {
    if (value == null) return "—"
    return when (this) {
        Metric.ENTRIES -> stringResource(R.string.jstat_entries, number(value.roundToLong()))
        Metric.CHARACTERS, Metric.AVERAGE -> chars(value.roundToLong())
        Metric.PARAGRAPHS -> parts(value.roundToLong())
        Metric.RATE -> percent(value)
    }
}

// 内部横滑到边缘时吞掉剩余的水平位移，垂直分量仍交给列表。
private object HorizontalBoundary : NestedScrollConnection {
    override fun onPostScroll(consumed: Offset, available: Offset, source: NestedScrollSource) =
        Offset(available.x, 0f)

    override suspend fun onPostFling(consumed: Velocity, available: Velocity) =
        Velocity(available.x, 0f)
}

internal fun Modifier.keepHorizontalDrag() = nestedScroll(HorizontalBoundary)

@Composable
internal fun StatCard(
    title: String,
    scope: String? = null,
    emphasized: Boolean = false,
    content: @Composable ColumnScope.() -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    val alpha = LocalAnnualAlpha.current
    val annual = scope == null

    val containerColor = if (emphasized) colors.primaryContainer else Color.Unspecified
    val contentColor =
        if (emphasized) colors.onPrimaryContainer else contentColorFor(containerColor)

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = Radius.Single,
        colors = CardDefaults.cardColors(
            containerColor = containerColor,
            contentColor = contentColor
        ),
    ) {
        Column(
            Modifier
                .fillMaxWidth()
                .graphicsLayer { this.alpha = if (annual) alpha.value else 1f }
                .padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
            FlowRow(
                Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                Text(
                    title,
                    Modifier
                        .padding(end = 8.dp)
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleMedium
                )
                if (scope == null || scope.isNotEmpty()) Caption(scope ?: yearLabel())
            }
            content()
        }
    }
}

@Composable
internal fun Caption(text: String, modifier: Modifier = Modifier) {
    Text(
        text, modifier, color = LocalContentColor.current.copy(alpha = 0.78f),
        style = MaterialTheme.typography.bodySmall
    )
}

@Composable
internal fun Fact(label: String, value: String) {
    FlowRow(
        Modifier
            .fillMaxWidth()
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(label, Modifier.padding(end = 8.dp), style = MaterialTheme.typography.bodyMedium)
        Text(value, style = MaterialTheme.typography.labelLarge)
    }
}

@Composable
internal fun StatLink(
    title: String,
    detail: String = "",
    icon: Int? = null,
    onClick: (() -> Unit)?,
) {
    val action = if (onClick == null) Modifier else Modifier.clickable(onClick = onClick)
    Row(
        Modifier
            .fillMaxWidth()
            .then(action)
            .heightIn(min = 48.dp)
            .padding(vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (icon != null) Icon(
            painterResource(icon),
            null,
            tint = MaterialTheme.colorScheme.primary
        )
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(title, style = MaterialTheme.typography.bodyLarge)
            if (detail.isNotEmpty()) Caption(detail)
        }
        if (onClick != null) {
            Icon(painterResource(R.drawable.outline_keyboard_arrow_right_24), null)
        }
    }
}

@Composable
internal fun Expandable(
    label: String = stringResource(R.string.jstat_more),
    content: @Composable ColumnScope.() -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val angle by animateFloatAsState(if (expanded) 180f else 0f, tween(180), label = "Disclosure")
    Column(Modifier.fillMaxWidth()) {
        TextButton(onClick = { expanded = !expanded }, modifier = Modifier.align(Alignment.End)) {
            Text(
                if (expanded) stringResource(R.string.jstat_less) else label,
                Modifier.weight(1f, fill = false)
            )
            Icon(
                painterResource(R.drawable.outline_keyboard_arrow_down_24),
                null,
                Modifier.rotate(angle)
            )
        }
        AnimatedVisibility(
            expanded,
            enter = expandVertically(tween(240), expandFrom = Alignment.Top) + fadeIn(
                tween(
                    140,
                    60
                )
            ),
            exit = shrinkVertically(tween(200), shrinkTowards = Alignment.Top) + fadeOut(tween(90)),
        ) {
            Column(
                Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) { content() }
        }
    }
}

@Composable
internal fun ChoiceChip(text: String, selected: Boolean, onClick: () -> Unit) {
    FilterChip(
        selected = selected, onClick = onClick, label = { Text(text, maxLines = 1) },
        leadingIcon = if (selected) {
            { Icon(Icons.Default.Check, null, Modifier.size(FilterChipDefaults.IconSize)) }
        } else null,
    )
}

@Composable
internal fun Choices(ids: List<Int>, selected: Int, onSelect: (Int) -> Unit) {
    val state = rememberLazyListState()
    LazyRow(
        Modifier
            .fillMaxWidth()
            .keepHorizontalDrag(),
        state,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(ids.size) { i -> ChoiceChip(stringResource(ids[i]), i == selected) { onSelect(i) } }
    }
    LaunchedEffect(selected) {
        val layout = state.layoutInfo
        val item = layout.visibleItemsInfo.find { it.index == selected }
        if (item == null || item.offset < 0 || item.offset + item.size > layout.viewportEndOffset) {
            state.animateScrollToItem(selected)
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun SheetContent(sheet: StatSheet, close: () -> Unit) {
    ModalBottomSheet(onDismissRequest = close) {
        Column(
            Modifier
                .widthIn(max = 680.dp)
                .fillMaxWidth()
                .align(Alignment.CenterHorizontally)
                .padding(horizontal = 20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    sheet.title,
                    Modifier
                        .weight(1f)
                        .semantics { heading() },
                    style = MaterialTheme.typography.titleLarge
                )
                TextButton(onClick = close) { Text(stringResource(R.string.common_action_close)) }
            }
            key(sheet) {
                LazyColumn(contentPadding = PaddingValues(bottom = 24.dp)) {
                    items(sheet.count) { i ->
                        if (i > 0) HorizontalDivider()
                        sheet.row(i)
                    }
                }
            }
        }
    }
}

@Composable
internal fun LoadError(retry: () -> Unit) {
    StatCard(stringResource(R.string.jstat_error), "") {
        TextButton(onClick = retry) {
            Text(
                stringResource(R.string.jstat_retry)
            )
        }
    }
}

@Composable
internal fun StatPlaceholder() {
    Box(
        Modifier
            .fillMaxWidth()
            .height(136.dp)
            .background(MaterialTheme.colorScheme.surfaceContainerLow, Radius.Single),
        contentAlignment = Alignment.Center
    ) {
        Caption(stringResource(R.string.jstat_loading))
    }
}
