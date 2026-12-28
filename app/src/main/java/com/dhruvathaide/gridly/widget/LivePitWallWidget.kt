package com.dhruvathaide.gridly.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.layout.fillMaxSize
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.shell.Tab
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary

class LivePitWallWidgetReceiver : RefreshingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LivePitWallWidget()
}

// Two missed refreshes.
private const val LIVE_SHELF_LIFE_MS = 30L * 60L * 1_000L

// Below this width at normal text size a whole race time doesn't fit beside the driver.
private val FULL_TIME_WIDTH: Dp = 180.dp

// Only a race time with hours is this long. Lap times and gaps are shorter.
private const val RACE_TIME_LENGTH = 11

private fun shortRaceTime(detail: String): String =
    if (detail.length >= RACE_TIME_LENGTH) detail.substringBefore('.') else detail

class LivePitWallWidget : SnapshotWidget() {

    @Composable
    override fun Body(snapshot: WidgetSnapshot, settings: Settings, accent: Color) {
        val context: Context = LocalContext.current
        val section: Section<PitWallCard>? = snapshot.pitWall
        WidgetFrame("Pit wall", section?.asOfMs, accent, openTab(context, Tab.PIT_WALL)) {
            val card: PitWallCard? = section?.card
            val hidden: Int? = card?.sessionKey?.takeIf(settings::hides)
            when {
                hidden != null -> SpoilerMessage(hidden)
                card == null -> WidgetMessage(emptyMessage(snapshot, WidgetKind.PIT_WALL), openTab(context, Tab.PIT_WALL))
                card.title.isEmpty() -> WidgetMessage(card.status, openTab(context, Tab.PIT_WALL))
                else -> Order(card, section.asOfMs, settings.favouriteDriver, accent)
            }
        }
    }

    @Composable
    private fun Order(card: PitWallCard, asOfMs: Long, favourite: Int?, accent: Color) {
        val context: Context = LocalContext.current
        // A running order that stopped updating must not keep calling itself live.
        val isOutOfDate: Boolean = card.isLive && System.currentTimeMillis() - asOfMs > LIVE_SHELF_LIFE_MS
        val isNarrow: Boolean = LocalSize.current.width < scaledForText(FULL_TIME_WIDTH, context)
        LazyColumn(GlanceModifier.fillMaxSize()) {
            item {
                Text(card.title, style = textStyle(TextPrimary, 13.sp, FontWeight.Bold), maxLines = 1)
            }
            item {
                val statusColour: Color = if (card.isLive && !isOutOfDate) accent else TextSecondary
                Text(if (isOutOfDate) "Out of date, tap ↻" else card.status, style = textStyle(statusColour, 11.sp, FontWeight.Bold), maxLines = 1)
            }
            items(card.rows, itemId = { it.number.toLong() }) { row ->
                ListRow(
                    position = row.position?.toString() ?: "-",
                    colour = teamColor(row.colour),
                    name = row.code,
                    trailing = if (isNarrow) shortRaceTime(row.detail) else row.detail,
                    isFavourite = row.number == favourite,
                    onClick = openTab(context, Tab.PIT_WALL)
                )
            }
        }
    }
}
