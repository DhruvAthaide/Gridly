package com.dhruvathaide.gridly.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.ui.theme.BorderMedium
import com.dhruvathaide.gridly.ui.theme.BorderSubtle
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import kotlin.math.abs

private const val GRID_LINES = 4
private const val DRAW_MS = 900

/** A line in a chart, in data coordinates with x ascending. */
data class ChartSeries(val label: String, val color: Color, val dashed: Boolean, val points: List<Offset>)

/** What each edge of the plot stands for. [top] may be smaller than [bottom], as for positions. */
data class ChartScale(val left: Float, val right: Float, val bottom: Float, val top: Float)

/**
 * Line chart with a touch readout: tap or drag sideways to read every series at one x. Values
 * outside the scale are drawn on its edge.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun LineChart(
    series: List<ChartSeries>,
    scale: ChartScale,
    xLabel: (Float) -> String,
    yLabel: (Float) -> String,
    description: String,
    height: Dp,
    modifier: Modifier
) {
    val measurer: TextMeasurer = rememberTextMeasurer()
    val labelStyle: TextStyle = MaterialTheme.typography.labelSmall.copy(color = TextTertiary)
    val drawn = remember { Animatable(0f) }
    var cursor: Float? by remember(scale.left, scale.right) { mutableStateOf(null) }
    LaunchedEffect(Unit) { drawn.animateTo(1f, tween(DRAW_MS, easing = FastOutSlowInEasing)) }

    Column(modifier, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Canvas(
            Modifier
                .fillMaxWidth()
                .height(height)
                .semantics { contentDescription = description }
                .pointerInput(scale) {
                    detectTapGestures { cursor = xAt(it.x, size.width.toFloat(), GUTTER.toPx(), scale) }
                }
                .pointerInput(scale) {
                    detectHorizontalDragGestures { change, _ ->
                        change.consume()
                        cursor = xAt(change.position.x, size.width.toFloat(), GUTTER.toPx(), scale)
                    }
                }
        ) {
            val gutter: Float = GUTTER.toPx()
            val labelHeight: Int = measurer.measure("0", labelStyle).size.height
            // Room above the plot, so the top label is centred on its gridline like the others.
            val inset: Float = labelHeight / 2f
            val foot: Float = labelHeight + 4.dp.toPx()
            val width: Float = size.width - gutter
            val plotHeight: Float = size.height - inset - foot
            val floor: Float = inset + plotHeight
            if (width <= 0f || plotHeight <= 0f) return@Canvas

            fun px(x: Float): Float = gutter + (x - scale.left) / span(scale.left, scale.right) * width
            fun py(y: Float): Float =
                floor - ((y - scale.bottom) / span(scale.bottom, scale.top)).coerceIn(0f, 1f) * plotHeight

            drawGrid(scale, yLabel, measurer, labelStyle, gutter, inset, plotHeight)
            drawXLabels(scale, xLabel, measurer, labelStyle, gutter, floor)

            // The margin keeps a line that runs along the top or bottom edge from being halved.
            val margin: Float = 3.dp.toPx()
            clipRect(left = gutter, top = inset - margin, right = gutter + width * drawn.value, bottom = floor + margin) {
                series.forEach { line ->
                    if (line.points.isEmpty()) return@forEach
                    val path = Path()
                    line.points.forEachIndexed { index, point ->
                        if (index == 0) path.moveTo(px(point.x), py(point.y)) else path.lineTo(px(point.x), py(point.y))
                    }
                    val dash: PathEffect? =
                        if (line.dashed) PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx())) else null
                    drawPath(path, line.color, style = Stroke(2.dp.toPx(), join = StrokeJoin.Round, pathEffect = dash))
                    if (line.points.size == 1) {
                        drawCircle(line.color, 3.dp.toPx(), Offset(px(line.points[0].x), py(line.points[0].y)))
                    }
                }
            }

            val at: Float = cursor ?: return@Canvas
            drawLine(TextSecondary, Offset(px(at), inset), Offset(px(at), floor), 1.dp.toPx())
            series.forEach { line ->
                nearest(line.points, at)?.let { drawCircle(line.color, 4.dp.toPx(), Offset(px(it.x), py(it.y))) }
            }
        }
        val at: Float? = cursor
        if (at != null) Text(xLabel(at), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            series.forEach { line ->
                val value: String? = at?.let { x -> nearest(line.points, x)?.let { yLabel(it.y) } }
                Text(
                    text = (if (line.dashed) "╌ " else "━ ") + line.label + value?.let { "  $it" }.orEmpty(),
                    style = MaterialTheme.typography.labelMedium,
                    color = line.color
                )
            }
        }
        if (at == null) {
            Text("Touch the chart to read values.", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
    }
}

private val GUTTER: Dp = 52.dp

private fun span(from: Float, to: Float): Float = if (to == from) 1f else to - from

private fun xAt(pixel: Float, width: Float, gutter: Float, scale: ChartScale): Float {
    val share: Float = ((pixel - gutter) / (width - gutter).coerceAtLeast(1f)).coerceIn(0f, 1f)
    return scale.left + share * (scale.right - scale.left)
}

/** The point closest to [x], unless the series doesn't reach that far. */
private fun nearest(points: List<Offset>, x: Float): Offset? {
    if (points.isEmpty()) return null
    val slack: Float = (points.last().x - points.first().x) / points.size.coerceAtLeast(2) * 2
    if (x < points.first().x - slack || x > points.last().x + slack) return null
    return points.minByOrNull { abs(it.x - x) }
}

private fun DrawScope.drawGrid(
    scale: ChartScale,
    yLabel: (Float) -> String,
    measurer: TextMeasurer,
    style: TextStyle,
    gutter: Float,
    inset: Float,
    plotHeight: Float
) {
    for (line in 0..GRID_LINES) {
        val share: Float = line.toFloat() / GRID_LINES
        val y: Float = inset + plotHeight - share * plotHeight
        drawLine(if (line == 0) BorderMedium else BorderSubtle, Offset(gutter, y), Offset(size.width, y), 1.dp.toPx())
        val text: TextLayoutResult = measurer.measure(yLabel(scale.bottom + share * (scale.top - scale.bottom)), style, maxLines = 1)
        drawText(text, topLeft = Offset((gutter - text.size.width - 6.dp.toPx()).coerceAtLeast(0f), y - text.size.height / 2f))
    }
}

private fun DrawScope.drawXLabels(
    scale: ChartScale,
    xLabel: (Float) -> String,
    measurer: TextMeasurer,
    style: TextStyle,
    gutter: Float,
    floor: Float
) {
    val width: Float = size.width - gutter
    listOf(0f, 0.5f, 1f).forEach { share ->
        val text: TextLayoutResult = measurer.measure(xLabel(scale.left + share * (scale.right - scale.left)), style, maxLines = 1)
        val left: Float = (gutter + share * width - text.size.width * share).coerceAtLeast(0f)
        drawText(text, topLeft = Offset(left, floor + 4.dp.toPx()))
    }
}
