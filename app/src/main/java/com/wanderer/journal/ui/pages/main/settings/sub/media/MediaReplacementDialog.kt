package com.wanderer.journal.ui.pages.main.settings.sub.media

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Radius

@Composable
internal fun MediaReplacementDialog(
    state: ReplacementState,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    // 只允许提交已经成功解码并显示的候选图。
    var loaded by remember(state.preview) { mutableStateOf<Boolean?>(null) }
    AlertDialog(
        onDismissRequest = { if (!state.saving) onDismiss() },
        title = { Text(stringResource(R.string.media_replace_title)) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Box(
                    modifier = Modifier.fillMaxWidth().height(208.dp).clip(RoundedCornerShape(Radius.Small)),
                    contentAlignment = Alignment.Center,
                ) {
                    if (state.preview != null) {
                        AsyncImage(
                            model = state.preview,
                            modifier = Modifier.matchParentSize(),
                            contentDescription = stringResource(R.string.a11y_media_file, state.outputName),
                            contentScale = ContentScale.Fit,
                            onSuccess = { loaded = true },
                            onError = { loaded = false },
                        )
                    }
                    if (loaded == null) CircularProgressIndicator()
                    if (loaded == false) {
                        Text(stringResource(R.string.media_replace_preview_failed), color = MaterialTheme.colorScheme.error)
                    }
                }
                if (loaded == true) {
                    Text(stringResource(R.string.media_replace_message, state.originalName, state.outputName))
                }
            }
        },
        confirmButton = {
            TextButton(enabled = loaded == true && !state.saving, onClick = onConfirm) {
                Text(stringResource(if (state.saving) R.string.media_replacing else R.string.media_replace_confirm))
            }
        },
        dismissButton = {
            TextButton(enabled = !state.saving, onClick = onDismiss) {
                Text(stringResource(R.string.common_action_cancel))
            }
        },
    )
}
