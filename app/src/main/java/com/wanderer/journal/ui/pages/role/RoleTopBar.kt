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
import androidx.compose.ui.res.stringResource
import com.wanderer.journal.R
import com.wanderer.journal.ui.components.BlurLargeTopAppBar
import com.wanderer.journal.ui.components.BlurTopAppBar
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
    val back: @Composable () -> Unit = {
        IconButton(onClick = onBack) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, stringResource(R.string.btn_back))
        }
    }

    if (searchField == null) {
        BlurLargeTopAppBar(
            hazeState = hazeState,
            navigationIcon = back,
            title = { Text(stringResource(title)) },
            actions = action,
            scrollBehavior = scrollBehavior,
        )
    } else {
        BlurTopAppBar(
            hazeState = hazeState,
            navigationIcon = back,
            title = searchField,
            actions = action,
        )
    }
}
