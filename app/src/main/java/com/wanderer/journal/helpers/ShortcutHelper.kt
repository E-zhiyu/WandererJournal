package com.wanderer.journal.helpers

import android.content.Context
import android.content.Intent
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.core.app.TaskStackBuilder
import com.wanderer.journal.R
import com.wanderer.journal.ui.pages.main.MainActivity

private enum class ShortcutBuildInfo(
    @param:StringRes val shortLabelRes: Int,
    val id: String,
    @param:DrawableRes val iconRes: Int,
    private val intentBuilder: (Context) -> Intent,
    val isIncludeParent: Boolean,
) {
    WRITE_DIARY(
        shortLabelRes = R.string.write_diary,
        id = "write_diary",
        iconRes = R.drawable.outline_ink_pen_24,
        intentBuilder = { context ->
            Intent(context, MainActivity::class.java).apply {
                // TODO:修改action
            }
        },
        isIncludeParent = true,
    ),
    READ_DIARY(
        shortLabelRes = R.string.read_diary,
        id = "read_diary",
        iconRes = R.drawable.outline_undereye_24,
        intentBuilder = { context ->
            Intent(context, MainActivity::class.java).apply {
                // TODO:修改action
            }
        },
        isIncludeParent = true,
    );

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
     */
    fun buildShortcuts(context: Context) {
        val shortcutManager = context.getSystemService(ShortcutManager::class.java) ?: return

        val shortcutInfoList = ShortcutBuildInfo.entries.map { info ->
            // 构建基本信息
            val builder = ShortcutInfo.Builder(context, info.id)
                .setShortLabel(context.getString(info.shortLabelRes))
                .setIcon(Icon.createWithResource(context, info.iconRes))

            // 填入 Intent
            if (info.isIncludeParent) {
                // 获取包含父界面的 Intent 数组
                val intent = info.getIntent(context)
                val stackBuilder = TaskStackBuilder.create(context)
                stackBuilder.addNextIntentWithParentStack(intent)
                builder.setIntents(stackBuilder.intents)
            } else {
                builder.setIntent(info.getIntent(context))
            }

            builder.build()
        }

        shortcutManager.addDynamicShortcuts(shortcutInfoList)
    }
}