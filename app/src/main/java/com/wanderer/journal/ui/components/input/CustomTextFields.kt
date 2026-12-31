package com.wanderer.journal.ui.components.input

import androidx.annotation.StringRes
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.FiniteAnimationSpec
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.InputTransformation
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.OutputTransformation
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.ui.components.rememberBlurStyle
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur

/**
 * 自定义的 Filled 样式输入框。
 *
 * 外观统一是「填充底色 + 无描边的圆角块」，文字垂直居中、按行数向下生长；
 * 图标、占位提示、富文本折叠都由这里负责，调用处只声明内容与高度要求。
 * 段落输入框、筛选对话框的搜索框都使用它，避免各处重复实现同一套样式。
 *
 * 与 `TextField` 的区别：完全基于 [BasicTextField]，不带 Material 的标签、下划线，
 * 也不限制固定高度（多行时可一直长到 [maxHeight]）。
 *
 * @param state              输入内容、光标和选区
 * @param modifier           外部修饰符（宽度、焦点请求器等）
 * @param placeholder        内容为空时的提示文本，空字符串表示不显示
 * @param leadingIcon        左侧图标，为 null 时不占位
 * @param trailingIcon       右侧图标，为 null 时不占位
 * @param lineLimits         单行或多行输入及行数限制
 * @param shape              圆角形状，默认与卡片一致的大圆角
 * @param minHeight          输入框最小高度（含上下内边距）
 * @param maxHeight          输入框最大高度（含上下内边距），`Dp.Unspecified` 表示不限
 * @param horizontalPadding  左右内边距
 * @param verticalPadding    文字上下的内边距
 * @param textStyle          输入文字样式
 * @param placeholderStyle   提示文本样式，默认与输入文字一致
 * @param placeholderColor   提示文本颜色
 * @param containerColor     填充底色
 * @param hazeState Haze 模糊源，传递非 null 值以实现对特定内容的毛玻璃模糊效果
 * @param inputTransformation  用户编辑时的输入处理，例如保护角色引用
 * @param outputTransformation 显示变换，例如把角色引用折叠成「@名字」
 * @param cursorBrush        光标画刷
 * @param enabled            是否可输入
 * @param keyboardOptions    软键盘配置
 * @param onKeyboardAction   软键盘操作回调
 */
@Composable
fun FilledTextField(
    state: TextFieldState,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    leadingIcon: (@Composable () -> Unit)? = null,
    trailingIcon: (@Composable () -> Unit)? = null,
    lineLimits: TextFieldLineLimits = TextFieldLineLimits.SingleLine,
    shape: Shape = RoundedCornerShape(Radius.Large),
    minHeight: Dp = 44.dp,
    maxHeight: Dp = Dp.Unspecified,
    horizontalPadding: Dp = 16.dp,
    verticalPadding: Dp = 12.dp,
    textStyle: TextStyle = MaterialTheme.typography.bodyLarge,
    placeholderStyle: TextStyle = textStyle,
    placeholderColor: Color = MaterialTheme.colorScheme.outline,
    containerColor: Color = MaterialTheme.colorScheme.surfaceContainerHighest,
    hazeState: HazeState? = null,
    inputTransformation: InputTransformation? = null,
    outputTransformation: OutputTransformation? = null,
    cursorBrush: Brush = SolidColor(MaterialTheme.colorScheme.primary),
    enabled: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    onKeyboardAction: KeyboardActionHandler? = null,
) {
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = modifier
            .clip(shape)
            .background(containerColor)
            .heightIn(min = minHeight, max = maxHeight)
            .then(
                other = if (hazeState != null) {
                    Modifier
                        .hazeBlur(
                            input = HazeInput.Sources(hazeState),
                            style = rememberBlurStyle(backgroundColor = containerColor),
                        )
                } else {
                    Modifier
                }
            )
            .padding(horizontal = horizontalPadding),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (leadingIcon != null) {
            Box(modifier = Modifier.padding(end = 8.dp), contentAlignment = Alignment.Center) {
                leadingIcon()
            }
        }

        // 文字区域自己带上内边距：图标（48dp 触控区）不该把输入框撑高，
        // 高度因此由「文字 + 上下内边距」决定，靠 Row 的垂直居中与文字本身对齐
        Box(
            modifier = Modifier
                .weight(1f)
                .padding(vertical = verticalPadding),
        ) {
            if (state.text.isEmpty() && placeholder.isNotEmpty()) {
                Text(
                    text = placeholder,
                    style = placeholderStyle,
                    color = placeholderColor,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
            }

            BasicTextField(
                state = state,
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
                enabled = enabled,
                keyboardOptions = keyboardOptions,
                onKeyboardAction = onKeyboardAction,
                textStyle = textStyle.copy(
                    color = if (enabled) colorScheme.onSurface else colorScheme.onSurfaceVariant
                ),
                cursorBrush = cursorBrush,
                inputTransformation = inputTransformation,
                outputTransformation = outputTransformation,
                lineLimits = lineLimits,
            )
        }

        if (trailingIcon != null) {
            Box(modifier = Modifier.padding(start = 4.dp), contentAlignment = Alignment.Center) {
                trailingIcon()
            }
        }
    }
}

