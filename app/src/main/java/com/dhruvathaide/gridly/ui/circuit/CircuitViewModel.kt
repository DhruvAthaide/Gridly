package com.dhruvathaide.gridly.ui.circuit

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.domain.Conditions
import com.dhruvathaide.gridly.domain.Driver
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.SessionPhase
import com.dhruvathaide.gridly.domain.combineStates
import com.dhruvathaide.gridly.domain.conditionsOf
import com.dhruvathaide.gridly.domain.fastestLap
import com.dhruvathaide.gridly.domain.mapData
import com.dhruvathaide.gridly.domain.phase
import com.dhruvathaide.gridly.domain.sessionListMaxAge
import com.dhruvathaide.gridly.domain.sessionMaxAge
import com.dhruvathaide.gridly.ui.common.Calendar
import com.dhruvathaide.gridly.ui.common.KEEP_ALIVE_MS
import com.dhruvathaide.gridly.ui.common.calendarSelection
import com.dhruvathaide.gridly.ui.common.reloading
import com.dhruvathaide.gridly.ui.common.result
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Instant

/** How far back to look for the last race at a circuit. */
private const val SEASONS_BACK = 2

/** The race weekend to show: the next one, or the latest once the season is over. */
data class Weekend(val event: Session, val sessions: List<Session>, val calendar: List<Session>)

data class CircuitHistory(
    val race: Session,
    val result: List<ResultRow>,
    val fastestDriver: Driver?,
    val fastestSeconds: Double?,
    val laps: Int?,
    val conditions: Conditions?
)

@OptIn(ExperimentalCoroutinesApi::class)
class CircuitViewModel(application: Application) : AndroidViewModel(application) {
    private val graph: AppGraph = application.appGraph
    private val retries = MutableStateFlow(0)
    private val whileVisible: SharingStarted = SharingStarted.WhileSubscribed(KEEP_ALIVE_MS)

    private val shared: Flow<LoadState<Weekend?>> =
        reloading(retries, graph.online) { graph.repository.calendarSelection() }
            .map { state -> state.mapData(::weekendOf) }
            .shareIn(viewModelScope, whileVisible, replay = 1)

    val weekend: StateFlow<LoadState<Weekend?>> = shared.stateIn(viewModelScope, whileVisible, LoadState.Loading)

    /** The most recent Grand Prix at the weekend's circuit; Ready(null) when there is none. */
    val history: StateFlow<LoadState<CircuitHistory?>> = shared
        .distinctUntilChanged { old, new -> keyOf(old) == keyOf(new) }
        .flatMapLatest { state ->
            when (state) {
                LoadState.Loading -> flowOf(LoadState.Loading)
                is LoadState.Failed -> flowOf(state)
                is LoadState.Ready -> reloading(retries, graph.online) { historyOf(state.data) }
            }
        }
        .stateIn(viewModelScope, whileVisible, LoadState.Loading)

    fun retry() {
        retries.update { it + 1 }
    }

    private fun keyOf(state: LoadState<Weekend?>): Pair<String, Int?> =
        state::class.java.name to (state as? LoadState.Ready)?.data?.event?.meetingKey

    private fun weekendOf(calendar: Calendar): Weekend? {
        val event: Session = calendar.selection.current ?: calendar.selection.lastCompleted ?: return null
        val sessions: List<Session> =
            calendar.sessions.filter { it.meetingKey == event.meetingKey && !it.isCancelled }.sortedBy { it.start }
        return Weekend(event, sessions, calendar.sessions)
    }

    private fun historyOf(weekend: Weekend?): Flow<LoadState<CircuitHistory?>> {
        val circuit: Int = weekend?.event?.circuitKey
            ?: return flowOf(LoadState.Ready(null, Instant.now(), isRefreshing = false, refreshError = null))
        return previousRace(circuit, weekend.calendar, weekend.event.year - 1, SEASONS_BACK).flatMapLatest { state ->
            when (state) {
                LoadState.Loading -> flowOf(LoadState.Loading)
                is LoadState.Failed -> flowOf(state)
                is LoadState.Ready -> {
                    val race: Session? = state.data
                    if (race == null) flowOf(LoadState.Ready(null, state.asOf, isRefreshing = false, refreshError = null))
                    else detailsOf(race)
                }
            }
        }
    }

    /** Looks in [known] first, then downloads earlier seasons one at a time. */
    private fun previousRace(circuit: Int, known: List<Session>, season: Int, seasonsLeft: Int): Flow<LoadState<Session?>> {
        val found: Session? = latestRaceAt(circuit, known)
        if (found != null || seasonsLeft == 0) {
            return flowOf(LoadState.Ready(found, Instant.now(), isRefreshing = false, refreshError = null))
        }
        val maxAge = sessionListMaxAge(season, Instant.now())
        return graph.repository.sessions(season, maxAge).flatMapLatest { state ->
            when (state) {
                LoadState.Loading -> flowOf(LoadState.Loading)
                is LoadState.Failed -> flowOf(state)
                is LoadState.Ready -> previousRace(circuit, state.data, season - 1, seasonsLeft - 1)
            }
        }
    }

    private fun latestRaceAt(circuit: Int, sessions: List<Session>): Session? {
        val now: Instant = Instant.now()
        return sessions
            .filter { it.circuitKey == circuit && it.name == "Race" && !it.isCancelled }
            .filter { it.phase(now) == SessionPhase.FINISHED }
            .maxByOrNull { it.start }
    }

    private fun detailsOf(race: Session): Flow<LoadState<CircuitHistory>> {
        val repository = graph.repository
        val maxAge = sessionMaxAge(race, Instant.now())
        return combine(
            repository.result(race),
            repository.laps(race.key, maxAge),
            repository.weather(race.key, maxAge)
        ) { result, laps, weather ->
            combineStates(combineStates(result, laps, ::Pair), weather) { (rows, lapRows), weatherRows ->
                val fastest = fastestLap(lapRows)
                CircuitHistory(
                    race = race,
                    result = rows,
                    fastestDriver = rows.firstOrNull { it.driver.number == fastest?.driverNumber }?.driver,
                    fastestSeconds = fastest?.lapDuration,
                    laps = rows.firstOrNull { it.position == 1 }?.laps,
                    conditions = conditionsOf(weatherRows)
                )
            }
        }
    }
}
