package com.wanderer.journal.ui.theme

import android.content.res.Configuration
import android.content.res.Resources
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.annotation.ChecksSdkIntAtLeast
import androidx.annotation.ColorRes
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalResources
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.enums.settings.ThemeMode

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
            val night = if (dark) Configuration.UI_MODE_NIGHT_YES else Configuration.UI_MODE_NIGHT_NO
            uiMode = (uiMode and Configuration.UI_MODE_NIGHT_MASK.inv()) or night
        }
        context.createConfigurationContext(config).resources
    }
    val scheme = remember(context, resources, dark, dynamicColor) {
        if (dynamicColor && supportsDynamicColor) {
            if (dark) dynamicDarkColorScheme(context) else dynamicLightColorScheme(context)
        } else {
            staticColorScheme(resources)
        }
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

    CompositionLocalProvider(LocalResources provides resources) {
        MaterialExpressiveTheme(
            colorScheme = animateColorScheme(scheme),
            motionScheme = MotionScheme.expressive(),
            content = content
        )
    }
}

/** 只过渡配色，保留现有导航栈和页面状态。连续切换时从当前颜色继续。 */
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

private fun staticColorScheme(resources: Resources): ColorScheme {
    fun color(@ColorRes id: Int) = Color(resources.getColor(id, null))

    return ColorScheme(
        primary = color(R.color.md_theme_primary),
        onPrimary = color(R.color.md_theme_onPrimary),
        primaryContainer = color(R.color.md_theme_primaryContainer),
        onPrimaryContainer = color(R.color.md_theme_onPrimaryContainer),
        secondary = color(R.color.md_theme_secondary),
        onSecondary = color(R.color.md_theme_onSecondary),
        secondaryContainer = color(R.color.md_theme_secondaryContainer),
        onSecondaryContainer = color(R.color.md_theme_onSecondaryContainer),
        tertiary = color(R.color.md_theme_tertiary),
        onTertiary = color(R.color.md_theme_onTertiary),
        tertiaryContainer = color(R.color.md_theme_tertiaryContainer),
        onTertiaryContainer = color(R.color.md_theme_onTertiaryContainer),
        error = color(R.color.md_theme_error),
        onError = color(R.color.md_theme_onError),
        errorContainer = color(R.color.md_theme_errorContainer),
        onErrorContainer = color(R.color.md_theme_onErrorContainer),
        background = color(R.color.md_theme_background),
        onBackground = color(R.color.md_theme_onBackground),
        surface = color(R.color.md_theme_surface),
        onSurface = color(R.color.md_theme_onSurface),
        surfaceVariant = color(R.color.md_theme_surfaceVariant),
        onSurfaceVariant = color(R.color.md_theme_onSurfaceVariant),
        outline = color(R.color.md_theme_outline),
        outlineVariant = color(R.color.md_theme_outlineVariant),
        scrim = color(R.color.md_theme_scrim),
        surfaceTint = color(R.color.md_theme_primary),
        inverseSurface = color(R.color.md_theme_inverseSurface),
        inverseOnSurface = color(R.color.md_theme_inverseOnSurface),
        inversePrimary = color(R.color.md_theme_inversePrimary),
        primaryFixed = color(R.color.md_theme_primaryFixed),
        onPrimaryFixed = color(R.color.md_theme_onPrimaryFixed),
        primaryFixedDim = color(R.color.md_theme_primaryFixedDim),
        onPrimaryFixedVariant = color(R.color.md_theme_onPrimaryFixedVariant),
        secondaryFixed = color(R.color.md_theme_secondaryFixed),
        onSecondaryFixed = color(R.color.md_theme_onSecondaryFixed),
        secondaryFixedDim = color(R.color.md_theme_secondaryFixedDim),
        onSecondaryFixedVariant = color(R.color.md_theme_onSecondaryFixedVariant),
        tertiaryFixed = color(R.color.md_theme_tertiaryFixed),
        onTertiaryFixed = color(R.color.md_theme_onTertiaryFixed),
        tertiaryFixedDim = color(R.color.md_theme_tertiaryFixedDim),
        onTertiaryFixedVariant = color(R.color.md_theme_onTertiaryFixedVariant),
        surfaceDim = color(R.color.md_theme_surfaceDim),
        surfaceBright = color(R.color.md_theme_surfaceBright),
        surfaceContainerLowest = color(R.color.md_theme_surfaceContainerLowest),
        surfaceContainerLow = color(R.color.md_theme_surfaceContainerLow),
        surfaceContainer = color(R.color.md_theme_surfaceContainer),
        surfaceContainerHigh = color(R.color.md_theme_surfaceContainerHigh),
        surfaceContainerHighest = color(R.color.md_theme_surfaceContainerHighest),
    )
}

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
        onPrimaryFixedVariant = lerp(from.onPrimaryFixedVariant, to.onPrimaryFixedVariant, fraction),
        secondaryFixed = lerp(from.secondaryFixed, to.secondaryFixed, fraction),
        onSecondaryFixed = lerp(from.onSecondaryFixed, to.onSecondaryFixed, fraction),
        secondaryFixedDim = lerp(from.secondaryFixedDim, to.secondaryFixedDim, fraction),
        onSecondaryFixedVariant = lerp(from.onSecondaryFixedVariant, to.onSecondaryFixedVariant, fraction),
        tertiaryFixed = lerp(from.tertiaryFixed, to.tertiaryFixed, fraction),
        onTertiaryFixed = lerp(from.onTertiaryFixed, to.onTertiaryFixed, fraction),
        tertiaryFixedDim = lerp(from.tertiaryFixedDim, to.tertiaryFixedDim, fraction),
        onTertiaryFixedVariant = lerp(from.onTertiaryFixedVariant, to.onTertiaryFixedVariant, fraction),
        surfaceDim = lerp(from.surfaceDim, to.surfaceDim, fraction),
        surfaceBright = lerp(from.surfaceBright, to.surfaceBright, fraction),
        surfaceContainerLowest = lerp(from.surfaceContainerLowest, to.surfaceContainerLowest, fraction),
        surfaceContainerLow = lerp(from.surfaceContainerLow, to.surfaceContainerLow, fraction),
        surfaceContainer = lerp(from.surfaceContainer, to.surfaceContainer, fraction),
        surfaceContainerHigh = lerp(from.surfaceContainerHigh, to.surfaceContainerHigh, fraction),
        surfaceContainerHighest = lerp(from.surfaceContainerHighest, to.surfaceContainerHighest, fraction),
    )
