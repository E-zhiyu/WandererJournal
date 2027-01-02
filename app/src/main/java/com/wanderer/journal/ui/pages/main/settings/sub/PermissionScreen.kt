package com.wanderer.journal.ui.pages.main.settings.sub

import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.provider.Settings
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.res.vectorResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.hjq.permissions.XXPermissions
import com.hjq.permissions.permission.PermissionLists
import com.hjq.permissions.permission.base.IPermission
import com.mikepenz.markdown.m3.Markdown
import com.wanderer.journal.R
import com.wanderer.journal.WandererJournal
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.helpers.ChannelInfo
import com.wanderer.journal.helpers.NotificationHelper
import com.wanderer.journal.helpers.PermissionDoNotShowAgainEvent
import com.wanderer.journal.helpers.PermissionRequest
import com.wanderer.journal.helpers.isAutoStartDefined
import com.wanderer.journal.helpers.requestAutoStartPermission
import com.wanderer.journal.ui.components.screen.LazyLargeTopAppBarScaffold
import com.wanderer.journal.ui.components.dialogs.PermissionExplanationDialog
import com.wanderer.journal.ui.components.settings.NotificationSettingsItem
import com.wanderer.journal.ui.components.settings.SettingClickableItem
import com.wanderer.journal.ui.components.settings.TipTitle
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

// 权限授予状态
class PermissionState(
    val camera: Boolean,
    val notification: Boolean,
    val battery: Boolean,
    val alarm: Boolean,
    val fineLocation: Boolean,
    val coarseLocation: Boolean
)

private val mutablePermissionStatesFlow = MutableStateFlow<PermissionState?>(null)
private val permissionStates: StateFlow<PermissionState?> =
    mutablePermissionStatesFlow.asStateFlow()
private val snackMessageChannel = Channel<String>(Channel.BUFFERED) // Snackbar 一次性文本频道

