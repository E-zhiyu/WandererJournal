package com.wanderer.journal.ui.theme

import android.app.UiModeManager
import android.content.res.Configuration
import android.os.Build
import android.text.format.DateFormat
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.RequiresApi
import androidx.compose.animation.core.animate
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalResources
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import com.wanderer.journal.auxiliary.classes.DisplayDateTimeFormats
import com.wanderer.journal.auxiliary.enums.settings.ThemeMode

internal val LocalDateTimeFormats = compositionLocalOf<DisplayDateTimeFormats> {
    error("MaterialAppTheme is missing")
}

@get:ChecksSdkIntAtLeast(api = Build.VERSION_CODES.S)
internal val supportsDynamicColor: Boolean
    get() = Build.VERSION.SDK_INT >= Build.VERSION_CODES.S

@Composable
fun MaterialAppTheme(
    themeMode: ThemeMode = ThemeMode.FOLLOW_SYSTEM,
    dynamicColor: Boolean = false,
    content: @Composable () -> Unit
) {
    val context = LocalContext.current
    val configuration = LocalConfiguration.current
    val systemDark = isSystemInDarkTheme()
    val dark = themeMode.isDark(systemDark)

    // 仅在 Compose 树中使用所选明暗模式的资源，不修改 Activity 或系统配置。
    val resources = remember(context, configuration, dark) {
        val config = Configuration(configuration).apply {
            val night =
                if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        }
        context.createConfigurationContext(config).resources
    }
    val scheme = if (dynamicColor && supportsDynamicColor) {
        remember(context, resources, dark) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        }
    } else {
        val contrast = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE &&
            !LocalInspectionMode.current
        ) {
            systemContrast()
        } else {
            0f
        }
        staticColorScheme(dark, contrast)
    }

    val activity = LocalActivity.current as? ComponentActivity
    LaunchedEffect(activity, dark, systemDark) {
        val transparent = android.graphics.Color.TRANSPARENT
        val style = if (dark) {
            SystemBarStyle.dark(transparent)
        } else {
            SystemBarStyle.light(transparent, transparent)
        }
        activity?.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
    }

    // 切换系统时制不一定会重建 Activity，返回应用时重新读取。
    val locale = resources.configuration.locales[0]
    var is24Hour by remember(context, locale) { mutableStateOf(DateFormat.is24HourFormat(context)) }
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) {
        is24Hour = DateFormat.is24HourFormat(context)
    }
    val formats = remember(locale, is24Hour) { DisplayDateTimeFormats(locale, is24Hour) }
    CompositionLocalProvider(LocalResources provides resources, LocalDateTimeFormats provides formats) {
        MaterialExpressiveTheme(
            colorScheme = animateColorScheme(scheme),
            typography = AppTypography,
            motionScheme = MotionScheme.expressive(),
            content = content
        )
    }
}

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
@Composable
private fun systemContrast(): Float {
    val context = LocalContext.current
    val manager = remember(context) { context.getSystemService(UiModeManager::class.java) }
        ?: return 0f
    var contrast by remember(manager) { mutableFloatStateOf(manager.contrast) }
    DisposableEffect(manager) {
        val listener = UiModeManager.ContrastChangeListener { contrast = it }
        manager.addContrastChangeListener(context.mainExecutor, listener)
        contrast = manager.contrast
        onDispose { manager.removeContrastChangeListener(listener) }
    }
    return contrast
}

/**
 * 带有渐变动画的配色方案切换函数
 * 只过渡配色，保留现有导航栈和页面状态。连续切换时从当前颜色继续。
 *
 * @param target 切换到的配色方案
 **/
@Composable
private fun animateColorScheme(target: ColorScheme): ColorScheme {
    var current by remember { mutableStateOf(target) }
    LaunchedEffect(target) {
        if (current == target) return@LaunchedEffect
        val start = current
        animate(0f, 1f, animationSpec = tween(300)) { progress, _ ->
            current = interpolateColors(start, target, progress)
        }
        current = target
    }
    return current
}

/**
 * 动态配色切换时用于插值
 *
 * @param from 原来的配色方案
 * @param to 切换到的配色方案
 * @param fraction 插值的进度
 */
