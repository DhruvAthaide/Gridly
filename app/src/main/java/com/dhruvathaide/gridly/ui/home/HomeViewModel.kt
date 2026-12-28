package com.dhruvathaide.gridly.ui.home

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.data.news.NEWS_SOURCES
import com.dhruvathaide.gridly.data.news.NewsDigest
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.ui.common.Calendar
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.common.KEEP_ALIVE_MS
import com.dhruvathaide.gridly.ui.common.calendarSelection
import com.dhruvathaide.gridly.ui.common.forSession
import com.dhruvathaide.gridly.ui.common.reloading
import com.dhruvathaide.gridly.ui.common.result
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Duration

private val NEWS_MAX_AGE: Duration = Duration.ofMinutes(10)

@OptIn(ExperimentalCoroutinesApi::class)
class HomeViewModel(application: Application) : AndroidViewModel(application) {
    private val graph: AppGraph = application.appGraph
    private val retries = MutableStateFlow(0)
    private val whileVisible: SharingStarted = SharingStarted.WhileSubscribed(KEEP_ALIVE_MS)

    val settings: StateFlow<Settings> = graph.settings.settings

    private val calendar: Flow<LoadState<Calendar>> =
        reloading(retries, graph.online) { graph.repository.calendarSelection() }
            .shareIn(viewModelScope, whileVisible, replay = 1)

    val schedule: StateFlow<LoadState<Calendar>> = calendar.stateIn(viewModelScope, whileVisible, LoadState.Loading)

    /** The latest Grand Prix or Sprint with its classification. */
    val lastRace: StateFlow<LoadState<ForSession<List<ResultRow>>?>> = calendar
        .forSession(retries, graph.online, { it.selection.lastCompletedRace }) { session, _ -> graph.repository.result(session) }
        .stateIn(viewModelScope, whileVisible, LoadState.Loading)

    val news: StateFlow<LoadState<NewsDigest>> = reloading(retries, graph.online) {
        settings.map { it.mutedFeeds }.distinctUntilChanged().flatMapLatest { muted ->
            graph.news.news(NEWS_SOURCES.filter { it.name !in muted }, NEWS_MAX_AGE)
        }
    }.stateIn(viewModelScope, whileVisible, LoadState.Loading)

    fun retry() {
        retries.update { it + 1 }
    }

    fun setFeedMuted(name: String, muted: Boolean) {
        graph.settings.setFeedMuted(name, muted)
    }
}
