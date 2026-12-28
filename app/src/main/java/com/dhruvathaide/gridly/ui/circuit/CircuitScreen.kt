package com.dhruvathaide.gridly.ui.circuit

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dhruvathaide.gridly.domain.ClockZone
import com.dhruvathaide.gridly.domain.Conditions
import com.dhruvathaide.gridly.domain.DistanceUnit
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.SessionPhase
import com.dhruvathaide.gridly.domain.TemperatureUnit
import com.dhruvathaide.gridly.domain.circuitLengthKm
import com.dhruvathaide.gridly.domain.formatClock
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.domain.formatDuration
import com.dhruvathaide.gridly.domain.phase
import com.dhruvathaide.gridly.ui.design.CONTENT_MAX_WIDTH
import com.dhruvathaide.gridly.ui.design.DriverAvatar
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.LoadContent
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.design.SCREEN_PADDING
import com.dhruvathaide.gridly.ui.design.SectionHeader
import com.dhruvathaide.gridly.ui.design.Skeleton
import com.dhruvathaide.gridly.ui.design.SpoilerCover
import com.dhruvathaide.gridly.ui.design.StatTile
import com.dhruvathaide.gridly.ui.design.TeamStripe
import com.dhruvathaide.gridly.ui.design.TrackOutline
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.is24HourClock
import com.dhruvathaide.gridly.ui.design.rememberNow
import com.dhruvathaide.gridly.ui.design.slantShape
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import java.time.Instant
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun CircuitScreen() {
    val viewModel: CircuitViewModel = viewModel()
    val weekend: LoadState<Weekend?> by viewModel.weekend.collectAsStateWithLifecycle()
    val history: LoadState<CircuitHistory?> by viewModel.history.collectAsStateWithLifecycle()

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "weekend") {
                LoadContent(weekend, viewModel::retry, Modifier.fillMaxWidth(), loading = {
                    Skeleton(380.dp, Modifier.fillMaxWidth())
                }) { current ->
                    if (current == null) {
                        EmptyPanel("No event", "The calendar has no race weekend yet.", Modifier.fillMaxWidth())
                    } else {
                        WeekendContent(current, (history as? LoadState.Ready)?.data)
                    }
                }
            }
            // The history is looked up for the weekend above, so without one it would repeat the error.
            if (weekend !is LoadState.Failed) item(key = "history") {
                LoadContent(history, viewModel::retry, Modifier.fillMaxWidth(), loading = {
                    Skeleton(220.dp, Modifier.fillMaxWidth())
                }) { past ->
                    // Only a race from the season on screen can still spoil anything.
                    val season: Int? = (weekend as? LoadState.Ready)?.data?.event?.year
                    if (past == null) {
                        EmptyPanel("New to the data", "No earlier race at this circuit is available.", Modifier.fillMaxWidth())
                    } else if (past.race.year == season && LocalSettings.current.hides(past.race.key)) {
                        SpoilerCover(past.race.key, "The race result here is hidden.", Modifier.fillMaxWidth())
                    } else {
                        LastRaceHere(past)
                    }
                }
            }
        }
    }
}

@Composable
private fun WeekendContent(weekend: Weekend, history: CircuitHistory?) {
    val event: Session = weekend.event
    val length: Double? = circuitLengthKm(event.circuitKey)
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(event.circuitName.uppercase(), style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Text(
                text = "${event.meetingName} · " +
                    listOf(event.location, event.countryName).filter { it.isNotEmpty() }.distinct().joinToString(", "),
                style = MaterialTheme.typography.bodyLarge,
                color = TextSecondary
            )
        }
        TrackOutline(
            circuitKey = event.circuitKey,
            color = MaterialTheme.colorScheme.primary,
            strokeWidth = 5.dp,
            modifier = Modifier.fillMaxWidth().cardSurface().height(240.dp).padding(12.dp)
        )
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            val unit: DistanceUnit = LocalSettings.current.distanceUnit
            val lap: Double? = length?.let(unit::fromKilometres)
            StatTile(lap?.let { String.format(Locale.US, "%.3f", it) } ?: "-", "Lap ${unit.lengthLabel}", Modifier.weight(1f))
            StatTile(history?.laps?.toString() ?: "-", "Race laps", Modifier.weight(1f))
            val distance: Double? = history?.laps?.let { laps -> lap?.times(laps) }
            StatTile(distance?.roundToInt()?.toString() ?: "-", "Race ${unit.lengthLabel}", Modifier.weight(1f))
        }
        Schedule(weekend.sessions)
    }
}

