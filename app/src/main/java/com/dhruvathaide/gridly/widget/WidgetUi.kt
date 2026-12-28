package com.dhruvathaide.gridly.widget

import android.content.Context
import android.content.Intent
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Box
import androidx.glance.layout.Column
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.height
import androidx.glance.layout.padding
import androidx.glance.layout.size
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.text.TextAlign
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.dhruvathaide.gridly.MainActivity
import com.dhruvathaide.gridly.R
import com.dhruvathaide.gridly.domain.formatClock
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

val WIDGET_PADDING: Dp = 12.dp

fun textStyle(color: Color, size: TextUnit, weight: FontWeight): TextStyle =
    TextStyle(color = ColorProvider(color), fontSize = size, fontWeight = weight)

fun openApp(context: Context): Action = actionStartActivity(Intent(context, MainActivity::class.java))

/** "14:05" for today, otherwise the day, so an old figure can't pass for a fresh one. */
private fun asOfLabel(context: Context, asOfMs: Long): String {
    val instant: Instant = Instant.ofEpochMilli(asOfMs)
    val zone: ZoneId = ZoneId.systemDefault()
    return if (instant.atZone(zone).toLocalDate() == LocalDate.now(zone)) {
        formatClock(instant, zone, DateFormat.is24HourFormat(context))
    } else {
        formatDay(instant, zone)
    }
}

/**
 * The frame every widget shares: an accent strip, the title, when the figures date from (tap to
 * refresh) and the body, which opens the app.
 */
@Composable
fun WidgetFrame(title: String, asOfMs: Long?, accent: Color, onOpen: Action, content: @Composable () -> Unit) {
    val context: Context = LocalContext.current
    Column(
        GlanceModifier
            .fillMaxSize()
            .background(ImageProvider(R.drawable.widget_background))
            .cornerRadius(20.dp)
            .padding(WIDGET_PADDING)
            .clickable(onOpen)
    ) {
        Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
            Box(GlanceModifier.width(3.dp).height(12.dp).background(ColorProvider(accent))) {}
            Spacer(GlanceModifier.width(6.dp))
            Text(
                text = title.uppercase(),
                style = textStyle(TextPrimary, 12.sp, FontWeight.Bold),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            Text(
                text = if (asOfMs == null) "Refresh" else "↻ ${asOfLabel(context, asOfMs)}",
                style = textStyle(TextTertiary, 11.sp, FontWeight.Medium),
                maxLines = 1,
                modifier = GlanceModifier.padding(start = 8.dp, top = 2.dp, bottom = 2.dp)
                    .clickable(actionRunCallback<RefreshWidgetsAction>())
            )
        }
        Spacer(GlanceModifier.height(6.dp))
        content()
    }
}

/** A single centred line or two, for loading, empty and error states. */
@Composable
fun WidgetMessage(message: String, onClick: Action) {
    Box(GlanceModifier.fillMaxSize().clickable(onClick), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = TextStyle(
                color = ColorProvider(TextSecondary),
                fontSize = 12.sp,
                textAlign = TextAlign.Center
            )
        )
    }
}

/** What to say while a widget has nothing to show yet. */
fun emptyMessage(snapshot: WidgetSnapshot, kind: WidgetKind): String =
    if (kind in snapshot.failed) "Couldn't load. Gridly will try again." else "Loading…"

@Composable
fun TeamMarker(colour: Color) {
    Box(GlanceModifier.size(width = 3.dp, height = 14.dp).background(ColorProvider(colour))) {}
}
