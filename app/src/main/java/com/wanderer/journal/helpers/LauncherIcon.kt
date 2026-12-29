package com.wanderer.journal.helpers

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DEFAULT
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_DISABLED
import android.content.pm.PackageManager.COMPONENT_ENABLED_STATE_ENABLED
import android.content.pm.PackageManager.DONT_KILL_APP
import android.os.Build
import androidx.annotation.DrawableRes
import androidx.annotation.StyleRes
import com.wanderer.journal.AppSettings
import com.wanderer.journal.R

internal fun AppSettings.launcherIcon(sdk: Int = Build.VERSION.SDK_INT): LauncherIcon =
    if (adaptiveIcon && sdk >= Build.VERSION_CODES.S) LauncherIcon.ADAPTIVE else LauncherIcon.COLOR

internal enum class LauncherIcon(
    private val alias: String,
    @param:DrawableRes val resource: Int,
    @param:StyleRes val splashTheme: Int,
) {
    COLOR("ColorLauncher", R.mipmap.ic_launcher, R.style.Theme_WandererJournal_Splash_Color),
    ADAPTIVE(
        "AdaptiveLauncher",
        R.mipmap.ic_launcher_adaptive,
        R.style.Theme_WandererJournal_Splash_Adaptive
    );

    private fun component(context: Context) = ComponentName(context, "${context.packageName}.$alias")

    /** Android 12 逐项切换时先启用新入口。关闭时恢复清单中的默认状态。 */
    internal fun changes(currentState: (LauncherIcon) -> Int): List<Pair<LauncherIcon, Int>> {
        val desired = when (this) {
            COLOR -> listOf(
                COLOR to COMPONENT_ENABLED_STATE_DEFAULT,
                ADAPTIVE to COMPONENT_ENABLED_STATE_DEFAULT
            )
            ADAPTIVE -> listOf(
                ADAPTIVE to COMPONENT_ENABLED_STATE_ENABLED,
                COLOR to COMPONENT_ENABLED_STATE_DISABLED
            )
        }
        return desired.filter { [icon, state] -> currentState(icon) != state }
    }

    /** 同步系统入口并返回快捷方式应绑定的组件。 */
    fun applyTo(context: Context): ComponentName {
        val manager = context.packageManager
        val changes = changes { manager.getComponentEnabledSetting(it.component(context)) }
        val launcher = component(context)
        if (changes.isEmpty()) return launcher

        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            manager.setComponentEnabledSettings(changes.map { [icon, state] ->
                PackageManager.ComponentEnabledSetting(icon.component(context), state, DONT_KILL_APP)
            })
        } else {
            changes.forEach { [icon, state] ->
                manager.setComponentEnabledSetting(icon.component(context), state, DONT_KILL_APP)
            }
        }
        return launcher
    }
}
