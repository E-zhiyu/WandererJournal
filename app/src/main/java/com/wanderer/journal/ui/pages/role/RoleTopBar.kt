package com.wanderer.journal.ui.pages.role

import androidx.annotation.StringRes
import androidx.compose.foundation.layout.RowScope
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBarScrollBehavior
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import com.wanderer.journal.R
import com.wanderer.journal.ui.components.BlurLargeTopAppBar
import com.wanderer.journal.ui.components.BlurTopAppBar
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import dev.chrisbanes.haze.HazeState

/** 搜索时切换为单行顶栏，输入框占用原来的标题位置。 */
@Composable
internal fun RoleTopBar(
    @StringRes title: Int,
    hazeState: HazeState,
    scrollBehavior: TopAppBarScrollBehavior,
    onBack: () -> Unit,
    searchField: (@Composable () -> Unit)? = null,
    action: @Composable RowScope.() -> Unit,
) {
    var showHelp by rememberSaveable { mutableStateOf(false) }
    val back: @Composable () -> Unit = {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.btn_back))
        }
    }
    val actions: @Composable RowScope.() -> Unit = {
        IconButton(onClick = { showHelp = true }) {
            Icon(
                painterResource(R.drawable.outline_help_24),
                stringResource(R.string.btn_of_explanation),
            )
        }
        action()
    }

    if (searchField == null) {
        BlurLargeTopAppBar(
            hazeState = hazeState,
            navigationIcon = back,
            title = { Text(stringResource(title)) },
            actions = actions,
            scrollBehavior = scrollBehavior,
        )
    } else {
        BlurTopAppBar(
            hazeState = hazeState,
            navigationIcon = back,
            title = searchField,
            actions = actions,
        )
    }

    if (showHelp && LocalIsTopNavScreen.current) {
        MessageDialog(
            onDismiss = { showHelp = false },
            title = stringResource(R.string.role_help_title),
            message = stringResource(R.string.role_help_message),
            markdown = true,
            confirmTitle = stringResource(R.string.close),
            onCancel = null,
        )
    }
}
