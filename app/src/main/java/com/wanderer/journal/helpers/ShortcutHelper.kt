package com.wanderer.journal.helpers

import android.content.Context
import android.content.pm.ShortcutInfo
import android.content.pm.ShortcutManager
import android.graphics.drawable.Icon
import androidx.core.app.TaskStackBuilder
import com.wanderer.journal.auxiliary.enums.ShortcutBuildInfo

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