package com.dhruvathaide.gridly.ui.intro

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import com.dhruvathaide.gridly.R
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.DarkAsphalt
import com.dhruvathaide.gridly.ui.theme.F1Red
import com.dhruvathaide.gridly.ui.theme.TextDisabled

private const val LIGHTS = 5
private const val LIGHT_STEP_MS = 220
private const val LIGHTS_OUT_MS = LIGHTS * LIGHT_STEP_MS + 250
private const val LAUNCH_MS = 450
private const val WORDMARK_DELAY_MS = 180
private const val HOLD_MS = 600
private const val TOTAL_MS = LIGHTS_OUT_MS + LAUNCH_MS + HOLD_MS
private val MAX_LOGO_WIDTH: Dp = 300.dp
private val MAX_LAMP: Dp = 38.dp

/** False when the user has turned animations off, so the intro should not run at all. */
fun animationsEnabled(context: Context): Boolean =
    Settings.Global.getFloat(context.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) != 0f

/**
 * The opening: the start lights come on one column at a time, go out, and the logo pulls away.
 * A tap skips it.
 */
@Composable
fun StartIntro(onFinished: () -> Unit) {
    val clock = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        clock.animateTo(TOTAL_MS.toFloat(), tween(TOTAL_MS, easing = LinearEasing))
        onFinished()
    }
    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(DarkAsphalt)
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null,
                onClickLabel = "Skip intro",
                onClick = onFinished
            ),
        contentAlignment = Alignment.Center
    ) {
        val logoWidth: Dp = min(min(maxWidth * 0.72f, maxHeight * 0.6f), MAX_LOGO_WIDTH)
        val lamp: Dp = min(maxWidth / 10, MAX_LAMP)
        // Read inside the draw phase, so a frame costs no recomposition of the layout.
        Gantry(lamp) { clock.value }
        Logo(logoWidth) { clock.value }
    }
}

@Composable
private fun Gantry(lamp: Dp, elapsed: () -> Float) {
    Row(
        modifier = Modifier.graphicsLayer { alpha = 1f - progress(elapsed(), LIGHTS_OUT_MS, LAUNCH_MS / 2) },
        horizontalArrangement = Arrangement.spacedBy(lamp / 3)
    ) {
        repeat(LIGHTS) { column ->
            Column(
                modifier = Modifier.clip(RoundedCornerShape(lamp / 3)).background(CarbonFiber).padding(lamp / 6),
                verticalArrangement = Arrangement.spacedBy(lamp / 5)
            ) {
                repeat(2) { Lamp(lamp) { elapsed() >= (column + 1) * LIGHT_STEP_MS && elapsed() < LIGHTS_OUT_MS } }
            }
        }
    }
}

@Composable
private fun Lamp(diameter: Dp, isLit: () -> Boolean) {
    Box(
        Modifier.size(diameter).drawBehind {
            if (isLit()) {
                drawCircle(Brush.radialGradient(listOf(F1Red.copy(alpha = 0.55f), Color.Transparent), radius = size.width), size.width)
                drawCircle(F1Red)
            } else {
                drawCircle(TextDisabled, alpha = 0.6f)
            }
        }.clip(CircleShape)
    )
}

@Composable
private fun Logo(width: Dp, elapsed: () -> Float) {
    Column(
        modifier = Modifier.width(width),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Image(
            painter = painterResource(R.drawable.intro_mark),
            contentDescription = null,
            contentScale = ContentScale.FillWidth,
            modifier = Modifier
                .width(width)
                .graphicsLayer {
                    val launch: Float = launch(elapsed(), LIGHTS_OUT_MS)
                    translationX = (launch - 1f) * size.width * 0.35f
                    alpha = launch
                }
                // Uncovered from the tail forward, as the car would be.
                .drawWithContent {
                    clipRect(right = size.width * launch(elapsed(), LIGHTS_OUT_MS)) { this@drawWithContent.drawContent() }
                }
        )
        Image(
            painter = painterResource(R.drawable.intro_wordmark),
            contentDescription = "Gridly",
            contentScale = ContentScale.FillWidth,
            modifier = Modifier.width(width).graphicsLayer {
                val rise: Float = launch(elapsed(), LIGHTS_OUT_MS + WORDMARK_DELAY_MS)
                alpha = rise
                translationY = (1f - rise) * 14.dp.toPx()
            }
        )
    }
}

/** How far through a stretch of the intro [elapsed] is, from 0 to 1. */
private fun progress(elapsed: Float, from: Int, duration: Int): Float =
    ((elapsed - from) / duration).coerceIn(0f, 1f)

private fun launch(elapsed: Float, from: Int): Float =
    FastOutSlowInEasing.transform(progress(elapsed, from, LAUNCH_MS))
