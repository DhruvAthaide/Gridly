package com.dhruvathaide.gridly.ui.standings

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.domain.DriverStanding
import com.dhruvathaide.gridly.domain.FinishStatus
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.formatDuration
import com.dhruvathaide.gridly.domain.formatPoints
import com.dhruvathaide.gridly.ui.design.DriverAvatar
import com.dhruvathaide.gridly.ui.design.LoadContent
import com.dhruvathaide.gridly.ui.design.Skeleton
import com.dhruvathaide.gridly.ui.design.StatTile
import com.dhruvathaide.gridly.ui.design.TeamLogo
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DriverSheet(
    standing: DriverStanding,
    race: LoadState<DriverRace?>,
    favourite: Boolean,
    onRetry: () -> Unit,
    onFavourite: (Int) -> Unit,
    onDismiss: () -> Unit
) {
    val driver = standing.driver
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        modifier = Modifier.statusBarsPadding(),
        // Opens at full height, so the last race and the favourite button are not below the fold.
        sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true),
        containerColor = CarbonFiber
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .padding(start = 24.dp, end = 24.dp, bottom = 32.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Box(Modifier.fillMaxWidth().height(4.dp).background(teamColor(driver.teamColour)))
            DriverAvatar(driver, 128.dp, Modifier)
            Text(driver.fullName, style = MaterialTheme.typography.headlineMedium, color = TextPrimary)
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                TeamLogo(driver.teamName, 24.dp, Modifier)
                Text(
                    text = "#${driver.number}  ${driver.teamName}",
                    style = MaterialTheme.typography.titleMedium,
                    color = TextSecondary
                )
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatTile("P${standing.position}", "Championship", Modifier.weight(1f))
                StatTile(formatPoints(standing.points), "Points", Modifier.weight(1f))
                StatTile(
                    if (standing.gapToLeader <= 0.0) "-" else formatPoints(standing.gapToLeader),
                    "Behind leader",
                    Modifier.weight(1f)
                )
            }
            LoadContent(race, onRetry, Modifier.fillMaxWidth(), loading = { Skeleton(96.dp, Modifier.fillMaxWidth()) }) { last ->
                if (last != null) LastRace(last)
            }
            if (favourite) {
                OutlinedButton(onClick = {}, enabled = false) { Text("YOUR FAVOURITE DRIVER") }
            } else {
                Button(onClick = { onFavourite(driver.number) }) { Text("SET AS FAVOURITE") }
            }
        }
    }
}

@Composable
private fun LastRace(last: DriverRace) {
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text(
            text = "LAST RACE · ${last.race.title}".uppercase(),
            style = MaterialTheme.typography.labelMedium,
            color = TextSecondary
        )
        val result: ResultRow? = last.result
        if (result == null) {
            Text("Did not take part.", style = MaterialTheme.typography.bodyMedium, color = TextSecondary)
        } else {
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val finish: String =
                    if (result.status == FinishStatus.CLASSIFIED) result.position?.let { "P$it" } ?: "-"
                    else result.status.name
                StatTile(finish, "Finish", Modifier.weight(1f))
                StatTile(formatPoints(result.points), "Points", Modifier.weight(1f))
                StatTile(last.bestLapSeconds?.let(::formatDuration) ?: "-", "Best lap", Modifier.weight(1f))
            }
        }
    }
}
