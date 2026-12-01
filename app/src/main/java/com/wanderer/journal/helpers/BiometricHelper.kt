package com.wanderer.journal.helpers

import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import java.util.concurrent.Executor

object BiometricHelper {
    interface AuthCallback {
        /** 验证成功回调 */
        fun onSuccess()

        /**
         * 验证出错回调
         *
         * @param errCode 错误代码，详见 [BiometricPrompt] 中的静态错误代码
         * @param errStr  错误提示
         */
        fun onError(errCode: Int, errStr: CharSequence)

        /** 验证失败回调 */
        fun onFailed()
    }

    /**
     * 进行身份验证
     *
     * @param title    对话框标题
     * @param subTitle 对话框副标题
     * @param activity 需要弹出身份验证对话框的活动界面
     * @param callback 身份验证回调
     */
    @JvmStatic
    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String,
        subTitle: String = activity.getString(R.string.biometric_subtitle),
        callback: AuthCallback
    ) {
        // 获取主线程执行器
        val executor: Executor = ContextCompat.getMainExecutor(activity)

        // 定义验证结果回调
        fun getBiometricPrompt(
            activity: FragmentActivity,
            callback: AuthCallback,
            executor: Executor
        ): BiometricPrompt {
            val authCallback = object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    super.onAuthenticationError(errorCode, errString)
                    callback.onError(errorCode, errString)
                }

                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    super.onAuthenticationSucceeded(result)
                    callback.onSuccess()
                }

                override fun onAuthenticationFailed() {
                    super.onAuthenticationFailed()
                    callback.onFailed()
                }
            }

            return BiometricPrompt(activity, executor, authCallback)
        }

        val biometricPrompt = getBiometricPrompt(activity, callback, executor)

        val biometricManager = BiometricManager.from(activity)
        val result = biometricManager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )

        // 显示身份验证对话框
        if (result == BiometricManager.BIOMETRIC_SUCCESS) {
            // 配置对话框信息
            val promptInfo = BiometricPrompt.PromptInfo.Builder()
                .setTitle(title)
                .setSubtitle(subTitle)
                .setAllowedAuthenticators(
                    BiometricManager.Authenticators.BIOMETRIC_STRONG or
                            BiometricManager.Authenticators.DEVICE_CREDENTIAL
                )
                .build()

            // 开始验证
            biometricPrompt.authenticate(promptInfo)
        } else {
            val errTip: String = when (result) {
                BiometricManager.BIOMETRIC_ERROR_NO_HARDWARE -> {
                    Log.e(LogTags.BIOMETRIC_HELPER.n(), "设备不支持生物识别")
                    activity.getString(R.string.biometric_error_no_hardware)
                }

                BiometricManager.BIOMETRIC_ERROR_HW_UNAVAILABLE -> {
                    Log.e(LogTags.BIOMETRIC_HELPER.n(), "硬件忙或不可用")
                    activity.getString(R.string.biometric_error_hw_unavailable)
                }

                BiometricManager.BIOMETRIC_ERROR_NONE_ENROLLED -> {
                    Log.e(LogTags.BIOMETRIC_HELPER.n(), "用户未设置指纹或锁屏密码")
                    activity.getString(R.string.biometric_error_none_enrolled)
                }

                else -> {
                    Log.e(LogTags.BIOMETRIC_HELPER.n(), "未知错误，无法使用身份验证")
                    activity.getString(R.string.biometric_error_other)
                }
            }
            callback.onError(result, errTip)
        }
    }
}