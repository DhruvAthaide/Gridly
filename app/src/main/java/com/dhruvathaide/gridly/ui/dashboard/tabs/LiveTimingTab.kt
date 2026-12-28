package com.dhruvathaide.gridly.ui.dashboard.tabs

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.domain.LiveBoard
import com.dhruvathaide.gridly.domain.LiveDriver
import com.dhruvathaide.gridly.domain.LiveTime
import com.dhruvathaide.gridly.domain.StintBar
import com.dhruvathaide.gridly.domain.TimeMark
import com.dhruvathaide.gridly.ui.design.CardShape
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.FitText
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.design.TeamStripe
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.slantShape
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.MediumYellow
import com.dhruvathaide.gridly.ui.theme.PurpleSector
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.SurfaceHighlight
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import com.dhruvathaide.gridly.ui.theme.TimingGreen

private const val NOTHING = "-"
private const val MAX_COMPARED = 2
private const val OUT_ALPHA = 0.5f
private const val FAVOURITE_TINT = 0.16f

/**
 * The timing screen: one row per car in running order. [compared] holds the car numbers picked for
 * the side by side card, at most two.
 */
fun LazyListScope.liveTimingItems(board: LiveBoard, compared: List<Int>, onCompare: (List<Int>) -> Unit) {
    if (board.rows.isEmpty()) {
        item(key = "no-timing") {
            EmptyPanel("No timing yet", "Cars appear here once they are on the timing screens.", Modifier.fillMaxWidth())
        }
        return
    }
    val picked: List<LiveDriver> = compared.mapNotNull { number -> board.rows.firstOrNull { it.driver.number == number } }
    item(key = "compare") { CompareCard(picked, onClear = { onCompare(emptyList()) }) }
    items(board.rows, key = { "live-${it.driver.number}" }) { row ->
        val number: Int = row.driver.number
        TimingRow(
            row = row,
            isCompared = number in compared,
            onToggle = {
                val next: List<Int> = if (number in compared) compared - number else (compared + number).takeLast(MAX_COMPARED)
                onCompare(next)
            },
            modifier = Modifier.animateItem()
        )
    }
}

private fun markColor(mark: TimeMark, plain: Color): Color = when (mark) {
    TimeMark.OVERALL_BEST -> PurpleSector
    TimeMark.PERSONAL_BEST -> TimingGreen
    TimeMark.NONE -> plain
}

private fun tyreAge(stint: StintBar): Int = stint.tyreAgeAtStart + stint.laps

@Composable
private fun TimingRow(row: LiveDriver, isCompared: Boolean, onToggle: () -> Unit, modifier: Modifier) {
    val outline: Color by animateColorAsState(
        if (isCompared) MaterialTheme.colorScheme.primary else Color.Transparent,
        label = "compared"
    )
    // A tint, because the outline already marks the cars picked for comparison.
    val isFavourite: Boolean = row.driver.number == LocalSettings.current.favouriteDriver
    val tint: Color = if (isFavourite) MaterialTheme.colorScheme.primary.copy(alpha = FAVOURITE_TINT) else Color.Transparent
    Row(
        modifier = modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .cardSurface()
            .background(tint)
            .border(2.dp, outline, CardShape)
            .toggleable(value = isCompared, onValueChange = { onToggle() })
            .alpha(if (row.isOut) OUT_ALPHA else 1f)
            .padding(horizontal = 8.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "${row.position}",
            style = MaterialTheme.typography.titleMedium,
            color = TextPrimary,
            textAlign = TextAlign.Center,
            modifier = Modifier.widthIn(min = 24.dp)
        )
        TeamStripe(teamColor(row.driver.teamColour))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FitText(row.driver.acronym, MaterialTheme.typography.titleSmall, TextPrimary, TextAlign.Start, 1, Modifier)
            Tag(row)
        }
        Column(Modifier.weight(1.1f), horizontalAlignment = Alignment.End) {
            FitText(row.gap.ifEmpty { if (row.position == 1) "Leader" else NOTHING }, MaterialTheme.typography.bodyMedium, TextPrimary, TextAlign.End, 1, Modifier)
            if (row.interval.isNotEmpty()) {
                FitText("Int ${row.interval}", MaterialTheme.typography.labelSmall, TextTertiary, TextAlign.End, 2, Modifier)
            }
        }
        Column(Modifier.weight(1.3f), horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(4.dp)) {
            FitText(row.lastLap.value.ifEmpty { NOTHING }, MaterialTheme.typography.bodyMedium, markColor(row.lastLap.mark, TextSecondary), TextAlign.End, 1, Modifier)
            SectorBars(row.sectors)
        }
    }
}

