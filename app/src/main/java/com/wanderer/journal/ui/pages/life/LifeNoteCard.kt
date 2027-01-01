package com.wanderer.journal.ui.pages.life

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.ui.components.DeletableListCard
import com.wanderer.journal.ui.theme.LocalDateTimeFormats
import java.time.LocalDateTime

/** 列表和历史版本共用卡片，仅列表传入修改次数。 */
@Composable
internal fun LifeNoteCard(
    insight: String,
    elaboration: String,
    dateTime: LocalDateTime,
    first: Boolean,
    last: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modificationCount: Int? = null,
    elaborationExpanded: Boolean = false,
) {
    DeletableListCard(
        first = first,
        last = last,
        onOpen = onOpen,
        onDelete = onDelete,
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = Interval.DefaultPadding, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = insight,
                    style = MaterialTheme.typography.titleMedium,
                    modifier = if (modificationCount == null) Modifier.animateContentSize() else Modifier,
                    maxLines = if (elaborationExpanded) Int.MAX_VALUE else 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = elaboration.ifBlank { stringResource(R.string.life_note_no_elaboration) },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                    modifier = if (modificationCount == null) Modifier.animateContentSize() else Modifier,
                    maxLines = if (elaborationExpanded) Int.MAX_VALUE else 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = stringResource(
                        R.string.common_date_time_format,
                        dateTime.format(LocalDateTimeFormats.current.date),
                        dateTime.format(LocalDateTimeFormats.current.time)
                    ),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            if (modificationCount != null) {
                Text(
                    text = stringResource(R.string.life_note_modification_count, modificationCount),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.primary,
                )
            }
        }
    }
}
