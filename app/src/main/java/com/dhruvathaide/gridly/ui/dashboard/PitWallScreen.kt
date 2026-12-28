package com.dhruvathaide.gridly.ui.dashboard

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModelProvider.AndroidViewModelFactory.Companion.APPLICATION_KEY
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.createSavedStateHandle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.LiveBoard
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.dataOrNull
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.dashboard.tabs.compareContent
import com.dhruvathaide.gridly.ui.dashboard.tabs.lapsContent
import com.dhruvathaide.gridly.ui.dashboard.tabs.overviewContent
import com.dhruvathaide.gridly.ui.dashboard.tabs.radioContent
import com.dhruvathaide.gridly.ui.dashboard.tabs.tyresContent
import com.dhruvathaide.gridly.ui.design.CONTENT_MAX_WIDTH
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.ErrorPanel
import com.dhruvathaide.gridly.ui.design.FreshnessNotice
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.design.SCREEN_PADDING
import com.dhruvathaide.gridly.ui.design.SegmentedTabs
import com.dhruvathaide.gridly.ui.design.SkeletonList
import com.dhruvathaide.gridly.ui.design.SpoilerCover
import com.dhruvathaide.gridly.ui.design.StartLightsLoader
import com.dhruvathaide.gridly.ui.design.sessionZone
import com.dhruvathaide.gridly.ui.design.slantShape
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary

private val TABS: List<String> = listOf("Result", "Compare", "Tyres", "Laps", "Radio")

/** The live screen while a session is on, and otherwise the replay of a finished one. */
@Composable
fun PitWallScreen() {
    // Season and session key of the session picked in History; null follows the latest one.
    var chosen: IntArray? by rememberSaveable { mutableStateOf(null) }
    var browsing: Boolean by rememberSaveable { mutableStateOf(false) }
    var tab: Int by rememberSaveable { mutableIntStateOf(0) }
    // Set by hand when the calendar can't say whether a session is on.
    var following: Boolean by rememberSaveable { mutableStateOf(false) }

    val live: LiveViewModel = viewModel()
    val timetable: Timetable by live.timetable.collectAsStateWithLifecycle()
    // The feed is only connected while it could have something to show.
    val watching: Boolean = following || timetable.around.isNotEmpty()
    val feed: LoadState<LiveBoard?> =
        if (watching) live.board.collectAsStateWithLifecycle().value else LoadState.Loading
    val board: LiveBoard? = feed.dataOrNull()?.takeIf { shown ->
        timetable.around.isEmpty() || timetable.around.any { it.key == shown.sessionKey }
    }
    val isLive: Boolean = watching && (following || timetable.isOn || board?.status?.isOngoing == true)

    if (browsing) {
        BackHandler { browsing = false }
        HistoryScreen(
            viewing = chosen?.get(1),
            onPick = {
                chosen = intArrayOf(it.year, it.key)
                browsing = false
            },
            onBack = { browsing = false }
        )
    } else if (chosen == null && isLive) {
        LivePitWall(
            viewModel = live,
            feed = feed,
            board = board,
            expected = timetable.around.lastOrNull(),
            onHistory = { browsing = true },
            onReplay = if (following && !timetable.isOn) ({ following = false }) else null
        )
    } else {
        // Each session has its own view model, so no tab can show another session's data or choices.
        val owner: String = "pit-wall-${chosen?.joinToString("-") ?: "latest"}"
        key(owner) {
            val viewModel: PitWallViewModel = viewModel(key = owner) {
                PitWallViewModel(checkNotNull(this[APPLICATION_KEY]), createSavedStateHandle(), chosen)
            }
            PitWall(
                viewModel = viewModel,
                tab = tab,
                onTab = { tab = it },
                onHistory = { browsing = true },
                leave = chosen?.let { LeaveChoice(if (isLive) "LIVE" else "LATEST SESSION") { chosen = null } },
                onOpenLive = { following = true }
            )
        }
    }
}

