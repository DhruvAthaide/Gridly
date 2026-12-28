package com.dhruvathaide.gridly.ui.dashboard.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhruvathaide.gridly.data.openf1.LapDto
import com.dhruvathaide.gridly.domain.DistanceUnit
import com.dhruvathaide.gridly.domain.Driver
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.TracePoint
import com.dhruvathaide.gridly.domain.bestSectors
import com.dhruvathaide.gridly.domain.formatDuration
import com.dhruvathaide.gridly.domain.lapWindow
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.dashboard.Compare
import com.dhruvathaide.gridly.ui.dashboard.Comparison
import com.dhruvathaide.gridly.ui.dashboard.PitWallViewModel
import com.dhruvathaide.gridly.ui.dashboard.Side
import com.dhruvathaide.gridly.ui.dashboard.sessionItems
import com.dhruvathaide.gridly.ui.design.ChartScale
import com.dhruvathaide.gridly.ui.design.ChartSeries
import com.dhruvathaide.gridly.ui.design.DriverAvatar
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.ErrorPanel
import com.dhruvathaide.gridly.ui.design.LineChart
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.design.SectionHeader
import com.dhruvathaide.gridly.ui.design.Skeleton
import com.dhruvathaide.gridly.ui.design.TeamStripe
import com.dhruvathaide.gridly.ui.design.ToggleChip
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.PurpleSector
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import java.util.Locale
import kotlin.math.roundToInt

/** Which list is open: a driver or a lap, for one side. */
private enum class Picker { DRIVER_A, DRIVER_B, LAP_A, LAP_B }

@Composable
fun compareContent(viewModel: PitWallViewModel): LazyListScope.() -> Unit {
    val state: LoadState<ForSession<Compare>?> by viewModel.compare.collectAsStateWithLifecycle()
    var picker: Picker? by rememberSaveable { mutableStateOf(null) }
    val compare: Compare? = (state as? LoadState.Ready)?.data?.data

    val open: Picker? = picker
    if (open != null && compare != null) {
        val side: Side = if (open == Picker.DRIVER_A || open == Picker.LAP_A) Side.A else Side.B
        val half: Comparison = if (side == Side.A) compare.a else compare.b
        if (open == Picker.DRIVER_A || open == Picker.DRIVER_B) {
            DriverPicker(
                compare.drivers,
                half.driver,
                {
                    viewModel.compareDriver(side, it)
                    picker = null
                }
            ) { picker = null }
        } else {
            LapPicker(compare.laps.filter { it.driverNumber == half.driver.number }, half.lap, {
                viewModel.compareLap(side, it)
                picker = null
            }) { picker = null }
        }
    }

    return {
        sessionItems(state, viewModel::retry) { _, data ->
            if (data.drivers.isEmpty()) {
                item(key = "no-laps") { EmptyPanel("No timed laps", "This session has no lap times to compare.", Modifier.fillMaxWidth()) }
            } else {
                compareItems(data, viewModel::retry) { picker = it }
            }
        }
    }
}

private fun LazyListScope.compareItems(data: Compare, onRetry: () -> Unit, pick: (Picker) -> Unit) {
    item(key = "sides") {
        Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SideCard(data.a, { pick(Picker.DRIVER_A) }, { pick(Picker.LAP_A) }, Modifier.weight(1f).fillMaxHeight())
            SideCard(data.b, { pick(Picker.DRIVER_B) }, { pick(Picker.LAP_B) }, Modifier.weight(1f).fillMaxHeight())
        }
    }
    item(key = "sectors") { Sectors(data) }
    item(key = "traces") { Traces(data, onRetry) }
}

@Composable
private fun SideCard(side: Comparison, onDriver: () -> Unit, onLap: () -> Unit, modifier: Modifier) {
    Column(
        modifier.cardSurface().padding(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(Modifier.fillMaxWidth().height(4.dp).background(teamColor(side.driver.teamColour)))
        DriverAvatar(side.driver, 56.dp, Modifier)
        Text(
            text = side.driver.shortName,
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = side.lap?.lapDuration?.let(::formatDuration) ?: "-",
            style = MaterialTheme.typography.headlineSmall,
            color = TextPrimary,
            maxLines = 1
        )
        OutlinedButton(onClick = onDriver, modifier = Modifier.fillMaxWidth()) { Text("DRIVER", maxLines = 1) }
        OutlinedButton(onClick = onLap, modifier = Modifier.fillMaxWidth()) {
            Text(side.lap?.let { "LAP ${it.lapNumber}" } ?: "LAP", maxLines = 1)
        }
    }
}

/** Sector times side by side. Purple marks the best of the whole session. */
@Composable
private fun Sectors(data: Compare) {
    val best: List<Double?> = remember(data.laps) { bestSectors(data.laps) }
    val a: List<Double?> = sectorsOf(data.a.lap)
    val b: List<Double?> = sectorsOf(data.b.lap)
    Column(Modifier.fillMaxWidth().cardSurface().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader("Sectors", Modifier) {}
        for (index in 0 until 3) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SectorTime(a[index], best[index], b[index], Modifier.weight(1f))
                Text("S${index + 1}", style = MaterialTheme.typography.labelMedium, color = TextTertiary)
                SectorTime(b[index], best[index], a[index], Modifier.weight(1f))
            }
        }
    }
}