internal fun interpolateColors(from: ColorScheme, to: ColorScheme, fraction: Float): ColorScheme =
    ColorScheme(
        primary = lerp(from.primary, to.primary, fraction),
        onPrimary = lerp(from.onPrimary, to.onPrimary, fraction),
        primaryContainer = lerp(from.primaryContainer, to.primaryContainer, fraction),
        onPrimaryContainer = lerp(from.onPrimaryContainer, to.onPrimaryContainer, fraction),
        secondary = lerp(from.secondary, to.secondary, fraction),
        onSecondary = lerp(from.onSecondary, to.onSecondary, fraction),
        secondaryContainer = lerp(from.secondaryContainer, to.secondaryContainer, fraction),
        onSecondaryContainer = lerp(from.onSecondaryContainer, to.onSecondaryContainer, fraction),
        tertiary = lerp(from.tertiary, to.tertiary, fraction),
        onTertiary = lerp(from.onTertiary, to.onTertiary, fraction),
        tertiaryContainer = lerp(from.tertiaryContainer, to.tertiaryContainer, fraction),
        onTertiaryContainer = lerp(from.onTertiaryContainer, to.onTertiaryContainer, fraction),
        error = lerp(from.error, to.error, fraction),
        onError = lerp(from.onError, to.onError, fraction),
        errorContainer = lerp(from.errorContainer, to.errorContainer, fraction),
        onErrorContainer = lerp(from.onErrorContainer, to.onErrorContainer, fraction),
        background = lerp(from.background, to.background, fraction),
        onBackground = lerp(from.onBackground, to.onBackground, fraction),
        surface = lerp(from.surface, to.surface, fraction),
        onSurface = lerp(from.onSurface, to.onSurface, fraction),
        surfaceVariant = lerp(from.surfaceVariant, to.surfaceVariant, fraction),
        onSurfaceVariant = lerp(from.onSurfaceVariant, to.onSurfaceVariant, fraction),
        outline = lerp(from.outline, to.outline, fraction),
        outlineVariant = lerp(from.outlineVariant, to.outlineVariant, fraction),
        scrim = lerp(from.scrim, to.scrim, fraction),
        surfaceTint = lerp(from.surfaceTint, to.surfaceTint, fraction),
        inverseSurface = lerp(from.inverseSurface, to.inverseSurface, fraction),
        inverseOnSurface = lerp(from.inverseOnSurface, to.inverseOnSurface, fraction),
        inversePrimary = lerp(from.inversePrimary, to.inversePrimary, fraction),
        primaryFixed = lerp(from.primaryFixed, to.primaryFixed, fraction),
        onPrimaryFixed = lerp(from.onPrimaryFixed, to.onPrimaryFixed, fraction),
        primaryFixedDim = lerp(from.primaryFixedDim, to.primaryFixedDim, fraction),
        onPrimaryFixedVariant = lerp(
            from.onPrimaryFixedVariant,
            to.onPrimaryFixedVariant,
            fraction
        ),
        secondaryFixed = lerp(from.secondaryFixed, to.secondaryFixed, fraction),
        onSecondaryFixed = lerp(from.onSecondaryFixed, to.onSecondaryFixed, fraction),
        secondaryFixedDim = lerp(from.secondaryFixedDim, to.secondaryFixedDim, fraction),
        onSecondaryFixedVariant = lerp(
            from.onSecondaryFixedVariant,
            to.onSecondaryFixedVariant,
            fraction
        ),
        tertiaryFixed = lerp(from.tertiaryFixed, to.tertiaryFixed, fraction),
        onTertiaryFixed = lerp(from.onTertiaryFixed, to.onTertiaryFixed, fraction),
        tertiaryFixedDim = lerp(from.tertiaryFixedDim, to.tertiaryFixedDim, fraction),
        onTertiaryFixedVariant = lerp(
            from.onTertiaryFixedVariant,
            to.onTertiaryFixedVariant,
            fraction
        ),
        surfaceDim = lerp(from.surfaceDim, to.surfaceDim, fraction),
        surfaceBright = lerp(from.surfaceBright, to.surfaceBright, fraction),
        surfaceContainerLowest = lerp(
            from.surfaceContainerLowest,
            to.surfaceContainerLowest,
            fraction
        ),
        surfaceContainerLow = lerp(from.surfaceContainerLow, to.surfaceContainerLow, fraction),
        surfaceContainer = lerp(from.surfaceContainer, to.surfaceContainer, fraction),
        surfaceContainerHigh = lerp(from.surfaceContainerHigh, to.surfaceContainerHigh, fraction),
        surfaceContainerHighest = lerp(
            from.surfaceContainerHighest,
            to.surfaceContainerHighest,
            fraction
        ),
    )
