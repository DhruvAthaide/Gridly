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
import androidx.glance.appwidget.lazy.LazyColumn
import androidx.glance.appwidget.lazy.items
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
import androidx.glance.layout.width
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import androidx.glance.unit.ColorProvider
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.formatPoints
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.shell.Table
import com.dhruvathaide.gridly.ui.theme.SurfaceHighlight
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary

class ConstructorBattleWidgetReceiver : RefreshingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = ConstructorBattleWidget()
}

private val POSITION_WIDTH: Dp = 22.dp

class ConstructorBattleWidget : SnapshotWidget() {

    @Composable
    override fun Body(snapshot: WidgetSnapshot, settings: Settings, accent: Color) {
        val context: Context = LocalContext.current
        val section: Section<TeamsCard>? = snapshot.teams
        WidgetFrame("Teams", section?.asOfMs, accent, openTable(context, Table.TEAMS)) {
            val rows: List<TeamLine> = section?.card?.rows.orEmpty()
            val hidden: Int? = section?.card?.sessionKey?.takeIf(settings::hides)
            when {
                hidden != null -> SpoilerMessage(hidden)
                section == null -> WidgetMessage(emptyMessage(snapshot, WidgetKind.TEAMS), openTable(context, Table.TEAMS))
                rows.isEmpty() -> WidgetMessage(noTableMessage(section.card.afterRace), openTable(context, Table.TEAMS))
                else -> Table(rows)
            }
        }
    }

    @Composable
    private fun Table(rows: List<TeamLine>) {
        val context: Context = LocalContext.current
        val barSpace: Dp = LocalSize.current.width - WIDGET_PADDING * 2 - POSITION_WIDTH
        val leader: Double = rows.first().points
        LazyColumn(GlanceModifier.fillMaxSize()) {
            items(rows, itemId = { it.position.toLong() }) { row ->
                Column(GlanceModifier.fillMaxWidth().padding(vertical = 3.dp).clickable(openTable(context, Table.TEAMS))) {
                    Row(GlanceModifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            "${row.position}",
                            style = textStyle(TextSecondary, 12.sp, FontWeight.Bold),
                            modifier = GlanceModifier.width(POSITION_WIDTH)
                        )
                        Text(
                            row.name,
                            style = textStyle(TextPrimary, 13.sp, FontWeight.Bold),
                            maxLines = 1,
                            modifier = GlanceModifier.defaultWeight()
                        )
                        Text(
                            formatPoints(row.points),
                            style = textStyle(TextPrimary, 12.sp, FontWeight.Medium),
                            modifier = GlanceModifier.padding(start = 6.dp)
                        )
                    }
                    PointsBar(if (leader > 0) (row.points / leader).toFloat() else 0f, barSpace, teamColor(row.colour))
                }
            }
        }
    }

    /** Drawn from two boxes: progress bars can't be tinted before Android 12. */
    @Composable
    private fun PointsBar(share: Float, space: Dp, colour: Color) {
        Row(GlanceModifier.fillMaxWidth().padding(start = POSITION_WIDTH, top = 3.dp)) {
            Box(GlanceModifier.width(space * share).height(3.dp).background(ColorProvider(colour))) {}
            Box(GlanceModifier.width(space * (1f - share)).height(3.dp).background(ColorProvider(SurfaceHighlight))) {}
            Spacer(GlanceModifier.defaultWeight())
        }
    }
}
