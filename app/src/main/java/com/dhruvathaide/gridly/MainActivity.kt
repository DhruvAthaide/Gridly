package com.dhruvathaide.gridly

import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.appcompat.app.AppCompatActivity
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.dhruvathaide.gridly.ui.design.LocalReveal
import com.dhruvathaide.gridly.ui.design.LocalSettings
import com.dhruvathaide.gridly.ui.intro.StartIntro
import com.dhruvathaide.gridly.ui.intro.animationsEnabled
import com.dhruvathaide.gridly.ui.shell.GridlyShell
import com.dhruvathaide.gridly.ui.shell.OpenRequest
import com.dhruvathaide.gridly.ui.shell.openRequest
import com.dhruvathaide.gridly.ui.theme.F1Red
import com.dhruvathaide.gridly.ui.theme.GridlyTheme
import com.dhruvathaide.gridly.ui.theme.colorFromHex
import com.dhruvathaide.gridly.widget.refreshPlacedWidgets
import kotlinx.coroutines.launch

class MainActivity : AppCompatActivity() {

    /** What a widget asked to open, until the screen has gone there. */
    private var pending: OpenRequest? by mutableStateOf(null)

    private var isIntroShowing: Boolean by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT)
        )
        super.onCreate(savedInstanceState)
        if (savedInstanceState == null) {
            refreshPlacedWidgets(this)
            lifecycleScope.launch { appGraph.reminders.schedule() }
            pending = requestFrom(intent)
            // A widget or a notification asks for a screen, so nothing should stand in front of it.
            isIntroShowing = pending == null && animationsEnabled(this)
        }

        setContent {
            val settings by appGraph.settings.settings.collectAsStateWithLifecycle()
            GridlyTheme(accent = colorFromHex(settings.accentHex, F1Red)) {
                CompositionLocalProvider(
                    LocalSettings provides settings,
                    LocalReveal provides appGraph.settings::reveal
                ) {
                    Box {
                        // Composed underneath, so data is loading while the intro plays.
                        GridlyShell(online = appGraph.online, request = pending, onRequestHandled = { pending = null })
                        AnimatedVisibility(isIntroShowing, enter = EnterTransition.None, exit = fadeOut()) {
                            StartIntro { isIntroShowing = false }
                        }
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        isIntroShowing = false
        pending = requestFrom(intent)
    }

    private fun requestFrom(intent: Intent): OpenRequest? =
        openRequest(intent, appGraph.widgets.snapshot.value.news?.card?.headline?.link)
}
