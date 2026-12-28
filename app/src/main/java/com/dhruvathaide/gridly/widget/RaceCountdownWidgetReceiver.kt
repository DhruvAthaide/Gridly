package com.dhruvathaide.gridly.widget

import androidx.glance.appwidget.GlanceAppWidget

class RaceCountdownWidgetReceiver : RefreshingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = RaceCountdownWidget()
}
