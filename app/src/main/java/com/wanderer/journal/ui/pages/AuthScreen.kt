package com.wanderer.journal.ui.pages

import android.content.Intent
import android.content.res.Configuration
import androidx.activity.compose.LocalActivity
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wanderer.journal.R
import com.wanderer.journal.data.save.store.viewmodels.SecurityViewModel
import com.wanderer.journal.data.save.store.viewmodels.dsSecurityViewModel
import com.wanderer.journal.helpers.BiometricHelper
import com.wanderer.journal.ui.navigation.back.NavBackHandler
import com.wanderer.journal.ui.theme.MaterialAppTheme
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

private const val MAX_FAIL_COUNT = 7

object AuthState {
    @Volatile
    var lastSuccessTimeMillis: Long = 0L

    // 是否需要弹出认证（由 Application 写入，Compose 读取）
    private val _needAuth = MutableStateFlow(false)
    val needAuth: StateFlow<Boolean> = _needAuth.asStateFlow()

    fun requestAuth() {
        _needAuth.value = true
    }

    fun consumeAuthRequest() {
        _needAuth.value = false
    }
}

@Composable
fun AuthScreen(
    onAuthSuccess: () -> Unit,
    onAuthFailed: () -> Unit = {},
    securityViewModel: SecurityViewModel = dsSecurityViewModel()
) {
    val context = LocalContext.current
    val resource = LocalResources.current
    val activity = LocalActivity.current as? FragmentActivity
    val snackHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    // 失败计数
    var failCount by remember { mutableIntStateOf(0) }

    // 是否正在展示 Biometric 对话框（防止重复弹出）
    var isPrompting by remember { mutableStateOf(false) }

    // 统一封装的提示函数
    fun showSnack(message: String) {
        scope.launch { snackHostState.showSnackbar(message) }
    }

    // 验证失败处理
    fun handleAuthFailed() {
        // 强制回到桌面，保持后台运行
        val intent = Intent(Intent.ACTION_MAIN).apply {
            addCategory(Intent.CATEGORY_HOME)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK
        }
        context.startActivity(intent)
        onAuthFailed()
    }

    // 弹出 Biometric 对话框
    val authPromptTitle = stringResource(R.string.auth_prompt_title)
    val authAutoClosedTip = stringResource(R.string.auth_auto_closed)
    val leftRetryCountTip = stringResource(R.string.auth_left_retry_count)
    fun showBiometric() {
        if (activity == null || isPrompting) return
        isPrompting = true

        BiometricHelper.showBiometricPrompt(
            title = authPromptTitle,
            activity = activity,
            callback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    isPrompting = false
                    AuthState.lastSuccessTimeMillis = System.currentTimeMillis()
                    onAuthSuccess()
                }

                override fun onAuthenticationError(
                    errorCode: Int,
                    errString: CharSequence
                ) {
                    isPrompting = false

                    if (errorCode == BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE ||
                        errorCode == BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED
                    ) {
                        // 设备无锁屏/不支持生物验证时关闭身份验证，否则用户可能无法进入 APP
                        showSnack(resource.getString(R.string.auth_error_auto_closed, errString, authAutoClosedTip))
                        securityViewModel.setAuthSwitchOpen(false)
                        onAuthSuccess() // 关闭验证后视为通过，直接进入
                    } else {
                        showSnack(errString.toString())
                    }
                }

                override fun onAuthenticationFailed() {
                    failCount++

                    val leftRetryCount = MAX_FAIL_COUNT - failCount
                    if (leftRetryCount <= 3) {
                        showSnack("${leftRetryCountTip}${leftRetryCount}")
                    }

                    if (failCount >= MAX_FAIL_COUNT) {
                        handleAuthFailed()
                    }
                }
            }
        )
    }

    // 拦截返回手势：禁止手动 finish，改为触发失败流程
    NavBackHandler {
        handleAuthFailed()
    }

    // 进入界面时自动弹出验证
    LifecycleEventEffect(Lifecycle.Event.ON_START) {
        showBiometric()
    }

    Scaffold(
        modifier = Modifier.fillMaxSize(),
        snackbarHost = { SnackbarHost(snackHostState) }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .clickable(
                    role = Role.Button,
                    interactionSource = remember { MutableInteractionSource() },
                    indication = null
                ) { showBiometric() }, // 点击空白处重新触发验证
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.outline_security_24),
                contentDescription = null,
                modifier = Modifier.size(150.dp)
            )
            Spacer(Modifier.height(50.dp))
            Text(
                text = stringResource(R.string.auth_click_prompt),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.outline
            )
        }
    }
}

@Preview(
    name = "Light Mode",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_NO,
    showSystemUi = true
)
@Preview(
    name = "Dark Mode",
    showBackground = true,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun AuthPreview() {
    MaterialAppTheme {
        AuthScreen(
            onAuthSuccess = {},
            onAuthFailed = {}
        )
    }
}
