package com.wanderer.journal.ui.components.dropdown

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.absoluteOffset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.AbsoluteAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.round
import com.wanderer.journal.auxiliary.classes.Radius

/**
 * 大圆角下拉框
 *
 * @param modifier DropdownMenu 的 Box 容器的修改器
 * @param expanded 是否展开
 * @param onDismissRequest 消失回调
 * @param shape 下拉框容器的形状
 * @param containerColor 下拉框容器的背景色
 */
@Composable
fun LargeRadiusDropdownMenu(
    modifier: Modifier = Modifier,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    shape: RoundedCornerShape = RoundedCornerShape(Radius.Large),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable () -> Unit
) {
    Box(modifier = modifier) {
        DropdownMenu(
            expanded = expanded,
            onDismissRequest = onDismissRequest,
            shape = shape,
            containerColor = containerColor
        ) {
            content()
        }
    }
}
/**
 * 以点击或长按位置为锚点的大圆角菜单。
 *
 * [touchPosition] 是相对于当前 Box 左上角的像素坐标。触摸区域与 Box 应共用原点。
 * 移动零尺寸锚点，让 Material 在空间不足时仍能从触点向左或向上展开。
 */
@Composable
fun BoxScope.TouchPositionDropdownMenu(
    touchPosition: Offset,
    expanded: Boolean,
    onDismissRequest: () -> Unit,
    shape: RoundedCornerShape = RoundedCornerShape(Radius.Large),
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerLow,
    content: @Composable () -> Unit
) {
    LargeRadiusDropdownMenu(
        modifier = Modifier
            .align(AbsoluteAlignment.TopLeft)
            .absoluteOffset { touchPosition.round() }
            .size(0.dp),
        expanded = expanded,
        onDismissRequest = onDismissRequest,
        shape = shape,
        containerColor = containerColor,
        content = content
    )
}
