package com.dhruvathaide.gridly.ui.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.ui.theme.BorderSubtle
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.TextPrimary

/** Wide screens keep content in a readable column instead of stretching it. */
val CONTENT_MAX_WIDTH: Dp = 840.dp
val SCREEN_PADDING: Dp = 16.dp

val CardShape: Shape = RoundedCornerShape(topStart = 4.dp, topEnd = 16.dp, bottomStart = 16.dp, bottomEnd = 16.dp)

/** A rectangle with its trailing edge cut on a slant, as on F1 graphics. */
@Composable
fun slantShape(cut: Dp): Shape {
    val cutPx: Float = with(LocalDensity.current) { cut.toPx() }
    return GenericShape { size, _ ->
        moveTo(0f, 0f)
        lineTo(size.width - cutPx, 0f)
        lineTo(size.width, size.height)
        lineTo(0f, size.height)
        close()
    }
}

fun Modifier.cardSurface(): Modifier =
    this.clip(CardShape).background(CarbonFiber).border(1.dp, BorderSubtle, CardShape)

/** A full-width column that stops growing on tablets and in landscape. */
fun Modifier.contentWidth(): Modifier = this.widthIn(max = CONTENT_MAX_WIDTH).fillMaxWidth()

@Composable
fun SectionHeader(title: String, modifier: Modifier, trailing: @Composable RowScope.() -> Unit) {
    Row(
        modifier = modifier.fillMaxWidth().padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.width(4.dp).height(18.dp).clip(slantShape(2.dp)).background(MaterialTheme.colorScheme.primary))
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(Modifier.width(4.dp))
        trailing()
    }
}
