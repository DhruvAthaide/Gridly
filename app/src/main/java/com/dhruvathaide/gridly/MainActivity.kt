package com.dhruvathaide.gridly

import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.runtime.getValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhruvathaide.gridly.ui.shell.GridlyShell
import com.dhruvathaide.gridly.ui.theme.F1Red
import com.dhruvathaide.gridly.ui.theme.GridlyTheme
import com.dhruvathaide.gridly.ui.theme.colorFromHex
import com.dhruvathaide.gridly.widget.refreshPlacedWidgets

class MainActivity : AppCompatActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) refreshPlacedWidgets(this)

        setContent {
            val settings by appGraph.settings.settings.collectAsStateWithLifecycle()
            GridlyTheme(accent = colorFromHex(settings.accentHex, F1Red)) {
                GridlyShell(online = appGraph.online)
            }
        }
    }
}
