package com.wanderer.journal.helpers

import android.annotation.SuppressLint
import android.util.Log
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.unique.LogTags
import java.util.concurrent.Executor

object BiometricHelper {
    /**
     * 进行身份验证
     *
     * @param title    对话框标题
     * @param subTitle 对话框副标题
     * @param activity 需要弹出身份验证对话框的活动界面
     * @param callback 身份验证回调
     */
    @SuppressLint("WrongConstant")
    @JvmStatic
    fun showBiometricPrompt(
        activity: FragmentActivity,
        title: String,
        subTitle: String = activity.getString(R.string.biometric_subtitle),
        callback: BiometricPrompt.AuthenticationCallback
    ) {
        // 获取主线程执行器
        val executor: Executor = ContextCompat.getMainExecutor(activity)

        // 定义验证结果回调
        val biometricPrompt = BiometricPrompt(activity, executor, callback)

        // 获取是否可以进行身份验证的结果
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
            callback.onAuthenticationError(result, errTip)
        }
    }
}