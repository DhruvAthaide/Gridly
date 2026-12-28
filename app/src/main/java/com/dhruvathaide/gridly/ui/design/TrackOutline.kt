package com.dhruvathaide.gridly.ui.design

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathMeasure
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.ui.theme.TextPrimary

private const val DRAW_MS = 1_400

/** The circuit's shape, drawn as one lap when it first appears. Draws nothing for an unknown circuit. */
@Composable
fun TrackOutline(circuitKey: Int?, color: Color, strokeWidth: Dp, modifier: Modifier) {
    val context = LocalContext.current
    val points: List<Int>? by produceState<List<Int>?>(initialValue = null, circuitKey) {
        value = circuitKey?.let { context.appGraph.outlines.outline(it) }
    }
    val shape: List<Int>? = points
    if (circuitKey == null || shape == null) Box(modifier) else Lap(circuitKey, shape, color, strokeWidth, modifier)
}

/** [shape] alternates x and y. */
@Composable
private fun Lap(circuitKey: Int, shape: List<Int>, color: Color, strokeWidth: Dp, modifier: Modifier) {
    val drawn = rememberEntrance(circuitKey, 0f, tween(DRAW_MS, easing = FastOutSlowInEasing))
    Box(
        modifier.drawWithCache {
            val places: List<Offset> = fit(shape, size, strokeWidth.toPx() * 2)
            val lap = Path().apply {
                places.forEachIndexed { index, place ->
                    if (index == 0) moveTo(place.x, place.y) else lineTo(place.x, place.y)
                }
                close()
            }
            val measure = PathMeasure().apply { setPath(lap, false) }
            val stroke = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
            onDrawBehind {
                val start: Offset = places.firstOrNull() ?: return@onDrawBehind
                val visible = Path()
                measure.getSegment(0f, measure.length * drawn.value, visible, true)
                drawPath(lap, color.copy(alpha = 0.18f), style = stroke)
                drawPath(visible, color, style = stroke)
                drawCircle(TextPrimary, radius = strokeWidth.toPx() * 1.5f, center = start)
            }
        }
    )
}

/** The points scaled and centred to fill [size] inside [inset]. Empty when there is no room. */
private fun fit(shape: List<Int>, size: Size, inset: Float): List<Offset> {
    val xs: List<Int> = shape.filterIndexed { index, _ -> index % 2 == 0 }
    val ys: List<Int> = shape.filterIndexed { index, _ -> index % 2 == 1 }
    val width: Int = xs.max().coerceAtLeast(1)
    val height: Int = ys.max().coerceAtLeast(1)
    val scale: Float = minOf((size.width - inset * 2) / width, (size.height - inset * 2) / height)
    if (scale <= 0f) return emptyList()
    val left: Float = (size.width - width * scale) / 2
    val top: Float = (size.height - height * scale) / 2
    return xs.indices.map { Offset(left + xs[it] * scale, top + ys[it] * scale) }
}