@Composable
fun PermissionScreen(
    onNavigateBack: () -> Unit,
) {
    val context = LocalContext.current
    val resources = LocalResources.current
    val scope = rememberCoroutineScope()

    // Snackbar
    val snackHostState = remember { SnackbarHostState() }
    LaunchedEffect(Unit) {
        for (message in snackMessageChannel) {
            if (message.isNotEmpty()) {
                snackHostState.showSnackbar(message)
            }
        }
    }

    // 权限解释对话框
    var permissionRequest by remember { mutableStateOf<PermissionRequest?>(null) }

    // 权限申请被拒绝的对话框
    var permissionDoNotShowAgainEvent by remember {
        mutableStateOf<PermissionDoNotShowAgainEvent?>(null)
    }

    // 权限申请通用回调
    val doNotShowAgainMessage = stringResource(R.string.permission_dont_show_again_message)
    val allGrantedCallback: (List<IPermission>) -> Unit = {
        sendSnackMessage(scope, resources.getString(R.string.permission_granted))
    }
    val requestedCallback: (List<IPermission>, List<IPermission>) -> Unit = { grantedList, _ ->
        if (grantedList.isNotEmpty()) {
            sendSnackMessage(scope, resources.getString(R.string.permission_granted))
        } else {
            sendSnackMessage(scope, resources.getString(R.string.permission_denied))
        }
    }

    // 界面可见时刷新权限授予情况
    val grantedText = stringResource(R.string.permission_state_granted)
    val notGrantedText = stringResource(R.string.permission_state_not_granted)
    val permissionStates by permissionStates.collectAsStateWithLifecycle()
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME, LocalLifecycleOwner.current) {
        refreshPermissionStates(context)
    }

    LazyLargeTopAppBarScaffold(
        onNavigateBack = onNavigateBack,
        title = stringResource(R.string.permission_settings_title),
        snackHostState = { SnackbarHost(snackHostState) }
    ) {
        // 相机权限
        item {
            SettingClickableItem(
                title = stringResource(R.string.permission_camera_title),
                subtitle = stringResource(R.string.permission_camera_subtitle),
                arrowText = permissionStates?.let { if (permissionStates!!.camera) grantedText else notGrantedText },
                onClick = {
                    permissionRequest = PermissionRequest.Common(
                        descriptionFun = { resources.getString(R.string.permission_camera_description) },
                        onAllGranted = allGrantedCallback,
                        onDoNotAskAgain = { permissionList ->
                            permissionDoNotShowAgainEvent = PermissionDoNotShowAgainEvent(
                                message = doNotShowAgainMessage,
                                permissionList = permissionList
                            )
                        },
                        onRequested = requestedCallback,
                        permissions = listOf(PermissionLists.getCameraPermission())
                    )
                },
                onLongClick = {
                    WandererJournal.lockLifecycleObserver(true)
                    XXPermissions.startPermissionActivity(
                        context,
                        PermissionLists.getCameraPermission()
                    )
                },
                icon = ImageVector.vectorResource(R.drawable.outline_photo_camera_24),
                normalRadius = Radius.TopArray
            )
        }

        // 通知权限
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(R.string.permission_notification_title),
                subtitle = stringResource(R.string.permission_notification_subtitle),
                arrowText = permissionStates?.let { if (permissionStates!!.notification) grantedText else notGrantedText },
                onClick = {
                    permissionRequest = PermissionRequest.Common(
                        descriptionFun = {
                            resources.getString(R.string.permission_notification_description)
                        },
                        onAllGranted = allGrantedCallback,
                        onDoNotAskAgain = { permissionList ->
                            permissionDoNotShowAgainEvent = PermissionDoNotShowAgainEvent(
                                message = doNotShowAgainMessage,
                                permissionList = permissionList
                            )
                        },
                        onRequested = requestedCallback,
                        permissions = listOf(PermissionLists.getPostNotificationsPermission())
                    )
                },
                onLongClick = { NotificationHelper.openSettings(context) },
                icon = Icons.Outlined.Notifications,
                normalRadius = Radius.MiddleArray
            )
        }

        // 自启动权限
        if (isAutoStartDefined()) {
            item {
                Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
                SettingClickableItem(
                    title = stringResource(R.string.permission_auto_start_title),
                    subtitle = stringResource(R.string.permission_auto_start_subtitle),
                    onClick = {
                        permissionRequest = PermissionRequest.AutoStart(
                            descriptionFun = {
                                resources.getString(R.string.permission_auto_start_description)
                            }
                        )
                    },
                    onLongClick = {
                        WandererJournal.lockLifecycleObserver(true)
                        requestAutoStartPermission(context)
                    },
                    icon = ImageVector.vectorResource(R.drawable.outline_autorenew_24),
                    normalRadius = Radius.MiddleArray
                )
            }
        }

        // 电池优化策略
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(R.string.permission_battery_optimization_title),
                subtitle = stringResource(R.string.permission_battery_optimization_subtitle),
                arrowText = permissionStates?.let {
                    if (permissionStates!!.battery) resources.getString(R.string.permission_battery_state_ignored)
                    else resources.getString(R.string.permission_battery_state_not_ignored)
                },
                onClick = {
                    permissionRequest = PermissionRequest.Common(
                        descriptionFun = {
                            resources.getString(R.string.permission_battery_description)
                        },
                        onAllGranted = allGrantedCallback,
                        onDoNotAskAgain = { permissionList ->
                            permissionDoNotShowAgainEvent = PermissionDoNotShowAgainEvent(
                                message = doNotShowAgainMessage,
                                permissionList = permissionList
                            )
                        },
                        onRequested = requestedCallback,
                        permissions = listOf(PermissionLists.getRequestIgnoreBatteryOptimizationsPermission())
                    )
                },
                onLongClick = {
                    WandererJournal.lockLifecycleObserver(true)
                    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
                    context.startActivity(intent)
                },
                icon = ImageVector.vectorResource(R.drawable.outline_battery_android_frame_3_24),
                normalRadius = Radius.MiddleArray
            )
        }

        // 精确闹钟权限
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(R.string.permission_alarm_title),
                subtitle = stringResource(R.string.permission_alarm_subtitle),
                arrowText = permissionStates?.let { if (permissionStates!!.alarm) grantedText else notGrantedText },
                onClick = {
                    permissionRequest = PermissionRequest.Common(
                        descriptionFun = {
                            resources.getString(R.string.permission_alarm_description)
                        },
                        onAllGranted = allGrantedCallback,
                        onDoNotAskAgain = { permissionList ->
                            permissionDoNotShowAgainEvent = PermissionDoNotShowAgainEvent(
                                message = doNotShowAgainMessage,
                                permissionList = permissionList
                            )
                        },
                        onRequested = requestedCallback,
                        permissions = listOf(PermissionLists.getScheduleExactAlarmPermission())
                    )
                },
                onLongClick = {
                    WandererJournal.lockLifecycleObserver(true)
                    XXPermissions.startPermissionActivity(
                        context,
                        PermissionLists.getScheduleExactAlarmPermission()
                    )
                },
                icon = ImageVector.vectorResource(R.drawable.outline_alarm_24),
                normalRadius = Radius.MiddleArray
            )
        }

        // 定位权限
        item {
            Spacer(modifier = Modifier.height(Interval.AdjacentPadding))
            SettingClickableItem(
                title = stringResource(R.string.permission_location_title),
                subtitle = stringResource(R.string.permission_location_subtitle),
                arrowText = permissionStates?.let {
                    if (permissionStates!!.fineLocation) {
                        resources.getString(R.string.permission_location_state_fine)
                    } else if (permissionStates!!.coarseLocation) {
                        resources.getString(R.string.permission_location_state_coarse)
                    } else {
                        notGrantedText
                    }
                },
                onClick = {
                    permissionRequest = PermissionRequest.Location(
                        hasFineLocation = {
                            sendSnackMessage(scope, resources.getString(R.string.permission_location_fine_granted))
                        },
                        descriptionFun = {
                            resources.getString(R.string.permission_location_description)
                        },
                        onRequested = { grantedList, deniedList ->
                            val noDenied = deniedList.isEmpty()
                            val noGranted = grantedList.isEmpty()
                            if (noGranted && !noDenied) {
                                sendSnackMessage(scope, resources.getString(R.string.permission_denied))
                            } else if (noDenied && !noGranted) {
                                sendSnackMessage(scope, resources.getString(R.string.permission_location_fine_granted))
                            } else {
                                sendSnackMessage(
                                    scope,
                                    resources.getString(R.string.permission_location_coarse_granted)
                                )
                            }
                        },
                        onDoNotAskAgain = { permissionList ->
                            permissionDoNotShowAgainEvent = PermissionDoNotShowAgainEvent(
                                message = doNotShowAgainMessage,
                                permissionList = permissionList
                            )
                        }
                    )
                },
                onLongClick = {
                    WandererJournal.lockLifecycleObserver(true)
                    XXPermissions.startPermissionActivity(
                        context,
                        PermissionLists.getAccessFineLocationPermission()
                    )
                },
                icon = Icons.Outlined.LocationOn,
                normalRadius = Radius.BottomArray
            )
        }

        // 通知设置项
        item {
            Spacer(modifier = Modifier.height(Interval.DefaultPadding))
            NotificationSettingsItem(ChannelInfo.DIARY_ALARM)
        }

        item {
            Spacer(modifier = Modifier.height(Interval.DefaultPadding))
            TipTitle(title = stringResource(R.string.permission_long_click_skip_tip))
        }
    }

    // 权限请求解释对话框
    permissionRequest?.let {
        PermissionExplanationDialog(
            permissionRequest = it,
            onDismiss = { permissionRequest = null }
        )
    }

    // 权限申请被拒绝信息对话框
    permissionDoNotShowAgainEvent?.let {
        PermissionDeniedDialog(
            message = it.message,
            onDismissRequest = { permissionDoNotShowAgainEvent = null },
            onConfirm = {
                XXPermissions.startPermissionActivity(
                    context,
                    it.permissionList
                )
                permissionDoNotShowAgainEvent = null
            }
        )
    }
}

