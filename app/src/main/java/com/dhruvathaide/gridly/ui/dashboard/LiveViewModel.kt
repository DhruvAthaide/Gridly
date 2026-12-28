package com.dhruvathaide.gridly.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.BuildConfig
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.data.audio.Playback
import com.dhruvathaide.gridly.data.audio.RadioPlayer
import com.dhruvathaide.gridly.domain.EMPTY_GAP_LOG
import com.dhruvathaide.gridly.domain.GapLog
import com.dhruvathaide.gridly.domain.LiveBoard
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.dataOrNull
import com.dhruvathaide.gridly.domain.isInLiveWindow
import com.dhruvathaide.gridly.domain.liveBoard
import com.dhruvathaide.gridly.domain.mapData
import com.dhruvathaide.gridly.domain.mayBeRunning
import com.dhruvathaide.gridly.domain.record
import com.dhruvathaide.gridly.ui.common.KEEP_ALIVE_MS
import com.dhruvathaide.gridly.ui.common.reloading
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.conflate
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transform
import kotlinx.coroutines.flow.update
import java.time.Instant

// The feed sends several messages a second; the screen doesn't need each one.
private const val SAMPLE_MS = 500L

// How often the timetable is checked, so an open screen turns live on time.
private const val TIMETABLE_TICK_MS = 15_000L

/** What the calendar says about right now. */
data class Timetable(
    /** Sessions that could have cars on track. */
    val around: List<Session>,
    /** True while one of them is inside its live window. */
    val isOn: Boolean
)

@OptIn(ExperimentalCoroutinesApi::class)
class LiveViewModel(application: Application) : AndroidViewModel(application) {
    private val graph: AppGraph = application.appGraph
    private val retries = MutableStateFlow(0)
    private val whileVisible: SharingStarted = SharingStarted.WhileSubscribed(KEEP_ALIVE_MS)
    private val staticBase: String = BuildConfig.LIVE_HUB_URL.removeSuffix("/signalrcore") + "/static/"

    private val player = RadioPlayer(application)
    val playback: StateFlow<Playback?> = player.playback

    private val gapLog = MutableStateFlow(EMPTY_GAP_LOG)
    val gaps: StateFlow<GapLog> = gapLog.asStateFlow()

    private val ticks: Flow<Instant> = flow {
        while (true) {
            emit(Instant.now())
            delay(TIMETABLE_TICK_MS)
        }
    }

    val timetable: StateFlow<Timetable> =
        combine(reloading(retries, graph.online) { graph.repository.calendar() }, ticks) { calendar, now ->
            val around: List<Session> = calendar.dataOrNull().orEmpty().filter { it.mayBeRunning(now) }
            Timetable(around, around.any { it.isInLiveWindow(now) })
        }.stateIn(viewModelScope, whileVisible, Timetable(emptyList(), false))

    /** Connected only while a screen is collecting it. Ready(null) until the feed names a session. */
    val board: StateFlow<LoadState<LiveBoard?>> = retries
        .flatMapLatest { graph.live.topics() }
        .conflate()
        .transform {
            emit(it)
            delay(SAMPLE_MS)
        }
        .map { state -> state.mapData { liveBoard(it, staticBase) } }
        .flowOn(Dispatchers.Default)
        .onEach { state -> state.dataOrNull()?.let { board -> gapLog.update { it.record(board) } } }
        .stateIn(viewModelScope, whileVisible, LoadState.Loading)

    fun retry() {
        retries.update { it + 1 }
    }

    fun toggleRadio(url: String) {
        player.toggle(url)
    }

    fun stopRadio() {
        player.stop()
    }

    override fun onCleared() {
        player.stop()
    }
}
