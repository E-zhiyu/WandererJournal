package com.wanderer.journal.ui.pages.statistics

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import kotlin.math.ceil
import kotlin.math.floor
import kotlin.math.log10
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToLong

internal fun scaleLimit(values: List<Double?>): Double {
    val peak = values.filterNotNull().maxOrNull() ?: return 1.0
    if (peak <= 1) return 1.0
    val base = 10.0.pow(floor(log10(peak)))
    return ceil(peak / base) * base
}

@Composable
internal fun chartProgress(duration: Int = 280): State<Float> {
    val active = LocalChartsActive.current
    var shown by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(active) { if (active) shown = true }
    return animateFloatAsState(if (shown) 1f else 0f, tween(duration), label = "Chart reveal")
}

@Composable
internal fun moodColors(): List<Color> {
    // 动态主题的三个强调色可能非常接近，保留青绿、蓝紫、琥珀三个辨识色。
    val scheme = MaterialTheme.colorScheme
    val light = scheme.surface.luminance() > .5f
    val hues = if (light) listOf(Color(0xFF087C68), Color(0xFF5568A6), Color(0xFFAE6323))
    else listOf(Color(0xFF72DBBD), Color(0xFFB0BCFF), Color(0xFFFFBA78))
    return hues.map { lerp(it, scheme.primary, .12f) }
}

/** 统一的星期、月份、小时图。空值保留位置，零值在基线标记。 */
@Composable
internal fun Columns(
    labels: List<String>,
    values: List<Double?>,
    limit: Double,
    selected: Int,
    onSelect: (Int) -> Unit,
    stacks: List<List<Int>>? = null,
    asPercent: Boolean = false,
    enabled: (Int) -> Boolean = { true },
    labelStyle: TextStyle? = null,
) {
    val colors = MaterialTheme.colorScheme
    val palette = moodColors()
    val reveal by chartProgress()
    val highlights = values.indices.map { i ->
        animateFloatAsState(if (selected == i) 1f else 0f, tween(120), label = "Selection")
    }
    val compact = LocalDensity.current.fontScale > 1.2f
    val measurer = rememberTextMeasurer()
    val axisStyle = labelStyle ?: MaterialTheme.typography.labelSmall
    val annotationStyle = axisStyle.copy(color = colors.primary)
    val value = values.getOrNull(selected)
    val annotation = if (!compact && stacks == null && value != null) {
        val text = if (asPercent) percent(value)
        else number(value.roundToLong())
        remember(text, annotationStyle, measurer) { measurer.measure(text, annotationStyle) }
    } else null
    val tap by rememberUpdatedState(onSelect)
    val isEnabled by rememberUpdatedState(enabled)
    val heights = values.map {
        animateFloatAsState(
            ((it ?: 0.0) / limit).toFloat().coerceIn(0f, 1f),
            tween(240),
            label = "Column"
        )
    }
    val boundaries = stacks?.map { counts ->
        val total = counts.sum().coerceAtLeast(1)
        listOf(counts[0], counts[0] + counts[1]).map {
            animateFloatAsState(it.toFloat() / total, tween(260), label = "Stack")
        }
    }
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        if (!compact) Column(
            Modifier.height(156.dp), verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.End
        ) {
            Caption(if (asPercent || stacks != null) percent(100.0) else number(limit.roundToLong()))
            Caption(number(0))
        }
        Column(Modifier.weight(1f)) {
            Canvas(Modifier
                .fillMaxWidth()
                .height(156.dp)
                .pointerInput(values.size) {
                    detectTapGestures { point ->
                        val index = (point.x / size.width * values.size).toInt()
                        if (index in values.indices && isEnabled(index)) tap(index)
                    }
                }) {
                val step = size.width / values.size
                val bottom = size.height - 7.dp.toPx()
                val height = bottom - if (compact || stacks != null) 10.dp.toPx() else 28.dp.toPx()
                val barWidth = min(26.dp.toPx(), step * .66f)
                for (tick in 0..3) {
                    val y = bottom - height * tick / 3
                    drawLine(
                        colors.outlineVariant,
                        Offset(0f, y),
                        Offset(size.width, y),
                        1.dp.toPx()
                    )
                }
                values.forEachIndexed { i, value ->
                    val x = step * (i + .5f)
                    val left = x - barWidth / 2
                    val h = heights[i].value * height * reveal
                    val top = bottom - h
                    val emphasis = highlights[i].value
                    when {
                        !isEnabled(i) -> Unit
                        value == null -> drawLine(
                            colors.outline, Offset(left, bottom - height / 2),
                            Offset(left + barWidth, bottom - height / 2), 1.dp.toPx()
                        )

                        value == 0.0 -> drawLine(
                            colors.outline, Offset(left, bottom),
                            Offset(left + barWidth, bottom), 2.dp.toPx()
                        )

                        boundaries != null -> {
                            val cuts = boundaries[i]
                            val stops = floatArrayOf(0f, cuts[0].value, cuts[1].value, 1f)
                            palette.forEachIndexed { j, color ->
                                val y = bottom - h * stops[j + 1]
                                drawRect(
                                    color,
                                    Offset(left, y),
                                    Size(barWidth, h * (stops[j + 1] - stops[j])),
                                    (.72f + .28f * emphasis)
                                )
                            }
                        }

                        else -> drawRoundRect(
                            colors.primary.copy(alpha = .43f + .57f * emphasis),
                            Offset(left, top),
                            Size(barWidth, h),
                            CornerRadius(min(5.dp.toPx(), barWidth / 3))
                        )
                    }
                    if (selected == i && isEnabled(i)) {
                        drawCircle(colors.primary, 3.dp.toPx(), Offset(x, top - 5.dp.toPx()))
                        if (annotation != null && annotation.size.width <= size.width) {
                            val labelX = (x - annotation.size.width / 2f).coerceIn(
                                0f,
                                size.width - annotation.size.width
                            )
                            drawText(
                                annotation,
                                topLeft = Offset(
                                    labelX,
                                    (top - 9.dp.toPx() - annotation.size.height).coerceAtLeast(0f)
                                )
                            )
                        }
                    }
                }
            }
            val interval = when (labels.size) {
                24 -> if (compact) 6 else 4
                12 if compact -> 3
                else -> 1
            }
            Row(Modifier.fillMaxWidth()) {
                labels.indices.step(interval).forEach { i ->
                    Text(
                        labels[i],
                        Modifier.weight(1f),
                        textAlign = if (interval == 1) TextAlign.Center else TextAlign.Start,
                        color = when {
                            !enabled(i) -> colors.outline
                            selected == i -> colors.primary
                            else -> colors.onSurfaceVariant
                        },
                        style = axisStyle
                    )
                }
            }
        }
    }
}

