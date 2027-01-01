package com.wanderer.journal.ui.components.settings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.toggleableState
import androidx.compose.ui.state.ToggleableState
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Size
import com.wanderer.journal.ui.components.PressableCard
import com.wanderer.journal.ui.components.dropdown.SelectableMenuOption
import com.wanderer.journal.ui.components.dropdown.TouchPositionDropdownMenu

/** 所有设置项共用左侧图标衬底、标题和说明文字，右侧保留各自的操作控件。 */
@Composable
private fun SettingRow(
    icon: ImageVector,
    title: String,
    subtitle: String?,
    trailingContent: @Composable () -> Unit,
) {
    val colors = MaterialTheme.colorScheme
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = colors.onPrimaryContainer,
            modifier = Modifier
                .size(40.dp)
                .background(colors.secondaryContainer, RoundedCornerShape(12.dp))
                .padding(8.dp),
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge)
            if (!subtitle.isNullOrEmpty()) {
                Spacer(Modifier.height(2.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodyMedium,
                    color = colors.outline,
                )
            }
        }
        Spacer(Modifier.width(12.dp))
        trailingContent()
    }
}

/** 可点击设置项，支持在箭头旁显示当前值。 */
@Composable
fun SettingClickableItem(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    arrowText: String? = null,
    onClick: () -> Unit,
    onLongClick: (() -> Unit)? = null,
    icon: ImageVector,
    normalRadius: Array<Dp>,
) {
    PressableCard(
        onClick = { onClick() },
        onLongClick = if (onLongClick == null) null else { _ -> onLongClick() },
        onLongClickLabel = if (onLongClick != null) stringResource(R.string.common_action_to_settings) else null,
        modifier = modifier,
        normalRadius = normalRadius,
    ) {
        SettingRow(icon, title, subtitle) {
            arrowText?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.outline,
                )
            }
            Icon(
                imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
            )
        }
    }
}

@Composable
fun SettingSwitchItem(
    modifier: Modifier = Modifier,
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    normalRadius: Array<Dp>,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
) {
    PressableCard(
        onClick = { onCheckedChange(!checked) },
        modifier = modifier.semantics {
            role = Role.Switch
            toggleableState = ToggleableState(checked)
        },
        normalRadius = normalRadius,
    ) {
        SettingRow(icon, title, subtitle) {
            // 整行提供名称、状态和切换操作，开关本身仍可触摸。
            Switch(
                checked = checked,
                onCheckedChange = onCheckedChange,
                modifier = Modifier.clearAndSetSemantics {}
            )
        }
    }
}

/** 卡片显示当前值，下拉菜单的圆角按选项在列表中的实际位置计算。 */
@Composable
fun <T> SettingSpinnerItem(
    title: String,
    subtitle: String? = null,
    icon: ImageVector,
    normalRadius: Array<Dp>,
    options: List<T>,
    selected: T,
    optionText: @Composable (T) -> String,
    optionIcon: (@Composable (T) -> ImageVector)? = null,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var pointOffset by remember { mutableStateOf(Offset.Zero) }

    PressableCard(
        onClickLabel = stringResource(R.string.a11y_show_options),
        onClick = { offset ->
            pointOffset = offset
            expanded = true
        },
        normalRadius = normalRadius,
    ) {
        Box {
            SettingRow(icon, title, subtitle) {
                Text(
                    text = optionText(selected),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                )
                Icon(
                    imageVector = ImageVector.vectorResource(R.drawable.outline_unfold_more_24),
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.primary,
                )
            }
            TouchPositionDropdownMenu(
                touchPosition = pointOffset,
                expanded = expanded,
                onDismissRequest = { expanded = false },
            ) {
                options.forEachIndexed { index, option ->
                    SelectableMenuOption(
                        text = optionText(option),
                        icon = optionIcon?.let { it(option) },
                        selected = selected == option,
                        shapes = MenuDefaults.itemShape(index, options.size),
                    ) {
                        expanded = false
                        onSelect(option)
                    }
                }
            }
        }
    }
}

/**
 * 设置分组标题
 */
@Composable
fun SettingCategoryTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.primary,
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 8.dp, top = 8.dp, bottom = 8.dp)
    )
}

/**
 * 提示文本
 */
@Composable
fun TipTitle(title: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.Center,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            modifier = Modifier.size(Size.bodySmallIcon),
            imageVector = Icons.Outlined.Info,
            tint = MaterialTheme.colorScheme.outline,
            contentDescription = null
        )
        Spacer(modifier = Modifier.width(Interval.TipTextIconPadding))
        Text(
            text = title,
            color = MaterialTheme.colorScheme.outline,
            style = MaterialTheme.typography.bodySmall
        )
    }
}
