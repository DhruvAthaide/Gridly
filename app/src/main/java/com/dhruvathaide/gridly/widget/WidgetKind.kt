package com.dhruvathaide.gridly.widget

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.GlanceId
import androidx.glance.action.ActionParameters
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.GlanceAppWidgetReceiver
import androidx.glance.appwidget.action.ActionCallback
import androidx.work.ExistingWorkPolicy
import com.dhruvathaide.gridly.ui.widget.GridlyGlanceWidget
import com.dhruvathaide.gridly.ui.widget.GridlyWidgetReceiver
import com.dhruvathaide.gridly.widget.worker.WidgetUpdateWorker

/** Every home screen widget, with what the worker needs to find and redraw it. */
enum class WidgetKind(
    val receiver: Class<out GlanceAppWidgetReceiver>,
    val createWidget: () -> GlanceAppWidget
) {
    NEXT_RACE(RaceCountdownWidgetReceiver::class.java, ::RaceCountdownWidget),
    DRIVERS(GridlyWidgetReceiver::class.java, ::GridlyGlanceWidget),
    TEAMS(ConstructorBattleWidgetReceiver::class.java, ::ConstructorBattleWidget),
    PIT_WALL(LivePitWallWidgetReceiver::class.java, ::LivePitWallWidget),
    NEWS(LatestIntelWidgetReceiver::class.java, ::LatestIntelWidget)
}

/** True while at least one of this widget is on a home screen. */
fun WidgetKind.isPlaced(context: Context): Boolean =
    AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, receiver)).isNotEmpty()

/** Brings placed widgets up to date. Android doesn't ask for this after the app's data is cleared. */
fun refreshPlacedWidgets(context: Context) {
    if (WidgetKind.entries.none { it.isPlaced(context) }) return
    WidgetUpdateWorker.schedule(context)
    WidgetUpdateWorker.refreshNow(context, ExistingWorkPolicy.KEEP)
}

/** Android calls this when a widget is added and every 30 minutes after that. */
abstract class RefreshingWidgetReceiver : GlanceAppWidgetReceiver() {
    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        super.onUpdate(context, appWidgetManager, appWidgetIds)
        WidgetUpdateWorker.schedule(context)
        WidgetUpdateWorker.refreshNow(context, ExistingWorkPolicy.KEEP)
    }
}

/** The "as of" label on every widget is a refresh button. */
class RefreshWidgetsAction : ActionCallback {
    override suspend fun onAction(context: Context, glanceId: GlanceId, parameters: ActionParameters) {
        WidgetUpdateWorker.refreshNow(context, ExistingWorkPolicy.REPLACE)
    }
}
