package com.wanderer.journal.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.semantics
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius

/** 按组内位置设置圆角，长按显示删除菜单，删除确认由所在页面处理。 */
@Composable
internal fun DeletableListCard(
    first: Boolean,
    last: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes deleteLabel: Int = R.string.delete,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var menuPosition by remember { mutableStateOf(Offset.Zero) }
    val deleteText = stringResource(deleteLabel)

    fun showMenu(position: Offset) {
        menuPosition = position
        expanded = true
    }

    Box(modifier = modifier.padding(top = Interval.AdjacentPadding)) {
        PressableCard(
            modifier = Modifier.fillMaxWidth().semantics(mergeDescendants = true) {
                onClick {
                    onOpen()
                    true
                }
                onLongClick(label = deleteText) {
                    showMenu(Offset.Zero)
                    true
                }
            },
            normalRadius = when {
                first && last -> Radius.SingleArray
                first -> Radius.TopArray
                last -> Radius.BottomArray
                else -> Radius.MiddleArray
            },
            onClick = { onOpen() },
            onLongClick = ::showMenu,
            content = content,
        )
        TouchPositionDropdownMenu(
            touchPosition = menuPosition,
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = { Text(deleteText, color = MaterialTheme.colorScheme.error) },
                leadingIcon = {
                    Icon(
                        painterResource(R.drawable.outline_delete_24),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error,
                    )
                },
                onClick = {
                    expanded = false
                    onDelete()
                },
                shape = MenuDefaults.standaloneItemShape,
            )
        }
    }
}
