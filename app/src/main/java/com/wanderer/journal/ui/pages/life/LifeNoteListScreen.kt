package com.wanderer.journal.ui.pages.life

import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wanderer.journal.R
import com.wanderer.journal.data.save.db.entities.LifeNoteEntity
import com.wanderer.journal.data.save.db.services.LifeNoteService
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.PressableFab
import com.wanderer.journal.ui.components.input.ScrollToTopOnQueryChange
import com.wanderer.journal.ui.components.input.TopBarSearchField
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.back.NavBackHandler

@Composable
fun LifeNoteListScreen(
    onNavigateBack: () -> Unit,
    onOpenLifeNote: (Long?) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val vm = viewModel { LifeNoteListViewModel(LifeNoteService(context.applicationContext)) }
    val result by vm.notes.collectAsStateWithLifecycle()
    val notes = result.orEmpty()
    val query = vm.query
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val snackHost = remember { SnackbarHostState() }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<LifeNoteEntity?>(null) }

    ScrollToTopOnQueryChange(listState, query)

    fun closeSearch() {
        focus.clearFocus()
        vm.query = null
    }

    fun openNote(id: Long?) {
        focus.clearFocus()
        onOpenLifeNote(id)
    }

    NavBackHandler(enabled = query != null, onBack = ::closeSearch)
    LaunchedEffect(vm.deleted) {
        if (vm.deleted) {
            snackHost.showSnackbar(resources.getString(R.string.life_note_deleted))
            vm.onDeletedShown()
        }
    }

    LazyLargeTopAppBarScaffold(
        title = stringResource(R.string.life_note_title),
        onNavigateBack = if (query != null) ::closeSearch else onNavigateBack,
        listState = listState,
        bottomContentPadding = 88.dp,
        isLoading = result == null,
        isEmpty = notes.isEmpty(),
        emptyContent = {
            val message = if (query?.text.isNullOrBlank()) R.string.life_note_empty
                else R.string.life_note_search_no_result
            Text(stringResource(message), modifier = Modifier.align(Alignment.Center))
        },
        searchField = if (query != null) {
            {
                TopBarSearchField(
                    placeholder = stringResource(R.string.life_note_search_hint),
                    query = query,
                    onSubmit = { focus.clearFocus() },
                )
            }
        } else null,
        actions = {
            if (query == null) {
                IconButton(onClick = { vm.query = TextFieldState() }) {
                    Icon(Icons.Filled.Search, stringResource(R.string.life_note_search))
                }
            }
            IconButton(onClick = { showHelp = true }) {
                Icon(
                    painterResource(R.drawable.outline_help_24),
                    stringResource(R.string.a11y_life_note_help),
                )
            }
        },
        floatingActionButton = {
            PressableFab(onClick = { openNote(null) }) {
                Icon(Icons.Filled.Add, stringResource(R.string.life_note_add_title))
            }
        },
        snackHostState = { SnackbarHost(snackHost) },
    ) {
        itemsIndexed(notes, key = { _, item -> item.note.noteId }) { index, item ->
            val note = item.note
            LifeNoteCard(
                insight = note.insight,
                elaboration = note.elaboration,
                dateTime = note.dateTime,
                modificationCount = item.modificationCount,
                first = index == 0,
                last = index == notes.lastIndex,
                onOpen = { openNote(note.noteId) },
                onDelete = { pendingDelete = note },
            )
        }
    }

    if (showHelp) {
        MessageDialog(
            onDismiss = { showHelp = false },
            title = stringResource(R.string.life_note_help_title),
            message = stringResource(R.string.life_note_help_message),
            markdown = true,
            confirmTitle = stringResource(R.string.common_action_close),
            onCancel = null,
        )
    }
    pendingDelete?.let { note ->
        MessageDialog(
            title = stringResource(R.string.life_note_delete_title),
            message = stringResource(R.string.life_note_delete_message, note.insight),
            confirmTitle = stringResource(R.string.common_action_delete),
            onDismiss = { pendingDelete = null },
            onConfirm = { vm.delete(note) },
        )
    }
    vm.error?.let { ExceptionDialog(onDismiss = vm::dismissError, message = it) }
}
