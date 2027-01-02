package com.wanderer.journal.ui.components.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.helpers.ChannelInfo
import com.wanderer.journal.helpers.NotificationHelper
import com.wanderer.journal.ui.components.dialogs.MessageDialog

@Composable
internal fun NotificationSettingsItem(channel: ChannelInfo) {
    val context = LocalContext.current
    val channelName = stringResource(channel.nameRes)
    var visible by remember { mutableStateOf(false) }
    SettingClickableItem(
        title = stringResource(R.string.notification_display_title),
        subtitle = stringResource(R.string.notification_display_subtitle, channelName),
        icon = ImageVector.vectorResource(R.drawable.outline_notification_settings_24),
        normalRadius = Radius.SingleArray,
        onClick = { visible = true }
    )
    if (visible) {
        MessageDialog(
            title = stringResource(R.string.notification_display_title),
            onDismiss = { visible = false },
            cancelTitle = stringResource(R.string.common_action_close),
            confirmTitle = stringResource(R.string.common_action_to_settings),
            onConfirm = { NotificationHelper.openSettings(context) },
            message = stringResource(R.string.notification_display_help)
        )
    }
}
