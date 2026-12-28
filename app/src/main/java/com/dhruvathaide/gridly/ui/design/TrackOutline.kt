package com.dhruvathaide.gridly.ui.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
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

/** The circuit's shape, drawn as one lap when it appears. Draws nothing for an unknown circuit. */
@Composable
fun TrackOutline(circuitKey: Int?, color: Color, strokeWidth: Dp, modifier: Modifier) {
    val context = LocalContext.current
    val points: List<Int>? by produceState<List<Int>?>(initialValue = null, circuitKey) {
        value = circuitKey?.let { context.appGraph.outlines.outline(it) }
    }
    val drawn = remember(circuitKey) { Animatable(0f) }
    LaunchedEffect(points) {
        if (points != null) drawn.animateTo(1f, tween(DRAW_MS, easing = FastOutSlowInEasing))
    }

    Canvas(modifier) {
        val shape: List<Int> = points ?: return@Canvas
        val xs: List<Int> = shape.filterIndexed { index, _ -> index % 2 == 0 }
        val ys: List<Int> = shape.filterIndexed { index, _ -> index % 2 == 1 }
        val inset: Float = strokeWidth.toPx() * 2
        val width: Int = xs.max().coerceAtLeast(1)
        val height: Int = ys.max().coerceAtLeast(1)
        val scale: Float = minOf((size.width - inset * 2) / width, (size.height - inset * 2) / height)
        if (scale <= 0f) return@Canvas
        val left: Float = (size.width - width * scale) / 2
        val top: Float = (size.height - height * scale) / 2
        fun place(index: Int): Offset = Offset(left + xs[index] * scale, top + ys[index] * scale)

        val lap = Path().apply {
            moveTo(place(0).x, place(0).y)
            for (index in 1 until xs.size) lineTo(place(index).x, place(index).y)
            close()
        }
        val measure = PathMeasure().apply { setPath(lap, false) }
        val visible = Path()
        measure.getSegment(0f, measure.length * drawn.value, visible, true)
        val stroke = Stroke(strokeWidth.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
        drawPath(lap, color.copy(alpha = 0.18f), style = stroke)
        drawPath(visible, color, style = stroke)
        drawCircle(TextPrimary, radius = strokeWidth.toPx() * 1.5f, center = place(0))
    }
}
