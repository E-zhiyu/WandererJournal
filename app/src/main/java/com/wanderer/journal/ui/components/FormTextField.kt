package com.wanderer.journal.ui.components

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import com.wanderer.journal.auxiliary.classes.Radius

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
        shape = Radius.Single,
    )
}
