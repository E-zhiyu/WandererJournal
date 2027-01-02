package com.wanderer.journal.helpers

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import android.provider.Settings
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.IntentActions
import com.wanderer.journal.ui.pages.main.MainActivity

private enum class ShortcutBuildInfo(
    @param:StringRes val shortLabelRes: Int,
    val id: String,
    @param:DrawableRes val iconRes: Int,
    private val intentBuilder: (Context) -> Intent,
) {
    WRITE_DIARY(
        shortLabelRes = R.string.diary_write_action,
        id = "write_diary",
        iconRes = R.drawable.outline_ink_pen_24,
        intentBuilder = { context ->
            Intent(context, MainActivity::class.java).apply {
                action = IntentActions.ACTION_OPEN_WRITE_DIARY
                // 如果任务栈已有 MainActivity，直接复用并回到栈顶；若其上方还有其他界面则一并清理
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
        },
    ),
    READ_DIARY(
        shortLabelRes = R.string.diary_read_action,
        id = "read_diary",
        iconRes = R.drawable.outline_undereye_24,
        intentBuilder = { context ->
            Intent(context, MainActivity::class.java).apply {
                action = IntentActions.ACTION_OPEN_READ_DIARY
                // 如果任务栈已有 MainActivity，直接复用并回到栈顶；若其上方还有其他界面则一并清理
                addFlags(
                    Intent.FLAG_ACTIVITY_NEW_TASK or
                            Intent.FLAG_ACTIVITY_CLEAR_TOP or
                            Intent.FLAG_ACTIVITY_SINGLE_TOP
                )
            }
        },
    ),
    BATTERY_OPTIMIZATION(
        shortLabelRes = R.string.shortcut_battery_optimization,
        id = "battery_optimization",
        iconRes = R.drawable.outline_battery_android_frame_3_24,
        intentBuilder = {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        },
    );// TODO:图标配色和底色需要更改

    /**
     * 获取 [Intent] 对象
     *
     * @param context 上下文
     * @return 点击快捷方式后触发的 [Intent]
     */
    fun getIntent(context: Context): Intent = intentBuilder(context)
}

object ShortcutHelper {
    /**
     * 构建在 [ShortcutBuildInfo] 中定义的快捷方式
     *
     * @param context 上下文
     * @param launcher 当前启用的桌面入口
     */
    fun buildShortcuts(context: Context, launcher: ComponentName) {
        val shortcutManager = context.getSystemService(ShortcutManager::class.java) ?: return

        val shortcutInfoList = ShortcutBuildInfo.entries.map { info ->
            // 构建基本信息
            val builder = ShortcutInfo.Builder(context, info.id)
                .setActivity(launcher)
                .setShortLabel(context.getString(info.shortLabelRes))
                .setIcon(Icon.createWithResource(context, info.iconRes))

            // 填入 Intent
            builder.setIntent(info.getIntent(context))

            builder.build()
        }

        shortcutManager.addDynamicShortcuts(shortcutInfoList)
    }
}
