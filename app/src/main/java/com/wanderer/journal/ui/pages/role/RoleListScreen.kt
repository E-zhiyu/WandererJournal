package com.wanderer.journal.ui.pages.role

import android.content.res.Configuration
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.RoleWithAliaUnionModel
import com.wanderer.journal.helpers.text.roleDisplayName
import com.wanderer.journal.ui.components.DeletableListCard
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.PressableFab
import com.wanderer.journal.ui.components.input.ScrollToTopOnQueryChange
import com.wanderer.journal.ui.components.StickyHeaderPill
import com.wanderer.journal.ui.components.input.TopBarSearchField
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.back.NavBackHandler
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun RoleListScreen(
    onNavigateBack: () -> Unit,
    onOpenRole: (Long?) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val vm = viewModel { RoleListViewModel(context.applicationContext) }
    val result by vm.result.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val headerHazeState = rememberHazeState()
    val snackHost = remember { SnackbarHostState() }
    var searching by rememberSaveable { mutableStateOf(false) }
    val query = rememberTextFieldState()
    var pendingDelete by remember { mutableStateOf<RoleEntity?>(null) }

    ScrollToTopOnQueryChange(listState, query)

    fun closeSearch() {
        focus.clearFocus()
        query.clearText()
        searching = false
    }

    fun openRole(id: Long?) {
        focus.clearFocus()
        onOpenRole(id)
    }

    NavBackHandler(enabled = searching, onBack = ::closeSearch)
    LaunchedEffect(query.text) { vm.search(query.text.toString()) }
    LaunchedEffect(vm.deleted) {
        if (vm.deleted) {
            snackHost.showSnackbar(resources.getString(R.string.role_deleted))
            vm.onDeletedShown()
        }
    }

    // 是否显示功能说明对话框
    var showHelp by rememberSaveable { mutableStateOf(false) }

    val groups = result?.groups.orEmpty()
    val keyword = query.text.toString().trim()

    LazyLargeTopAppBarScaffold(
        title = stringResource(R.string.role_title),
        onNavigateBack = if (searching) ::closeSearch else onNavigateBack,
        listState = listState,
        hasStickyHeaders = true,
        useDefaultTopPadding = false,
        bottomContentPadding = 88.dp,
        isLoading = result == null,
        isEmpty = groups.isEmpty() && result?.keyword == keyword,
        emptyContent = {
            Text(
                text = stringResource(
                    if (keyword.isEmpty()) R.string.role_empty else R.string.role_search_no_result
                ),
                modifier = Modifier.align(Alignment.Center),
            )
        },
        searchField = if (searching) {
            {
                TopBarSearchField(
                    placeholder = stringResource(R.string.role_search_hint),
                    query = query,
                    onSubmit = { focus.clearFocus() },
                )
            }
        } else null,
        actions = {
            if (!searching) {
                IconButton(onClick = { searching = true }) {
                    Icon(Icons.Filled.Search, stringResource(R.string.role_search))
                }
            }
            IconButton(onClick = { showHelp = true }) {
                Icon(
                    painterResource(R.drawable.outline_help_24),
                    stringResource(R.string.a11y_role_help),
                )
            }
        },
        floatingActionButton = {
            PressableFab(onClick = { openRole(null) }) {
                Icon(Icons.Filled.Add, stringResource(R.string.role_add_title))
            }
        },
        snackHostState = { SnackbarHost(snackHost) },
    ) {
        groups.forEach { [relationship, roles] ->
            stickyHeader(key = relationship.name) {
                StickyHeaderPill(stringResource(relationship.titleRes), headerHazeState)
            }
            itemsIndexed(roles, key = { _, model -> model.role.roleId }) { index, model ->
                RoleCard(
                    model = model,
                    first = index == 0,
                    last = index == roles.lastIndex,
                    modifier = Modifier.hazeSource(headerHazeState),
                    onEdit = { openRole(model.role.roleId) },
                    onDelete = { pendingDelete = model.role },
                )
            }
        }
    }

    // 功能说明对话框
    if (showHelp) {
        MessageDialog(
            onDismiss = { showHelp = false },
            title = stringResource(R.string.role_help_title),
            message = stringResource(R.string.role_help_message),
            markdown = true,
            confirmTitle = stringResource(R.string.common_action_close),
            onCancel = null,
        )
    }

    // 删除对话框
    pendingDelete?.let { role ->
        MessageDialog(
            title = stringResource(R.string.role_delete_title),
            message = stringResource(R.string.role_delete_message, roleDisplayName(role.name, role.displayName)),
            confirmTitle = stringResource(R.string.common_action_delete),
            onDismiss = { pendingDelete = null },
            onConfirm = { vm.delete(role) },
        )
    }
    vm.error?.let { ExceptionDialog(onDismiss = vm::dismissError, message = it) }
}

@Composable
private fun RoleCard(
    model: RoleWithAliaUnionModel,
    first: Boolean,
    last: Boolean,
    modifier: Modifier = Modifier,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    val separator = stringResource(R.string.role_alias_separator)
    val aliases =
        remember(model, separator) { model.roleAliaList.joinToString(separator) { it.alia.trim() } }

    // TODO:可以考虑换为闪光骨架屏
    DeletableListCard(
        first = first,
        last = last,
        onOpen = onEdit,
        onDelete = onDelete,
        modifier = modifier,
        deleteLabel = R.string.common_action_delete,
    ) {
        Column(
            modifier = Modifier.padding(
                horizontal = Interval.DefaultPadding,
                vertical = 12.dp
            )
        ) {
            Text(
                text = roleDisplayName(model.role.name, model.role.displayName),
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = aliases.ifBlank { stringResource(R.string.role_alias_empty) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = model.role.identity.ifBlank { stringResource(R.string.role_identity_empty) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
        }
    }
}

@Preview(
    name = "List Light",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "List Night",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun RoleListPreview() {
    MaterialAppTheme {
        RoleListScreen(
            {},
            {}
        )
    }
}
