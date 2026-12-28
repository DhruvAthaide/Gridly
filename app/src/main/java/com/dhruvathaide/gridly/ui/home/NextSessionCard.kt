package com.dhruvathaide.gridly.ui.home

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.domain.ClockZone
import com.dhruvathaide.gridly.domain.Countdown
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.SessionPhase
import com.dhruvathaide.gridly.domain.countdown
import com.dhruvathaide.gridly.domain.formatClock
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.domain.isInLiveWindow
import com.dhruvathaide.gridly.domain.phase
import com.dhruvathaide.gridly.ui.design.CardShape
import com.dhruvathaide.gridly.ui.design.LocalReveal
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.design.TrackOutline
import com.dhruvathaide.gridly.ui.design.is24HourClock
import com.dhruvathaide.gridly.ui.design.rememberNow
import com.dhruvathaide.gridly.ui.design.slantShape
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import com.dhruvathaide.gridly.ui.theme.contentColorOn
import java.time.Instant
import java.time.ZoneId

/** The next session, or the one running now, with a countdown in the viewer's own time. */
@Composable
fun NextSessionCard(session: Session, onFinished: () -> Unit, onOpenLive: () -> Unit, modifier: Modifier) {
    val now: Instant = rememberNow()
    val phase: SessionPhase = session.phase(now)
    LaunchedEffect(session.key, phase) {
        if (phase == SessionPhase.FINISHED) onFinished()
    }
    val clockZone: ClockZone = LocalSettings.current.clockZone
    val reveal: (Int) -> Unit = LocalReveal.current
    val zone: ZoneId = clockZone.zone(session.trackOffset)
    val accent = MaterialTheme.colorScheme.primary

    Column(
        modifier = modifier
            .clip(CardShape)
            .background(Brush.linearGradient(listOf(accent.copy(alpha = 0.24f), CarbonFiber, CarbonFiber)))
            .padding(20.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.clip(slantShape(6.dp)).background(accent).padding(start = 10.dp, end = 16.dp, top = 3.dp, bottom = 3.dp)) {
            Text(
                text = when (phase) {
                    SessionPhase.UPCOMING -> "NEXT SESSION"
                    SessionPhase.IN_PROGRESS -> "ON TRACK NOW"
                    SessionPhase.FINISHED -> "JUST FINISHED"
                },
                style = MaterialTheme.typography.labelMedium,
                color = contentColorOn(accent)
            )
        }
        Text(session.meetingName.uppercase(), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
        Text("${session.name} · ${session.circuitName}", style = MaterialTheme.typography.titleMedium, color = TextSecondary)
        Text(
            text = "${formatDay(session.start, zone)} · ${formatClock(session.start, zone, is24HourClock())} ${clockZone.label.lowercase()}",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        TrackOutline(
            circuitKey = session.circuitKey,
            color = TextPrimary,
            strokeWidth = 3.dp,
            modifier = Modifier.fillMaxWidth().heightIn(max = 180.dp).aspectRatio(2.2f, matchHeightConstraintsFirst = false)
        )
        if (phase == SessionPhase.UPCOMING) CountdownRow(countdown(now, session.start))
        if (session.isInLiveWindow(now)) {
            Button(onClick = {
                    // Asking for live timing is asking to see it.
                    reveal(session.key)
                    onOpenLive()
                }, modifier = Modifier.fillMaxWidth()) { Text("OPEN LIVE TIMING", textAlign = TextAlign.Center) }
        }
    }
}

@Composable
private fun CountdownRow(left: Countdown) {
    val spoken = "Starts in ${left.days} days, ${left.hours} hours and ${left.minutes} minutes"
    Row(
        modifier = Modifier.fillMaxWidth().clearAndSetSemantics { contentDescription = spoken },
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        CountdownCell(left.days, "Days", Modifier.weight(1f))
        CountdownCell(left.hours, "Hrs", Modifier.weight(1f))
        CountdownCell(left.minutes, "Min", Modifier.weight(1f))
        CountdownCell(left.seconds, "Sec", Modifier.weight(1f))
    }
}

@Composable
private fun CountdownCell(value: Long, caption: String, modifier: Modifier) {
    BoxWithConstraints(modifier.clip(CardShape).background(SurfaceElevated).padding(vertical = 8.dp)) {
        // Sized from the cell so that three digits or a large font setting still fit.
        val digits: Dp = minOf(maxWidth * 0.4f, 32.dp)
        val density = LocalDensity.current
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            AnimatedContent(
                targetState = value,
                transitionSpec = {
                    slideInVertically(tween(260)) { -it } togetherWith slideOutVertically(tween(260)) { it }
                },
                label = caption
            ) { shown ->
                Text(
                    text = "$shown".padStart(2, '0'),
                    fontSize = with(density) { digits.toSp() },
                    fontWeight = FontWeight.Black,
                    color = TextPrimary,
                    style = MaterialTheme.typography.headlineMedium,
                    maxLines = 1,
                    softWrap = false
                )
            }
            Text(caption.uppercase(), style = MaterialTheme.typography.labelSmall, color = TextTertiary, maxLines = 1)
        }
    }
}
