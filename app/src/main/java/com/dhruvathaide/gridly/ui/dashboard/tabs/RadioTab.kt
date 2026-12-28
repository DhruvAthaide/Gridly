package com.dhruvathaide.gridly.ui.dashboard.tabs

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhruvathaide.gridly.R
import com.dhruvathaide.gridly.data.audio.Playback
import com.dhruvathaide.gridly.data.audio.PlaybackStatus
import com.dhruvathaide.gridly.domain.ClockZone
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.formatClock
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.dashboard.PitWallViewModel
import com.dhruvathaide.gridly.ui.dashboard.RadioMessage
import com.dhruvathaide.gridly.ui.dashboard.sessionItems
import com.dhruvathaide.gridly.ui.design.DriverAvatar
import com.dhruvathaide.gridly.ui.design.EmptyPanel
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.design.TeamStripe
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.is24HourClock
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.SafetyYellow
import com.dhruvathaide.gridly.ui.theme.SurfaceHighlight
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import java.time.ZoneId

@Composable
fun radioContent(viewModel: PitWallViewModel): LazyListScope.() -> Unit {
    val state: LoadState<ForSession<List<RadioMessage>>?> by viewModel.radio.collectAsStateWithLifecycle()
    val playback: Playback? by viewModel.playback.collectAsStateWithLifecycle()
    val is24Hour: Boolean = is24HourClock()
    val clockZone: ClockZone = LocalSettings.current.clockZone

    StopRadioWhenHidden(viewModel::stopRadio)

    return {
        sessionItems(state, viewModel::retry) { session, messages ->
            if (messages.isEmpty()) {
                item(key = "no-radio") { EmptyPanel("Radio silence", "No team radio was published for this session.", Modifier.fillMaxWidth()) }
            }
            items(messages, key = { it.url }) { message ->
                RadioRow(
                    message = message,
                    status = playback?.takeIf { it.url == message.url }?.status,
                    zone = clockZone.zone(session.trackOffset),
                    is24Hour = is24Hour,
                    onToggle = { viewModel.toggleRadio(message.url) }
                )
            }
        }
    }
}

/** A clip must not keep playing once its tab or the app is out of sight. */
@Composable
fun StopRadioWhenHidden(onStop: () -> Unit) {
    DisposableEffect(Unit) { onDispose { onStop() } }
    LifecycleEventEffect(Lifecycle.Event.ON_STOP) { onStop() }
}

@Composable
fun RadioRow(
    message: RadioMessage,
    status: PlaybackStatus?,
    zone: ZoneId,
    is24Hour: Boolean,
    onToggle: () -> Unit
) {
    val action: String = when (status) {
        null, PlaybackStatus.FAILED -> "Play"
        PlaybackStatus.LOADING -> "Cancel"
        PlaybackStatus.PLAYING -> "Stop"
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(IntrinsicSize.Min)
            .cardSurface()
            .clickable(onClickLabel = action, role = Role.Button, onClick = onToggle)
            .padding(start = 8.dp, end = 12.dp, top = 10.dp, bottom = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        TeamStripe(teamColor(message.driver.teamColour))
        Box(Modifier.size(44.dp).clip(CircleShape).background(SurfaceHighlight), contentAlignment = Alignment.Center) {
            when (status) {
                PlaybackStatus.LOADING -> CircularProgressIndicator(Modifier.size(22.dp), strokeWidth = 2.dp)
                PlaybackStatus.PLAYING -> Icon(painterResource(R.drawable.ic_stop), action, tint = MaterialTheme.colorScheme.primary)
                null, PlaybackStatus.FAILED -> Icon(painterResource(R.drawable.ic_play), action, tint = TextPrimary)
            }
        }
        Column(Modifier.weight(1f)) {
            Text(
                text = message.driver.fullName,
                style = MaterialTheme.typography.titleSmall,
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    message.lap?.let { "Lap $it" },
                    formatClock(message.time, zone, is24Hour)
                ).joinToString(" · "),
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
            if (status == PlaybackStatus.FAILED) {
                Text("Couldn't play. Tap to try again.", style = MaterialTheme.typography.labelSmall, color = SafetyYellow)
            }
        }
        DriverAvatar(message.driver, 36.dp, Modifier)
    }
}
