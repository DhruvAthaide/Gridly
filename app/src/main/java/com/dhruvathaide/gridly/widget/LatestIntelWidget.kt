package com.dhruvathaide.gridly.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceModifier
import androidx.glance.LocalContext
import androidx.glance.action.clickable
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.action.actionStartActivity
import androidx.glance.layout.Alignment
import androidx.glance.layout.Column
import androidx.glance.layout.Spacer
import androidx.glance.layout.fillMaxSize
import androidx.glance.layout.height
import androidx.glance.text.FontWeight
import androidx.glance.text.Text
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.ageLabel
import com.dhruvathaide.gridly.ui.shell.Tab
import com.dhruvathaide.gridly.ui.shell.openHeadlineIntent
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import java.time.Instant

class LatestIntelWidgetReceiver : RefreshingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = LatestIntelWidget()
}

class LatestIntelWidget : SnapshotWidget() {

    @Composable
    override fun Body(snapshot: WidgetSnapshot, settings: Settings, accent: Color) {
        val context: Context = LocalContext.current
        val section: Section<NewsCard>? = snapshot.news
        WidgetFrame("Latest news", section?.asOfMs, accent, openTab(context, Tab.HOME)) {
            val headline: Headline? = section?.card?.headline
            val hidden: Int? = section?.card?.sessionKey?.takeIf(settings::hides)
            when {
                hidden != null && headline != null -> SpoilerMessage(hidden)
                section == null -> WidgetMessage(emptyMessage(snapshot, WidgetKind.NEWS), openTab(context, Tab.HOME))
                section.card.isEverySourceOff -> WidgetMessage("Every news source is switched off.", openTab(context, Tab.HOME))
                headline == null -> WidgetMessage("No headlines right now.", openTab(context, Tab.HOME))
                else -> Story(headline)
            }
        }
    }

    @Composable
    private fun Story(headline: Headline) {
        val context: Context = LocalContext.current
        val age: String? = headline.publishedAtMs?.let { ageLabel(Instant.ofEpochMilli(it), Instant.now()) }
        Column(
            GlanceModifier.fillMaxSize().clickable(actionStartActivity(openHeadlineIntent(context))),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(headline.title, style = textStyle(TextPrimary, 14.sp, FontWeight.Bold), maxLines = 3)
            Spacer(GlanceModifier.height(4.dp))
            Text(
                listOfNotNull(headline.source, age).joinToString(" · "),
                style = textStyle(TextSecondary, 11.sp, FontWeight.Normal),
                maxLines = 1
            )
        }
    }
}
