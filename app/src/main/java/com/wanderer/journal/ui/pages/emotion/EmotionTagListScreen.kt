package com.wanderer.journal.ui.pages.emotion

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.input.TextFieldState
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
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.data.save.db.entities.composite.UsedEmotionTagUnionModel
import com.wanderer.journal.data.save.db.services.EmotionTagService
import com.wanderer.journal.ui.components.DeletableListCard
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.PressableFab
import com.wanderer.journal.ui.components.input.ScrollToTopOnQueryChange
import com.wanderer.journal.ui.components.StickyHeaderPill
import com.wanderer.journal.ui.components.input.TopBarSearchField
import com.wanderer.journal.ui.components.dialogs.ExceptionDialog
import com.wanderer.journal.ui.components.dialogs.MessageDialog
import com.wanderer.journal.ui.navigation.back.NavBackHandler
import dev.chrisbanes.haze.hazeSource
import dev.chrisbanes.haze.rememberHazeState

@Composable
fun EmotionTagListScreen(
    onNavigateBack: () -> Unit,
    onOpenEmotionTag: (Long?) -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val vm = viewModel { EmotionTagListViewModel(EmotionTagService(context.applicationContext)) }
    val result by vm.result.collectAsStateWithLifecycle()
    val groups = result?.groups.orEmpty()
    val query = vm.query
    val keyword = query?.text?.toString().orEmpty().trim()
    val headerHazeState = rememberHazeState()
    val focus = LocalFocusManager.current
    val listState = rememberLazyListState()
    val snackHost = remember { SnackbarHostState() }
    var showHelp by rememberSaveable { mutableStateOf(false) }
    var pendingDelete by remember { mutableStateOf<UsedEmotionTagUnionModel?>(null) }

    ScrollToTopOnQueryChange(listState, query)

    fun closeSearch() {
        focus.clearFocus()
        vm.query = null
    }

    fun openTag(id: Long?) {
        focus.clearFocus()
        onOpenEmotionTag(id)
    }

    NavBackHandler(enabled = query != null, onBack = ::closeSearch)
    LaunchedEffect(vm.deleted) {
        if (vm.deleted) {
            snackHost.showSnackbar(resources.getString(R.string.emotion_tag_deleted))
            vm.onDeletedShown()
        }
    }

    LazyLargeTopAppBarScaffold(
        title = stringResource(R.string.emotion_tag_title),
        onNavigateBack = if (query != null) ::closeSearch else onNavigateBack,
        listState = listState,
        hasStickyHeaders = true,
        useDefaultTopPadding = false,
        bottomContentPadding = 88.dp,
        isLoading = result == null,
        isEmpty = groups.isEmpty() && result?.keyword == keyword,
        emptyContent = {
            val message = if (keyword.isEmpty()) {
                R.string.emotion_tag_empty
            } else {
                R.string.emotion_tag_search_no_result
            }
            Text(stringResource(message), modifier = Modifier.align(Alignment.Center))
        },
        searchField = if (query != null) {
            {
                TopBarSearchField(
                    placeholder = stringResource(R.string.emotion_tag_search_hint),
                    query = query,
                    onSubmit = { focus.clearFocus() },
                )
            }
        } else null,
        actions = {
            if (query == null) {
                IconButton(onClick = { vm.query = TextFieldState() }) {
                    Icon(Icons.Filled.Search, stringResource(R.string.emotion_tag_search))
                }
            }
            IconButton(onClick = { showHelp = true }) {
                Icon(
                    painterResource(R.drawable.outline_help_24),
                    stringResource(R.string.a11y_emotion_tag_help),
                )
            }
        },
        floatingActionButton = {
            PressableFab(onClick = { openTag(null) }) {
                Icon(Icons.Filled.Add, stringResource(R.string.emotion_tag_add_title))
            }
        },
        snackHostState = { SnackbarHost(snackHost) },
    ) {
        groups.forEach { [type, tags] ->
            stickyHeader(key = type.name) {
                StickyHeaderPill(stringResource(type.titleRes), headerHazeState)
            }
            itemsIndexed(tags, key = { _, model -> model.emotionTag.emotionId }) { index, model ->
                DeletableListCard(
                    first = index == 0,
                    last = index == tags.lastIndex,
                    onOpen = { openTag(model.emotionTag.emotionId) },
                    onDelete = { pendingDelete = model },
                    modifier = Modifier.hazeSource(headerHazeState),
                    deleteLabel = R.string.common_action_delete,
                ) {
                    EmotionTagCardContent(model)
                }
            }
        }
    }

    if (showHelp) {
        MessageDialog(
            onDismiss = { showHelp = false },
            title = stringResource(R.string.emotion_tag_help_title),
            message = stringResource(R.string.emotion_tag_help_message),
            markdown = true,
            confirmTitle = stringResource(R.string.common_action_close),
            onCancel = null,
        )
    }
    pendingDelete?.let { model ->
        val tag = model.emotionTag
        MessageDialog(
            title = stringResource(R.string.emotion_tag_delete_title),
            message = if (model.useCount == 0) {
                stringResource(R.string.emotion_tag_delete_unused, tag.name)
            } else {
                stringResource(R.string.emotion_tag_delete_used, tag.name, model.useCount)
            },
            confirmTitle = stringResource(R.string.common_action_delete),
            onDismiss = { pendingDelete = null },
            onConfirm = { vm.delete(tag) },
        )
    }
    vm.error?.let { ExceptionDialog(onDismiss = vm::dismissError, message = it) }
}

@Composable
private fun EmotionTagCardContent(model: UsedEmotionTagUnionModel) {
    val tag = model.emotionTag
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = Interval.DefaultPadding, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = tag.name,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            Text(
                text = tag.description.ifBlank { stringResource(R.string.emotion_tag_no_description) },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.outline,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        Text(
            text = if (model.useCount == 0) {
                stringResource(R.string.emotion_tag_unused)
            } else {
                stringResource(R.string.emotion_tag_use_count, model.useCount)
            },
            style = MaterialTheme.typography.labelLarge,
            color = if (model.useCount == 0) MaterialTheme.colorScheme.outline else MaterialTheme.colorScheme.primary,
        )
    }
}
