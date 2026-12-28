package com.dhruvathaide.gridly.widget

import android.content.Context
import android.os.SystemClock
import android.text.format.DateFormat
import android.widget.RemoteViews
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.AndroidRemoteViews
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import com.dhruvathaide.gridly.R
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.ClockZone
import com.dhruvathaide.gridly.domain.formatClock
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.ui.shell.Tab
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.ZoneOffset

class RaceCountdownWidgetReceiver : RefreshingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RaceCountdownWidget()
}

/** Below this height at normal text size there's no room for the session that runs before the race. */
private val ROOM_FOR_NEXT_SESSION = 170.dp

/** Within this the countdown ticks by the second. */
private val TICKING_WINDOW: Duration = Duration.ofHours(24)

class RaceCountdownWidget : SnapshotWidget() {

    @Composable
    override fun Body(snapshot: WidgetSnapshot, settings: Settings, accent: Color) {
        val context: Context = LocalContext.current
        val section: Section<NextRaceCard>? = snapshot.nextRace
        WidgetFrame("Next race", section?.asOfMs, accent, openTab(context, Tab.HOME)) {
            val grandPrix: RaceSlot? = section?.card?.grandPrix
            when {
                section == null -> WidgetMessage(emptyMessage(snapshot, WidgetKind.NEXT_RACE), openTab(context, Tab.HOME))
                grandPrix == null -> WidgetMessage("The next calendar isn't out yet.", openTab(context, Tab.HOME))
                else -> Race(grandPrix, section.card.nextSession, settings.clockZone, accent)
            }
        }
    }

    @Composable
    private fun Race(grandPrix: RaceSlot, nextSession: RaceSlot?, clockZone: ClockZone, accent: Color) {
        val context: Context = LocalContext.current
        val remaining: Duration = Duration.between(Instant.now(), Instant.ofEpochMilli(grandPrix.startMs))
        Column(
            GlanceModifier.fillMaxSize(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(grandPrix.title, style = centredStyle(TextPrimary, 15.sp, FontWeight.Bold), maxLines = 2)
            Text(startLabel(context, grandPrix, clockZone), style = textStyle(TextSecondary, 12.sp, FontWeight.Normal))
            Spacer(GlanceModifier.height(4.dp))
            when {
                Instant.now().toEpochMilli() > grandPrix.endMs ->
                    Text("Finished", style = textStyle(TextSecondary, 20.sp, FontWeight.Bold))
                remaining.isNegative -> Text("Underway", style = textStyle(accent, 24.sp, FontWeight.Bold))
                remaining < TICKING_WINDOW -> TickingClock(context, remaining, accent)
                else -> Text(
                    "${remaining.toDays()}d ${remaining.toHours() % 24}h",
                    style = textStyle(accent, 26.sp, FontWeight.Bold)
                )
            }
            if (nextSession != null && LocalSize.current.height >= scaledForText(ROOM_FOR_NEXT_SESSION, context)) {
                Spacer(GlanceModifier.height(6.dp))
                // A line each, so a long session name can't push the time out.
                Text("First: ${nextSession.title}", style = centredStyle(TextSecondary, 11.sp, FontWeight.Normal), maxLines = 1)
                Text(
                    startLabel(context, nextSession, clockZone),
                    style = centredStyle(TextSecondary, 11.sp, FontWeight.Normal),
                    maxLines = 1
                )
            }
        }
    }

    /** Android's own countdown view, so it ticks without the widget being redrawn. */
    @Composable
    private fun TickingClock(context: Context, remaining: Duration, accent: Color) {
        val views = RemoteViews(context.packageName, R.layout.widget_countdown)
        views.setChronometerCountDown(R.id.widget_countdown, true)
        views.setChronometer(R.id.widget_countdown, SystemClock.elapsedRealtime() + remaining.toMillis(), null, true)
        views.setTextColor(R.id.widget_countdown, accent.toArgb())
        AndroidRemoteViews(views)
    }

    private fun startLabel(context: Context, slot: RaceSlot, clockZone: ClockZone): String {
        val start: Instant = Instant.ofEpochMilli(slot.startMs)
        val zone: ZoneId = clockZone.zone(ZoneOffset.ofTotalSeconds(slot.trackOffsetSeconds))
        val label: String = "${formatDay(start, zone)} · ${formatClock(start, zone, DateFormat.is24HourFormat(context))}"
        return when (clockZone) {
            ClockZone.YOURS -> label
            ClockZone.TRACK -> "$label track"
        }
    }
}