@Composable
internal fun ChartDetails(
    title: String,
    labels: List<String>,
    details: List<String>,
    selected: Int,
    enabled: (Int) -> Boolean = { true },
    select: (Int) -> Unit,
) {
    val actions = LocalStats.current
    TextButton(onClick = {
        actions.open(StatSheet(title, labels.size) { i ->
            val label = if (i == selected) "✓ " + labels[i] else labels[i]
            StatLink(
                label, details[i], onClick = if (enabled(i)) {
                    { select(i); actions.dismiss() }
                } else null)
        })
    }) { Text(stringResource(R.string.jstat_data)) }
}

@Composable
internal fun RankBar(
    label: String,
    value: String,
    fraction: Float,
    selected: Boolean = false,
    onClick: (() -> Unit)? = null,
) {
    val reveal by chartProgress()
    val ratio by animateFloatAsState(fraction.coerceIn(0f, 1f), tween(240), label = "Bar")
    val modifier = if (onClick == null) Modifier else Modifier
        .semantics { this.selected = selected }
        .clickable(onClick = onClick)
        .heightIn(min = 48.dp)
    Column(
        Modifier
            .fillMaxWidth()
            .then(modifier),
        verticalArrangement = Arrangement.spacedBy(5.dp, Alignment.CenterVertically)
    ) {
        Fact(if (selected) "✓ $label" else label, value)
        val colors = MaterialTheme.colorScheme
        Canvas(Modifier
            .fillMaxWidth()
            .height(7.dp)) {
            val corner = CornerRadius(size.height / 2)
            drawRoundRect(colors.surfaceVariant, cornerRadius = corner)
            drawRoundRect(
                colors.primary,
                size = Size(size.width * ratio * reveal, size.height),
                cornerRadius = corner
            )
        }
    }
}
