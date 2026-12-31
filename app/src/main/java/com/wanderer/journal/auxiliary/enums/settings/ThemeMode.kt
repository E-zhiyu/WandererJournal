package com.wanderer.journal.auxiliary.enums.settings

import androidx.annotation.StringRes
import com.wanderer.journal.R

// DataStore 和旧版偏好设置均按此顺序保存主题模式。
enum class ThemeMode(@param:StringRes val titleRes: Int) {
    LIGHT_MODE(R.string.settings_theme_mode_light),
    DARK_MODE(R.string.settings_theme_mode_dark),
    FOLLOW_SYSTEM(R.string.settings_theme_mode_follow_system);

    fun isDark(systemDark: Boolean): Boolean = when (this) {
        LIGHT_MODE -> false
        DARK_MODE -> true
        FOLLOW_SYSTEM -> systemDark
    }

    companion object {
        fun fromOrdinal(value: Int): ThemeMode = entries.getOrElse(value) { FOLLOW_SYSTEM }
    }
}
