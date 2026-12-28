package com.dhruvathaide.gridly.ui.dashboard

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.CircleShape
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
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhruvathaide.gridly.data.audio.Playback
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.ClockZone
import com.dhruvathaide.gridly.domain.GapLog
import com.dhruvathaide.gridly.domain.LiveBoard
import com.dhruvathaide.gridly.domain.LiveStatus
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.ageLabel
import com.dhruvathaide.gridly.domain.formatClock
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.ui.dashboard.tabs.StopRadioWhenHidden
import com.dhruvathaide.gridly.ui.dashboard.tabs.flagColor
import com.dhruvathaide.gridly.ui.dashboard.tabs.liveControlItems
import com.dhruvathaide.gridly.ui.dashboard.tabs.liveGapItems
import com.dhruvathaide.gridly.ui.dashboard.tabs.liveRadioItems
import com.dhruvathaide.gridly.ui.dashboard.tabs.liveTimingItems
import com.dhruvathaide.gridly.ui.dashboard.tabs.liveTyreItems
import com.dhruvathaide.gridly.ui.design.CONTENT_MAX_WIDTH
import com.dhruvathaide.gridly.ui.design.CardShape
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.ErrorPanel
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.design.SCREEN_PADDING
import com.dhruvathaide.gridly.ui.design.SegmentedTabs
import com.dhruvathaide.gridly.ui.design.SkeletonList
import com.dhruvathaide.gridly.ui.design.SpoilerCover
import com.dhruvathaide.gridly.ui.design.StartLightsLoader
import com.dhruvathaide.gridly.ui.design.is24HourClock
import com.dhruvathaide.gridly.ui.design.rememberNow
import com.dhruvathaide.gridly.ui.design.slantShape
import com.dhruvathaide.gridly.ui.theme.F1Red
import com.dhruvathaide.gridly.ui.theme.SafetyYellow
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.contentColorOn
import java.time.Duration
import java.time.Instant
import java.util.Locale

private enum class LiveTab(val label: String) {
    TIMING("Timing"), TYRES("Tyres"), GAPS("Gaps"), CONTROL("Control"), RADIO("Radio")
}

/**
 * The Pit Wall while a session is on. [board] is null until the feed shows the session the timetable
 * expects, so an earlier session's figures never appear as this one's.
 */
@Composable
fun LivePitWall(
    viewModel: LiveViewModel,
    feed: LoadState<LiveBoard?>,
    board: LiveBoard?,
    expected: Session?,
    onHistory: () -> Unit,
    onReplay: (() -> Unit)?
) {
    var tabName: String by rememberSaveable { mutableStateOf(LiveTab.TIMING.name) }
    var compared: List<Int> by rememberSaveable { mutableStateOf(emptyList()) }
    val gaps: GapLog by viewModel.gaps.collectAsStateWithLifecycle()
    val playback: Playback? by viewModel.playback.collectAsStateWithLifecycle()
    val is24Hour: Boolean = is24HourClock()
    val settings: Settings = LocalSettings.current
    val clockZone: ClockZone = settings.clockZone

    // Gaps between cars over a distance only mean something in a race.
    val offered: List<LiveTab> = if (board?.isRace == true) LiveTab.entries else LiveTab.entries - LiveTab.GAPS
    val tab: LiveTab = offered.firstOrNull { it.name == tabName } ?: LiveTab.TIMING
    if (tab == LiveTab.RADIO) StopRadioWhenHidden(viewModel::stopRadio)

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            val isStale: Boolean = (feed as? LoadState.Ready)?.refreshError != null
            item(key = "header") { LiveHeader(board, isStale, expected, onHistory, onReplay) }
            connectionItems(feed, viewModel::retry)
            if (feed is LoadState.Ready) {
                if (board == null) {
                    item(key = "waiting") { Waiting(expected, is24Hour) }
                } else if (settings.hides(board.sessionKey)) {
                    item(key = "hidden") {
                        SpoilerCover(board.sessionKey, "Live timing is hidden.", Modifier.fillMaxWidth())
                    }
                } else {
                    item(key = "tabs") {
                        SegmentedTabs(offered.map { it.label }, offered.indexOf(tab), { tabName = offered[it].name }, Modifier)
                    }
                    when (tab) {
                        LiveTab.TIMING -> liveTimingItems(board, compared) { compared = it }
                        LiveTab.TYRES -> liveTyreItems(board)
                        LiveTab.GAPS -> liveGapItems(board, gaps)
                        LiveTab.CONTROL -> liveControlItems(board, clockZone.zone(board.trackOffset), is24Hour)
                        LiveTab.RADIO -> liveRadioItems(
                            board, playback, clockZone.zone(board.trackOffset), is24Hour, viewModel::toggleRadio
                        )
                    }
                }
            }
        }
    }
}