// 空输入框失焦时，浮动标签的动画进度会参与高度计算。使用无回弹的曲线，避免标签越过终点撑高输入框。
internal class FormFieldMotionScheme(base: MotionScheme) : MotionScheme by base {
    override fun <T> fastSpatialSpec(): FiniteAnimationSpec<T> = fastEffectsSpec()
}

/** 表单输入框在失去焦点或提交后显示错误提示。 */
@Composable
internal fun FormTextField(
    value: String,
    onChange: (String) -> Unit,
    @StringRes label: Int,
    @StringRes hint: Int,
    modifier: Modifier = Modifier,
    @StringRes error: Int? = null,
    submitted: Boolean = false,
    singleLine: Boolean = true,
    enabled: Boolean = true,
) {
    var focused by remember { mutableStateOf(false) }
    var touched by rememberSaveable { mutableStateOf(false) }
    val showError = error != null && (submitted || touched)
    val motionScheme = MaterialTheme.motionScheme
    val fieldMotion = remember(motionScheme) { FormFieldMotionScheme(motionScheme) }

    MaterialTheme(motionScheme = fieldMotion) {
        OutlinedTextField(
            modifier = modifier
                .fillMaxWidth()
                .onFocusChanged {
                    if (focused && !it.isFocused) touched = true
                    focused = it.isFocused
                },
            value = value,
            onValueChange = onChange,
            label = { Text(stringResource(label)) },
            supportingText = { Text(stringResource(if (showError) error else hint)) },
            enabled = enabled,
            isError = showError,
            singleLine = singleLine,
            maxLines = if (singleLine) 1 else 5,
            keyboardOptions = if (singleLine) KeyboardOptions(imeAction = ImeAction.Next) else KeyboardOptions.Default,
        )
    }
}

/** 只读下拉选择框，选中项显示勾选图标。 */
@Composable
internal fun <T> FormDropdownField(
    value: T,
    options: List<T>,
    titleRes: (T) -> Int,
    @StringRes label: Int,
    @StringRes hint: Int,
    enabled: Boolean = true,
    onSelect: (T) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it && enabled }) {
        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable, enabled),
            value = stringResource(titleRes(value)),
            onValueChange = {},
            enabled = enabled,
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(label)) },
            supportingText = { Text(stringResource(hint)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            options.forEach { item ->
                DropdownMenuItem(
                    text = { Text(stringResource(titleRes(item))) },
                    trailingIcon = { if (value == item) Icon(Icons.Filled.Check, null) },
                    onClick = {
                        onSelect(item)
                        expanded = false
                    },
                )
            }
        }
    }
}
