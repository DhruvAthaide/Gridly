package com.dhruvathaide.gridly.ui.dashboard

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.data.audio.Playback
import com.dhruvathaide.gridly.data.audio.RadioPlayer
import com.dhruvathaide.gridly.data.openf1.IntervalDto
import com.dhruvathaide.gridly.data.openf1.LapDto
import com.dhruvathaide.gridly.data.openf1.TeamRadioDto
import com.dhruvathaide.gridly.data.openf1.parseApiInstantOrNull
import com.dhruvathaide.gridly.domain.Conditions
import com.dhruvathaide.gridly.domain.ControlMessage
import com.dhruvathaide.gridly.domain.ControlSummary
import com.dhruvathaide.gridly.domain.Driver
import com.dhruvathaide.gridly.domain.GapPoint
import com.dhruvathaide.gridly.domain.LapPosition
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.StrategyRow
import com.dhruvathaide.gridly.domain.TracePoint
import com.dhruvathaide.gridly.domain.combineStates
import com.dhruvathaide.gridly.domain.conditionsOf
import com.dhruvathaide.gridly.domain.controlMessages
import com.dhruvathaide.gridly.domain.controlSummary
import com.dhruvathaide.gridly.domain.dataOrNull
import com.dhruvathaide.gridly.domain.driver
import com.dhruvathaide.gridly.domain.driversByNumber
import com.dhruvathaide.gridly.domain.fastestLap
import com.dhruvathaide.gridly.domain.gapSeries
import com.dhruvathaide.gridly.domain.lapTrace
import com.dhruvathaide.gridly.domain.lapWindow
import com.dhruvathaide.gridly.domain.mapData
import com.dhruvathaide.gridly.domain.positionHistory
import com.dhruvathaide.gridly.domain.sessionListMaxAge
import com.dhruvathaide.gridly.domain.sessionMaxAge
import com.dhruvathaide.gridly.domain.strategyRows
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
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.shareIn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import java.time.Instant

const val MAX_CHART_DRIVERS = 6
private const val DEFAULT_CHART_DRIVERS = 3
private const val KEY_COMPARE_A = "compare_a"
private const val KEY_COMPARE_B = "compare_b"
private const val KEY_LAP_A = "lap_a"
private const val KEY_LAP_B = "lap_b"
private const val KEY_CHART_DRIVERS = "chart_drivers"

/** Which of the two compared drivers a choice applies to. */
enum class Side { A, B }

data class Overview(
    val result: List<ResultRow>,
    val summary: ControlSummary,
    val messages: List<ControlMessage>,
    val conditions: Conditions?
)

/** The classification with every lap of the session: what most tabs are built from. */
data class Timing(val result: List<ResultRow>, val laps: List<LapDto>) {
    /** Drivers who set a lap, in finishing order. */
    val drivers: List<Driver>
        get() {
            val timed: Set<Int> = laps.filter { it.lapDuration != null }.map { it.driverNumber }.toSet()
            return result.map { it.driver }.filter { it.number in timed }
        }
}

/** One half of the comparison. */
data class Comparison(val driver: Driver, val lap: LapDto?, val trace: LoadState<List<TracePoint>>)

data class Compare(
    val drivers: List<Driver>,
    val laps: List<LapDto>,
    val a: Comparison,
    val b: Comparison
)

data class Tyres(val rows: List<StrategyRow>, val totalLaps: Int)

data class Charts(
    val drivers: List<Driver>,
    val selected: List<Driver>,
    val timing: Timing,
    val tyres: List<StrategyRow>,
    val positions: Map<Int, List<LapPosition>>
)

data class RadioMessage(val driver: Driver, val time: Instant, val lap: Int?, val url: String)

private data class Choice(val a: Int?, val b: Int?, val lapA: Int?, val lapB: Int?)

