package com.dhruvathaide.gridly.ui.home

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dhruvathaide.gridly.data.news.NewsDigest
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.latestStarted
import com.dhruvathaide.gridly.ui.common.Calendar
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.design.CONTENT_MAX_WIDTH
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.LoadContent
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.design.SCREEN_PADDING
import com.dhruvathaide.gridly.ui.design.SectionHeader
import com.dhruvathaide.gridly.ui.design.Skeleton
import com.dhruvathaide.gridly.ui.design.SpoilerCover
import com.dhruvathaide.gridly.ui.design.slantShape
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import java.time.Instant

/** Width from which the next session and the last race sit side by side. */
private val TWO_COLUMNS_FROM: Dp = 640.dp

@Composable
fun HomeScreen(onNewsClick: (String) -> Unit, onOpenLive: () -> Unit) {
    val viewModel: HomeViewModel = viewModel()
    val schedule: LoadState<Calendar> by viewModel.schedule.collectAsStateWithLifecycle()
    val lastRace: LoadState<ForSession<List<ResultRow>>?> by viewModel.lastRace.collectAsStateWithLifecycle()
    val news: LoadState<NewsDigest> by viewModel.news.collectAsStateWithLifecycle()
    val settings: Settings by viewModel.settings.collectAsStateWithLifecycle()
    var filtering: Boolean by rememberSaveable { mutableStateOf(false) }

    BoxWithConstraints(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        val twoColumns: Boolean = maxWidth >= TWO_COLUMNS_FROM
        LazyColumn(
            modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "wordmark") { Wordmark() }
            // The last race is read from the calendar, so without one a second panel would repeat the error.
            val raceKnown: Boolean = schedule !is LoadState.Failed
            if (twoColumns) {
                item(key = "race") {
                    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        NextSection(schedule, viewModel::retry, onOpenLive, Modifier.weight(1f))
                        if (raceKnown) LastRaceSection(lastRace, viewModel::retry, Modifier.weight(1f))
                    }
                }
            } else {
                item(key = "next") { NextSection(schedule, viewModel::retry, onOpenLive, Modifier.fillMaxWidth()) }
                if (raceKnown) item(key = "last") { LastRaceSection(lastRace, viewModel::retry, Modifier.fillMaxWidth()) }
            }
            item(key = "news-header") {
                SectionHeader("Latest news", Modifier) {
                    TextButton(onClick = { filtering = true }) { Text("SOURCES") }
                }
            }
            val latest: Session? = (schedule as? LoadState.Ready)?.data?.let { latestStarted(it.sessions, Instant.now()) }
            when {
                // Held back until the calendar says which session the headlines could give away.
                settings.spoilerFree && schedule is LoadState.Loading ->
                    item(key = "news-waiting") { Skeleton(96.dp, Modifier.fillMaxWidth()) }
                latest != null && settings.hides(latest.key) -> item(key = "news-hidden") {
                    SpoilerCover(latest.key, "Headlines could give away the ${latest.title}.", Modifier.fillMaxWidth())
                }
                else -> newsItems(news, settings.mutedFeeds, viewModel::retry, onNewsClick)
            }
        }
    }

    if (filtering) {
        NewsSourcesSheet(settings.mutedFeeds, viewModel::setFeedMuted) { filtering = false }
    }
}

@Composable
private fun Wordmark() {
    Row(verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.width(22.dp).height(20.dp).clip(slantShape(10.dp)).background(MaterialTheme.colorScheme.primary))
        Text(
            text = "GRIDLY",
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = TextPrimary,
            modifier = Modifier.padding(start = 8.dp)
        )
    }
}

@Composable
private fun NextSection(schedule: LoadState<Calendar>, onRetry: () -> Unit, onOpenLive: () -> Unit, modifier: Modifier) {
    LoadContent(settled(schedule), onRetry, modifier, loading = { Skeleton(300.dp, Modifier.fillMaxWidth()) }) { calendar ->
        val next: Session? = calendar.selection.current
        if (next == null) {
            EmptyPanel("Season complete", "The next season's calendar isn't published yet.", Modifier.fillMaxWidth())
        } else {
            NextSessionCard(next, onRetry, onOpenLive, Modifier.fillMaxWidth())
        }
    }
}

/**
 * "No next session" isn't known while next season's calendar is still on its way, or after it failed
 * to arrive.
 */
private fun settled(schedule: LoadState<Calendar>): LoadState<Calendar> = when {
    schedule !is LoadState.Ready || schedule.data.selection.current != null -> schedule
    schedule.isRefreshing -> LoadState.Loading
    else -> schedule.refreshError?.let { LoadState.Failed(it) } ?: schedule
}

@Composable
private fun LastRaceSection(lastRace: LoadState<ForSession<List<ResultRow>>?>, onRetry: () -> Unit, modifier: Modifier) {
    LoadContent(lastRace, onRetry, modifier, loading = { Skeleton(240.dp, Modifier.fillMaxWidth()) }) { race ->
        if (race == null) {
            EmptyPanel("No races yet", "The first result appears after the first race.", Modifier.fillMaxWidth())
        } else if (LocalSettings.current.hides(race.session.key)) {
            SpoilerCover(race.session.key, "The ${race.session.title} result is hidden.", Modifier.fillMaxWidth())
        } else {
            PodiumCard(race.session, race.data, Modifier.fillMaxWidth())
        }
    }
}
