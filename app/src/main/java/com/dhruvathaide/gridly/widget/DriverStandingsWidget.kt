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
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.cornerRadius
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.background
import androidx.glance.layout.Alignment
import androidx.glance.layout.Row
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.fillMaxWidth
import androidx.glance.layout.padding
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.formatPoints
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.SurfaceHighlight
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary

class DriverStandingsWidgetReceiver : RefreshingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DriverStandingsWidget()
}

/** From this width the surname fits; below it the three-letter code is shown. */
private val SURNAME_WIDTH: Dp = 220.dp

class DriverStandingsWidget : SnapshotWidget() {

    @Composable
    override fun Body(snapshot: WidgetSnapshot, settings: Settings, accent: Color) {
        val context: Context = LocalContext.current
        val section: Section<DriversCard>? = snapshot.drivers
        WidgetFrame("Drivers", section?.asOfMs, accent, openApp(context)) {
            val rows: List<DriverLine> = section?.card?.rows.orEmpty()
            when {
                section == null -> WidgetMessage(emptyMessage(snapshot, WidgetKind.DRIVERS), openApp(context))
                rows.isEmpty() -> WidgetMessage("The championship starts at the first race.", openApp(context))
                else -> LazyColumn(GlanceModifier.fillMaxSize()) {
                    items(rows, itemId = { it.number.toLong() }) { Standing(it, it.number == settings.favouriteDriver) }
                }
            }
        }
    }

    @Composable
    private fun Standing(row: DriverLine, isFavourite: Boolean) {
        val context: Context = LocalContext.current
        val name: String = if (LocalSize.current.width >= SURNAME_WIDTH) row.name else row.code
        val highlight: Color = if (isFavourite) SurfaceHighlight else Color.Transparent
        Row(
            GlanceModifier.fillMaxWidth().background(ColorProvider(highlight)).cornerRadius(6.dp)
                .padding(vertical = 4.dp, horizontal = 2.dp).clickable(openApp(context)),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                "${row.position}",
                style = textStyle(TextSecondary, 12.sp, FontWeight.Bold),
                modifier = GlanceModifier.width(22.dp)
            )
            TeamMarker(teamColor(row.colour))
            Spacer(GlanceModifier.width(8.dp))
            Text(
                name,
                style = textStyle(TextPrimary, 13.sp, FontWeight.Bold),
                maxLines = 1,
                modifier = GlanceModifier.defaultWeight()
            )
            Text(formatPoints(row.points), style = textStyle(TextPrimary, 12.sp, FontWeight.Medium))
        }
    }
}
