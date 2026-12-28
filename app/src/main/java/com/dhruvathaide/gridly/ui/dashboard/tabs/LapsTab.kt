package com.dhruvathaide.gridly.ui.dashboard.tabs

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhruvathaide.gridly.data.openf1.LapDto
import com.dhruvathaide.gridly.domain.Driver
import com.dhruvathaide.gridly.domain.GapPoint
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.StintBar
import com.dhruvathaide.gridly.domain.dataOrNull
import com.dhruvathaide.gridly.domain.flyingLapLimit
import com.dhruvathaide.gridly.domain.formatDuration
import com.dhruvathaide.gridly.domain.racingLimit
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.dashboard.Charts
import com.dhruvathaide.gridly.ui.dashboard.MAX_CHART_DRIVERS
import com.dhruvathaide.gridly.ui.dashboard.PitWallViewModel
import com.dhruvathaide.gridly.ui.dashboard.sessionItems
import com.dhruvathaide.gridly.ui.design.ChartScale
import com.dhruvathaide.gridly.ui.design.ChartSeries
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.LineChart
import com.dhruvathaide.gridly.ui.design.SegmentedTabs
import com.dhruvathaide.gridly.ui.design.Skeleton
import com.dhruvathaide.gridly.ui.design.ToggleChip
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import java.util.Locale
import kotlin.math.roundToInt

private enum class Chart(val label: String) { TIMES("Times"), PLACES("Places"), GAP("Gap"), WEAR("Wear") }

/** Running order and gaps to a leader only mean something in a race. */
private val TIMED_CHARTS: List<Chart> = listOf(Chart.TIMES, Chart.WEAR)
private val CHART_HEIGHT = 280.dp

