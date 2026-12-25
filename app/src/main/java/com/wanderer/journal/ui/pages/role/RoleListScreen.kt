package com.wanderer.journal.ui.pages.role

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.MenuDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextRange
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.TextFieldValue
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.data.save.db.entities.RoleEntity
import com.wanderer.journal.data.save.db.entities.composite.union.RoleWithAliaUnionModel
import com.wanderer.journal.ui.components.FilledTextField
import com.wanderer.journal.ui.components.PressableCard
import com.wanderer.journal.ui.components.PressableFab
import com.wanderer.journal.ui.components.StickyHeaderPill
import com.wanderer.journal.ui.components.TouchPositionDropdownMenu
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import com.wanderer.journal.ui.navigation.back.NavBackHandler
import com.wanderer.journal.ui.theme.MaterialAppTheme
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun RoleListScreen(
    onNavigateBack: () -> Unit,
    onOpenRole: (Long?) -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val vm = viewModel { RoleListViewModel(context) }
    val result by vm.result.collectAsStateWithLifecycle()
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val hazeState = rememberHazeState()
    val snackHost = remember { SnackbarHostState() }
    var searching by rememberSaveable { mutableStateOf(false) }
    var query by rememberSaveable(stateSaver = TextFieldValue.Saver) { mutableStateOf(TextFieldValue()) }
    var pendingDelete by remember { mutableStateOf<RoleEntity?>(null) }

    fun changeQuery(value: TextFieldValue) {
        if (query.text != value.text) listState.requestScrollToItem(0)
        query = value
    }

    fun closeSearch() {
        focus.clearFocus()
        changeQuery(TextFieldValue())
        searching = false
    }

    fun openRole(id: Long?) {
        focus.clearFocus()
        if (id != null) vm.rememberSearch(query.text)
        onOpenRole(id)
    }

    NavBackHandler(enabled = searching, onBack = ::closeSearch)
    LaunchedEffect(query.text) { vm.search(query.text) }
    LaunchedEffect(vm.deleted) {
        if (vm.deleted) {
            snackHost.showSnackbar(context.getString(R.string.role_deleted))
            vm.onDeletedShown()
        }
    }

    // 是否显示功能说明对话框
    var showHelp by rememberSaveable { mutableStateOf(false) }

    Scaffold(
        modifier = if (searching) Modifier else Modifier.nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            RoleTopBar(
                title = R.string.role,
                hazeState = hazeState,
                scrollBehavior = scrollBehavior,
                onBack = if (searching) ::closeSearch else onNavigateBack,
                searchField = if (searching) {
                    {
                        RoleSearchField(
                            query = query,
                            onChange = ::changeQuery,
                            onSubmit = {
                                vm.rememberSearch(query.text)
                                focus.clearFocus()
                            },
                        )
                    }
                } else null,
            ) {
                if (!searching) {
                    IconButton(onClick = {
                        searching = true
                        if (vm.history.isNotEmpty()) listState.requestScrollToItem(0)
                    }) {
                        Icon(Icons.Filled.Search, stringResource(R.string.role_search))
                    }
                }

                IconButton(onClick = { showHelp = true }) {
                    Icon(
                        painterResource(R.drawable.outline_help_24),
                        stringResource(R.string.btn_of_explanation),
                    )
                }
            }
        },
        floatingActionButton = {
            PressableFab(onClick = { openRole(null) }) {
                Icon(Icons.Filled.Add, stringResource(R.string.add_role))
            }
        },
        snackbarHost = { SnackbarHost(snackHost) },
    ) { padding ->
        // 将顶栏高度留在列表外，确保 stickyHeader 始终停在顶栏正下方。
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(
                    start = padding.calculateStartPadding(LayoutDirection.Ltr),
                    end = padding.calculateEndPadding(LayoutDirection.Ltr),
                    top = padding.calculateTopPadding()
                )
                .consumeWindowInsets(padding)
                .imePadding(),
            contentAlignment = Alignment.Center,
        ) {
            val data = result
            val showHistory = searching && query.text.isBlank() && vm.history.isNotEmpty()
            if (data == null) {
                CircularProgressIndicator()
            } else if (data.groups.isEmpty() && !showHistory) {
                if (data.keyword == query.text.trim()) {
                    Text(stringResource(if (data.keyword.isEmpty()) R.string.no_role else R.string.role_search_no_result))
                }
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(horizontal = Interval.SidePadding),
                    state = listState,
                    contentPadding = PaddingValues(bottom = 88.dp),
                ) {
                    if (showHistory) {
                        item(key = "history") {
                            SearchHistory(
                                history = vm.history,
                                onSelect = {
                                    changeQuery(TextFieldValue(it, TextRange(it.length)))
                                    vm.rememberSearch(it)
                                    focus.clearFocus()
                                },
                                onRemove = vm::removeSearch,
                                onClear = vm::clearHistory,
                            )
                        }
                    }
                    data.groups.forEach { [relationship, roles] ->
                        stickyHeader(key = relationship.name) {
                            StickyHeaderPill(stringResource(relationship.titleRes), hazeState)
                        }
                        itemsIndexed(
                            roles,
                            key = { _, model -> model.role.roleId }) { index, model ->
                            RoleCard(
                                model = model,
                                first = index == 0,
                                last = index == roles.lastIndex,
                                modifier = Modifier.hazeSource(hazeState),
                                onEdit = { openRole(model.role.roleId) },
                                onDelete = { pendingDelete = model.role },
                            )
                        }
                    }
                }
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
            confirmTitle = stringResource(R.string.close),
            onCancel = null,
        )
    }

    // 删除对话框
    pendingDelete?.let { role ->
        MessageDialog(
            title = stringResource(R.string.delete_role),
            message = stringResource(R.string.role_delete_message, role.generateDisplayName()),
            confirmTitle = stringResource(R.string.delete),
            onDismiss = { pendingDelete = null },
            onConfirm = { vm.delete(role) },
        )
    }
    vm.error?.let { ExceptionDialog(onDismiss = vm::dismissError, message = it) }
}

