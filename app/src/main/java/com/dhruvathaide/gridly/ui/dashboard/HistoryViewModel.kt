package com.dhruvathaide.gridly.ui.dashboard

import android.app.Application
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.data.cache.OpenedSessionEntity
import com.dhruvathaide.gridly.domain.FIRST_SEASON
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.PastEvent
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.mapData
import com.dhruvathaide.gridly.domain.pastEvents
import com.dhruvathaide.gridly.domain.sessionListMaxAge
import com.dhruvathaide.gridly.ui.common.KEEP_ALIVE_MS
import com.dhruvathaide.gridly.ui.common.calendarSelection
import com.dhruvathaide.gridly.ui.common.reloading
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.Instant
import java.time.ZoneOffset

private const val TAG = "History"
private const val KEY_SEASON = "season"
private const val RECENT_SESSIONS = 3

/** The seasons on offer and the events of the selected one. */
data class History(val seasons: List<Int>, val season: Int, val events: LoadState<List<PastEvent>>)

@OptIn(ExperimentalCoroutinesApi::class)
class HistoryViewModel(application: Application, private val saved: SavedStateHandle) :
    AndroidViewModel(application) {
    private val graph: AppGraph = application.appGraph
    private val retries = MutableStateFlow(0)
    private val whileVisible: SharingStarted = SharingStarted.WhileSubscribed(KEEP_ALIVE_MS)

    /** Null until the calendar has said which season finished last. */
    val history: StateFlow<LoadState<History>> = reloading(retries, graph.online) {
        combine(
            graph.repository.calendarSelection(),
            saved.getStateFlow<Int?>(KEY_SEASON, null),
            ::Pair
        ).flatMapLatest { (calendar, picked) ->
            when (calendar) {
                LoadState.Loading -> flowOf(LoadState.Loading)
                is LoadState.Failed -> flowOf(calendar)
                is LoadState.Ready -> {
                    val latest: Int = calendar.data.selection.lastCompleted?.year
                        ?: Instant.now().atZone(ZoneOffset.UTC).year
                    historyOf(picked ?: latest, (FIRST_SEASON..latest).toList())
                }
            }
        }
    }.stateIn(viewModelScope, whileVisible, LoadState.Loading)

    val recent: StateFlow<List<Session>> = graph.database.openedSessionDao().recent(RECENT_SESSIONS)
        .map { rows -> rows.map { it.toSession() } }
        .stateIn(viewModelScope, whileVisible, emptyList())

    fun selectSeason(season: Int) {
        saved[KEY_SEASON] = season
    }

    fun retry() {
        retries.update { it + 1 }
    }

    /** Remembers the session, which also keeps its data in the cache longer than others. */
    fun opened(session: Session) {
        viewModelScope.launch {
            try {
                graph.database.openedSessionDao().upsert(session.toOpened(Instant.now()))
            } catch (e: SQLiteException) {
                // The session still opens; it just isn't listed as recent.
                Log.w(TAG, "recent_write_failed session=${session.key}", e)
            }
        }
    }

    private fun historyOf(season: Int, seasons: List<Int>): Flow<LoadState<History>> =
        graph.repository.sessions(season, sessionListMaxAge(season, Instant.now())).map { state ->
            // The season chips stay usable while this season loads or fails.
            val events: LoadState<List<PastEvent>> = state.mapData { pastEvents(it, Instant.now()) }
            LoadState.Ready(History(seasons, season, events), Instant.now(), isRefreshing = false, refreshError = null)
        }
}

private fun Session.toOpened(now: Instant): OpenedSessionEntity = OpenedSessionEntity(
    sessionKey = key,
    meetingKey = meetingKey,
    meetingName = meetingName,
    sessionName = name,
    sessionType = type,
    location = location,
    countryName = countryName,
    circuitShortName = circuitName,
    circuitKey = circuitKey,
    dateStart = start.toString(),
    dateEnd = end.toString(),
    gmtOffset = trackOffset.id,
    year = year,
    lastOpenedAtMs = now.toEpochMilli()
)

private fun OpenedSessionEntity.toSession(): Session = Session(
    key = sessionKey,
    meetingKey = meetingKey,
    meetingName = meetingName,
    name = sessionName,
    type = sessionType,
    location = location.orEmpty(),
    countryName = countryName.orEmpty(),
    circuitKey = circuitKey,
    circuitName = circuitShortName.orEmpty(),
    start = Instant.parse(dateStart),
    end = Instant.parse(dateEnd),
    trackOffset = gmtOffset?.let(ZoneOffset::of) ?: ZoneOffset.UTC,
    year = year,
    isCancelled = false
)