/** Connecting, failed and reconnecting states of the feed. */
private fun LazyListScope.connectionItems(feed: LoadState<LiveBoard?>, onRetry: () -> Unit) {
    when (feed) {
        LoadState.Loading -> {
            item(key = "connecting-lights") { StartLightsLoader("Connecting to live timing", Modifier.fillMaxWidth()) }
            item(key = "connecting-rows") { SkeletonList(5, 56.dp, Modifier.fillMaxWidth()) }
        }
        is LoadState.Failed -> item(key = "failed") { ErrorPanel(feed.message, onRetry, Modifier.fillMaxWidth()) }
        is LoadState.Ready -> {
            val problem: String = feed.refreshError ?: return
            item(key = "reconnecting") { Reconnecting(feed, problem) }
        }
    }
}

@Composable
private fun Reconnecting(feed: LoadState.Ready<LiveBoard?>, problem: String) {
    Row(
        modifier = Modifier.fillMaxWidth().clip(CardShape).background(SurfaceElevated).padding(12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Box(Modifier.size(8.dp).clip(CircleShape).background(SafetyYellow))
        Text(
            text = "Last update ${updatedLabel(feed.asOf, rememberNow())}. $problem",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

/** "Last update now" reads badly, so the first minute is spelled out. */
private fun updatedLabel(asOf: Instant, now: Instant): String =
    ageLabel(asOf, now).let { if (it == "now") "less than a minute ago" else it }

@Composable
private fun Waiting(expected: Session?, is24Hour: Boolean) {
    val clockZone: ClockZone = LocalSettings.current.clockZone
    val message: String = if (expected == null) {
        "Live timing hasn't named a session yet."
    } else {
        "Live timing hasn't switched to the ${expected.title} yet. It is scheduled for " +
            "${formatClock(expected.start, clockZone.zone(expected.trackOffset), is24Hour)} " +
            "${clockZone.label.lowercase()} on ${formatDay(expected.start, clockZone.zone(expected.trackOffset))}."
    }
    EmptyPanel("Waiting for the session", message, Modifier.fillMaxWidth())
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun LiveHeader(
    board: LiveBoard?,
    isStale: Boolean,
    expected: Session?,
    onHistory: () -> Unit,
    onReplay: (() -> Unit)?
) {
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
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            val status: LiveStatus = board?.status ?: LiveStatus.NOT_RUNNING
            // Without a connection the app can't say the session is still live.
            if (isStale) Chip("Reconnecting", SurfaceElevated, TextSecondary) else StatusBadge(status)
            board?.track?.let { track ->
                val color: Color by animateColorAsState(flagColor(track.kind), label = "track")
                Chip(track.label, color, contentColorOn(color))
            }
            board?.let { SessionProgress(it) }
        }
        Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            val title: String = board?.let { "${it.meetingName} · ${it.sessionName}" } ?: expected?.title.orEmpty()
            Text(title, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, modifier = Modifier.weight(1f))
            Spacer(Modifier.size(8.dp))
            if (onReplay != null) {
                TextButton(onClick = onReplay) { Text("LAST SESSION") }
            }
        }
    }
}

@Composable
private fun Chip(label: String, background: Color, color: Color) {
    Box(Modifier.clip(slantShape(6.dp)).background(background).padding(start = 10.dp, end = 16.dp, top = 4.dp, bottom = 4.dp)) {
        Text(label.uppercase(), style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Red with a pulsing light only while the feed says cars are running. */
@Composable
private fun StatusBadge(status: LiveStatus) {
    val background: Color = when (status) {
        LiveStatus.RUNNING -> F1Red
        LiveStatus.SUSPENDED -> SafetyYellow
        LiveStatus.NOT_RUNNING, LiveStatus.FINISHED -> SurfaceElevated
    }
    val color: Color = contentColorOn(background)
    Row(
        modifier = Modifier.clip(slantShape(6.dp)).background(background)
            .padding(start = 10.dp, end = 16.dp, top = 4.dp, bottom = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        if (status == LiveStatus.RUNNING) {
            val transition = rememberInfiniteTransition(label = "onAir")
            val glow: Float by transition.animateFloat(1f, 0.25f, infiniteRepeatable(tween(800), RepeatMode.Reverse), label = "glow")
            Box(Modifier.size(8.dp).alpha(glow).clip(CircleShape).background(color))
        }
        Text(status.label.uppercase(), style = MaterialTheme.typography.labelMedium, color = color)
    }
}

/** Laps in a race, time remaining otherwise. */
@Composable
private fun SessionProgress(board: LiveBoard) {
    val text: String = if (board.isRace && board.lap != null) {
        "Lap ${board.lap}" + (board.totalLaps?.let { " / $it" }.orEmpty())
    } else {
        val clock = board.clock ?: return
        "${formatRemaining(clock.remainingAt(rememberNow()))} left"
    }
    Text(
        text,
        style = MaterialTheme.typography.titleMedium,
        color = TextPrimary,
        modifier = Modifier.padding(vertical = 2.dp)
    )
}

private fun formatRemaining(remaining: Duration): String {
    val seconds: Long = remaining.seconds
    val hours: Long = seconds / 3600
    return if (hours > 0) {
        String.format(Locale.US, "%d:%02d:%02d", hours, seconds % 3600 / 60, seconds % 60)
    } else {
        String.format(Locale.US, "%d:%02d", seconds / 60, seconds % 60)
    }
}
