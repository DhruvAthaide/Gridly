package com.dhruvathaide.gridly.ui.dashboard

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.PastEvent
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.ui.design.CONTENT_MAX_WIDTH
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.ErrorPanel
import com.dhruvathaide.gridly.ui.design.SCREEN_PADDING
import com.dhruvathaide.gridly.ui.design.SectionHeader
import com.dhruvathaide.gridly.ui.design.SegmentedTabs
import com.dhruvathaide.gridly.ui.design.SkeletonList
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.sessionZone
import com.dhruvathaide.gridly.ui.design.slantShape
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import com.dhruvathaide.gridly.ui.theme.contentColorOn

/** Past sessions by season; picking one opens it on the pit wall. */
@Composable
fun HistoryScreen(viewing: Int?, onPick: (Session) -> Unit, onBack: () -> Unit) {
    val viewModel: HistoryViewModel = viewModel()
    val history: LoadState<History> by viewModel.history.collectAsStateWithLifecycle()
    val recent: List<Session> by viewModel.recent.collectAsStateWithLifecycle()
    val pick: (Session) -> Unit = {
        viewModel.opened(it)
        onPick(it)
    }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "title") {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = TextPrimary)
                    }
                    Text("HISTORY", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
                }
            }
            if (recent.isNotEmpty()) {
                item(key = "recent-header") { SectionHeader("Recently viewed", Modifier) {} }
                items(recent, key = { "recent-${it.key}" }) { session ->
                    Column(Modifier.fillMaxWidth().cardSurface().clickable(role = Role.Button) { pick(session) }.padding(12.dp)) {
                        Text(session.title, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(dayAndYear(session), style = MaterialTheme.typography.labelSmall, color = TextTertiary)
                    }
                }
            }
            when (val state: LoadState<History> = history) {
                LoadState.Loading -> item(key = "loading") { SkeletonList(6, 96.dp, Modifier.fillMaxWidth()) }
                is LoadState.Failed -> item(key = "failed") {
                    ErrorPanel(state.message, viewModel::retry, Modifier.fillMaxWidth())
                }
                is LoadState.Ready -> season(state.data, viewing, viewModel, pick)
            }
        }
    }
}

private fun LazyListScope.season(
    history: History,
    viewing: Int?,
    viewModel: HistoryViewModel,
    onPick: (Session) -> Unit
) {
    item(key = "seasons") {
        SegmentedTabs(
            labels = history.seasons.map { it.toString() },
            selected = history.seasons.indexOf(history.season).coerceAtLeast(0),
            onSelect = { viewModel.selectSeason(history.seasons[it]) },
            modifier = Modifier
        )
    }
    when (val events: LoadState<List<PastEvent>> = history.events) {
        LoadState.Loading -> item(key = "season-loading") { SkeletonList(6, 96.dp, Modifier.fillMaxWidth()) }
        is LoadState.Failed -> item(key = "season-failed") {
            ErrorPanel(events.message, viewModel::retry, Modifier.fillMaxWidth())
        }
        is LoadState.Ready -> {
            if (events.data.isEmpty()) {
                item(key = "season-empty") {
                    EmptyPanel("No sessions yet", "Nothing has finished in this season.", Modifier.fillMaxWidth())
                }
            }
            items(events.data, key = { "event-${it.meetingKey}" }) { EventCard(it, viewing, onPick) }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EventCard(event: PastEvent, viewing: Int?, onPick: (Session) -> Unit) {
    Column(
        Modifier.fillMaxWidth().cardSurface().padding(12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Column {
            Text(event.title, style = MaterialTheme.typography.titleMedium, color = TextPrimary)
            Text(
                text = "${event.place} · ${dayAndYear(event.sessions.last())}",
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
        FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            event.sessions.forEach { session -> SessionButton(session, session.key == viewing) { onPick(session) } }
        }
    }
}

@Composable
private fun SessionButton(session: Session, current: Boolean, onClick: () -> Unit) {
    val accent = MaterialTheme.colorScheme.primary
    Box(
        modifier = Modifier.clip(slantShape(5.dp))
            .background(if (current) accent else SurfaceElevated)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(horizontal = 16.dp, vertical = 8.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = session.name,
            style = MaterialTheme.typography.labelLarge,
            color = if (current) contentColorOn(accent) else TextPrimary
        )
    }
}

@Composable
private fun dayAndYear(session: Session): String =
    "${formatDay(session.start, sessionZone(session.trackOffset))} ${session.year}"
