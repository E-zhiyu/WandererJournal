package com.wanderer.journal.ui.theme

import android.app.Activity
import android.content.res.Configuration
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat
import androidx.datastore.core.IOException
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.wanderer.journal.AppSettings
import com.wanderer.journal.R
import com.wanderer.journal.WandererJournal
import com.wanderer.journal.auxiliary.enums.settings.ThemeMode
import com.wanderer.journal.data.save.store.appSettingStore
import kotlinx.coroutines.flow.catch

/**
 * 统一加载静态色彩方案
 * 读取 R.color.md_theme_*，并按 [darkTheme] 对应的 uiMode 解析色值
 * （values/colors.xml 与 values-night/colors.xml 中分别定义了浅色与深色色值）。
 */
@Composable
private fun rememberStaticColorScheme(darkTheme: Boolean): ColorScheme {
    val context = LocalContext.current

    // values-night 下的色值只在 uiMode 为 night 时生效，而“跟随系统”与“强制深色/浅色”是两个概念：
    // 系统是浅色、App 内强制深色时，直接读当前 Context 会取到浅色色值，
    // 因此这里按最终算出的深浅色重新解析一次资源。
    val currentConfig = LocalConfiguration.current
    val resources = remember(context, darkTheme) {
        val config = Configuration(currentConfig).apply {
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or
                    if (darkTheme) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
        }
        context.createConfigurationContext(config).resources
    }
    val theme = context.theme

    fun color(id: Int): Color = Color(resources.getColor(id, theme))

    val primary = color(R.color.md_theme_primary)
    val onPrimary = color(R.color.md_theme_onPrimary)
    val primaryContainer = color(R.color.md_theme_primaryContainer)
    val onPrimaryContainer = color(R.color.md_theme_onPrimaryContainer)
    val secondary = color(R.color.md_theme_secondary)
    val onSecondary = color(R.color.md_theme_onSecondary)
    val secondaryContainer = color(R.color.md_theme_secondaryContainer)
    val onSecondaryContainer = color(R.color.md_theme_onSecondaryContainer)
    val tertiary = color(R.color.md_theme_tertiary)
    val onTertiary = color(R.color.md_theme_onTertiary)
    val tertiaryContainer = color(R.color.md_theme_tertiaryContainer)
    val onTertiaryContainer = color(R.color.md_theme_onTertiaryContainer)
    val error = color(R.color.md_theme_error)
    val onError = color(R.color.md_theme_onError)
    val errorContainer = color(R.color.md_theme_errorContainer)
    val onErrorContainer = color(R.color.md_theme_onErrorContainer)
    val background = color(R.color.md_theme_background)
    val onBackground = color(R.color.md_theme_onBackground)
    val surface = color(R.color.md_theme_surface)
    val onSurface = color(R.color.md_theme_onSurface)
    val surfaceVariant = color(R.color.md_theme_surfaceVariant)
    val onSurfaceVariant = color(R.color.md_theme_onSurfaceVariant)
    val outline = color(R.color.md_theme_outline)
    val outlineVariant = color(R.color.md_theme_outlineVariant)
    val inverseSurface = color(R.color.md_theme_inverseSurface)
    val inverseOnSurface = color(R.color.md_theme_inverseOnSurface)
    val inversePrimary = color(R.color.md_theme_inversePrimary)
    val surfaceDim = color(R.color.md_theme_surfaceDim)
    val surfaceBright = color(R.color.md_theme_surfaceBright)
    val surfaceContainerLowest = color(R.color.md_theme_surfaceContainerLowest)
    val surfaceContainerLow = color(R.color.md_theme_surfaceContainerLow)
    val surfaceContainer = color(R.color.md_theme_surfaceContainer)
    val surfaceContainerHigh = color(R.color.md_theme_surfaceContainerHigh)
    val surfaceContainerHighest = color(R.color.md_theme_surfaceContainerHighest)

    return if (darkTheme) {
        darkColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            error = error,
            onError = onError,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            outline = outline,
            outlineVariant = outlineVariant,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            inversePrimary = inversePrimary,
            surfaceDim = surfaceDim,
            surfaceBright = surfaceBright,
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest,
        )
    } else {
        lightColorScheme(
            primary = primary,
            onPrimary = onPrimary,
            primaryContainer = primaryContainer,
            onPrimaryContainer = onPrimaryContainer,
            secondary = secondary,
            onSecondary = onSecondary,
            secondaryContainer = secondaryContainer,
            onSecondaryContainer = onSecondaryContainer,
            tertiary = tertiary,
            onTertiary = onTertiary,
            tertiaryContainer = tertiaryContainer,
            onTertiaryContainer = onTertiaryContainer,
            error = error,
            onError = onError,
            errorContainer = errorContainer,
            onErrorContainer = onErrorContainer,
            background = background,
            onBackground = onBackground,
            surface = surface,
            onSurface = onSurface,
            surfaceVariant = surfaceVariant,
            onSurfaceVariant = onSurfaceVariant,
            outline = outline,
            outlineVariant = outlineVariant,
            inverseSurface = inverseSurface,
            inverseOnSurface = inverseOnSurface,
            inversePrimary = inversePrimary,
            surfaceDim = surfaceDim,
            surfaceBright = surfaceBright,
            surfaceContainerLowest = surfaceContainerLowest,
            surfaceContainerLow = surfaceContainerLow,
            surfaceContainer = surfaceContainer,
            surfaceContainerHigh = surfaceContainerHigh,
            surfaceContainerHighest = surfaceContainerHighest,
        )
    }
}

