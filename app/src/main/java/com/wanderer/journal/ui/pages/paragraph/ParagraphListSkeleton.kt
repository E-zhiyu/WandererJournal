package com.wanderer.journal.ui.pages.paragraph

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.wanderer.journal.R
import com.wanderer.journal.auxiliary.classes.Interval
import com.wanderer.journal.auxiliary.classes.Radius
import com.wanderer.journal.ui.components.screen.ShimmerSkeleton
import com.wanderer.journal.ui.components.screen.SkeletonScope
import com.wanderer.journal.ui.theme.MaterialAppTheme

/** 段落列表首次加载时的骨架屏。仅写日记时用 [bottomPadding] 避让输入栏。 */
@Composable
fun ParagraphLoadingState(
    modifier: Modifier = Modifier,
    bottomPadding: Dp = 0.dp
) {
    val loading = stringResource(R.string.a11y_loading_paragraphs)
    val cardColor = MaterialTheme.colorScheme.surfaceContainerHighest
    ShimmerSkeleton(
        modifier = modifier
            .fillMaxSize()
            .padding(bottom = bottomPadding)
            .semantics { contentDescription = loading }
    ) {
        paragraphList(cardColor)
    }
}

/** 交替绘制多段和单段的日期分组，只生成可见区域所需的轮廓。 */
internal fun SkeletonScope.paragraphList(cardColor: Color) {
    var top = 0.dp
    while (top < height) {
        top = datePill(top, cardColor)
        top =
            paragraph(top, cardColor, 0.95f, 0.87f, 0.53f, tags = true, bottomRadius = Radius.Small)
        top = paragraph(top, cardColor, 0.90f, 0.63f, topRadius = Radius.Small)
        if (top >= height) break
        top = datePill(top, cardColor)
        top = paragraph(top, cardColor, 0.98f, 0.82f, 0.35f)
    }
}

private fun SkeletonScope.datePill(top: Dp, color: Color): Dp {
    val pillWidth = minOf(width, 122.dp)
    val start = (width - pillWidth) / 2
    block(start, top + 15.dp, pillWidth, 26.dp, color = color.copy(alpha = 0.5f))
    block(start + 14.dp, top + 23.dp, pillWidth - 28.dp, 10.dp)
    return top + 56.dp
}

private fun SkeletonScope.paragraph(
    top: Dp,
    color: Color,
    vararg lineWidths: Float,
    tags: Boolean = false,
    topRadius: Dp = Radius.Large,
    bottomRadius: Dp = Radius.Large
): Dp {
    val side = Interval.SidePadding
    val padding = Interval.DefaultPadding
    val cardTop = top + Interval.AdjacentPadding
    val start = side + padding
    val textWidth = width - start * 2
    var y = cardTop + padding
    lineWidths.forEachIndexed { index, fraction ->
        if (index > 0) y += 9.dp
        block(start, y, textWidth * fraction, 11.dp)
        y += 11.dp
    }
    if (tags) {
        y += 12.dp
        block(start, y, minOf(56.dp, textWidth), 21.dp)
        block(start + 62.dp, y, minOf(68.dp, textWidth - 62.dp), 21.dp)
        y += 21.dp
    }
    y += 12.dp
    val timeWidth = minOf(36.dp, textWidth)
    block(start + textWidth - timeWidth, y, timeWidth, 8.dp)
    val bottom = y + 8.dp + padding
    block(side, cardTop, width - side * 2, bottom - cardTop, topRadius, bottomRadius, color)
    return bottom
}

@Preview(
    name = "段落加载 · 浅色",
    widthDp = 390,
    heightDp = 695,
    showSystemUi = true
)
@Preview(
    name = "段落加载 · 深色",
    widthDp = 390,
    heightDp = 695,
    uiMode = Configuration.UI_MODE_NIGHT_YES,
    showSystemUi = true
)
@Composable
private fun ParagraphLoadingPreview() {
    MaterialAppTheme {
        Surface { ParagraphLoadingState() }
    }
}
