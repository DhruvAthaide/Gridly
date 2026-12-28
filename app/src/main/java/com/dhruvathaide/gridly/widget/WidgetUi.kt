package com.dhruvathaide.gridly.widget

import android.content.Context
import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.ImageProvider
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.action.Action
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.SizeMode
import androidx.glance.appwidget.action.actionRunCallback
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.provideContent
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
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.R
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.formatClock
import com.dhruvathaide.gridly.domain.formatDay
import com.dhruvathaide.gridly.ui.shell.Tab
import com.dhruvathaide.gridly.ui.shell.Table
import com.dhruvathaide.gridly.ui.shell.openTableIntent
import com.dhruvathaide.gridly.ui.shell.openTabIntent
import com.dhruvathaide.gridly.ui.theme.F1Red
import com.dhruvathaide.gridly.ui.theme.SurfaceHighlight
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import com.dhruvathaide.gridly.ui.theme.colorFromHex
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId

val WIDGET_PADDING: Dp = 12.dp

// Below this width at normal text size, the header has no room for both the title and a time.
private val FULL_HEADER_WIDTH: Dp = 200.dp

fun textStyle(color: Color, size: TextUnit, weight: FontWeight): TextStyle =
    TextStyle(color = ColorProvider(color), fontSize = size, fontWeight = weight)

fun centredStyle(color: Color, size: TextUnit, weight: FontWeight): TextStyle =
    TextStyle(color = ColorProvider(color), fontSize = size, fontWeight = weight, textAlign = TextAlign.Center)

fun openTab(context: Context, tab: Tab): Action = actionStartActivity(openTabIntent(context, tab))

fun openTable(context: Context, table: Table): Action = actionStartActivity(openTableIntent(context, table))

/** A layout threshold grown by the user's text size, since bigger text needs more room. */
fun scaledForText(size: Dp, context: Context): Dp = size * context.resources.configuration.fontScale

/**
 * The refresh control with the age of the figures: the time for today, otherwise the day, so an old
 * figure can't pass for a fresh one. A narrow header drops today's time to keep the title readable.
 */
private fun refreshLabel(context: Context, asOfMs: Long, isNarrow: Boolean): String {
    val instant: Instant = Instant.ofEpochMilli(asOfMs)
    val zone: ZoneId = ZoneId.systemDefault()
    return when {
        instant.atZone(zone).toLocalDate() != LocalDate.now(zone) -> "↻ ${formatDay(instant, zone)}"
        isNarrow -> "↻"
        else -> "↻ ${formatClock(instant, zone, DateFormat.is24HourFormat(context))}"
    }
}

/**
 * The frame every widget shares: an accent strip, the title, when the figures date from (tap to
 * refresh) and the body, which opens the app.
 */
@Composable
fun WidgetFrame(title: String, asOfMs: Long?, accent: Color, onOpen: Action, content: @Composable () -> Unit) {
    val context: Context = LocalContext.current
    val isNarrow: Boolean = LocalSize.current.width < scaledForText(FULL_HEADER_WIDTH, context)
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
                text = if (asOfMs == null) "↻" else refreshLabel(context, asOfMs, isNarrow),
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

/** Stands where results would while the user is spoiler-free. A tap shows the session's. */
@Composable
fun SpoilerMessage(sessionKey: Int) {
    WidgetMessage("Spoiler-free\nTap to show", revealAction(sessionKey))
}

/** A single centred line or two, for loading, empty and error states. */
@Composable
fun WidgetMessage(message: String, onClick: Action) {
    Box(GlanceModifier.fillMaxSize().clickable(onClick), contentAlignment = Alignment.Center) {
        Text(
            text = message,
            style = centredStyle(TextSecondary, 12.sp, FontWeight.Normal)
        )
    }
}

/** What to say while a widget has nothing to show yet. */
fun emptyMessage(snapshot: WidgetSnapshot, kind: WidgetKind): String =
    if (kind in snapshot.failed) "Couldn't load. Gridly will try again." else "Loading…"

/** A line of a running order or table: position, team colour, driver and a figure. */
@Composable
fun ListRow(position: String, colour: Color, name: String, trailing: String, isFavourite: Boolean, onClick: Action) {
    val highlight: Color = if (isFavourite) SurfaceHighlight else Color.Transparent
    Row(
        GlanceModifier.fillMaxWidth().background(ColorProvider(highlight)).cornerRadius(6.dp)
            .padding(vertical = 4.dp, horizontal = 2.dp).clickable(onClick),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(position, style = textStyle(TextSecondary, 12.sp, FontWeight.Bold), modifier = GlanceModifier.width(22.dp))
        Box(GlanceModifier.size(width = 3.dp, height = 14.dp).background(ColorProvider(colour))) {}
        Spacer(GlanceModifier.width(8.dp))
        Text(name, style = textStyle(TextPrimary, 13.sp, FontWeight.Bold), maxLines = 1)
        // The figure takes what's left, so a long race time is cut before the driver is.
        Text(
            text = trailing,
            style = TextStyle(
                color = ColorProvider(TextPrimary),
                fontSize = 12.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.End
            ),
            maxLines = 1,
            modifier = GlanceModifier.defaultWeight().padding(start = 4.dp)
        )
    }
}

/** A widget that draws the saved snapshot and redraws whenever it or the settings change. */
abstract class SnapshotWidget : GlanceAppWidget() {
    final override val sizeMode: SizeMode = SizeMode.Exact

    final override suspend fun provideGlance(context: Context, id: GlanceId) {
        val graph: AppGraph = context.appGraph
        provideContent {
            val snapshot: WidgetSnapshot by graph.widgets.snapshot.collectAsState()
            val settings: Settings by graph.settings.settings.collectAsState()
            Body(snapshot, settings, colorFromHex(settings.accentHex, F1Red))
        }
    }

    @Composable
    protected abstract fun Body(snapshot: WidgetSnapshot, settings: Settings, accent: Color)
}

/** Why a championship table is empty: the season hasn't started, or the figures aren't out. */
fun noTableMessage(afterRace: String): String =
    if (afterRace.isEmpty()) "The championship starts at the first race."
    else "No standings published for the $afterRace yet."