@Composable
private fun PermissionDeniedDialog(
    message: String,
    onDismissRequest: () -> Unit,
    onConfirm: () -> Unit
) {
    val scrollState = rememberScrollState()

    AlertDialog(
        modifier = Modifier.padding(top = 40.dp, bottom = 40.dp),
        onDismissRequest = onDismissRequest,
        title = {
            Text(stringResource(R.string.common_action_request_permission))
        },
        text = {
            Column(modifier = Modifier.verticalScroll(scrollState)) {
                Markdown(message)
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm
            ) {
                Text(stringResource(R.string.common_action_to_settings))
            }
        },
        dismissButton = {
            TextButton(
                onClick = onDismissRequest
            ) {
                Text(stringResource(R.string.common_action_cancel))
            }
        }
    )
}

private fun sendSnackMessage(scope: CoroutineScope, message: String) {
    scope.launch {
        snackMessageChannel.send(message)
    }
}

/**
 * 刷新权限授予状态
 */
private fun refreshPermissionStates(context: Context) {
    val states = PermissionState(
        camera = XXPermissions.isGrantedPermission(
            context,
            PermissionLists.getCameraPermission()
        ),
        notification = XXPermissions.isGrantedPermission(
            context,
            PermissionLists.getPostNotificationsPermission()
        ),
        battery = XXPermissions.isGrantedPermission(
            context,
            PermissionLists.getRequestIgnoreBatteryOptimizationsPermission()
        ),
        alarm = XXPermissions.isGrantedPermission(
            context,
            PermissionLists.getScheduleExactAlarmPermission()
        ),
        fineLocation = XXPermissions.isGrantedPermission(
            context,
            PermissionLists.getAccessFineLocationPermission()
        ),
        coarseLocation = XXPermissions.isGrantedPermission(
            context,
            PermissionLists.getAccessCoarseLocationPermission()
        )
    )
    mutablePermissionStatesFlow.value = states
}

@Preview(
    name = "Light Mode",
    showBackground = true,
    showSystemUi = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO
)
@Preview(
    name = "Dark Mode",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun PermissionPreview() {
    MaterialAppTheme {
        PermissionScreen(
            onNavigateBack = {}
        )
    }
}
