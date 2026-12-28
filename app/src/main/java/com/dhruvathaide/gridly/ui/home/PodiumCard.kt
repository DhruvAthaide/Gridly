package com.dhruvathaide.gridly.ui.home

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.ui.design.CardShape
import com.dhruvathaide.gridly.ui.design.DriverAvatar
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.sessionZone
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary

/** The top three of a finished Grand Prix or Sprint. */
@Composable
fun PodiumCard(session: Session, result: List<ResultRow>, modifier: Modifier) {
    val top: List<ResultRow> = result.filter { it.position != null }.take(3)
    Column(modifier.cardSurface().padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column {
            Text(
                text = session.title.uppercase(),
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary
            )
            Text(
                text = formatDay(session.start, sessionZone(session.trackOffset)),
                style = MaterialTheme.typography.bodySmall,
                color = TextTertiary
            )
        }
        if (top.isEmpty()) {
            Text("The classification isn't published yet.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        } else {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                // Second, first, third: the order the three stand in on the rostrum.
                listOfNotNull(top.getOrNull(1), top.getOrNull(0), top.getOrNull(2)).forEach { row ->
                    PodiumStep(row, Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun PodiumStep(row: ResultRow, modifier: Modifier) {
    val step: Dp = when (row.position) {
        1 -> 72.dp
        2 -> 54.dp
        else -> 42.dp
    }
    val rise = remember(row.driver.number) { Animatable(0.2f) }
    LaunchedEffect(row.driver.number) { rise.animateTo(1f, spring(dampingRatio = 0.6f, stiffness = 180f)) }

    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        DriverAvatar(row.driver, if (row.position == 1) 64.dp else 52.dp, Modifier)
        Text(row.driver.acronym, style = MaterialTheme.typography.titleMedium, color = TextPrimary, maxLines = 1)
        Text(
            text = row.time,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Column(Modifier.fillMaxWidth().clip(CardShape).background(SurfaceElevated)) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(teamColor(row.driver.teamColour)))
            Box(Modifier.fillMaxWidth().height(step * rise.value), contentAlignment = Alignment.Center) {
                Text(
                    text = "${row.position}",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}
