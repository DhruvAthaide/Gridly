package com.dhruvathaide.gridly.ui.design

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import com.dhruvathaide.gridly.ui.theme.contentColorOn

private val SEGMENT_PADDING: Dp = 2.dp
private val SCROLLING_SEGMENT_ROOM: Dp = 16.dp
private val EDGE_FADE: Dp = 24.dp

/**
 * A row of exclusive choices with a marker that slides to the selected one. When the labels can't
 * all fit, the row scrolls sideways and fades at whichever edge has more beyond it.
 */
@Composable
fun SegmentedTabs(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier) {
    val measurer: TextMeasurer = rememberTextMeasurer()
    val style: TextStyle = MaterialTheme.typography.labelMedium
    val density = LocalDensity.current
    val natural: List<Dp> = with(density) {
        labels.map { measurer.measure(it.uppercase(), style, maxLines = 1).size.width.toDp() + SEGMENT_PADDING * 2 }
    }

    BoxWithConstraints(modifier.fillMaxWidth().clip(CardShape).background(CarbonFiber).padding(4.dp)) {
        val widths: List<Dp> = segmentWidths(natural, maxWidth)
        val starts: List<Dp> = widths.runningFold(0.dp) { start, width -> start + width }
        val height: Dp = with(density) { style.lineHeight.toDp() + 20.dp }.coerceAtLeast(48.dp)
        val markerAt: Dp by animateDpAsState(starts[selected], spring(stiffness = 500f), label = "segment")
        val markerWidth: Dp by animateDpAsState(widths[selected], spring(stiffness = 500f), label = "segmentWidth")
        val scroll: ScrollState = rememberScrollState()
        // Keeps the chosen segment in view, with the one before it showing.
        LaunchedEffect(selected) {
            scroll.animateScrollTo(with(density) { starts[(selected - 1).coerceAtLeast(0)].roundToPx() })
        }
        Box(Modifier.edgeFade(scroll, CarbonFiber).horizontalScroll(scroll)) {
            Box(
                Modifier.offset(x = markerAt).width(markerWidth).height(height).clip(slantShape(6.dp))
                    .background(MaterialTheme.colorScheme.primary)
            )
            Row {
                labels.forEachIndexed { index, label ->
                    Box(
                        modifier = Modifier.width(widths[index]).height(height).selectable(
                            selected = index == selected,
                            role = Role.Tab,
                            onClick = { onSelect(index) }
                        ),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = label.uppercase(),
                            style = style,
                            color = if (index == selected) contentColorOn(MaterialTheme.colorScheme.primary) else TextSecondary,
                            maxLines = 1,
                            softWrap = false
                        )
                    }
                }
            }
        }
    }
}

/** Equal shares if every label fits one, else sized to the labels, else wider than [available]. */
private fun segmentWidths(natural: List<Dp>, available: Dp): List<Dp> {
    val share: Dp = available / natural.size
    val total: Dp = natural.fold(0.dp) { sum, width -> sum + width }
    return when {
        natural.all { it <= share } -> List(natural.size) { share }
        total <= available -> natural.map { it + (available - total) / natural.size }
        else -> natural.map { it + SCROLLING_SEGMENT_ROOM }
    }
}

private fun Modifier.edgeFade(scroll: ScrollState, color: Color): Modifier = drawWithContent {
    drawContent()
    val fade: Float = EDGE_FADE.toPx()
    if (scroll.canScrollBackward) {
        drawRect(Brush.horizontalGradient(listOf(color, Color.Transparent), 0f, fade), size = Size(fade, size.height))
    }
    if (scroll.canScrollForward) {
        drawRect(
            brush = Brush.horizontalGradient(listOf(Color.Transparent, color), size.width - fade, size.width),
            topLeft = Offset(size.width - fade, 0f),
            size = Size(fade, size.height)
        )
    }
}

/** A chip that can be switched on and off, in the colour of what it stands for. */
@Composable
fun ToggleChip(label: String, selected: Boolean, color: Color, onToggle: () -> Unit, modifier: Modifier) {
    Box(
        modifier = modifier
            .clip(slantShape(5.dp))
            .background(if (selected) color else SurfaceElevated)
            .selectable(selected = selected, role = Role.Checkbox, onClick = onToggle)
            .heightIn(min = 40.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = if (selected) contentColorOn(color) else TextPrimary,
            maxLines = 1
        )
    }
}

/** A number with its caption, for rows of headline figures. */
@Composable
fun StatTile(value: String, caption: String, modifier: Modifier) {
    Column(
        modifier = modifier.cardSurface().padding(horizontal = 8.dp, vertical = 12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        FitText(value, MaterialTheme.typography.titleLarge, TextPrimary, TextAlign.Center, 2, Modifier)
        FitText(caption.uppercase(), MaterialTheme.typography.labelSmall, TextTertiary, TextAlign.Center, 3, Modifier)
    }
}

/** The thin bar in a team's colour that leads a driver or team row. */
@Composable
fun RowScope.TeamStripe(color: Color) {
    Box(Modifier.width(4.dp).fillMaxHeight().clip(slantShape(1.dp)).background(color))
}
