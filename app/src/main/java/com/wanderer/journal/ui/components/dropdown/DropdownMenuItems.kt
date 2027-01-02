package com.wanderer.journal.ui.components.dropdown

import androidx.annotation.StringRes
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.MenuItemColors
import androidx.compose.material3.MenuItemShapes
import androidx.compose.material3.SelectableDropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import com.wanderer.journal.R

@Composable
internal fun ActionMenuItem(
    @StringRes label: Int,
    icon: ImageVector,
    shape: Shape,
    colors: MenuItemColors = MenuDefaults.itemColors(),
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    DropdownMenuItem(
        text = { Text(stringResource(label)) },
        leadingIcon = { Icon(icon, contentDescription = null) },
        shape = shape,
        colors = colors,
        enabled = enabled,
        onClick = onClick,
    )
}

@Composable
internal fun DeleteMenuItem(
    @StringRes label: Int = R.string.common_action_delete,
    shape: Shape = MenuDefaults.trailingItemShape,
    onClick: () -> Unit,
) {
    val error = MaterialTheme.colorScheme.error
    ActionMenuItem(
        label = label,
        icon = Icons.Outlined.Delete,
        shape = shape,
        colors = MenuDefaults.itemColors(textColor = error, leadingIconColor = error),
        onClick = onClick,
    )
}

/** 左侧保留选项图标，右侧的勾选标记独立表示选中状态。 */
@Composable
internal fun SelectableMenuOption(
    text: String,
    icon: ImageVector? = null,
    selected: Boolean,
    shapes: MenuItemShapes,
    onClick: () -> Unit,
) {
    SelectableDropdownMenuItem(
        selected = selected,
        text = { Text(text) },
        leadingIcon = icon?.let { { Icon(it, contentDescription = null) } },
        trailingContent = {
            if (selected) Icon(Icons.Filled.Check, contentDescription = null)
        },
        shapes = shapes,
        onClick = onClick,
    )
}