@Composable
fun lapsContent(viewModel: PitWallViewModel): LazyListScope.() -> Unit {
    val state: LoadState<ForSession<Charts>?> by viewModel.charts.collectAsStateWithLifecycle()
    val gaps: Map<Int, LoadState<List<GapPoint>>> by viewModel.gaps.collectAsStateWithLifecycle()
    var chart: Int by rememberSaveable { mutableIntStateOf(0) }
    var wearDriver: Int by rememberSaveable { mutableIntStateOf(0) }

    val offered: List<Chart> =
        if (state.dataOrNull()?.session?.awardsPoints == true) Chart.entries else TIMED_CHARTS
    val shown: Int = chart.coerceAtMost(offered.lastIndex)

    return {
        sessionItems(state, viewModel::retry) { _, charts ->
            if (charts.drivers.isEmpty()) {
                item(key = "no-laps") { EmptyPanel("No timed laps", "This session has no lap times to chart.", Modifier.fillMaxWidth()) }
            } else {
                item(key = "drivers") {
                    DriverChips(charts) { number -> viewModel.toggleChartDriver(number, charts.selected.map { it.number }) }
                }
                item(key = "chart-tabs") { SegmentedTabs(offered.map { it.label }, shown, { chart = it }, Modifier) }
                item(key = "chart") {
                    Column(
                        Modifier.fillMaxWidth().cardSurface().padding(12.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        // Each chart keeps its own touch cursor and draw-in animation.
                        key(offered[shown]) {
                            when (offered[shown]) {
                                Chart.TIMES -> LapTimes(charts, isRace = offered.size == Chart.entries.size)
                                Chart.PLACES -> Places(charts)
                                Chart.GAP -> Gaps(charts, gaps)
                                Chart.WEAR -> Wear(charts, wearDriver) { wearDriver = it }
                            }
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun DriverChips(charts: Charts, onToggle: (Int) -> Unit) {
    val chosen: Set<Int> = charts.selected.map { it.number }.toSet()
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            "Choose up to $MAX_CHART_DRIVERS drivers (${chosen.size} chosen)",
            style = MaterialTheme.typography.bodySmall,
            color = TextTertiary
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            charts.drivers.forEach { driver ->
                ToggleChip(driver.acronym, driver.number in chosen, teamColor(driver.teamColour), { onToggle(driver.number) }, Modifier)
            }
        }
    }
}

/** A line per selected driver; the second driver of a team is dashed. */
private fun seriesFor(selected: List<Driver>, points: (Driver) -> List<Offset>): List<ChartSeries> =
    selected.mapIndexed { index, driver ->
        ChartSeries(
            label = driver.acronym,
            color = teamColor(driver.teamColour),
            dashed = selected.take(index).any { it.teamColour == driver.teamColour },
            points = points(driver)
        )
    }

@Composable
private fun LapTimes(charts: Charts, isRace: Boolean) {
    val flying: Double? = if (isRace) null else flyingLapLimit(charts.timing.laps.mapNotNull { it.lapDuration })
    val laps: Map<Int, List<LapDto>> = charts.timing.laps
        .filter { lap -> lap.lapDuration?.let { flying == null || it <= flying } == true }
        .groupBy { it.driverNumber }
    val series: List<ChartSeries> = seriesFor(charts.selected) { driver ->
        laps[driver.number].orEmpty().sortedBy { it.lapNumber }
            .map { Offset(it.lapNumber.toFloat(), requireNotNull(it.lapDuration).toFloat()) }
    }
    val times: List<Double> = charts.selected.flatMap { laps[it.number].orEmpty() }.mapNotNull { it.lapDuration }
    val slowest: Double = (if (isRace) racingLimit(times) else times.maxOrNull())
        ?: return NothingToChart("None of these drivers set a lap time.")
    val lastLap: Float = series.maxOf { line -> line.points.lastOrNull()?.x ?: 1f }
    LineChart(
        series = series,
        scale = ChartScale(1f, lastLap, (times.min() * 0.995).toFloat(), slowest.toFloat()),
        xLabel = { "Lap ${it.roundToInt()}" },
        yLabel = { formatDuration(it.toDouble()) },
        description = "Lap times by lap",
        height = CHART_HEIGHT,
        modifier = Modifier.fillMaxWidth()
    )
    val note: String =
        if (isRace) "Pit and safety car laps run off the top of the chart." else "Flying laps only, within 107% of the fastest."
    Text(note, style = MaterialTheme.typography.labelSmall, color = TextTertiary)
}

@Composable
private fun Places(charts: Charts) {
    val series: List<ChartSeries> = seriesFor(charts.selected) { driver ->
        charts.positions[driver.number].orEmpty().map { Offset(it.lap.toFloat(), it.position.toFloat()) }
    }
    if (series.all { it.points.isEmpty() }) return NothingToChart("No position data for this session.")
    val lastLap: Float = series.maxOf { line -> line.points.lastOrNull()?.x ?: 1f }.coerceAtLeast(1f)
    val field: Int = maxOf(charts.positions.size, 2)
    LineChart(
        series = series,
        scale = ChartScale(0f, lastLap, field.toFloat(), 1f),
        xLabel = { if (it < 0.5f) "Start" else "Lap ${it.roundToInt()}" },
        yLabel = { "P${it.roundToInt()}" },
        description = "Track position by lap",
        height = CHART_HEIGHT,
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun Gaps(charts: Charts, gaps: Map<Int, LoadState<List<GapPoint>>>) {
    val states: List<LoadState<List<GapPoint>>?> = charts.selected.map { gaps[it.number] }
    if (states.any { it == null || it is LoadState.Loading }) return Skeleton(CHART_HEIGHT, Modifier.fillMaxWidth())
    val failed: LoadState.Failed? = states.filterIsInstance<LoadState.Failed>().firstOrNull()
    val series: List<ChartSeries> = seriesFor(charts.selected) { driver ->
        (gaps[driver.number] as? LoadState.Ready)?.data.orEmpty()
            .map { Offset(it.minutes.toFloat(), it.seconds.toFloat()) }
    }
    val values: List<Float> = series.flatMap { line -> line.points.map { it.y } }
    if (values.isEmpty()) {
        return NothingToChart(failed?.message ?: "Gaps to the leader are only timed in races.")
    }
    LineChart(
        series = series,
        // Pit stops and lapped cars would flatten everything else, so the axis stops at most gaps.
        scale = ChartScale(
            left = series.minOf { line -> line.points.firstOrNull()?.x ?: Float.MAX_VALUE },
            right = series.maxOf { line -> line.points.lastOrNull()?.x ?: 0f },
            bottom = values.sorted()[(values.size * 0.98f).toInt().coerceAtMost(values.size - 1)].coerceAtLeast(1f),
            top = 0f
        ),
        xLabel = { "${it.roundToInt()} min" },
        yLabel = { String.format(Locale.US, "+%.1fs", it) },
        description = "Gap to the leader over time",
        height = CHART_HEIGHT,
        modifier = Modifier.fillMaxWidth()
    )
    if (failed != null) Text(failed.message, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
}

/** Lap time against tyre age, one line per stint. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Wear(charts: Charts, picked: Int, onPick: (Int) -> Unit) {
    val driver: Driver = charts.selected.firstOrNull { it.number == picked } ?: charts.selected.first()
    FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
        charts.selected.forEach {
            ToggleChip(it.acronym, it.number == driver.number, teamColor(it.teamColour), { onPick(it.number) }, Modifier)
        }
    }
    val laps: List<LapDto> = charts.timing.laps
        .filter { it.driverNumber == driver.number && it.lapDuration != null && it.isPitOutLap != true }
    val limit: Double = racingLimit(laps.mapNotNull { it.lapDuration }) ?: return NothingToChart("No lap times for this driver.")
    val stints: List<StintBar> = charts.tyres.firstOrNull { it.driver.number == driver.number }?.stints.orEmpty()
    val series: List<ChartSeries> = stints.mapIndexed { index, stint ->
        ChartSeries(
            label = "Stint ${index + 1} ${stint.compound.name.lowercase()}",
            color = compoundColor(stint.compound),
            dashed = stints.take(index).any { it.compound == stint.compound },
            points = laps
                .filter { it.lapNumber in stint.startLap..stint.endLap && requireNotNull(it.lapDuration) <= limit }
                .sortedBy { it.lapNumber }
                .map { Offset((stint.tyreAgeAtStart + it.lapNumber - stint.startLap).toFloat(), requireNotNull(it.lapDuration).toFloat()) }
        )
    }.filter { it.points.isNotEmpty() }
    if (series.isEmpty()) return NothingToChart("No racing laps on record for this driver's stints.")
    val points: List<Offset> = series.flatMap { it.points }
    key(driver.number) {
        LineChart(
            series = series,
            scale = ChartScale(
                points.minOf { it.x }, points.maxOf { it.x },
                points.minOf { it.y } * 0.997f, points.maxOf { it.y } * 1.003f
            ),
            xLabel = { "Age ${it.roundToInt()}" },
            yLabel = { formatDuration(it.toDouble()) },
            description = "Lap time by tyre age",
            height = CHART_HEIGHT,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@Composable
private fun NothingToChart(message: String) {
    Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.padding(vertical = 24.dp))
}