/**
 * 订阅 DataStore 中的应用设置
 *
 * 用 [WandererJournal.appSettingsSnapshot] 作为初始值，避免冷启动时先按默认值渲染一帧再跳到真实主题。
 */
@Composable
private fun rememberAppSettings(): AppSettings {
    // 预览环境下没有真实 Context，直接返回默认值
    if (LocalInspectionMode.current) return AppSettings.getDefaultInstance()

    val context = LocalContext.current.applicationContext
    // remember 住 Flow，否则每次重组都会生成新的 Flow 实例，导致 collectAsStateWithLifecycle 重新订阅
    val settingsFlow = remember(context) {
        context.appSettingStore.data
            .catch { cause ->
                if (cause is IOException) emit(AppSettings.getDefaultInstance()) else throw cause
            }
    }
    return settingsFlow
        .collectAsStateWithLifecycle(initialValue = WandererJournal.appSettingsSnapshot)
        .value
}

/**
 * Material 3 主题
 *
 * 主题模式与动态配色直接取自 DataStore，设置项变更后会立即重组生效。
 *
 * @param edgeToEdge 是否开启边到边沉浸式（推荐开启，配合 Scaffold 自动处理安全区域）
 */
@Composable
fun MaterialAppTheme(
    edgeToEdge: Boolean = true,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current

    // 决定最终的 ColorScheme
    val appSettings = rememberAppSettings()
    val themeMode = ThemeMode.entries.getOrElse(appSettings.themeMode) {
        ThemeMode.FOLLOW_SYSTEM
    }
    val darkTheme = when (themeMode) {
        ThemeMode.LIGHT_MODE -> false
        ThemeMode.DARK_MODE -> true
        ThemeMode.FOLLOW_SYSTEM -> isSystemInDarkTheme()
    }
    val dynamicColor = appSettings.dynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

    val colorScheme = if (dynamicColor) {
        if (darkTheme) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
    } else {
        rememberStaticColorScheme(darkTheme = darkTheme)
    }

    // 2. 控制状态栏和导航栏的外观（对应你 XML 中的 windowLightStatusBar 和 navigationBarColor）
    val view = LocalView.current
    if (!view.isInEditMode) {
        SideEffect {
            val activity = view.context as? ComponentActivity
            if (edgeToEdge && activity != null) {
                // 使用现代 AndroidX 推荐的 enableEdgeToEdge 动态更新系统栏样式
                val barStyle = if (darkTheme) {
                    SystemBarStyle.dark(android.graphics.Color.TRANSPARENT)
                } else {
                    SystemBarStyle.light(
                        android.graphics.Color.TRANSPARENT,
                        android.graphics.Color.TRANSPARENT
                    )
                }
                activity.enableEdgeToEdge(
                    statusBarStyle = barStyle,
                    navigationBarStyle = barStyle
                )
            } else {
                // 兼容非 EdgeToEdge 模式（严格对齐你原 XML 中的 colorSurface 填充）
                val window = (view.context as Activity).window
                @Suppress("DEPRECATION")
                window.statusBarColor = colorScheme.surface.toArgb()
                @Suppress("DEPRECATION")
                window.navigationBarColor = colorScheme.surface.toArgb()

                WindowCompat.getInsetsController(window, view).apply {
                    // 深色模式下为 false（浅色图标），浅色模式下为 true（深色图标）
                    isAppearanceLightStatusBars = !darkTheme
                    isAppearanceLightNavigationBars = !darkTheme
                }
            }
        }
    }

    MaterialExpressiveTheme(
        colorScheme = colorScheme,
        motionScheme = MotionScheme.expressive(),
        content = content
    )
}
