package com.wanderer.journal.ui.components.settings

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.helpers.ChannelInfo
import com.wanderer.journal.helpers.NotificationHelper
import com.wanderer.journal.ui.components.dialogs.MessageDialog

@Composable
internal fun NotificationSettingsItem(channel: ChannelInfo) {
    val context = LocalContext.current
    val channelName = stringResource(
        when (channel) {
            ChannelInfo.DIARY_ALARM -> R.string.diary_alarm
            ChannelInfo.BACKUP_AND_RESTORE -> R.string.backup_and_restore
        }
    )
    var visible by remember { mutableStateOf(false) }
    SettingClickableItem(
        title = stringResource(R.string.notification_display),
        subtitle = stringResource(R.string.notification_display_subtitle, channelName),
        icon = Icons.Outlined.Notifications,
        normalRadius = Radius.SingleArray,
        onClick = { visible = true }
    )
    if (visible) {
        MessageDialog(
            title = stringResource(R.string.notification_display),
            onDismiss = { visible = false },
            cancelTitle = stringResource(R.string.close),
            confirmTitle = stringResource(R.string.to_settings),
            onConfirm = { NotificationHelper.openSettings(context) },
            message = stringResource(R.string.notification_display_help)
        )
    }
}
