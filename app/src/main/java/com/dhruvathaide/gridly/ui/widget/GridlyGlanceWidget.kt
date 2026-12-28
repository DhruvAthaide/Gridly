package com.dhruvathaide.gridly.ui.widget

import android.content.Context
import androidx.compose.runtime.Composable
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.glance.GlanceId
import androidx.glance.GlanceModifier
import androidx.glance.GlanceTheme
import androidx.glance.appwidget.GlanceAppWidget
import androidx.glance.appwidget.provideContent
import androidx.glance.background
import androidx.glance.layout.Alignment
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
import androidx.glance.text.TextStyle
import androidx.glance.unit.ColorProvider
import com.dhruvathaide.gridly.widget.RefreshingWidgetReceiver
import com.dhruvathaide.gridly.widget.data.WidgetDataManager
import com.dhruvathaide.gridly.data.remote.model.DriverStandingDto
import com.dhruvathaide.gridly.data.remote.model.DriverDto

class GridlyWidgetReceiver : RefreshingWidgetReceiver() {
    override val glanceAppWidget: GlanceAppWidget = GridlyGlanceWidget()
}

class GridlyGlanceWidget : GlanceAppWidget() {

    override suspend fun provideGlance(context: Context, id: GlanceId) {
        val standings = WidgetDataManager.getDriverStandings(context).sortedBy { it.position }.take(10)
        val drivers = WidgetDataManager.getDrivers(context)
        
        provideContent {
            GridlyGlanceTheme {
                WidgetContent(standings, drivers)
            }
        }
    }

    @Composable
    private fun WidgetContent(standings: List<DriverStandingDto>, drivers: List<DriverDto>) {
        Column(
            modifier = GlanceModifier
                .fillMaxSize()
                .background(ColorProvider(Color(0xFF121212))) // Dark Asphalt
                .padding(12.dp),
            verticalAlignment = Alignment.Top,
            horizontalAlignment = Alignment.Start
        ) {
            // Header
             Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = "DRIVER STANDINGS",
                    style = TextStyle(
                        color = ColorProvider(Color(0xFFE10600)), // F1 Red
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    ),
                    modifier = GlanceModifier.padding(bottom = 8.dp)
                )
             }
             
             if (standings.isEmpty()) {
                 Text(
                     text = "NO DATA AVAILABLE",
                     style = TextStyle(color = ColorProvider(Color.Gray))
                 )
             } else {
                 Column(modifier = GlanceModifier.fillMaxWidth()) {
                    standings.forEach { standing ->
                        val driver = drivers.find { it.driverNumber == standing.driverNumber }
                        DriverRow(standing, driver)
                    }
                }
             }
        }
    }
    
    @Composable
    private fun DriverRow(standing: DriverStandingDto, driver: DriverDto?) {
        val teamColor = try {
            if (driver?.teamColour != null) Color(android.graphics.Color.parseColor("#${driver.teamColour}")) 
            else Color.Gray
        } catch(e: Exception) { Color.Gray }
        
        Row(
            modifier = GlanceModifier
                .fillMaxWidth()
                .padding(vertical = 3.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Position
             Text(
                text = "${standing.position}",
                style = TextStyle(
                    color = ColorProvider(Color.Gray),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                ),
                modifier = GlanceModifier.width(20.dp)
            )
            
            // Team Strip
            Spacer(modifier = GlanceModifier.width(4.dp))
            Spacer(
                modifier = GlanceModifier
                    .width(4.dp)
                    .height(14.dp)
                    .background(ColorProvider(teamColor))
            )
            Spacer(modifier = GlanceModifier.width(8.dp))
            
            // Name
            Text(
                text = driver?.nameAcronym ?: "UNK",
                style = TextStyle(
                    color = ColorProvider(Color.White),
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                ),
                 modifier = GlanceModifier.defaultWeight()
            )
            
            // Points
            Text(
                text = "${standing.points.toInt()} PTS",
                style = TextStyle(
                    color = ColorProvider(Color.LightGray),
                    fontSize = 12.sp
                )
            )
        }
    }
}

@Composable
fun GridlyGlanceTheme(content: @Composable () -> Unit) {
    val colors = androidx.glance.material3.ColorProviders(
        light = androidx.compose.material3.lightColorScheme(
            primary = Color(0xFFE10600),
            background = Color.White,
            onSurface = Color.Black
        ),
        dark = androidx.compose.material3.darkColorScheme(
            primary = Color(0xFFE10600),
            background = Color(0xFF121212),
            onSurface = Color.White
        )
    )

    GlanceTheme(colors = colors) {
        content()
    }
}
