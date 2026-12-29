package com.wanderer.journal.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.Image
import androidx.compose.runtime.Composable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat
import androidx.core.graphics.drawable.toBitmap
import com.wanderer.journal.helpers.LauncherIcon

internal val LocalAppIcon = compositionLocalOf { LauncherIcon.COLOR }

@Composable
internal fun AppIcon(modifier: Modifier = Modifier) {
    val context = LocalContext.current
    val icon = LocalAppIcon.current.resource
    // 与桌面共用系统深浅色配置，避免应用内主题覆盖图标配色。
    val bitmap = remember(context, icon, LocalConfiguration.current) {
        ContextCompat.getDrawable(context, icon)
            ?.toBitmap(config = Bitmap.Config.ARGB_8888)
            ?.asImageBitmap()
    }
    if (bitmap != null) {
        Image(bitmap = bitmap, contentDescription = null, modifier = modifier)
    }
}
