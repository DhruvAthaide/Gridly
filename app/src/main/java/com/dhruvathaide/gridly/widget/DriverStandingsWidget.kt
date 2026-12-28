package com.dhruvathaide.gridly.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.LocalSize
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
import androidx.glance.layout.fillMaxSize
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.formatPoints
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.shell.Table

class DriverStandingsWidgetReceiver : RefreshingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = DriverStandingsWidget()
}

/** From this width at normal text size the surname fits. Below it the three-letter code is shown. */
private val SURNAME_WIDTH: Dp = 220.dp

class DriverStandingsWidget : SnapshotWidget() {

    @Composable
    override fun Body(snapshot: WidgetSnapshot, settings: Settings, accent: Color) {
        val context: Context = LocalContext.current
        val section: Section<DriversCard>? = snapshot.drivers
        WidgetFrame("Drivers", section?.asOfMs, accent, openTable(context, Table.DRIVERS)) {
            val rows: List<DriverLine> = section?.card?.rows.orEmpty()
            val hidden: Int? = section?.card?.sessionKey?.takeIf(settings::hides)
            when {
                hidden != null -> SpoilerMessage(hidden)
                section == null -> WidgetMessage(emptyMessage(snapshot, WidgetKind.DRIVERS), openTable(context, Table.DRIVERS))
                rows.isEmpty() -> WidgetMessage(noTableMessage(section.card.afterRace), openTable(context, Table.DRIVERS))
                else -> LazyColumn(GlanceModifier.fillMaxSize()) {
                    items(rows, itemId = { it.number.toLong() }) { row ->
                        val isWide: Boolean = LocalSize.current.width >= scaledForText(SURNAME_WIDTH, context)
                        val name: String = if (isWide) row.name else row.code
                        ListRow(
                            position = "${row.position}",
                            colour = teamColor(row.colour),
                            name = name,
                            trailing = formatPoints(row.points),
                            isFavourite = row.number == settings.favouriteDriver,
                            onClick = openTable(context, Table.DRIVERS)
                        )
                    }
                }
            }
        }
    }
}