/** The pit or retirement marker, or else the tyre the car is on and its age in laps. */
@Composable
private fun Tag(row: LiveDriver) {
    val stint: StintBar? = row.stints.lastOrNull()
    when {
        row.isOut -> Badge("OUT", SurfaceHighlight, TextSecondary)
        row.inPit -> Badge("PIT", SurfaceHighlight, TextPrimary)
        stint != null -> Text(
            text = "${stint.compound.name.first()} ${tyreAge(stint)}",
            style = MaterialTheme.typography.labelSmall,
            color = compoundColor(stint.compound),
            maxLines = 1
        )
    }
}

@Composable
private fun Badge(label: String, background: Color, color: Color) {
    Box(Modifier.clip(slantShape(4.dp)).background(background).padding(start = 6.dp, end = 10.dp)) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = color, maxLines = 1)
    }
}

/** Purple for the best of anyone, green for a personal best, yellow otherwise, dim if not yet run. */
@Composable
private fun SectorBars(sectors: List<LiveTime>) {
    Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
        sectors.forEach { sector ->
            val color: Color by animateColorAsState(
                if (sector.value.isEmpty()) SurfaceElevated else markColor(sector.mark, MediumYellow),
                label = "sector"
            )
            Box(Modifier.size(width = 14.dp, height = 4.dp).clip(slantShape(2.dp)).background(color))
        }
    }
}

private data class Figure(val label: String, val value: (LiveDriver) -> String, val mark: (LiveDriver) -> TimeMark)

private fun plain(label: String, value: (LiveDriver) -> String): Figure = Figure(label, value) { TimeMark.NONE }

private val FIGURES: List<Figure> = listOf(
    plain("Position") { "P${it.position}" },
    plain("Gap") { it.gap },
    plain("Interval") { it.interval },
    Figure("Last lap", { it.lastLap.value }, { it.lastLap.mark }),
    plain("Best lap") { it.bestLap }
) + List(3) { index ->
    Figure(
        "Sector ${index + 1}",
        { it.sectors.getOrNull(index)?.value.orEmpty() },
        { it.sectors.getOrNull(index)?.mark ?: TimeMark.NONE }
    )
} + listOf(
    plain("Tyre") { driver -> driver.stints.lastOrNull()?.compound?.name?.lowercase()?.replaceFirstChar(Char::uppercase).orEmpty() },
    plain("Tyre age") { driver -> driver.stints.lastOrNull()?.let { "${tyreAge(it)} laps" }.orEmpty() },
    plain("Pit stops") { "${it.stops}" },
    plain("Laps") { it.laps?.toString().orEmpty() }
)

/** Two picked drivers show their figures side by side. Until then a hint keeps the list in reach. */
@Composable
private fun CompareCard(drivers: List<LiveDriver>, onClear: () -> Unit) {
    Column(Modifier.fillMaxWidth().animateContentSize()) {
        if (drivers.size < MAX_COMPARED) {
            val hint: String = drivers.firstOrNull()?.let { "Tap another driver to compare with ${it.driver.acronym}." }
                ?: "Tap two drivers to compare them."
            Text(hint, style = MaterialTheme.typography.bodySmall, color = TextTertiary)
            return@Column
        }
        val first: LiveDriver = drivers[0]
        val second: LiveDriver = drivers[1]
        Column(
            Modifier.fillMaxWidth().cardSurface().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Initials(first, TextAlign.Start, Modifier.weight(1f))
                Box(Modifier.weight(1f))
                Initials(second, TextAlign.End, Modifier.weight(1f))
            }
            FIGURES.forEach { figure -> FigureLine(figure, first, second) }
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Car telemetry isn't published live.",
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    modifier = Modifier.weight(1f)
                )
                TextButton(onClick = onClear) { Text("CLEAR") }
            }
        }
    }
}

@Composable
private fun Initials(row: LiveDriver, align: TextAlign, modifier: Modifier) {
    FitText(row.driver.acronym, MaterialTheme.typography.titleLarge, teamColor(row.driver.teamColour), align, 1, modifier)
}

@Composable
private fun FigureLine(figure: Figure, first: LiveDriver, second: LiveDriver) {
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        FigureValue(figure, first, TextAlign.Start, Modifier.weight(1f))
        FitText(figure.label.uppercase(), MaterialTheme.typography.labelSmall, TextTertiary, TextAlign.Center, 2, Modifier.weight(1f))
        FigureValue(figure, second, TextAlign.End, Modifier.weight(1f))
    }
}

@Composable
private fun FigureValue(figure: Figure, row: LiveDriver, align: TextAlign, modifier: Modifier) {
    FitText(
        figure.value(row).ifEmpty { NOTHING },
        MaterialTheme.typography.bodyMedium,
        markColor(figure.mark(row), TextPrimary),
        align,
        1,
        modifier
    )
}
