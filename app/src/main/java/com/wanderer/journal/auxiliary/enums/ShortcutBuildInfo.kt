package com.wanderer.journal.auxiliary.enums

import android.content.Context
import android.content.Intent
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import com.wanderer.journal.R
import com.wanderer.journal.ui.pages.paragraph.read.ReadActivity
import com.wanderer.journal.ui.pages.paragraph.write.WriteActivity

enum class ShortcutBuildInfo(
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
            Intent(context, WriteActivity::class.java).apply {
                action = Intent.ACTION_VIEW
            }
        },
        isIncludeParent = true,
    ),
    READ_DIARY(
        shortLabelRes = R.string.read_diary,
        id = "read_diary",
        iconRes = R.drawable.outline_undereye_24,
        intentBuilder = { context ->
            Intent(context, ReadActivity::class.java).apply {
                action = Intent.ACTION_VIEW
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