package com.wanderer.journal.ui.pages.main.settings.sub.media

import androidx.annotation.StringRes
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.rememberTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties
import com.wanderer.journal.R

@Composable
internal fun FormatHelpButton(enabled: Boolean) {
    val visible = remember { MutableTransitionState(false) }
    val dismiss = remember { { visible.targetState = false } }

    // Popup 以父布局为锚点，让 Box 只包住说明按钮。
    Box {
        IconButton(enabled = enabled, onClick = { visible.targetState = true }) {
            Icon(painterResource(R.drawable.outline_info_24), stringResource(R.string.media_compress_format_help))
        }
        if (visible.targetState || !visible.isIdle) {
            val position = remember { FormatHelpPositionProvider() }
            Popup(
                popupPositionProvider = position,
                onDismissRequest = dismiss,
                properties = PopupProperties(focusable = true)
            ) {
                // 保持窗口的测量尺寸不变，等缩回和淡出都结束后再移除窗口。
                val transition = rememberTransition(visible, label = "formatHelp")
                val scale by transition.animateFloat(
                    transitionSpec = { tween(if (targetState) 230 else 160) },
                    label = "scale"
                ) { if (it) 1f else 0.35f }
                val opacity by transition.animateFloat(
                    transitionSpec = { tween(if (targetState) 150 else 130) },
                    label = "opacity"
                ) { if (it) 1f else 0f }

                Box(
                    Modifier.width(336.dp).heightIn(max = 432.dp)
                        .graphicsLayer {
                            transformOrigin = position.origin
                            scaleX = scale
                            scaleY = scale
                            alpha = opacity
                        }
                ) {
                    // 留出按钮半径和阴影空间，让动画起点始终位于窗口内。
                    Box(Modifier.matchParentSize().pointerInput(Unit) { detectTapGestures { dismiss() } })
                    FormatHelpCard(Modifier.padding(horizontal = 12.dp, vertical = 28.dp), dismiss)
                }
            }
        }
    }
}

@Composable
private fun FormatHelpCard(modifier: Modifier, onDismiss: () -> Unit) {
    Surface(
        modifier = modifier,
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
        shadowElevation = 6.dp
    ) {
        Column(Modifier.verticalScroll(rememberScrollState())) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    stringResource(R.string.media_compress_format_help),
                    modifier = Modifier.weight(1f).padding(start = 16.dp),
                    style = MaterialTheme.typography.titleSmall
                )
                IconButton(onClick = onDismiss) {
                    Icon(painterResource(R.drawable.outline_close_small_24), stringResource(R.string.common_action_close))
                }
            }
            Column(
                Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                FormatHint(R.string.media_compress_format_jpeg, R.string.media_compress_help_jpeg)
                FormatHint(R.string.media_compress_format_png, R.string.media_compress_help_png)
                FormatHint(R.string.media_compress_format_webp, R.string.media_compress_help_webp)
            }
        }
    }
}

@Composable
private fun FormatHint(@StringRes format: Int, @StringRes description: Int) {
    val label = stringResource(format)
    val text = stringResource(description)
    val start = text.indexOf(label)
    val emphasis = SpanStyle(color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.SemiBold)
    Text(
        buildAnnotatedString {
            append(text)
            if (start >= 0) addStyle(emphasis, start, start + label.length)
        },
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

internal class FormatHelpPositionProvider : PopupPositionProvider {
    var origin by mutableStateOf(TransformOrigin.Center)
        private set

    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ): IntOffset {
        val center = anchorBounds.center
        val width = popupContentSize.width
        val height = popupContentSize.height
        val maxX = (windowSize.width - width).coerceAtLeast(0)
        val maxY = (windowSize.height - height).coerceAtLeast(0)
        val x = (center.x - width / 2).coerceIn(0, maxX)
        val y = when {
            center.y <= maxY -> center.y
            center.y >= height -> center.y - height
            center.y < windowSize.height / 2 -> maxY
            else -> 0
        }.coerceIn(0, maxY)

        // 贴边、翻到上方或空间不足时，仍以按钮中心在浮窗内的实际坐标缩放。
        origin = TransformOrigin(
            (center.x - x).toFloat() / width.coerceAtLeast(1),
            (center.y - y).toFloat() / height.coerceAtLeast(1)
        )
        return IntOffset(x, y)
    }
}
