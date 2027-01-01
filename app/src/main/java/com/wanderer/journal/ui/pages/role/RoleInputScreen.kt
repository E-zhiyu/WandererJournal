package com.wanderer.journal.ui.pages.role

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.data.save.db.services.RoleService
import com.wanderer.journal.ui.components.input.FormDropdownField
import com.wanderer.journal.ui.components.input.FormTextField
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.dialogs.EditTextDialog
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.back.NavBackHandler

@Composable
fun RoleInputScreen(roleId: Long?, onNavigateBack: () -> Unit) {
    val context = LocalContext.current
    val vm =
        viewModel { RoleInputViewModel(roleId, RoleService(context.applicationContext), createSavedStateHandle()) }
    val form = vm.form
    val focus = LocalFocusManager.current
    val requester = remember { FocusRequester() }
    val displayNameFocus = remember { FocusRequester() }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var addingAlias by rememberSaveable { mutableStateOf(false) }

    NavBackHandler(enabled = vm.saving) {}
    LaunchedEffect(vm.saved) {
        if (vm.saved) {
            val message = if (roleId == null) R.string.role_created else R.string.role_updated
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            onNavigateBack()
        }
    }

    LazyLargeTopAppBarScaffold(
        modifier = Modifier.imePadding(),
        title = stringResource(if (roleId == null) R.string.role_add_title else R.string.role_modify_title),
        onNavigateBack = { if (!vm.saving && !vm.saved) onNavigateBack() },
        isLoading = form == null,
        bottomContentPadding = Interval.DefaultPadding,
        actions = {
            IconButton(
                enabled = form != null && !vm.saving && !vm.saved,
                onClick = {
                    if (form == null) return@IconButton
                    submitted = true
                    when {
                        form.nameError != null -> requester.requestFocus()
                        form.displayNameError != null -> displayNameFocus.requestFocus()
                        else -> {
                            focus.clearFocus()
                            vm.save()
                        }
                    }
                },
            ) {
                if (vm.saving) {
                    CircularProgressIndicator(modifier = Modifier.size(24.dp))
                } else {
                    Icon(Icons.Filled.Check, stringResource(R.string.a11y_save_role))
                }
            }
        },
    ) {
        if (form == null) return@LazyLargeTopAppBarScaffold
        item {
            Column(
                modifier = Modifier
                    .widthIn(max = 640.dp)
                    .fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                // 进入界面时申请焦点
                LaunchedEffect(Unit) {
                    requester.requestFocus()
                }

                FormTextField(
                    value = form.name,
                    onChange = { vm.updateForm(form.copy(name = it)) },
                    label = R.string.common_label_name,
                    hint = R.string.role_name_helper,
                    error = form.nameError,
                    submitted = submitted,
                    modifier = Modifier.focusRequester(requester),
                )
                FormTextField(
                    value = form.displayName,
                    onChange = { vm.updateForm(form.copy(displayName = it)) },
                    label = R.string.role_display_name_label,
                    hint = R.string.role_display_name_helper,
                    error = form.displayNameError,
                    submitted = submitted,
                    modifier = Modifier.focusRequester(displayNameFocus),
                )
                FormTextField(
                    value = form.identity,
                    onChange = { vm.updateForm(form.copy(identity = it)) },
                    label = R.string.role_identity_label,
                    hint = R.string.role_identity_helper,
                )
                FormTextField(
                    value = form.impression,
                    onChange = { vm.updateForm(form.copy(impression = it)) },
                    label = R.string.role_impression_label,
                    hint = R.string.role_impression_helper,
                    singleLine = false,
                )
                FormDropdownField(
                    value = form.relationship,
                    options = RoleRelationship.entries.asReversed(),
                    titleRes = { it.titleRes },
                    label = R.string.role_relationship,
                    hint = R.string.role_relationship_helper,
                    onSelect = { vm.updateForm(form.copy(relationship = it)) },
                )
                AliasEditor(
                    aliases = form.aliases,
                    onAdd = {
                        focus.clearFocus()
                        addingAlias = true
                    },
                    onRemove = { vm.updateForm(form.copy(aliases = form.aliases - it)) },
                )
            }
        }
    }

    if (addingAlias && form != null) {
        EditTextDialog(
            title = stringResource(R.string.role_add_alias),
            label = stringResource(R.string.role_alias),
            helpText = stringResource(R.string.role_alias_hint),
            errorMessage = { input -> form.aliasError(input)?.let { stringResource(it) } },
            onConfirm = { alias ->
                vm.updateForm(form.copy(aliases = form.aliases + alias.trim()))
            },
            onDismiss = { addingAlias = false },
        )
    }
    if (vm.duplicateCount > 0) {
        MessageDialog(
            title = stringResource(R.string.role_duplicate_title),
            message = stringResource(R.string.role_duplicate_message, vm.duplicateCount),
            onConfirm = { vm.save(confirmedDuplicate = true) },
            onDismiss = vm::dismissDuplicate,
        )
    }
    if (vm.missing) {
        MessageDialog(
            title = stringResource(R.string.role_modify_title),
            message = stringResource(R.string.role_missing),
            confirmTitle = stringResource(R.string.common_action_close),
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
private fun AliasEditor(aliases: List<String>, onAdd: () -> Unit, onRemove: (String) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.role_alias_label),
                style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.weight(1f),
            )
            TextButton(onClick = onAdd) {
                Icon(Icons.Filled.Add, null)
                Text(stringResource(R.string.role_add_alias))
            }
        }
        if (aliases.isEmpty()) {
            Text(
                text = stringResource(R.string.role_alias_hint),
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        } else {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                aliases.forEach { alias ->
                    InputChip(
                        selected = false,
                        onClick = { onRemove(alias) },
                        label = { Text(alias, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                        trailingIcon = {
                            Icon(
                                Icons.Filled.Close,
                                stringResource(R.string.role_remove_alias, alias),
                                modifier = Modifier.size(18.dp),
                            )
                        },
                    )
                }
            }
        }
    }
}
