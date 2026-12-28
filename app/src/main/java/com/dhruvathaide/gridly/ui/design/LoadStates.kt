package com.dhruvathaide.gridly.ui.design

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ageLabel
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.F1Red
import com.dhruvathaide.gridly.ui.theme.SafetyYellow
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.SurfaceHighlight
import com.dhruvathaide.gridly.ui.theme.TextDisabled
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import java.time.Instant

private const val LIGHTS = 5
private const val LIGHT_STEP_MS = 320
private const val LIGHTS_CYCLE_MS = LIGHT_STEP_MS * (LIGHTS + 3)

/**
 * Renders one section of a screen in whichever state it is in. Data stays visible when a refresh
 * fails, with a note saying how old it is.
 */
@Composable
fun <T> LoadContent(
    state: LoadState<T>,
    onRetry: () -> Unit,
    modifier: Modifier,
    loading: @Composable () -> Unit,
    content: @Composable (T) -> Unit
) {
    AnimatedContent(
        targetState = state,
        modifier = modifier,
        transitionSpec = { fadeIn(tween(260)) togetherWith fadeOut(tween(160)) },
        // A refresh keeps the same key, so new data updates in place instead of fading.
        contentKey = { it::class },
        label = "load"
    ) { current ->
        when (current) {
            LoadState.Loading -> loading()
            is LoadState.Failed -> ErrorPanel(current.message, onRetry, Modifier.fillMaxWidth())
            is LoadState.Ready -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                FreshnessNotice(current.asOf, current.isRefreshing, current.refreshError, onRetry)
                content(current.data)
            }
        }
    }
}

@Composable
fun FreshnessNotice(asOf: Instant, isRefreshing: Boolean, refreshError: String?, onRetry: () -> Unit) {
    if (isRefreshing) {
        LinearProgressIndicator(
            modifier = Modifier.fillMaxWidth().height(2.dp),
            color = MaterialTheme.colorScheme.primary,
            trackColor = SurfaceElevated
        )
    } else if (refreshError != null) {
        Row(
            modifier = Modifier.fillMaxWidth().clip(CardShape).background(SurfaceElevated).padding(start = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(SafetyYellow))
            Text(
                text = "Saved data from ${ageLabel(asOf, Instant.now())}. $refreshError",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                modifier = Modifier.weight(1f).padding(vertical = 8.dp)
            )
            TextButton(onClick = onRetry) { Text("RETRY") }
        }
    }
}

@Composable
fun ErrorPanel(message: String, onRetry: () -> Unit, modifier: Modifier) {
    Column(
        modifier = modifier.cardSurface().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.size(width = 36.dp, height = 4.dp).background(F1Red))
        Text("TECHNICAL ISSUE", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
        Button(onClick = onRetry) { Text("TRY AGAIN") }
    }
}

@Composable
fun EmptyPanel(title: String, message: String, modifier: Modifier) {
    Column(
        modifier = modifier.cardSurface().padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(title.uppercase(), style = MaterialTheme.typography.titleMedium, color = TextPrimary, textAlign = TextAlign.Center)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
    }
}

/** A placeholder block with a light sweeping across it while data is on its way. */
@Composable
fun Skeleton(height: Dp, modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val sweep: Float by transition.animateFloat(
        initialValue = -1f,
        targetValue = 2f,
        animationSpec = infiniteRepeatable(tween(1300, easing = LinearEasing), RepeatMode.Restart),
        label = "sweep"
    )
    Box(modifier.height(height).clip(CardShape).background(CarbonFiber)) {
        Box(
            Modifier
                .matchParentSize()
                .graphicsLayer { translationX = sweep * size.width }
                .background(Brush.horizontalGradient(listOf(CarbonFiber, SurfaceHighlight, CarbonFiber)))
        )
    }
}

@Composable
fun SkeletonList(rows: Int, rowHeight: Dp, modifier: Modifier) {
    Column(modifier, verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(rows) { Skeleton(rowHeight, Modifier.fillMaxWidth()) }
    }
}

/** Five start lights that come on one by one, then all go out. */
@Composable
fun StartLightsLoader(label: String, modifier: Modifier) {
    val transition = rememberInfiniteTransition(label = "lights")
    val elapsed: Float by transition.animateFloat(
        initialValue = 0f,
        targetValue = LIGHTS_CYCLE_MS.toFloat(),
        animationSpec = infiniteRepeatable(tween(LIGHTS_CYCLE_MS, easing = LinearEasing)),
        label = "elapsed"
    )
    val lit: Int = if (elapsed >= (LIGHTS + 2) * LIGHT_STEP_MS) 0 else (elapsed / LIGHT_STEP_MS).toInt().coerceAtMost(LIGHTS)
    Column(
        modifier = modifier.padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            repeat(LIGHTS) { index ->
                Box(Modifier.size(18.dp).clip(CircleShape).background(if (index < lit) F1Red else TextDisabled))
            }
        }
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = TextSecondary)
    }
}
