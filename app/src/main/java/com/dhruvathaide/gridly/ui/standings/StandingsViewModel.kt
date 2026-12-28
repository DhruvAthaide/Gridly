package com.dhruvathaide.gridly.ui.standings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.data.openf1.ChampionshipDriverDto
import com.dhruvathaide.gridly.data.openf1.ChampionshipTeamDto
import com.dhruvathaide.gridly.data.openf1.LapDto
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.Driver
import com.dhruvathaide.gridly.domain.DriverStanding
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.TeamStanding
import com.dhruvathaide.gridly.domain.combineStates
import com.dhruvathaide.gridly.domain.dataOrNull
import com.dhruvathaide.gridly.domain.driverStandings
import com.dhruvathaide.gridly.domain.driversByNumber
import com.dhruvathaide.gridly.domain.fastestLap
import com.dhruvathaide.gridly.domain.mapData
import com.dhruvathaide.gridly.domain.missingDrivers
import com.dhruvathaide.gridly.domain.sessionMaxAge
import com.dhruvathaide.gridly.domain.teamStandings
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
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Instant

data class Tables(val drivers: List<DriverStanding>, val teams: List<TeamStanding>)

/** What the driver sheet adds to the championship row: the driver's last race. */
data class DriverRace(val race: Session, val result: ResultRow?, val bestLapSeconds: Double?)

private data class Championship(
    val drivers: List<ChampionshipDriverDto>,
    val teams: List<ChampionshipTeamDto>,
    val details: Map<Int, Driver>
) {
    fun tables(extra: Map<Int, Driver>): Tables =
        Tables(driverStandings(drivers, extra + details), teamStandings(teams, details))
}

private const val KEY_SELECTED = "selected_driver"

@OptIn(ExperimentalCoroutinesApi::class)
class StandingsViewModel(application: Application, private val saved: SavedStateHandle) :
    AndroidViewModel(application) {
    private val graph: AppGraph = application.appGraph
    private val retries = MutableStateFlow(0)
    private val whileVisible: SharingStarted = SharingStarted.WhileSubscribed(KEEP_ALIVE_MS)

    val settings: StateFlow<Settings> = graph.settings.settings

    /** The car number whose sheet is open. */
    val selected: StateFlow<Int?> = saved.getStateFlow(KEY_SELECTED, null)

    private val calendar: Flow<LoadState<Calendar>> =
        reloading(retries, graph.online) { graph.repository.calendarSelection() }
            .shareIn(viewModelScope, whileVisible, replay = 1)

    val tables: StateFlow<LoadState<ForSession<Tables>?>> = calendar
        .forSession(retries, graph.online, { it.selection.lastCompletedRace }) { session, schedule -> tablesAfter(session, schedule) }
        .stateIn(viewModelScope, whileVisible, LoadState.Loading)

    val driverRace: StateFlow<LoadState<DriverRace?>> = selected.flatMapLatest { number ->
        if (number == null) {
            flowOf(LoadState.Loading)
        } else {
            calendar.forSession(retries, graph.online, { it.selection.lastCompletedRace }) { session, _ -> raceOf(session, number) }
                .map { state -> state.mapData { it?.data } }
        }
    }.stateIn(viewModelScope, whileVisible, LoadState.Loading)

    fun retry() {
        retries.update { it + 1 }
    }

    fun select(driverNumber: Int?) {
        saved[KEY_SELECTED] = driverNumber
    }

    fun setFavourite(driverNumber: Int) {
        graph.settings.setFavouriteDriver(driverNumber)
    }

    private fun tablesAfter(session: Session, schedule: Calendar): Flow<LoadState<Tables>> {
        val maxAge = sessionMaxAge(session, Instant.now())
        val repository = graph.repository
        val championship: Flow<LoadState<Championship>> = combine(
            repository.championshipDrivers(session.key, maxAge),
            repository.championshipTeams(session.key, maxAge),
            repository.drivers(session.key, maxAge)
        ) { drivers, teams, details ->
            combineStates(combineStates(drivers, teams, ::Pair), details) { (driverRows, teamRows), rows ->
                Championship(driverRows, teamRows, driversByNumber(rows))
            }
        }
        // The table includes drivers who sat out this race; their names come from earlier sessions.
        val seasonStart: Int = schedule.sessions.filter { it.year == session.year }
            .minOfOrNull { it.meetingKey } ?: session.meetingKey
        return championship.flatMapLatest { state ->
            val data: Championship? = state.dataOrNull()
            val missing: List<Int> = data?.let { missingDrivers(it.drivers, it.details) }.orEmpty()
            if (missing.isEmpty()) {
                flowOf(state.mapData { it.tables(emptyMap()) })
            } else {
                repository.driversSince(seasonStart, missing, maxAge).map { extra ->
                    val known: Map<Int, Driver> = extra.dataOrNull()?.let(::driversByNumber).orEmpty()
                    state.mapData { it.tables(known) }
                }
            }
        }
    }

    private fun raceOf(session: Session, driverNumber: Int): Flow<LoadState<DriverRace>> {
        val laps: Flow<LoadState<List<LapDto>>> =
            graph.repository.laps(session.key, sessionMaxAge(session, Instant.now()))
        return combine(graph.repository.result(session), laps) { result, lapRows ->
            combineStates(result, lapRows) { rows, all ->
                DriverRace(
                    race = session,
                    result = rows.firstOrNull { it.driver.number == driverNumber },
                    bestLapSeconds = fastestLap(all.filter { it.driverNumber == driverNumber })?.lapDuration
                )
            }
        }
    }
}
