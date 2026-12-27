package com.wanderer.journal.ui.pages.life_note

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.selection.SelectionContainer
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.data.save.db.entities.LifeNoteHistoryEntity
import com.wanderer.journal.data.save.db.services.LifeNoteService
import com.wanderer.journal.ui.components.FormTextField
import com.wanderer.journal.ui.components.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.dialogs.DialogScaffold
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import com.wanderer.journal.ui.navigation.back.NavBackHandler

@Composable
fun LifeNoteInputScreen(
    lifeNoteId: Long?,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val vm = viewModel {
        LifeNoteInputViewModel(lifeNoteId, LifeNoteService(context), createSavedStateHandle())
    }
    val form = vm.form
    val history by vm.history.collectAsStateWithLifecycle()
    val isTop = LocalIsTopNavScreen.current
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val snackHost = remember { SnackbarHostState() }
    var focusInsight by remember { mutableStateOf(false) }
    var detail by remember { mutableStateOf<LifeNoteHistoryEntity?>(null) }
    var pendingDelete by remember { mutableStateOf<LifeNoteHistoryEntity?>(null) }

    NavBackHandler(enabled = vm.saving) {}
    LaunchedEffect(vm.saved, isTop) {
        if (vm.saved && isTop) {
            val message = if (lifeNoteId == null) R.string.life_note_created else R.string.life_note_updated
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            onNavigateBack()
        }
    }
    LaunchedEffect(vm.historyDeleted) {
        if (vm.historyDeleted) {
            snackHost.showSnackbar(context.getString(R.string.life_note_history_deleted))
            vm.onHistoryDeletedShown()
        }
    }

    Box(modifier = Modifier.imePadding()) {
        LazyLargeTopAppBarScaffold(
            title = stringResource(if (lifeNoteId == null) R.string.add_life_note else R.string.modify_life_note),
            onNavigateBack = { if (!vm.saving) onNavigateBack() },
            listState = listState,
            isLoading = form == null,
            bottomContentPadding = Interval.DefaultPadding,
            snackHostState = { SnackbarHost(snackHost) },
            actions = {
                IconButton(
                    enabled = form != null && !vm.saving && !vm.saved,
                    onClick = {
                        if (form?.insight.isNullOrBlank()) {
                            listState.requestScrollToItem(0)
                            focusInsight = true
                        } else {
                            focus.clearFocus()
                            vm.save()
                        }
                    },
                ) {
                    if (vm.saving) {
                        CircularProgressIndicator(modifier = Modifier.size(24.dp))
                    } else {
                        Icon(Icons.Filled.Check, stringResource(R.string.btn_save))
                    }
                }
            },
        ) {
            if (form == null) return@LazyLargeTopAppBarScaffold
            item(key = "form") {
                LifeNoteFields(
                    form = form,
                    onChange = vm::updateForm,
                    enabled = !vm.saving && !vm.saved,
                    focusInsight = focusInsight,
                    onFocusHandled = { focusInsight = false },
                )
            }
            if (history.isNotEmpty()) {
                item(key = "history") {
                    HorizontalDivider(Modifier.padding(vertical = Interval.DefaultPadding))
                    Text(
                        text = stringResource(R.string.modify_history_record),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.fillMaxWidth().padding(bottom = 8.dp),
                    )
                }
                itemsIndexed(history, key = { _, record -> record.historyId }) { index, record ->
                    LifeNoteCard(
                        insight = record.insight,
                        elaboration = record.elaboration,
                        dateTime = record.updateDateTime,
                        first = index == 0,
                        last = index == history.lastIndex,
                        onOpen = {
                            focus.clearFocus()
                            detail = record
                        },
                        onDelete = { pendingDelete = record },
                    )
                }
            }
        }
    }

    if (!isTop) return
    detail?.let { record ->
        LifeNoteHistoryDialog(record, onDismiss = { detail = null })
    }
    pendingDelete?.let { record ->
        MessageDialog(
            title = stringResource(R.string.delete_life_note_history),
            message = stringResource(R.string.life_note_history_delete_message),
            confirmTitle = stringResource(R.string.delete),
            onConfirm = { vm.deleteHistory(record) },
            onDismiss = { pendingDelete = null },
        )
    }
    if (vm.missing) {
        MessageDialog(
            title = stringResource(R.string.modify_life_note),
            message = stringResource(R.string.life_note_missing),
            confirmTitle = stringResource(R.string.close),
            onCancel = null,
            onDismiss = onNavigateBack,
        )
    }
    vm.error?.let { message ->
        ExceptionDialog(
            message = message,
            onDismiss = {
                vm.dismissError()
                if (form == null) onNavigateBack()
            },
        )
    }
}

@Composable
private fun LifeNoteFields(
    form: LifeNoteForm,
    onChange: (LifeNoteForm) -> Unit,
    enabled: Boolean,
    focusInsight: Boolean,
    onFocusHandled: () -> Unit,
) {
    val requester = remember { FocusRequester() }
    var submitted by rememberSaveable { mutableStateOf(false) }

    // 从历史列表滚回后，等输入框重新进入组合再请求焦点。
    if (focusInsight) {
        LaunchedEffect(Unit) {
            submitted = true
            requester.requestFocus()
            onFocusHandled()
        }
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        FormTextField(
            value = form.insight,
            onChange = { onChange(form.copy(insight = it)) },
            label = R.string.life_note_insight,
            hint = R.string.life_note_insight_helper,
            error = if (form.insight.isBlank()) R.string.life_note_insight_required else null,
            submitted = submitted,
            modifier = Modifier.focusRequester(requester),
            enabled = enabled,
        )
        FormTextField(
            value = form.elaboration,
            onChange = { onChange(form.copy(elaboration = it)) },
            label = R.string.life_note_elaboration,
            hint = R.string.life_note_elaboration_helper,
            enabled = enabled,
            singleLine = false,
        )
    }
}

@Composable
private fun LifeNoteHistoryDialog(record: LifeNoteHistoryEntity, onDismiss: () -> Unit) {
    DialogScaffold(
        title = stringResource(R.string.life_note_history_detail),
        confirmTitle = stringResource(R.string.close),
        onCancel = null,
        onDismiss = onDismiss,
    ) {
        SelectionContainer {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(stringResource(R.string.life_note_insight), style = MaterialTheme.typography.titleSmall)
                Text(record.insight)
                Text(stringResource(R.string.life_note_elaboration), style = MaterialTheme.typography.titleSmall)
                Text(record.elaboration.ifBlank { stringResource(R.string.life_note_no_elaboration) })
                Text(stringResource(R.string.time), style = MaterialTheme.typography.titleSmall)
                Text(lifeNoteTime(record.updateDateTime))
            }
        }
    }
}