@OptIn(ExperimentalCoroutinesApi::class)
class PitWallViewModel(
    application: Application,
    private val saved: SavedStateHandle,
    /** Season and session key of a past session. Null follows the latest one. */
    chosen: IntArray?
) : AndroidViewModel(application) {
    private val graph: AppGraph = application.appGraph
    private val retries = MutableStateFlow(0)
    private val whileVisible: SharingStarted = SharingStarted.WhileSubscribed(KEEP_ALIVE_MS)

    private val player = RadioPlayer(application)
    val playback: StateFlow<Playback?> = player.playback

    private val viewed: Flow<LoadState<Session?>> =
        reloading(retries, graph.online) { if (chosen == null) latestSession() else pastSession(chosen[0], chosen[1]) }
            .shareIn(viewModelScope, whileVisible, replay = 1)

    /** The session every tab follows. */
    val session: StateFlow<LoadState<Session?>> =
        viewed.stateIn(viewModelScope, whileVisible, LoadState.Loading)

    val overview: StateFlow<LoadState<ForSession<Overview>?>> = perSession(::overviewOf)

    val tyres: StateFlow<LoadState<ForSession<Tyres>?>> = perSession(::tyresOf)

    val radio: StateFlow<LoadState<ForSession<List<RadioMessage>>?>> = perSession(::radioOf)

    private val choice: Flow<Choice> = combine(
        saved.getStateFlow<Int?>(KEY_COMPARE_A, null),
        saved.getStateFlow<Int?>(KEY_COMPARE_B, null),
        saved.getStateFlow<Int?>(KEY_LAP_A, null),
        saved.getStateFlow<Int?>(KEY_LAP_B, null),
        ::Choice
    )

    val compare: StateFlow<LoadState<ForSession<Compare>?>> = perSession(::compareOf)

    private val chartDrivers: StateFlow<IntArray?> = saved.getStateFlow(KEY_CHART_DRIVERS, null)

    val charts: StateFlow<LoadState<ForSession<Charts>?>> = perSession(::chartsOf)

    /** Gap to the leader for each charted driver. Only races have these. */
    val gaps: StateFlow<Map<Int, LoadState<List<GapPoint>>>> = charts
        .map { state -> state.dataOrNull()?.let { it.session to it.data.selected.map(Driver::number) } }
        .distinctUntilChanged()
        .flatMapLatest { picked ->
            if (picked == null || picked.second.isEmpty()) flowOf(emptyMap())
            else reloading(retries, graph.online) { gapsOf(picked.first, picked.second) }
        }
        .stateIn(viewModelScope, whileVisible, emptyMap())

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

    fun compareDriver(side: Side, driverNumber: Int) {
        saved[if (side == Side.A) KEY_COMPARE_A else KEY_COMPARE_B] = driverNumber
        saved[if (side == Side.A) KEY_LAP_A else KEY_LAP_B] = null
    }

    fun compareLap(side: Side, lapNumber: Int) {
        saved[if (side == Side.A) KEY_LAP_A else KEY_LAP_B] = lapNumber
    }

    /** Adds or removes a driver from the charts, keeping between one and [MAX_CHART_DRIVERS]. */
    fun toggleChartDriver(driverNumber: Int, shown: List<Int>) {
        val next: List<Int> = if (driverNumber in shown) shown - driverNumber else shown + driverNumber
        if (next.isEmpty() || next.size > MAX_CHART_DRIVERS) return
        saved[KEY_CHART_DRIVERS] = next.toIntArray()
    }

    private fun <T> perSession(load: (Session) -> Flow<LoadState<T>>): StateFlow<LoadState<ForSession<T>?>> =
        viewed.forSession(retries, graph.online, { it }) { session, _ -> load(session) }
            .stateIn(viewModelScope, whileVisible, LoadState.Loading)

    private fun latestSession(): Flow<LoadState<Session?>> =
        graph.repository.calendarSelection().map { state -> state.mapData { it.selection.lastCompleted } }

    private fun pastSession(season: Int, key: Int): Flow<LoadState<Session?>> =
        graph.repository.sessions(season, sessionListMaxAge(season, Instant.now()))
            .map { state -> state.mapData { sessions -> sessions.firstOrNull { it.key == key } } }

    private fun overviewOf(session: Session): Flow<LoadState<Overview>> {
        val maxAge = sessionMaxAge(session, Instant.now())
        val repository = graph.repository
        return combine(
            repository.result(session),
            repository.raceControl(session.key, maxAge),
            repository.weather(session.key, maxAge)
        ) { result, control, weather ->
            combineStates(combineStates(result, control, ::Pair), weather) { (rows, messages), weatherRows ->
                Overview(rows, controlSummary(messages), controlMessages(messages), conditionsOf(weatherRows))
            }
        }
    }

    private fun timingOf(session: Session): Flow<LoadState<Timing>> {
        val maxAge = sessionMaxAge(session, Instant.now())
        return combine(graph.repository.result(session), graph.repository.laps(session.key, maxAge)) { result, laps ->
            combineStates(result, laps, ::Timing)
        }
    }

    private fun tyresOf(session: Session): Flow<LoadState<Tyres>> {
        val maxAge = sessionMaxAge(session, Instant.now())
        val repository = graph.repository
        return combine(
            repository.result(session),
            repository.stints(session.key, maxAge),
            repository.drivers(session.key, maxAge)
        ) { result, stints, drivers ->
            combineStates(combineStates(result, stints, ::Pair), drivers) { (rows, stintRows), details ->
                val strategy: List<StrategyRow> = strategyRows(stintRows, rows, driversByNumber(details))
                Tyres(strategy, strategy.flatMap { it.stints }.maxOfOrNull { it.endLap } ?: 0)
            }
        }
    }

    private fun compareOf(session: Session): Flow<LoadState<Compare>> =
        combine(timingOf(session), choice, ::Pair).flatMapLatest { (state, picked) ->
            val timing: Timing = state.dataOrNull() ?: return@flatMapLatest flowOf(state.mapData { emptyCompare() })
            val drivers: List<Driver> = timing.drivers
            if (drivers.isEmpty()) return@flatMapLatest flowOf(state.mapData { emptyCompare() })
            val first: Driver = drivers.firstOrNull { it.number == picked.a } ?: drivers.first()
            val second: Driver = drivers.firstOrNull { it.number == picked.b }
                ?: drivers.firstOrNull { it.number != first.number } ?: first
            combine(
                sideOf(session, first, picked.lapA, timing.laps),
                sideOf(session, second, picked.lapB, timing.laps)
            ) { a, b -> state.mapData { Compare(drivers, timing.laps, a, b) } }
        }

    private fun emptyCompare(): Compare {
        val nobody = Comparison(Driver(0, "", "", "", "", null, null), null, LoadState.Loading)
        return Compare(emptyList(), emptyList(), nobody, nobody)
    }

    private fun sideOf(session: Session, driver: Driver, lapNumber: Int?, laps: List<LapDto>): Flow<Comparison> {
        val own: List<LapDto> = laps.filter { it.driverNumber == driver.number }
        val lap: LapDto? = own.firstOrNull { it.lapNumber == lapNumber && lapWindow(it) != null } ?: fastestLap(own)
        val window = lap?.let(::lapWindow)
        if (window == null) {
            val none: LoadState<List<TracePoint>> =
                LoadState.Ready(emptyList(), Instant.now(), isRefreshing = false, refreshError = null)
            return flowOf(Comparison(driver, lap, none))
        }
        val maxAge = sessionMaxAge(session, Instant.now())
        return graph.repository.carData(session.key, driver.number, window.from, window.to, maxAge)
            .map { state -> Comparison(driver, lap, state.mapData(::lapTrace)) }
    }

    private fun chartsOf(session: Session): Flow<LoadState<Charts>> {
        val maxAge = sessionMaxAge(session, Instant.now())
        val repository = graph.repository
        val base = combine(
            timingOf(session),
            repository.positions(session.key, maxAge),
            repository.stints(session.key, maxAge),
            repository.drivers(session.key, maxAge)
        ) { timing, positions, stints, drivers ->
            combineStates(combineStates(timing, positions, ::Pair), combineStates(stints, drivers, ::Pair)) {
                    (times, places), (stintRows, details) ->
                Triple(
                    times,
                    positionHistory(places, times.laps, times.result),
                    strategyRows(stintRows, times.result, driversByNumber(details))
                )
            }
        }
        return combine(base, chartDrivers) { state, picked ->
            state.mapData { (timing, positions, tyres) ->
                val drivers: List<Driver> = timing.drivers
                // A saved choice from another session may name drivers who aren't in this one.
                val chosen: List<Driver> = drivers.filter { driver -> picked?.contains(driver.number) == true }
                Charts(
                    drivers = drivers,
                    selected = chosen.ifEmpty { drivers.take(DEFAULT_CHART_DRIVERS) },
                    timing = timing,
                    tyres = tyres,
                    positions = positions
                )
            }
        }
    }

    private fun gapsOf(session: Session, numbers: List<Int>): Flow<Map<Int, LoadState<List<GapPoint>>>> {
        val maxAge = sessionMaxAge(session, Instant.now())
        val flows: List<Flow<Pair<Int, LoadState<List<GapPoint>>>>> = numbers.map { number ->
            graph.repository.intervals(session.key, number, maxAge).map { state: LoadState<List<IntervalDto>> ->
                number to state.mapData { gapSeries(it, session.start) }
            }
        }
        return combine(flows) { it.toMap() }
    }

    private fun radioOf(session: Session): Flow<LoadState<List<RadioMessage>>> {
        val maxAge = sessionMaxAge(session, Instant.now())
        val repository = graph.repository
        return combine(
            repository.teamRadio(session.key, maxAge),
            repository.drivers(session.key, maxAge),
            repository.laps(session.key, maxAge)
        ) { radio, drivers, laps ->
            combineStates(combineStates(radio, drivers, ::Pair), laps) { (messages, details), lapRows ->
                radioMessages(messages, driversByNumber(details), lapRows)
            }
        }
    }

    /** Newest first, each with the lap its driver was on. */
    private fun radioMessages(rows: List<TeamRadioDto>, drivers: Map<Int, Driver>, laps: List<LapDto>): List<RadioMessage> {
        val starts: Map<Int, List<Pair<Instant, Int>>> = laps
            .mapNotNull { lap ->
                val start: Instant = lap.dateStart?.let(::parseApiInstantOrNull) ?: return@mapNotNull null
                Triple(lap.driverNumber, start, lap.lapNumber)
            }
            .groupBy({ it.first }, { it.second to it.third })
        return rows.mapNotNull { row ->
            val url: String = row.recordingUrl ?: return@mapNotNull null
            val time: Instant = parseApiInstantOrNull(row.date) ?: return@mapNotNull null
            val lap: Int? = starts[row.driverNumber]?.filter { !it.first.isAfter(time) }?.maxByOrNull { it.first }?.second
            RadioMessage(drivers.driver(row.driverNumber), time, lap, url)
        }.sortedByDescending { it.time }
    }
}
