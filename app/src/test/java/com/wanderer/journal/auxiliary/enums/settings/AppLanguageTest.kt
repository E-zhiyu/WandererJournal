package com.wanderer.journal.auxiliary.enums.settings

import org.junit.Assert.assertEquals
import org.junit.Test
import java.util.Locale

class AppLanguageTest {
    @Test
    fun systemDefaultClearsTheLanguageOverride() {
        assertEquals("", AppLanguage.FOLLOW_SYSTEM.languageTag)
        assertEquals(AppLanguage.FOLLOW_SYSTEM, AppLanguage.fromLocale(null))
        assertEquals(AppLanguage.FOLLOW_SYSTEM, AppLanguage.fromLocale(Locale.FRENCH))
    }

    @Test
    fun explicitLanguageTagsRoundTrip() {
        for (language in AppLanguage.entries.filter { it != AppLanguage.FOLLOW_SYSTEM }) {
            val locale = Locale.forLanguageTag(language.languageTag)
            assertEquals(language, AppLanguage.fromLocale(locale))
        }
    }

    @Test
    fun regionalVariantsSelectTheMatchingOption() {
        assertEquals(AppLanguage.ENGLISH, AppLanguage.fromLocale(Locale.UK))
        assertEquals(
            AppLanguage.SIMPLIFIED_CHINESE,
            AppLanguage.fromLocale(Locale.forLanguageTag("zh-Hans-CN"))
        )
    }
}
