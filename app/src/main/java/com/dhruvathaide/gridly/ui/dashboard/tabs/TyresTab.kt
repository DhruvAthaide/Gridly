package com.dhruvathaide.gridly.ui.dashboard.tabs

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextMeasurer
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhruvathaide.gridly.domain.Compound
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.StintBar
import com.dhruvathaide.gridly.domain.StrategyRow
import com.dhruvathaide.gridly.domain.dataOrNull
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.dashboard.PitWallViewModel
import com.dhruvathaide.gridly.ui.dashboard.Tyres
import com.dhruvathaide.gridly.ui.dashboard.sessionItems
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.theme.HardWhite
import com.dhruvathaide.gridly.ui.theme.InterGreen
import com.dhruvathaide.gridly.ui.theme.MediumYellow
import com.dhruvathaide.gridly.ui.theme.SoftRed
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import com.dhruvathaide.gridly.ui.theme.WetBlue
import com.dhruvathaide.gridly.ui.theme.contentColorOn

@Composable
fun tyresContent(viewModel: PitWallViewModel): LazyListScope.() -> Unit {
    val state: LoadState<ForSession<Tyres>?> by viewModel.tyres.collectAsStateWithLifecycle()
    // Outside races a stint is a run on track, not the gap between two pit stops.
    val isRace: Boolean = state.dataOrNull()?.session?.awardsPoints == true
    return {
        sessionItems(state, viewModel::retry) { _, tyres ->
            if (tyres.rows.isEmpty()) {
                item(key = "no-tyres") { EmptyPanel("No tyre data", "OpenF1 has no stints for this session.", Modifier.fillMaxWidth()) }
            } else {
                item(key = "legend") { CompoundLegend() }
                items(tyres.rows, key = { "stints-${it.driver.number}" }) { StintRow(it, tyres.totalLaps, isRace) }
            }
        }
    }
}

private fun counted(count: Int, noun: String): String = if (count == 1) "1 $noun" else "$count ${noun}s"

fun compoundColor(compound: Compound): Color = when (compound) {
    Compound.SOFT -> SoftRed
    Compound.MEDIUM -> MediumYellow
    Compound.HARD -> HardWhite
    Compound.INTERMEDIATE -> InterGreen
    Compound.WET -> WetBlue
    Compound.UNKNOWN -> TextTertiary
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CompoundLegend() {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(14.dp)) {
        listOf(Compound.SOFT, Compound.MEDIUM, Compound.HARD, Compound.INTERMEDIATE, Compound.WET).forEach {
            Text("● " + it.name.lowercase().replaceFirstChar(Char::uppercase), style = MaterialTheme.typography.labelMedium, color = compoundColor(it))
        }
    }
}

@Composable
fun StintRow(row: StrategyRow, totalLaps: Int, isRace: Boolean) {
    val measurer: TextMeasurer = rememberTextMeasurer()
    val labelStyle = MaterialTheme.typography.labelSmall
    val grown = remember(row.driver.number) { Animatable(0f) }
    LaunchedEffect(row.driver.number) { grown.animateTo(1f, tween(600)) }
    val spoken: String = row.driver.shortName + ": " + row.stints.joinToString(", ") {
        "${it.compound.name.lowercase()} laps ${it.startLap} to ${it.endLap}"
    }

    Row(
        modifier = Modifier.fillMaxWidth().cardSurface().padding(horizontal = 12.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.widthIn(min = 44.dp)) {
            Text(row.driver.acronym, style = MaterialTheme.typography.titleSmall, color = TextPrimary, maxLines = 1)
            Text(row.position?.let { "P$it" } ?: "-", style = MaterialTheme.typography.labelSmall, color = TextTertiary)
        }
        Canvas(Modifier.weight(1f).height(26.dp).semantics { contentDescription = spoken }) {
            if (totalLaps <= 0) return@Canvas
            row.stints.forEach { stint: StintBar ->
                val left: Float = size.width * (stint.startLap - 1) / totalLaps
                val width: Float = (size.width * stint.laps / totalLaps - 2.dp.toPx()).coerceAtLeast(2.dp.toPx())
                val color: Color = compoundColor(stint.compound)
                drawRoundRect(color, Offset(left * grown.value, 0f), Size(width * grown.value, size.height), CornerRadius(4.dp.toPx()))
                val label = measurer.measure("${stint.laps}", labelStyle.copy(color = contentColorOn(color)), maxLines = 1)
                // Only where the number fits inside its bar.
                if (grown.value == 1f && label.size.width + 6.dp.toPx() <= width && label.size.height <= size.height) {
                    drawText(label, topLeft = Offset(left + (width - label.size.width) / 2, (size.height - label.size.height) / 2))
                }
            }
        }
        Text(
            text = if (isRace) counted(row.stops, "stop") else counted(row.stints.size, "run"),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
    }
}
