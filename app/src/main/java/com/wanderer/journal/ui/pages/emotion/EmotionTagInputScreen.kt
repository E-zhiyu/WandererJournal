package com.wanderer.journal.ui.pages.emotion

import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.enums.types.EmotionType
import com.wanderer.journal.data.save.db.services.EmotionTagService
import com.wanderer.journal.ui.components.FormDropdownField
import com.wanderer.journal.ui.components.FormTextField
import com.wanderer.journal.ui.components.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.back.LocalIsTopNavScreen
import com.wanderer.journal.ui.navigation.back.NavBackHandler

@Composable
fun EmotionTagInputScreen(
    emotionId: Long?,
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current.applicationContext
    val vm = viewModel {
        EmotionTagInputViewModel(emotionId, EmotionTagService(context), createSavedStateHandle())
    }
    val form = vm.form
    val isTop = LocalIsTopNavScreen.current
    val focus = LocalFocusManager.current
    val nameFocus = remember { FocusRequester() }
    var submitted by rememberSaveable { mutableStateOf(false) }
    var initialFocus by rememberSaveable { mutableStateOf(true) }
    val enabled = !vm.saving && !vm.saved && !vm.missing

    NavBackHandler(enabled = vm.saving) {}
    LaunchedEffect(vm.saved, isTop) {
        if (vm.saved && isTop) {
            val message = if (emotionId == null) R.string.emotion_tag_created else R.string.emotion_tag_updated
            Toast.makeText(context, message, Toast.LENGTH_SHORT).show()
            onNavigateBack()
        }
    }

    Box(modifier = Modifier.imePadding()) {
        LazyLargeTopAppBarScaffold(
            title = stringResource(if (emotionId == null) R.string.add_emotion_tag else R.string.modify_emotion_tag),
            onNavigateBack = { if (!vm.saving && !vm.saved) onNavigateBack() },
            isLoading = form == null,
            bottomContentPadding = Interval.DefaultPadding,
            actions = {
                IconButton(
                    enabled = form != null && enabled,
                    onClick = {
                        if (form == null) return@IconButton
                        submitted = true
                        if (form.nameError != null) {
                            nameFocus.requestFocus()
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
            item {
                if (initialFocus && isTop && enabled) {
                    LaunchedEffect(Unit) {
                        nameFocus.requestFocus()
                        initialFocus = false
                    }
                }
                Column(
                    modifier = Modifier.widthIn(max = 640.dp).fillMaxWidth(),
                    verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    FormTextField(
                        value = form.name,
                        onChange = { vm.updateForm(form.copy(name = it)) },
                        label = R.string.name,
                        hint = R.string.emotion_tag_name_helper,
                        error = form.nameError,
                        submitted = submitted,
                        modifier = Modifier.focusRequester(nameFocus),
                        enabled = enabled,
                    )
                    FormTextField(
                        value = form.description,
                        onChange = { vm.updateForm(form.copy(description = it)) },
                        label = R.string.emotion_tag_description,
                        hint = R.string.emotion_tag_description_helper,
                        enabled = enabled,
                    )
                    FormDropdownField(
                        value = form.type,
                        options = EmotionType.entries,
                        titleRes = { it.titleRes },
                        label = R.string.emotion_type,
                        hint = R.string.emotion_type_helper,
                        enabled = enabled,
                        onSelect = { vm.updateForm(form.copy(type = it)) },
                    )
                }
            }
        }
    }

    if (!isTop) return
    if (vm.missing) {
        MessageDialog(
            title = stringResource(R.string.modify_emotion_tag),
            message = stringResource(R.string.emotion_tag_missing),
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