@Composable
private fun Schedule(sessions: List<Session>) {
    val now: Instant = rememberNow()
    val clockZone: ClockZone = LocalSettings.current.clockZone
    val is24Hour: Boolean = is24HourClock()
    Column(Modifier.fillMaxWidth().cardSurface().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader("Weekend · ${clockZone.label}", Modifier) {}
        sessions.forEach { session ->
            val phase: SessionPhase = session.phase(now)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Column(Modifier.weight(1f)) {
                    Text(
                        text = session.name,
                        style = MaterialTheme.typography.titleSmall,
                        color = if (phase == SessionPhase.FINISHED) TextTertiary else TextPrimary
                    )
                    Text(
                        text = "${formatDay(session.start, clockZone.zone(session.trackOffset))} · ${formatClock(session.start, clockZone.zone(session.trackOffset), is24Hour)}",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary
                    )
                }
                Text(
                    text = when (phase) {
                        SessionPhase.UPCOMING -> "UPCOMING"
                        SessionPhase.IN_PROGRESS -> "LIVE"
                        SessionPhase.FINISHED -> "FINISHED"
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = if (phase == SessionPhase.IN_PROGRESS) TextPrimary else TextSecondary,
                    modifier = Modifier
                        .clip(slantShape(4.dp))
                        .background(if (phase == SessionPhase.IN_PROGRESS) MaterialTheme.colorScheme.primary else SurfaceElevated)
                        .padding(start = 8.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)
                )
            }
        }
    }
}

@Composable
private fun LastRaceHere(past: CircuitHistory) {
    Column(Modifier.fillMaxWidth().cardSurface().padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SectionHeader("Last race here · ${past.race.year}", Modifier) {}
        past.result.filter { it.position != null }.take(3).forEach { PodiumLine(it) }
        val fastest: Double? = past.fastestSeconds
        if (fastest != null) {
            Fact("Fastest lap", "${formatDuration(fastest)}  ${past.fastestDriver?.shortName.orEmpty()}".trim())
        }
        val conditions: Conditions? = past.conditions
        if (conditions != null) {
            val unit: TemperatureUnit = LocalSettings.current.temperatureUnit
            conditions.airCelsius?.let { Fact("Air", unit.format(it)) }
            conditions.trackCelsius?.let { Fact("Track", unit.format(it)) }
            conditions.humidityPercent?.let { Fact("Humidity", "${it.roundToInt()}%") }
            Fact("Rain", if (conditions.rained) "Yes" else "No")
        }
    }
}

@Composable
private fun PodiumLine(row: ResultRow) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).heightIn(min = 36.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("${row.position}", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        TeamStripe(teamColor(row.driver.teamColour))
        DriverAvatar(row.driver, 32.dp, Modifier)
        Text(
            text = row.driver.shortName,
            style = MaterialTheme.typography.titleSmall,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Text(row.time, style = MaterialTheme.typography.bodySmall, color = TextSecondary, maxLines = 1)
    }
}

@Composable
private fun Fact(label: String, value: String) {
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Text(label, style = MaterialTheme.typography.bodyMedium, color = TextTertiary, modifier = Modifier.weight(1f))
        Text(value, style = MaterialTheme.typography.bodyMedium, color = TextPrimary)
    }
}
