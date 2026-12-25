package com.wanderer.journal.ui.components

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.wanderer.journal.auxiliary.classes.Radius
import dev.chrisbanes.haze.HazeInput
import dev.chrisbanes.haze.HazeState
import dev.chrisbanes.haze.blur.hazeBlur

/** 段落日期和角色关系共用的粘性头部。仅模糊胶囊下方的列表内容。 */
@Composable
fun StickyHeaderPill(text: String, hazeState: HazeState) {
    val colors = MaterialTheme.colorScheme
    val blurStyle = rememberBlurStyle(backgroundColor = colors.surface, blurRadius = 15.dp)
    val shape = RoundedCornerShape(Radius.Large)

    Box(
        modifier = Modifier.fillMaxWidth().padding(vertical = 15.dp),
        contentAlignment = Alignment.Center,
    ) {
        Surface(
            modifier = Modifier
                .clip(shape)
                .hazeBlur(input = HazeInput.Sources(hazeState), style = blurStyle),
            shape = shape,
            color = colors.surfaceContainerHighest.copy(alpha = 0.5f),
            contentColor = colors.onSurface,
        ) {
            Text(
                text = text,
                style = MaterialTheme.typography.bodySmall,
                modifier = Modifier
                    .semantics { heading() }
                    .padding(horizontal = 10.dp, vertical = 5.dp),
            )
        }
    }
}