@Composable
private fun RoleSearchField(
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
        placeholder = stringResource(R.string.role_search_hint),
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

@Composable
private fun SearchHistory(
    history: List<String>,
    onSelect: (String) -> Unit,
    onRemove: (String) -> Unit,
    onClear: () -> Unit,
) {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Text(
            text = stringResource(R.string.search_history),
            style = MaterialTheme.typography.titleMedium,
            modifier = Modifier.weight(1f),
        )
        TextButton(onClick = onClear) { Text(stringResource(R.string.clear_search_history)) }
    }
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        history.forEach { keyword ->
            InputChip(
                selected = false,
                onClick = { onSelect(keyword) },
                label = { Text(keyword, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                trailingIcon = {
                    IconButton(onClick = { onRemove(keyword) }, modifier = Modifier.size(24.dp)) {
                        Icon(
                            imageVector = Icons.Filled.Close,
                            contentDescription = stringResource(
                                R.string.role_remove_history,
                                keyword
                            ),
                            modifier = Modifier.size(16.dp),
                        )
                    }
                },
            )
        }
    }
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
    var expanded by remember { mutableStateOf(false) }
    var menuPosition by remember { mutableStateOf(Offset.Zero) }
    val separator = stringResource(R.string.role_alias_separator)
    val aliases =
        remember(model, separator) { model.roleAliaList.joinToString(separator) { it.alia.trim() } }

    Box(modifier = modifier.padding(top = Interval.AdjacentPadding)) {
        PressableCard(
            modifier = Modifier
                .fillMaxWidth(),
            normalRadius = when {
                first && last -> Radius.SingleArray
                first -> Radius.TopArray
                last -> Radius.BottomArray
                else -> Radius.MiddleArray
            },
            onClick = { onEdit() },
            onLongClick = {
                menuPosition = it
                expanded = true
            },
        ) {
            Column(
                modifier = Modifier.padding(
                    horizontal = Interval.DefaultPadding,
                    vertical = 12.dp
                )
            ) {
                Text(
                    text = model.role.generateDisplayName(),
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
        TouchPositionDropdownMenu(
            touchPosition = menuPosition,
            expanded = expanded,
            onDismissRequest = { expanded = false },
        ) {
            DropdownMenuItem(
                text = {
                    Text(
                        stringResource(R.string.delete_role),
                        color = MaterialTheme.colorScheme.error
                    )
                },
                leadingIcon = {
                    Icon(
                        painter = painterResource(R.drawable.outline_delete_24),
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.error
                    )
                },
                onClick = {
                    onDelete()
                    expanded = false
                },
                shape = MenuDefaults.standaloneItemShape
            )
        }
    }
}

@Preview(
    name = "Write Mode Light",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Write Mode Night",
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
