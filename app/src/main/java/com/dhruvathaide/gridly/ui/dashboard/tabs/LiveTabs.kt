package com.dhruvathaide.gridly.ui.dashboard.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.data.audio.Playback
import com.dhruvathaide.gridly.domain.GapLog
import com.dhruvathaide.gridly.domain.LiveBoard
import com.dhruvathaide.gridly.domain.LiveDriver
import com.dhruvathaide.gridly.domain.StrategyRow
import com.dhruvathaide.gridly.ui.dashboard.RadioMessage
import com.dhruvathaide.gridly.ui.design.ChartScale
import com.dhruvathaide.gridly.ui.design.ChartSeries
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.LineChart
import com.dhruvathaide.gridly.ui.design.SectionHeader
import com.dhruvathaide.gridly.ui.design.ToggleChip
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import java.time.ZoneId
import java.util.Locale
import kotlin.math.roundToInt

private const val DEFAULT_GAP_DRIVERS = 3
private const val MAX_GAP_DRIVERS = 6
private val CHART_HEIGHT = 280.dp

fun LazyListScope.liveTyreItems(board: LiveBoard) {
    val rows: List<LiveDriver> = board.rows.filter { it.stints.isNotEmpty() }
    if (rows.isEmpty()) {
        item(key = "no-tyres") { EmptyPanel("No tyre data", "No stints have been reported yet.", Modifier.fillMaxWidth()) }
        return
    }
    val longest: Int = rows.maxOf { it.stints.last().endLap }
    // A race bar is drawn against the full distance, so it grows as the race runs.
    val totalLaps: Int = if (board.isRace) maxOf(board.totalLaps ?: 0, longest) else longest
    item(key = "legend") { CompoundLegend() }
    items(rows, key = { "live-stints-${it.driver.number}" }) { row ->
        StintRow(StrategyRow(row.driver, row.position, row.stints), totalLaps, board.isRace)
    }
}

fun LazyListScope.liveControlItems(board: LiveBoard, zone: ZoneId, is24Hour: Boolean) {
    item(key = "summary") { SessionSummary(board.summary, board.conditions) }
    item(key = "control-header") { SectionHeader("Race control", Modifier) {} }
    if (board.messages.isEmpty()) {
        item(key = "no-messages") { EmptyPanel("Quiet session", "Race control has sent no messages.", Modifier.fillMaxWidth()) }
    }
    items(board.messages) { ControlLine(it, zone, is24Hour) }
}

fun LazyListScope.liveRadioItems(
    board: LiveBoard,
    playback: Playback?,
    zone: ZoneId,
    is24Hour: Boolean,
    onToggle: (String) -> Unit
) {
    if (board.radio.isEmpty()) {
        item(key = "no-radio") { EmptyPanel("Radio silence", "No team radio has been released yet.", Modifier.fillMaxWidth()) }
        return
    }
    items(board.radio, key = { it.url }) { clip ->
        RadioRow(
            message = RadioMessage(clip.driver, clip.time, lap = null, url = clip.url),
            status = playback?.takeIf { it.url == clip.url }?.status,
            zone = zone,
            is24Hour = is24Hour,
            onToggle = { onToggle(clip.url) }
        )
    }
}

fun LazyListScope.liveGapItems(board: LiveBoard, log: GapLog) {
    item(key = "gaps") { GapChart(board, log) }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun GapChart(board: LiveBoard, log: GapLog) {
    var picked: List<Int> by rememberSaveable(board.sessionKey) { mutableStateOf(emptyList()) }
    val shown: List<Int> = picked.ifEmpty { board.rows.take(DEFAULT_GAP_DRIVERS).map { it.driver.number } }

    val series: List<ChartSeries> = shown.mapNotNull { number -> board.rows.firstOrNull { it.driver.number == number } }
        .mapIndexed { index, row ->
            val teammateDrawn: Boolean = shown.take(index).any { other ->
                board.rows.firstOrNull { it.driver.number == other }?.driver?.teamColour == row.driver.teamColour
            }
            ChartSeries(
                label = row.driver.acronym,
                color = teamColor(row.driver.teamColour),
                dashed = teammateDrawn,
                points = log.gaps[row.driver.number].orEmpty().entries.sortedBy { it.key }
                    .map { Offset(it.key.toFloat(), it.value) }
            )
        }

    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            "Choose up to $MAX_GAP_DRIVERS drivers",
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            board.rows.forEach { row ->
                val number: Int = row.driver.number
                ToggleChip(row.driver.acronym, number in shown, teamColor(row.driver.teamColour), {
                    val next: List<Int> = if (number in shown) shown - number else shown + number
                    if (next.isNotEmpty() && next.size <= MAX_GAP_DRIVERS) picked = next
                }, Modifier)
            }
        }
        Column(Modifier.fillMaxWidth().cardSurface().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val points: List<Offset> = series.flatMap { it.points }
            if (points.isEmpty()) {
                Text(
                    "Gaps appear as drivers complete laps.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(vertical = 24.dp)
                )
            } else {
                val values: List<Float> = points.map { it.y }.sorted()
                val first: Float = points.minOf { it.x }
                LineChart(
                    series = series,
                    scale = ChartScale(
                        left = first,
                        right = points.maxOf { it.x }.coerceAtLeast(first + 1f),
                        // One slow stop would flatten everything else, so the axis stops at most gaps.
                        bottom = values[(values.size * 0.98f).toInt().coerceAtMost(values.size - 1)].coerceAtLeast(1f),
                        top = 0f
                    ),
                    xLabel = { "Lap ${it.roundToInt()}" },
                    yLabel = { String.format(Locale.US, "+%.1fs", it) },
                    description = "Gap to the leader by lap",
                    height = CHART_HEIGHT,
                    modifier = Modifier.fillMaxWidth()
                )
            }
            Text(
                "Covers the laps since live timing was opened.",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }
}
