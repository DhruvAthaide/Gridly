package com.dhruvathaide.gridly.ui.dashboard.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhruvathaide.gridly.domain.ClockZone
import com.dhruvathaide.gridly.domain.Conditions
import com.dhruvathaide.gridly.domain.ControlMessage
import com.dhruvathaide.gridly.domain.ControlSummary
import com.dhruvathaide.gridly.domain.FlagKind
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.TemperatureUnit
import com.dhruvathaide.gridly.domain.formatClock
import com.dhruvathaide.gridly.domain.formatPoints
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.dashboard.Overview
import com.dhruvathaide.gridly.ui.dashboard.PitWallViewModel
import com.dhruvathaide.gridly.ui.dashboard.sessionItems
import com.dhruvathaide.gridly.ui.design.CardShape
import com.dhruvathaide.gridly.ui.design.DriverAvatar
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.design.SectionHeader
import com.dhruvathaide.gridly.ui.design.StatTile
import com.dhruvathaide.gridly.ui.design.TeamStripe
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.is24HourClock
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.F1Red
import com.dhruvathaide.gridly.ui.theme.FlagBlue
import com.dhruvathaide.gridly.ui.theme.HardWhite
import com.dhruvathaide.gridly.ui.theme.SafetyYellow
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import com.dhruvathaide.gridly.ui.theme.TimingGreen
import java.time.ZoneId
import kotlin.math.roundToInt

@Composable
fun overviewContent(viewModel: PitWallViewModel): LazyListScope.() -> Unit {
    val state: LoadState<ForSession<Overview>?> by viewModel.overview.collectAsStateWithLifecycle()
    val is24Hour: Boolean = is24HourClock()
    val clockZone: ClockZone = LocalSettings.current.clockZone
    return {
        sessionItems(state, viewModel::retry) { session, overview ->
            overviewItems(overview, clockZone.zone(session.trackOffset), is24Hour)
        }
    }
}

private fun LazyListScope.overviewItems(overview: Overview, zone: ZoneId, is24Hour: Boolean) {
    item(key = "summary") { SessionSummary(overview.summary, overview.conditions) }
    item(key = "classification-header") { SectionHeader("Classification", Modifier) {} }
    if (overview.result.isEmpty()) {
        item(key = "no-result") {
            EmptyPanel("No classification", "It isn't published yet for this session.", Modifier.fillMaxWidth())
        }
    }
    items(overview.result, key = { "result-${it.driver.number}" }) { ResultLine(it) }
    item(key = "control-header") { SectionHeader("Race control", Modifier) {} }
    if (overview.messages.isEmpty()) {
        item(key = "no-messages") { EmptyPanel("Quiet session", "Race control sent no messages.", Modifier.fillMaxWidth()) }
    }
    items(overview.messages) { ControlLine(it, zone, is24Hour) }
}

/** Interruption counts over the session, with the weather underneath. */
@Composable
fun SessionSummary(summary: ControlSummary, conditions: Conditions?) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            StatTile("${summary.safetyCars}", "Safety car", Modifier.weight(1f).fillMaxHeight())
            StatTile("${summary.virtualSafetyCars}", "Virtual SC", Modifier.weight(1f).fillMaxHeight())
            StatTile("${summary.redFlags}", "Red flags", Modifier.weight(1f).fillMaxHeight())
        }
        conditions?.let { ConditionsLine(it) }
    }
}

@Composable
private fun ConditionsLine(conditions: Conditions) {
    val unit: TemperatureUnit = LocalSettings.current.temperatureUnit
    val parts: List<String> = listOfNotNull(
        conditions.airCelsius?.let { "Air ${unit.format(it)}" },
        conditions.trackCelsius?.let { "Track ${unit.format(it)}" },
        conditions.humidityPercent?.let { "Humidity ${it.roundToInt()}%" },
        if (conditions.rained) "Rain" else "Dry"
    )
    Text(parts.joinToString("  ·  "), style = MaterialTheme.typography.bodySmall, color = TextSecondary)
}

@Composable
private fun ResultLine(row: ResultRow) {
    val isFavourite: Boolean = row.driver.number == LocalSettings.current.favouriteDriver
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).cardSurface()
            .then(if (isFavourite) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CardShape) else Modifier)
            .padding(start = 8.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = row.position?.toString() ?: "-",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 26.dp)
        )
        TeamStripe(teamColor(row.driver.teamColour))
        DriverAvatar(row.driver, 32.dp, Modifier)
        Column(Modifier.weight(1f)) {
            Text(
                text = row.driver.shortName,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = row.driver.teamName,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Column(horizontalAlignment = Alignment.End) {
            Text(row.time, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, maxLines = 1)
            if (row.points > 0.0) {
                Text("+${formatPoints(row.points)} pts", style = MaterialTheme.typography.labelSmall, color = TimingGreen)
            }
        }
    }
}

@Composable
fun ControlLine(message: ControlMessage, zone: ZoneId, is24Hour: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).cardSurface(),
        horizontalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Box(Modifier.width(4.dp).fillMaxHeight().background(flagColor(message.kind)))
        Column(Modifier.weight(1f).padding(top = 8.dp, end = 12.dp, bottom = 8.dp)) {
            val whenText: String = listOfNotNull(
                message.lap?.let { "Lap $it" },
                formatClock(message.time, zone, is24Hour)
            ).joinToString(" · ")
            Text(whenText, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
            Text(message.text, style = MaterialTheme.typography.bodySmall, color = TextPrimary)
        }
    }
}

fun flagColor(kind: FlagKind): Color = when (kind) {
    FlagKind.GREEN -> TimingGreen
    FlagKind.YELLOW, FlagKind.SAFETY_CAR -> SafetyYellow
    FlagKind.RED, FlagKind.PENALTY -> F1Red
    FlagKind.BLUE -> FlagBlue
    FlagKind.CHEQUERED -> HardWhite
    FlagKind.NOTE -> TextTertiary
}
