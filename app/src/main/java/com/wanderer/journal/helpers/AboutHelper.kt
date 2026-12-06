package com.wanderer.journal.helpers

import android.content.Context

object AboutHelper{
    /**
     * 获取版本名称
     *
     * @param context 上下文
     * @return 版本名称字符串
     */
    fun getVersionName(context: Context): String {
        val packageInfo = context.packageManager
            .getPackageInfo(context.packageName, 0)
        return packageInfo.versionName ?: ""
    }

    /**
     * 获取当前版本代码
     *
     * @param context 上下文
     * @return 版本代码整数值
     */
    fun getVersionCode(context: Context): Long {
        val packageInfo = context.packageManager
            .getPackageInfo(context.packageName, 0)
        return packageInfo.longVersionCode
    }
}