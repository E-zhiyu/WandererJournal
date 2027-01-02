package com.wanderer.journal.ui.pages.statistics

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.SizeTransform
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R

/** 年份放不下一行时，可切换到自动换行的完整列表。 */
@Composable
internal fun MemoryPixelYearSelector(
    years: List<Int>,
    selectedYear: Int,
    onSelect: (Int) -> Unit,
    onCollapse: () -> Unit,
) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val listState = rememberLazyListState()
    val spacing = Arrangement.spacedBy(8.dp)
    val chip: @Composable (Int) -> Unit = { year ->
        ChoiceChip(year.toString(), year == selectedYear) {
            if (expanded) onCollapse()
            expanded = false
            onSelect(year)
        }
    }

    Row(Modifier.fillMaxWidth()) {
        AnimatedContent(
            targetState = expanded,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                if (targetState) {
                    (fadeIn(tween(150, 60)) togetherWith fadeOut(tween(90)))
                        .using(SizeTransform { _, _ -> tween(260) })
                } else {
                    (fadeIn(tween(140, 80)) togetherWith fadeOut(tween(80)))
                        .using(SizeTransform { _, _ -> tween(220) })
                }
            },
            label = "MemoryPixelYears",
        ) { showAll ->
            if (showAll) {
                FlowRow(Modifier.fillMaxWidth(), horizontalArrangement = spacing) {
                    years.forEach { chip(it) }
                }
            } else {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .keepHorizontalDrag(),
                    state = listState,
                    horizontalArrangement = spacing,
                ) {
                    items(years, key = { it }) { chip(it) }
                }
                // 从展开列表选择较远的年份后，折叠时直接定位到选中的 Chip。
                LaunchedEffect(years, selectedYear) {
                    val layout = listState.layoutInfo
                    val selected = layout.visibleItemsInfo.find { it.key == selectedYear }
                    if (selected == null || selected.offset < layout.viewportStartOffset ||
                        selected.offset + selected.size > layout.viewportEndOffset
                    ) {
                        listState.scrollToItem(years.indexOf(selectedYear))
                    }
                }
            }
        }
        if (expanded || listState.canScrollForward || listState.canScrollBackward) {
            val rotation by animateFloatAsState(
                if (expanded) 180f else 0f,
                tween(200),
                label = "YearArrow"
            )
            IconButton(onClick = {
                if (expanded) onCollapse()
                expanded = !expanded
            }) {
                Icon(
                    painter = painterResource(R.drawable.outline_keyboard_arrow_down_24),
                    contentDescription = stringResource(
                        if (expanded) R.string.stats_collapse_years else R.string.stats_expand_years
                    ),
                    modifier = Modifier.rotate(rotation),
                )
            }
        }
    }
}
