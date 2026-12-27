package com.wanderer.journal.ui.components

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen

/** 顶栏展开搜索时使用的单行输入框。 */
@Composable
internal fun TopBarSearchField(
    placeholder: String,
    query: TextFieldValue,
    onChange: (TextFieldValue) -> Unit,
    onSubmit: () -> Unit,
) {
    val requester = remember { FocusRequester() }
    val isTop = LocalIsTopNavScreen.current
    LaunchedEffect(Unit) { if (isTop) requester.requestFocus() }
    FilledTextField(
        value = query,
        onValueChange = onChange,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(requester),
        shape = CircleShape,
        placeholder = placeholder,
        verticalPadding = 8.dp,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
        trailingIcon = {
            if (query.text.isNotEmpty()) {
                IconButton(onClick = {
                    onChange(TextFieldValue())
                    requester.requestFocus()
                }) {
                    Icon(Icons.Filled.Close, stringResource(R.string.clear))
                }
            }
        },
    )
}
