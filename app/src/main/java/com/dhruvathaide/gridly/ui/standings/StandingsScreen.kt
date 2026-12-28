package com.dhruvathaide.gridly.ui.standings

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.DriverStanding
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.Tables
import com.dhruvathaide.gridly.domain.TeamStanding
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.domain.formatPoints
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.design.CONTENT_MAX_WIDTH
import com.dhruvathaide.gridly.ui.design.CardShape
import com.dhruvathaide.gridly.ui.design.DriverAvatar
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.ErrorPanel
import com.dhruvathaide.gridly.ui.design.FitText
import com.dhruvathaide.gridly.ui.design.FreshnessNotice
import com.dhruvathaide.gridly.ui.design.SCREEN_PADDING
import com.dhruvathaide.gridly.ui.design.SegmentedTabs
import com.dhruvathaide.gridly.ui.design.SkeletonList
import com.dhruvathaide.gridly.ui.design.SpoilerCover
import com.dhruvathaide.gridly.ui.design.TeamLogo
import com.dhruvathaide.gridly.ui.design.TeamStripe
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.sessionZone
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.shell.Table
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import com.dhruvathaide.gridly.ui.theme.TimingGreen

@Composable
fun StandingsScreen(requestedTable: Table?, onTableShown: () -> Unit) {
    val viewModel: StandingsViewModel = viewModel()
    val tables: LoadState<ForSession<Tables>?> by viewModel.tables.collectAsStateWithLifecycle()
    val settings: Settings by viewModel.settings.collectAsStateWithLifecycle()
    val selected: Int? by viewModel.selected.collectAsStateWithLifecycle()
    var page: Int by rememberSaveable { mutableIntStateOf(0) }
    LaunchedEffect(requestedTable) {
        if (requestedTable != null) {
            page = requestedTable.ordinal
            onTableShown()
        }
    }
    val data: Tables? = (tables as? LoadState.Ready)?.data?.data

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "title") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Text("CHAMPIONSHIP", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                    SegmentedTabs(listOf("Drivers", "Teams"), page, { page = it }, Modifier)
                }
            }
            when (val state: LoadState<ForSession<Tables>?> = tables) {
                LoadState.Loading -> item(key = "loading") { SkeletonList(8, 68.dp, Modifier.fillMaxWidth()) }
                is LoadState.Failed -> item(key = "failed") {
                    ErrorPanel(state.message, viewModel::retry, Modifier.fillMaxWidth())
                }
                is LoadState.Ready -> {
                    val ready: ForSession<Tables>? = state.data
                    item(key = "status") {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            FreshnessNotice(state.asOf, state.isRefreshing, state.refreshError, viewModel::retry)
                            if (ready != null) AsOfCaption(ready.session)
                        }
                    }
                    val rows: Boolean = ready != null &&
                        (if (page == 0) ready.data.drivers.isNotEmpty() else ready.data.teams.isNotEmpty())
                    if (ready != null && settings.hides(ready.session.key)) {
                        item(key = "hidden") {
                            val message = "The table after the ${ready.session.title} is hidden."
                            SpoilerCover(ready.session.key, message, Modifier.fillMaxWidth())
                        }
                    } else if (ready == null || !rows) {
                        item(key = "empty") {
                            EmptyPanel("No standings yet", "The table appears after the first race.", Modifier.fillMaxWidth())
                        }
                    } else if (page == 0) {
                        val leader: Double = ready.data.drivers.first().points
                        items(ready.data.drivers, key = { "driver-${it.driver.number}" }) { standing ->
                            DriverRow(
                                standing = standing,
                                share = share(standing.points, leader),
                                favourite = standing.driver.number == settings.favouriteDriver,
                                onClick = { viewModel.select(standing.driver.number) }
                            )
                        }
                    } else {
                        val leader: Double = ready.data.teams.first().points
                        items(ready.data.teams, key = { "team-${it.teamName}" }) { standing ->
                            TeamRow(standing, share(standing.points, leader))
                        }
                    }
                }
            }
        }
    }

    val race: ForSession<Tables>? = (tables as? LoadState.Ready)?.data
    val isHidden: Boolean = race != null && settings.hides(race.session.key)
    val open: DriverStanding? = data?.drivers?.firstOrNull { !isHidden && it.driver.number == selected }
    if (open != null) {
        val race: LoadState<DriverRace?> by viewModel.driverRace.collectAsStateWithLifecycle()
        DriverSheet(
            standing = open,
            race = race,
            favourite = open.driver.number == settings.favouriteDriver,
            onRetry = viewModel::retry,
            onFavourite = viewModel::setFavourite,
            onDismiss = { viewModel.select(null) }
        )
    }
}

