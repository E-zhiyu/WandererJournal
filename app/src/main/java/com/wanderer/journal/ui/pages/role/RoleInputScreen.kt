package com.wanderer.journal.ui.pages.role

import android.widget.Toast
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExposedDropdownMenu
import androidx.compose.material3.ExposedDropdownMenuAnchorType
import androidx.compose.material3.ExposedDropdownMenuBox
import androidx.compose.material3.ExposedDropdownMenuDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.input.nestedscroll.nestedScroll
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.auxiliary.enums.text.RoleRelationship
import com.wanderer.journal.data.save.db.services.RoleService
import com.wanderer.journal.ui.components.BlurLargeTopAppBar
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import com.wanderer.journal.ui.navigation.back.NavBackHandler
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun RoleInputScreen(roleId: Long?, onNavigateBack: () -> Unit) {
    val context = LocalContext.current.applicationContext
    val vm =
        viewModel { RoleInputViewModel(roleId, RoleService(context), createSavedStateHandle()) }
    val form = vm.form
    val focus = LocalFocusManager.current
    val isTop = LocalIsTopNavScreen.current
    val scrollBehavior = TopAppBarDefaults.exitUntilCollapsedScrollBehavior()
    val hazeState = rememberHazeState()
    val nameFocus = remember { FocusRequester() }
    val displayNameFocus = remember { FocusRequester() }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var addingAlias by rememberSaveable { mutableStateOf(false) }

    NavBackHandler(enabled = vm.saving) {}
    LaunchedEffect(vm.saved, isTop) {
        if (vm.saved && isTop) {
            val message = if (roleId == null) R.string.role_created else R.string.role_updated
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            onNavigateBack()
        }
    }

    Scaffold(
        modifier = Modifier
            .imePadding()
            .nestedScroll(scrollBehavior.nestedScrollConnection),
        topBar = {
            BlurLargeTopAppBar(
                title = stringResource(if (roleId == null) R.string.add_role else R.string.modify_role),
                hazeState = hazeState,
                scrollBehavior = scrollBehavior,
                onNavigateBack = onNavigateBack,
            ) {
                IconButton(
                    enabled = form != null && !vm.saving && !vm.saved,
                    onClick = {
                        if (form == null) return@IconButton
                        submitted = true
                        when {
                            form.nameError != null -> nameFocus.requestFocus()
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
                        Icon(Icons.Filled.Check, stringResource(R.string.btn_save))
                    }
                }
            }
        },
    ) { padding ->
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
            if (form == null) {
                CircularProgressIndicator(modifier = Modifier.align(Alignment.Center))
            } else {
                Column(
                    modifier = Modifier
                        .widthIn(max = 640.dp)
                        .fillMaxWidth()
                        .hazeSource(hazeState)
                        .verticalScroll(rememberScrollState())
                        .padding(padding)
                        .padding(
                            horizontal = Interval.SidePadding,
                            vertical = Interval.DefaultPadding
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    RoleTextField(
                        value = form.name,
                        onChange = { vm.update(form.copy(name = it)) },
                        label = R.string.name,
                        hint = R.string.role_name_helper,
                        error = form.nameError,
                        submitted = submitted,
                        modifier = Modifier.focusRequester(nameFocus),
                    )
                    RoleTextField(
                        value = form.displayName,
                        onChange = { vm.update(form.copy(displayName = it)) },
                        label = R.string.display_name,
                        hint = R.string.role_display_name_helper,
                        error = form.displayNameError,
                        submitted = submitted,
                        modifier = Modifier.focusRequester(displayNameFocus),
                    )
                    RoleTextField(
                        value = form.identity,
                        onChange = { vm.update(form.copy(identity = it)) },
                        label = R.string.identity,
                        hint = R.string.role_identity_helper,
                    )
                    RoleTextField(
                        value = form.impression,
                        onChange = { vm.update(form.copy(impression = it)) },
                        label = R.string.impression,
                        hint = R.string.role_impression_helper,
                        singleLine = false,
                    )
                    RelationshipField(
                        relationship = form.relationship,
                        onSelect = { vm.update(form.copy(relationship = it)) },
                    )
                    AliasEditor(
                        aliases = form.aliases,
                        onAdd = {
                            focus.clearFocus()
                            addingAlias = true
                        },
                        onRemove = { vm.update(form.copy(aliases = form.aliases - it)) },
                    )
                }
            }
        }
    }

    if (!isTop) return
    if (addingAlias && form != null) {
        AddAliasDialog(
            form = form,
            onDismiss = { addingAlias = false },
            onAdd = {
                vm.update(form.copy(aliases = form.aliases + it))
                addingAlias = false
            },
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
            title = stringResource(R.string.modify_role),
            message = stringResource(R.string.role_missing),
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
private fun RoleTextField(
    value: String,
    onChange: (String) -> Unit,
    @StringRes label: Int,
    @StringRes hint: Int,
    modifier: Modifier = Modifier,
    @StringRes error: Int? = null,
    submitted: Boolean = false,
    singleLine: Boolean = true,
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
        isError = showError,
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else 5,
        keyboardOptions = if (singleLine) KeyboardOptions(imeAction = ImeAction.Next) else KeyboardOptions.Default,
        shape = Radius.Single,
    )
}

@Composable
private fun RelationshipField(
    relationship: RoleRelationship,
    onSelect: (RoleRelationship) -> Unit,
) {
    var expanded by remember { mutableStateOf(false) }
    ExposedDropdownMenuBox(expanded = expanded, onExpandedChange = { expanded = it }) {
        OutlinedTextField(
            modifier = Modifier
                .fillMaxWidth()
                .menuAnchor(ExposedDropdownMenuAnchorType.PrimaryNotEditable),
            value = stringResource(relationship.titleRes),
            onValueChange = {},
            readOnly = true,
            singleLine = true,
            label = { Text(stringResource(R.string.role_relationship)) },
            supportingText = { Text(stringResource(R.string.role_relationship_helper)) },
            trailingIcon = { ExposedDropdownMenuDefaults.TrailingIcon(expanded = expanded) },
            shape = Radius.Single,
        )
        ExposedDropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            RoleRelationship.entries.asReversed().forEach { item ->
                DropdownMenuItem(
                    text = { Text(stringResource(item.titleRes)) },
                    trailingIcon = { if (relationship == item) Icon(Icons.Filled.Check, null) },
                    onClick = {
                        onSelect(item)
                        expanded = false
                    },
                )
            }
        }
    }
}

@Composable
private fun AliasEditor(aliases: List<String>, onAdd: () -> Unit, onRemove: (String) -> Unit) {
    Column {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = stringResource(R.string.role_alia),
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

@Composable
private fun AddAliasDialog(form: RoleForm, onDismiss: () -> Unit, onAdd: (String) -> Unit) {
    var value by rememberSaveable { mutableStateOf("") }
    var submitted by rememberSaveable { mutableStateOf(false) }
    val error = form.aliasError(value)
    val requester = remember { FocusRequester() }
    fun submit() {
        submitted = true
        if (error == null) onAdd(value.trim())
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.role_add_alias)) },
        text = {
            LaunchedEffect(Unit) { requester.requestFocus() }
            OutlinedTextField(
                modifier = Modifier
                    .fillMaxWidth()
                    .focusRequester(requester),
                value = value,
                onValueChange = { value = it },
                label = { Text(stringResource(R.string.role_alias)) },
                singleLine = true,
                isError = submitted && error != null,
                supportingText = { if (submitted && error != null) Text(stringResource(error)) },
                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                keyboardActions = KeyboardActions(onDone = { submit() }),
                shape = Radius.Single,
            )
        },
        confirmButton = {
            TextButton(onClick = ::submit) { Text(stringResource(R.string.confirm)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.cancel)) }
        },
    )
}
