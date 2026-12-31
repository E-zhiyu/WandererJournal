package com.wanderer.journal.ui.components

import androidx.annotation.StringRes
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.hoverable
import androidx.compose.foundation.indication
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.PressInteraction
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardColors
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.FloatingActionButtonDefaults
import androidx.compose.material3.FloatingActionButtonElevation
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.contentColorFor
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.onLongClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.ui.components.dropdown.DeleteMenuItem
import com.wanderer.journal.ui.components.dropdown.TouchPositionDropdownMenu
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * 带有按压效果的卡片
 *
 * @param onClick 点击监听
 * @param onLongClick 长按监听，设置为 `null` 时不响应长按动作
 * @param onClickLabel 读屏时提示点击操作，卡片内已有的标题无需重复
 * @param onLongClickLabel 读屏时提示长按操作
 * @param normalRadius 未按下时的圆角大小（左上、右上、左下、右下）
 * @param pressedCorner 按下时的圆角大小
 * @param colors 卡片背景颜色
 */
@Composable
fun PressableCard(
    modifier: Modifier = Modifier,
    onClick: (Offset) -> Unit,
    onLongClick: ((Offset) -> Unit)? = null,
    onClickLabel: String? = null,
    onLongClickLabel: String? = null,
    normalRadius: Array<Dp> = Radius.SingleArray,
    pressedCorner: Dp = Radius.Large, // 按下时统一变成的大圆角大小
    colors: CardColors = CardDefaults.cardColors(),
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    // pointerInput(Unit) 的手势检测只在首次组合时启动，其闭包会一直持有最初传入的 lambda。
    // 若点击逻辑依赖外部状态（如开关的 checked），重组后仍会读到过期值，
    // 因此用 rememberUpdatedState 保证始终调用最新的回调。
    val currentOnClick by rememberUpdatedState(onClick)
    val currentOnLongClick by rememberUpdatedState(onLongClick)

    // 马达震动
    LaunchedEffect(isPressed) {
        if (isPressed) {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        }
    }

    // 缩放动画
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "scale"
    )

    // 四个角的平滑过渡动画
    val animTopStart by animateDpAsState(
        if (isPressed) pressedCorner else normalRadius[0],
        label = "ts"
    )
    val animTopEnd by animateDpAsState(
        if (isPressed) pressedCorner else normalRadius[1],
        label = "te"
    )
    val animBottomStart by animateDpAsState(
        if (isPressed) pressedCorner else normalRadius[2],
        label = "bs"
    )
    val animBottomEnd by animateDpAsState(
        if (isPressed) pressedCorner else normalRadius[3],
        label = "be"
    )

    // 计算缩放后的形状
    val animatedShape = RoundedCornerShape(
        topStart = animTopStart,
        topEnd = animTopEnd,
        bottomEnd = animBottomEnd,
        bottomStart = animBottomStart
    )

    Card(
        modifier = modifier
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(animatedShape)
            .hoverable(interactionSource)
            // 自定义手势不会生成无障碍操作。读屏点击没有触点，菜单以卡片原点定位。
            .semantics(mergeDescendants = true) {
                role = Role.Button
                this.onClick(label = onClickLabel) {
                    onClick(Offset.Zero)
                    true
                }
                onLongClick?.let { action ->
                    this.onLongClick(label = onLongClickLabel) {
                        action(Offset.Zero)
                        true
                    }
                }
            }
            .indication(interactionSource, ripple())    // 绘制按压涟漪
            .pointerInput(Unit) {
                detectTapGestures(
                    onPress = { offset ->
                        // 手动发送按压/释放事件，触发涟漪绘制
                        val press = PressInteraction.Press(offset)
                        interactionSource.emit(press)
                        tryAwaitRelease()
                        interactionSource.emit(PressInteraction.Release(press))
                    },
                    onTap = { offset -> currentOnClick(offset) },
                    onLongPress = { offset ->
                        currentOnLongClick?.let { onLongClick ->
                            onLongClick(offset)
                            haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        }
                    }
                )
            },
        shape = animatedShape,
        colors = colors
    ) {
        content()
    }
}

/**
 * 带有按下效果的 FloatingActionButton
 *
 * @param onClick 点击监听
 * @param pressedCorner 按下时的圆角大小
 * @param containerColor 容器颜色
 * @param contentColor 内容颜色（如图标等）
 */
@Composable
fun PressableFab(
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
    pressedCorner: Dp = Radius.XLarge,
    hazeState: HazeState? = null,
    containerColor: Color = MaterialTheme.colorScheme.tertiaryContainer,
    contentColor: Color = contentColorFor(containerColor),
    elevation: FloatingActionButtonElevation = FloatingActionButtonDefaults.elevation(),
    content: @Composable () -> Unit
) {
    val interactionSource = remember { MutableInteractionSource() }
    val isPressed by interactionSource.collectIsPressedAsState()
    val haptic = LocalHapticFeedback.current

    // 1. 马达震动
    LaunchedEffect(isPressed) {
        if (isPressed) {
            haptic.performHapticFeedback(HapticFeedbackType.ContextClick)
        }
    }

    // 2. 缩放动画
    val scale by animateFloatAsState(
        targetValue = if (isPressed) 0.97f else 1.0f,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessLow
        ),
        label = "scale"
    )

    // 3. 四个角的平滑过渡动画
    val animTopStart by animateDpAsState(
        if (isPressed) pressedCorner else Radius.FabArray[0],
        label = "ts"
    )
    val animTopEnd by animateDpAsState(
        if (isPressed) pressedCorner else Radius.FabArray[1],
        label = "te"
    )
    val animBottomStart by animateDpAsState(
        if (isPressed) pressedCorner else Radius.FabArray[2],
        label = "bs"
    )
    val animBottomEnd by animateDpAsState(
        if (isPressed) pressedCorner else Radius.FabArray[3],
        label = "be"
    )

    val animatedShape = RoundedCornerShape(
        topStart = animTopStart,
        topEnd = animTopEnd,
        bottomEnd = animBottomEnd,
        bottomStart = animBottomStart
    )

    FloatingActionButton(
        onClick = onClick,
        interactionSource = interactionSource,
        containerColor = containerColor,
        contentColor = contentColor,
        elevation = elevation,
        modifier = modifier
            .clip(animatedShape)
            .then(
                if (hazeState != null) {
                    val blurStyle = rememberBlurBottomBarStyle()
                    Modifier.hazeBlur(
                        input = HazeInput.Sources(hazeState),
                        style = blurStyle
                    )
                } else {
                    Modifier
                }
            )
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            },
        shape = animatedShape
    ) {
        content()
    }
}

/** 按组内位置设置圆角，长按显示删除菜单，删除确认由所在页面处理。 */
@Composable
internal fun DeletableListCard(
    first: Boolean,
    last: Boolean,
    onOpen: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
    @StringRes deleteLabel: Int = R.string.common_action_delete,
    content: @Composable () -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    var menuPosition by remember { mutableStateOf(Offset.Zero) }

    fun showMenu(position: Offset) {
        menuPosition = position
        expanded = true
    }

    Box(modifier = modifier.padding(top = Interval.AdjacentPadding)) {
        PressableCard(
            modifier = Modifier.fillMaxWidth(),
            onLongClickLabel = stringResource(deleteLabel),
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
            DeleteMenuItem(label = deleteLabel, shape = MenuDefaults.standaloneItemShape) {
                expanded = false
                onDelete()
            }
        }
    }
}