private fun sectorsOf(lap: LapDto?): List<Double?> = listOf(lap?.sector1, lap?.sector2, lap?.sector3)

@Composable
private fun SectorTime(time: Double?, best: Double?, other: Double?, modifier: Modifier) {
    val color: Color = when {
        time == null -> TextTertiary
        best != null && time <= best -> PurpleSector
        other != null && time < other -> TextPrimary
        else -> TextSecondary
    }
    val delta: String = if (time != null && other != null && time > other) {
        String.format(Locale.US, "  +%.3f", time - other)
    } else ""
    Text(
        text = (time?.let { String.format(Locale.US, "%.3f", it) } ?: "-") + delta,
        style = MaterialTheme.typography.bodyMedium,
        color = color,
        textAlign = TextAlign.Center,
        modifier = modifier
    )
}

@Composable
private fun Traces(data: Compare, onRetry: () -> Unit) {
    val first: LoadState<List<TracePoint>> = data.a.trace
    val second: LoadState<List<TracePoint>> = data.b.trace
    val failed: LoadState.Failed? = first as? LoadState.Failed ?: second as? LoadState.Failed
    if (failed != null) {
        ErrorPanel(failed.message, onRetry, Modifier.fillMaxWidth())
        return
    }
    if (first !is LoadState.Ready || second !is LoadState.Ready) {
        Skeleton(240.dp, Modifier.fillMaxWidth())
        return
    }
    val sides: List<Pair<Comparison, List<TracePoint>>> =
        listOf(data.a to first.data, data.b to second.data).filter { it.second.isNotEmpty() }
    if (sides.isEmpty()) {
        EmptyPanel("No telemetry", "OpenF1 has no car data for these laps.", Modifier.fillMaxWidth())
        return
    }
    val unit: DistanceUnit = LocalSettings.current.distanceUnit
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        TraceChart("Speed · ${unit.speedLabel}", data, sides, unit.topSpeed) { point ->
            point.speed?.let { unit.fromKilometres(it.toDouble()).roundToInt() }
        }
        TraceChart("Throttle · %", data, sides, 100f) { it.throttle }
        TraceChart("Brake · %", data, sides, 100f) { it.brake }
        TraceChart("Gear", data, sides, 8f) { it.gear }
    }
}

@Composable
private fun TraceChart(
    title: String,
    data: Compare,
    sides: List<Pair<Comparison, List<TracePoint>>>,
    ceiling: Float,
    value: (TracePoint) -> Int?
) {
    // Team mates share a colour, so the second line is dashed.
    val sameColour: Boolean = data.a.driver.teamColour == data.b.driver.teamColour
    val series: List<ChartSeries> = sides.map { (side, trace) ->
        ChartSeries(
            label = "${side.driver.acronym} L${side.lap?.lapNumber}",
            color = teamColor(side.driver.teamColour),
            dashed = sameColour && side === data.b,
            points = trace.mapNotNull { point -> value(point)?.let { Offset(point.seconds.toFloat(), it.toFloat()) } }
        )
    }
    val longest: Float = sides.maxOf { it.second.last().seconds }.toFloat()
    Column(Modifier.fillMaxWidth().cardSurface().padding(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SectionHeader(title, Modifier) {}
        LineChart(
            series = series,
            scale = ChartScale(0f, longest, 0f, ceiling),
            xLabel = { String.format(Locale.US, "%.1fs", it) },
            yLabel = { "${it.toInt()}" },
            description = "$title against time into the lap",
            height = 150.dp,
            modifier = Modifier.fillMaxWidth()
        )
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
private fun DriverPicker(drivers: List<Driver>, current: Driver, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.statusBarsPadding(), containerColor = CarbonFiber) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(start = 20.dp, end = 20.dp, bottom = 32.dp)) {
            Text("CHOOSE A DRIVER", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(top = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                drivers.forEach { driver ->
                    ToggleChip(driver.acronym, driver.number == current.number, teamColor(driver.teamColour), {
                        onPick(driver.number)
                    }, Modifier)
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun LapPicker(laps: List<LapDto>, current: LapDto?, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    val usable: List<LapDto> = laps.filter { lapWindow(it) != null }.sortedBy { it.lapNumber }
    val best: Double? = usable.mapNotNull { it.lapDuration }.minOrNull()
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.statusBarsPadding(), containerColor = CarbonFiber) {
        Text(
            "CHOOSE A LAP",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            modifier = Modifier.padding(horizontal = 20.dp, vertical = 8.dp)
        )
        LazyColumn(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            items(usable, key = { it.lapNumber }) { lap ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .background(if (lap.lapNumber == current?.lapNumber) SurfaceElevated else CarbonFiber)
                        .clickable(role = Role.Button) { onPick(lap.lapNumber) }
                        .heightIn(min = 48.dp)
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = 20.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TeamStripe(if (lap.lapDuration == best) PurpleSector else SurfaceElevated)
                    Text("Lap ${lap.lapNumber}", style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                    if (lap.isPitOutLap == true) {
                        Text("PIT OUT", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    }
                    Text(
                        text = lap.lapDuration?.let(::formatDuration) ?: "-",
                        style = MaterialTheme.typography.bodyLarge,
                        color = if (lap.lapDuration == best) PurpleSector else TextSecondary
                    )
                }
            }
        }
    }
}
