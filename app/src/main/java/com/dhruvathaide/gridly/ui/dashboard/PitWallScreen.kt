package com.dhruvathaide.gridly.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.Session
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
import com.dhruvathaide.gridly.ui.design.SCREEN_PADDING
import com.dhruvathaide.gridly.ui.design.SegmentedTabs
import com.dhruvathaide.gridly.ui.design.SkeletonList
import com.dhruvathaide.gridly.ui.design.StartLightsLoader
import com.dhruvathaide.gridly.ui.design.slantShape
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import java.time.ZoneId

private val TABS: List<String> = listOf("Result", "Compare", "Tyres", "Laps", "Radio")

@Composable
fun PitWallScreen() {
    val viewModel: PitWallViewModel = viewModel()
    val session: LoadState<Session?> by viewModel.session.collectAsStateWithLifecycle()
    var tab: Int by rememberSaveable { mutableIntStateOf(0) }
    val content: LazyListScope.() -> Unit = when (tab) {
        0 -> overviewContent(viewModel)
        1 -> compareContent(viewModel)
        2 -> tyresContent(viewModel)
        3 -> lapsContent(viewModel)
        else -> radioContent(viewModel)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "header") { Header(session) }
            item(key = "tabs") { SegmentedTabs(TABS, tab, { tab = it }, Modifier) }
            content()
        }
    }
}

@Composable
private fun Header(state: LoadState<Session?>) {
    val session: Session? = (state as? LoadState.Ready)?.data
    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
        Text("PIT WALL", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
        if (session != null) {
            Box(
                Modifier.clip(slantShape(6.dp)).background(SurfaceElevated)
                    .padding(start = 10.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)
            ) {
                Text("REPLAY", style = MaterialTheme.typography.labelMedium, color = TextPrimary)
            }
            Text(
                text = "${session.circuitName} · ${session.name} · ${formatDay(session.start, ZoneId.systemDefault())} ${session.year}",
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
    ready: LazyListScope.(T) -> Unit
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
                ready(data.data)
            }
        }
    }
}