private fun share(points: Double, leader: Double): Float =
    if (leader <= 0.0) 0f else (points / leader).toFloat().coerceIn(0f, 1f)

@Composable
private fun AsOfCaption(session: Session) {
    val day: String = formatDay(session.start, sessionZone(session.trackOffset))
    Text(
        text = "${session.year} season · after the ${session.title}, $day",
        style = MaterialTheme.typography.bodySmall,
        color = TextTertiary
    )
}

@Composable
private fun DriverRow(standing: DriverStanding, share: Float, favourite: Boolean, onClick: () -> Unit) {
    val colour: Color = teamColor(standing.driver.teamColour)
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .cardSurface()
            .then(if (favourite) Modifier.border(2.dp, MaterialTheme.colorScheme.primary, CardShape) else Modifier)
            .clickable(role = Role.Button, onClick = onClick)
            .padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Position(standing.position)
        TeamStripe(colour)
        // On a narrow screen with large text the name needs the room the photo takes.
        val crowded: Boolean = LocalConfiguration.current.screenWidthDp < 360 && LocalDensity.current.fontScale >= 1.5f
        if (!crowded) DriverAvatar(standing.driver, 40.dp, Modifier)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
            FitText(standing.driver.shortName, MaterialTheme.typography.titleMedium, TextPrimary, TextAlign.Start, 1, Modifier)
            Text(
                text = standing.driver.teamName.ifEmpty { "Car ${standing.driver.number}" },
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            PointsBar(share, colour)
        }
        PointsColumn(standing.points, standing.pointsGained, standing.gapToLeader)
    }
}

@Composable
private fun TeamRow(standing: TeamStanding, share: Float) {
    val colour: Color = teamColor(standing.teamColour)
    Row(
        modifier = Modifier.fillMaxWidth().height(IntrinsicSize.Min).cardSurface()
            .padding(start = 8.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Position(standing.position)
        TeamStripe(colour)
        TeamLogo(standing.teamName, 32.dp, Modifier)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Text(
                text = standing.teamName,
                style = MaterialTheme.typography.titleMedium,
                color = TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            PointsBar(share, colour)
        }
        PointsColumn(standing.points, standing.pointsGained, standing.gapToLeader)
    }
}

@Composable
private fun Position(position: Int) {
    Text(
        text = "$position",
        style = MaterialTheme.typography.titleLarge,
        color = if (position <= 3) TextPrimary else TextTertiary,
        textAlign = TextAlign.Center,
        maxLines = 1,
        softWrap = false,
        modifier = Modifier.widthIn(min = 28.dp)
    )
}

@Composable
private fun PointsBar(share: Float, colour: Color) {
    var grown: Boolean by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) { grown = true }
    val width: Float by animateFloatAsState(if (grown) share else 0f, tween(700), label = "points")
    Box(Modifier.fillMaxWidth().height(3.dp).clip(CardShape).background(SurfaceElevated)) {
        Box(Modifier.fillMaxWidth(width).fillMaxHeight().background(colour))
    }
}

/** Points, what the last race added, and the distance to the leader. */
@Composable
private fun PointsColumn(points: Double, gained: Double, gap: Double) {
    Column(horizontalAlignment = Alignment.End) {
        Text(formatPoints(points), style = MaterialTheme.typography.titleLarge, color = TextPrimary, maxLines = 1)
        if (gained > 0.0) {
            Text("+${formatPoints(gained)}", style = MaterialTheme.typography.labelSmall, color = TimingGreen)
        }
        Text(
            text = if (gap <= 0.0) "LEADER" else "-${formatPoints(gap)}",
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
    }
}
