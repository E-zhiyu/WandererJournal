package com.wanderer.journal.ui.components.input

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import kotlinx.coroutines.flow.drop

/** 仅在搜索文本改变时回到列表顶部，保留移动光标或从详情页返回时的滚动位置。 */
@Composable
internal fun ScrollToTopOnQueryChange(listState: LazyListState, query: TextFieldState?) {
    val currentQuery by rememberUpdatedState(query)
    LaunchedEffect(listState) {
        snapshotFlow { currentQuery?.text?.toString().orEmpty() }
            .drop(1)
            .collect { listState.requestScrollToItem(0) }
    }
}

/** 顶栏展开搜索时使用的单行输入框。 */
@Composable
internal fun TopBarSearchField(
    placeholder: String,
    query: TextFieldState,
    onSubmit: () -> Unit,
) {
    val requester = remember { FocusRequester() }
    val isTop = LocalIsTopNavScreen.current
    LaunchedEffect(Unit) { if (isTop) requester.requestFocus() }
    FilledTextField(
        state = query,
        modifier = Modifier
            .fillMaxWidth()
            .focusRequester(requester),
        shape = CircleShape,
        placeholder = placeholder,
        verticalPadding = 8.dp,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = { onSubmit() },
        trailingIcon = {
            if (query.text.isNotEmpty()) {
                IconButton(onClick = {
                    query.clearText()
                    requester.requestFocus()
                }) {
                    Icon(Icons.Filled.Close, stringResource(R.string.a11y_clear_search))
                }
            }
        },
    )
}
