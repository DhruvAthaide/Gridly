package com.dhruvathaide.gridly.ui.shell

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.saveable.rememberSaveableStateHolder
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dhruvathaide.gridly.ui.circuit.CircuitScreen
import com.dhruvathaide.gridly.ui.dashboard.PitWallScreen
import com.dhruvathaide.gridly.ui.home.HomeScreen
import com.dhruvathaide.gridly.ui.news.NewsDetailScreen
import com.dhruvathaide.gridly.ui.settings.SettingsScreen
import com.dhruvathaide.gridly.ui.standings.StandingsScreen
import com.dhruvathaide.gridly.ui.theme.DarkAsphalt
import com.dhruvathaide.gridly.ui.theme.SafetyYellow
import com.dhruvathaide.gridly.ui.theme.SurfaceElevated
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import kotlinx.coroutines.flow.Flow

/** The window width from which a side rail replaces the bottom bar. */
private val RAIL_BREAKPOINT = 600.dp

/** The app's single screen host: tabs, the detail screen above them, and connection status. */
@Composable
fun GridlyShell(online: Flow<Boolean>, request: OpenRequest?, onRequestHandled: () -> Unit) {
    var tab: Tab by rememberSaveable { mutableStateOf(Tab.HOME) }
    var articleUrl: String? by rememberSaveable { mutableStateOf(null) }
    var requestedTable: Table? by rememberSaveable { mutableStateOf(null) }
    val isOnline: Boolean by online.collectAsStateWithLifecycle(initialValue = true)
    val tabStates = rememberSaveableStateHolder()

    LaunchedEffect(request) {
        if (request != null) {
            tab = request.tab
            articleUrl = request.articleUrl
            requestedTable = request.table
            onRequestHandled()
        }
    }

    BackHandler(enabled = articleUrl == null && tab != Tab.HOME) { tab = Tab.HOME }
    BackHandler(enabled = articleUrl != null) { articleUrl = null }

    Box(Modifier.fillMaxSize().background(DarkAsphalt)) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val isWide: Boolean = maxWidth >= RAIL_BREAKPOINT
            val contentSides: WindowInsetsSides =
                if (isWide) WindowInsetsSides.Top + WindowInsetsSides.Bottom + WindowInsetsSides.End
                else WindowInsetsSides.Top + WindowInsetsSides.Horizontal
            Row(Modifier.fillMaxSize()) {
                if (isWide) GridlyRail(tab) { tab = it }
                Column(Modifier.weight(1f)) {
                    Column(Modifier.weight(1f).windowInsetsPadding(WindowInsets.safeDrawing.only(contentSides))) {
                        OfflineBanner(!isOnline)
                        AnimatedContent(
                            targetState = tab,
                            modifier = Modifier.weight(1f).fillMaxWidth(),
                            transitionSpec = {
                                val direction: Int = if (targetState.ordinal > initialState.ordinal) 1 else -1
                                (fadeIn(tween(220, delayMillis = 60)) + slideInHorizontally(tween(280)) { direction * it / 12 }) togetherWith
                                    fadeOut(tween(90))
                            },
                            label = "tab",
                            // Keyed by name: an enum's hash differs in a new process, which would drop the saved state.
                            contentKey = { it.name }
                        ) { current ->
                            tabStates.SaveableStateProvider(current.name) {
                                TabContent(current, requestedTable, { requestedTable = null }, { tab = Tab.PIT_WALL }) {
                                    articleUrl = it
                                }
                            }
                        }
                    }
                    if (!isWide) GridlyBottomBar(tab) { tab = it }
                }
            }
        }
        AnimatedContent(
            targetState = articleUrl,
            transitionSpec = {
                (slideInHorizontally(tween(300)) { it } + fadeIn(tween(300))) togetherWith
                    (slideOutHorizontally(tween(260)) { it } + fadeOut(tween(260)))
            },
            label = "article"
        ) { url ->
            if (url != null) {
                Surface(Modifier.fillMaxSize(), color = DarkAsphalt) {
                    Box(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
                        NewsDetailScreen(url = url, online = isOnline, onBack = { articleUrl = null })
                    }
                }
            }
        }
    }
}

@Composable
private fun TabContent(
    tab: Tab,
    requestedTable: Table?,
    onTableShown: () -> Unit,
    onOpenPitWall: () -> Unit,
    onOpenArticle: (String) -> Unit
) {
    when (tab) {
        Tab.HOME -> HomeScreen(onNewsClick = onOpenArticle, onOpenLive = onOpenPitWall)
        Tab.PIT_WALL -> PitWallScreen()
        Tab.STANDINGS -> StandingsScreen(requestedTable, onTableShown)
        Tab.CIRCUIT -> CircuitScreen()
        Tab.SETTINGS -> SettingsScreen()
    }
}

@Composable
private fun OfflineBanner(visible: Boolean) {
    AnimatedVisibility(visible = visible, enter = expandVertically() + fadeIn(), exit = shrinkVertically() + fadeOut()) {
        Row(
            modifier = Modifier.fillMaxWidth().background(SurfaceElevated).padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Box(Modifier.size(8.dp).clip(CircleShape).background(SafetyYellow))
            Text("No connection. Showing what is saved on this phone.", style = MaterialTheme.typography.bodySmall, color = TextPrimary)
        }
    }
}
