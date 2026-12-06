package com.wanderer.journal.auxiliary.enums.settings

import androidx.appcompat.app.AppCompatDelegate

enum class ThemeMode(
    val title: String,
    @param:AppCompatDelegate.NightMode val code: Int,
) {
    LIGHT_MODE(title = "浅色模式", code = AppCompatDelegate.MODE_NIGHT_NO),
    DARK_MODE(title = "深色模式", code = AppCompatDelegate.MODE_NIGHT_YES),
    FOLLOW_SYSTEM(title = "跟随系统", code = AppCompatDelegate.MODE_NIGHT_FOLLOW_SYSTEM);
}