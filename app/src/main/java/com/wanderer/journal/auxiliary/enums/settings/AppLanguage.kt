package com.wanderer.journal.auxiliary.enums.settings

import androidx.annotation.StringRes
import com.wanderer.journal.R
import java.util.Locale

enum class AppLanguage(val languageTag: String, @param:StringRes val titleRes: Int) {
    FOLLOW_SYSTEM("", R.string.settings_language_follow_system),
    SIMPLIFIED_CHINESE("zh-CN", R.string.settings_language_zh_cn),
    ENGLISH("en", R.string.settings_language_en);

    companion object {
        // 只读取应用指定的语言，空列表表示跟随系统。
        fun fromLocale(locale: Locale?): AppLanguage = when (locale?.language) {
            "zh" -> SIMPLIFIED_CHINESE
            "en" -> ENGLISH
            else -> FOLLOW_SYSTEM
        }
    }
}
