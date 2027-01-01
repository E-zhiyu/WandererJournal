package com.wanderer.journal

import android.content.res.Configuration
import android.os.LocaleList
import androidx.core.os.LocaleListCompat
import androidx.test.platform.app.InstrumentationRegistry
import com.wanderer.journal.auxiliary.enums.settings.AppLanguage
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class AppLanguageResourcesTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    private fun resourcesFor(vararg locales: Locale) = context.createConfigurationContext(
        Configuration().apply { setLocales(LocaleList(*locales)) }
    ).resources

    @Test
    fun explicitLanguageTakesPrecedenceOverTheSystemLanguage() {
        val chinese = resourcesFor(Locale.SIMPLIFIED_CHINESE, Locale.US)
        val english = resourcesFor(Locale.ENGLISH, Locale.SIMPLIFIED_CHINESE)
        assertEquals("应用语言", chinese.getString(R.string.settings_language_title))
        assertEquals("App language", english.getString(R.string.settings_language_title))
        assertEquals("简体中文", english.getString(AppLanguage.SIMPLIFIED_CHINESE.titleRes))
        assertEquals("English", chinese.getString(AppLanguage.ENGLISH.titleRes))
        assertTrue(
            resourcesFor(Locale.SIMPLIFIED_CHINESE).getStringArray(R.array.home_tips)
                .contentEquals(chinese.getStringArray(R.array.home_tips))
        )
    }

    @Test
    fun systemDefaultUsesAnEmptyLocaleList() {
        val locales = LocaleListCompat.forLanguageTags(AppLanguage.FOLLOW_SYSTEM.languageTag)
        assertTrue(locales.isEmpty)
        assertEquals(AppLanguage.FOLLOW_SYSTEM, AppLanguage.fromLocale(locales[0]))
    }
}
