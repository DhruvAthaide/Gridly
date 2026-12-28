package com.dhruvathaide.gridly.ui.standings

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.data.openf1.LapDto
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.Driver
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.Tables
import com.dhruvathaide.gridly.domain.combineStates
import com.dhruvathaide.gridly.domain.dataOrNull
import com.dhruvathaide.gridly.domain.fastestLap
import com.dhruvathaide.gridly.domain.mapData
import com.dhruvathaide.gridly.domain.sessionMaxAge
import com.dhruvathaide.gridly.ui.common.Calendar
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.common.KEEP_ALIVE_MS
import com.dhruvathaide.gridly.ui.common.calendarSelection
import com.dhruvathaide.gridly.ui.common.championshipTables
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

/** What the driver sheet adds to the championship row: the driver's last race. */
data class DriverRace(val race: Session, val result: ResultRow?, val bestLapSeconds: Double?)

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
        .forSession(retries, graph.online, { it.selection.lastCompletedRace }) { session, schedule -> graph.repository.championshipTables(session, schedule.sessions) }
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