/** The way back from a session picked in History. */
private data class LeaveChoice(val label: String, val onLeave: () -> Unit)

@Composable
private fun PitWall(
    viewModel: PitWallViewModel,
    tab: Int,
    onTab: (Int) -> Unit,
    onHistory: () -> Unit,
    leave: LeaveChoice?,
    onOpenLive: () -> Unit
) {
    val session: LoadState<Session?> by viewModel.session.collectAsStateWithLifecycle()
    val content: LazyListScope.() -> Unit = when (tab) {
        0 -> overviewContent(viewModel)
        1 -> compareContent(viewModel)
        2 -> tyresContent(viewModel)
        3 -> lapsContent(viewModel)
        else -> radioContent(viewModel)
    }
    // A session picked from History was asked for, so only the latest one is ever covered.
    val settings: Settings = LocalSettings.current
    val covered: Session? = (session as? LoadState.Ready)?.data?.takeIf { leave == null && settings.hides(it.key) }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "header") { Header(session, onHistory, leave, onOpenLive) }
            item(key = "tabs") { SegmentedTabs(TABS, tab, onTab, Modifier) }
            if (covered == null) {
                content()
            } else {
                item(key = "hidden") {
                    SpoilerCover(covered.key, "The ${covered.title} result is hidden.", Modifier.fillMaxWidth())
                }
            }
        }
    }
}

@Composable
private fun Header(
    state: LoadState<Session?>,
    onHistory: () -> Unit,
    leave: LeaveChoice?,
    onOpenLive: () -> Unit
) {
    val session: Session? = (state as? LoadState.Ready)?.data
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Text(
                "PIT WALL",
                style = MaterialTheme.typography.headlineSmall,
                color = TextPrimary,
                modifier = Modifier.weight(1f)
            )
            TextButton(onClick = onHistory) { Text("HISTORY") }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            if (session != null) {
                Box(
                    Modifier.clip(slantShape(6.dp)).background(SurfaceElevated)
                        .padding(start = 10.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
                ) {
                    Text("FINISHED", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
                }
            }
            Spacer(Modifier.weight(1f))
            if (leave != null) {
                TextButton(onClick = leave.onLeave) { Text(leave.label) }
            } else if (state is LoadState.Failed) {
                // OpenF1 refuses requests during a session, which is when live timing matters.
                TextButton(onClick = onOpenLive) { Text("OPEN LIVE TIMING") }
            }
        }
        if (session != null) {
            Text(
                text = "${session.meetingName} · ${session.name} · ${formatDay(session.start, sessionZone(session.trackOffset))} ${session.year}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary
            )
        }
    }
}

/**
 * The loading, failure and empty states every tab shares; [ready] adds the tab's own items once
 * its data for the session is there.
 */
fun <T> LazyListScope.sessionItems(
    state: LoadState<ForSession<T>?>,
    onRetry: () -> Unit,
    ready: LazyListScope.(Session, T) -> Unit
) {
    when (state) {
        LoadState.Loading -> {
            item(key = "loading-lights") { StartLightsLoader("Loading session data", Modifier.fillMaxWidth()) }
            item(key = "loading-rows") { SkeletonList(4, 64.dp, Modifier.fillMaxWidth()) }
        }
        is LoadState.Failed -> item(key = "failed") { ErrorPanel(state.message, onRetry, Modifier.fillMaxWidth()) }
        is LoadState.Ready -> {
            if (state.isRefreshing || state.refreshError != null) {
                item(key = "freshness") { FreshnessNotice(state.asOf, state.isRefreshing, state.refreshError, onRetry) }
            }
            val data: ForSession<T>? = state.data
            if (data == null) {
                item(key = "none") {
                    EmptyPanel("No session yet", "The first finished session of the season appears here.", Modifier.fillMaxWidth())
                }
            } else {
                ready(data.session, data.data)
            }
        }
    }
}
