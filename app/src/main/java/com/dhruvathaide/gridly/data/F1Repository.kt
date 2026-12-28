package com.dhruvathaide.gridly.data

import android.util.Log
import com.dhruvathaide.gridly.data.cache.ResponseStore
import com.dhruvathaide.gridly.data.cache.StoredResponse
import com.dhruvathaide.gridly.data.openf1.CarDataDto
import com.dhruvathaide.gridly.data.openf1.ChampionshipDriverDto
import com.dhruvathaide.gridly.data.openf1.ChampionshipTeamDto
import com.dhruvathaide.gridly.data.openf1.DriverDto
import com.dhruvathaide.gridly.data.openf1.IntervalDto
import com.dhruvathaide.gridly.data.openf1.LapDto
import com.dhruvathaide.gridly.data.openf1.LocationDto
import com.dhruvathaide.gridly.data.openf1.MeetingDto
import com.dhruvathaide.gridly.data.openf1.OpenF1Client
import com.dhruvathaide.gridly.data.openf1.OpenF1DecodeException
import com.dhruvathaide.gridly.data.openf1.PositionDto
import com.dhruvathaide.gridly.data.openf1.QueryParam
import com.dhruvathaide.gridly.data.openf1.RaceControlDto
import com.dhruvathaide.gridly.data.openf1.SessionDto
import com.dhruvathaide.gridly.data.openf1.SessionResultDto
import com.dhruvathaide.gridly.data.openf1.StintDto
import com.dhruvathaide.gridly.data.openf1.TeamRadioDto
import com.dhruvathaide.gridly.data.openf1.WeatherDto
import com.dhruvathaide.gridly.data.openf1.decodeRows
import com.dhruvathaide.gridly.data.openf1.userMessage
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.combineStates
import com.dhruvathaide.gridly.domain.dataOrNull
import com.dhruvathaide.gridly.domain.selectSessions
import com.dhruvathaide.gridly.domain.sessionListMaxAge
import com.dhruvathaide.gridly.domain.toSession
import com.dhruvathaide.gridly.domain.unlistedMeetingName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.IOException
import java.time.DateTimeException
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentHashMap

private const val TAG = "F1Repository"

data class OpenF1Request(val path: String, val query: List<QueryParam>, val sessionKey: Int?) {
    val key: String get() = path + query.joinToString("&", prefix = "?") { "${it.name}=${it.value}" }
}

/**
 * Cache-first access to OpenF1. Each function emits what is stored, then refreshes it when older
 * than [maxAge]. Pass [Duration.ZERO] to force a refresh.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class F1Repository(
    private val client: OpenF1Client,
    private val store: ResponseStore,
    private val now: () -> Instant
) {
    private val locks = ConcurrentHashMap<String, Mutex>()

    /** A season's sessions, each carrying the name of its weekend from the meetings list. */
    fun sessions(year: Int, maxAge: Duration): Flow<LoadState<List<Session>>> {
        val query = listOf(QueryParam("year", "$year"))
        val meetings: Flow<LoadState<List<MeetingDto>>> = rows(OpenF1Request("meetings", query, null), maxAge)
        val request = OpenF1Request("sessions", query, null)
        val unnamed: Flow<LoadState<List<Session>>> = cached(request, maxAge) { body ->
            convertDates(request.path) { decodeRows<SessionDto>(request.path, body).map { it.toSession("") } }
        }
        return combine(unnamed, meetings, ::nameSessions)
    }

    /**
     * This season's calendar with next season's, plus last season's while no race has finished yet,
     * so that there is always a next session and a last result to show.
     */
    fun calendar(): Flow<LoadState<List<Session>>> {
        val instant: Instant = now()
        val year: Int = instant.atZone(ZoneOffset.UTC).year
        return combine(season(year, instant), season(year + 1, instant)) { current, next -> current.plusSeason(next) }
            .flatMapLatest { state ->
                val hasResult: Boolean = state.dataOrNull()
                    ?.let { selectSessions(it, instant).lastCompletedRace != null } ?: true
                if (hasResult) flowOf(state)
                else season(year - 1, instant).map { previous -> state.plusSeason(previous) }
            }
    }

    private fun season(year: Int, instant: Instant): Flow<LoadState<List<Session>>> =
        sessions(year, sessionListMaxAge(year, instant))

    fun drivers(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<DriverDto>>> =
        rows(forSession("drivers", sessionKey), maxAge)

    /** Details of particular drivers from any session since [meetingKey]. */
    fun driversSince(meetingKey: Int, driverNumbers: List<Int>, maxAge: Duration): Flow<LoadState<List<DriverDto>>> =
        rows(
            OpenF1Request(
                "drivers",
                listOf(QueryParam("meeting_key>", "${meetingKey - 1}")) +
                    driverNumbers.map { QueryParam("driver_number", "$it") },
                null
            ),
            maxAge
        )

    fun laps(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<LapDto>>> =
        rows(forSession("laps", sessionKey), maxAge)

    fun stints(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<StintDto>>> =
        rows(forSession("stints", sessionKey), maxAge)

    fun raceControl(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<RaceControlDto>>> =
        rows(forSession("race_control", sessionKey), maxAge)

    fun teamRadio(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<TeamRadioDto>>> =
        rows(forSession("team_radio", sessionKey), maxAge)

    fun weather(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<WeatherDto>>> =
        rows(forSession("weather", sessionKey), maxAge)

    fun positions(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<PositionDto>>> =
        rows(forSession("position", sessionKey), maxAge)

    fun sessionResult(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<SessionResultDto>>> =
        rows(forSession("session_result", sessionKey), maxAge)

    fun championshipDrivers(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<ChampionshipDriverDto>>> =
        rows(forSession("championship_drivers", sessionKey), maxAge)

    fun championshipTeams(sessionKey: Int, maxAge: Duration): Flow<LoadState<List<ChampionshipTeamDto>>> =
        rows(forSession("championship_teams", sessionKey), maxAge)

    fun intervals(sessionKey: Int, driverNumber: Int, maxAge: Duration): Flow<LoadState<List<IntervalDto>>> =
        rows(forDriver("intervals", sessionKey, driverNumber), maxAge)

    fun carData(
        sessionKey: Int,
        driverNumber: Int,
        from: String,
        to: String,
        maxAge: Duration
    ): Flow<LoadState<List<CarDataDto>>> = rows(forWindow("car_data", sessionKey, driverNumber, from, to), maxAge)

    fun location(
        sessionKey: Int,
        driverNumber: Int,
        from: String,
        to: String,
        maxAge: Duration
    ): Flow<LoadState<List<LocationDto>>> = rows(forWindow("location", sessionKey, driverNumber, from, to), maxAge)

    private fun forSession(path: String, sessionKey: Int): OpenF1Request =
        OpenF1Request(path, listOf(QueryParam("session_key", "$sessionKey")), sessionKey)

    private fun forDriver(path: String, sessionKey: Int, driverNumber: Int): OpenF1Request =
        OpenF1Request(
            path,
            listOf(QueryParam("session_key", "$sessionKey"), QueryParam("driver_number", "$driverNumber")),
            sessionKey
        )

    private fun forWindow(path: String, sessionKey: Int, driverNumber: Int, from: String, to: String) =
        forDriver(path, sessionKey, driverNumber).let {
            it.copy(query = it.query + QueryParam("date>", from) + QueryParam("date<", to))
        }

    private inline fun <reified T> rows(request: OpenF1Request, maxAge: Duration): Flow<LoadState<List<T>>> =
        cached(request, maxAge) { body -> decodeRows<T>(request.path, body) }

    private fun <T> cached(
        request: OpenF1Request,
        maxAge: Duration,
        decode: (String) -> T
    ): Flow<LoadState<T>> = flow {
        val requestedAt: Instant = now()
        val stored: Pair<T, Instant>? = readStored(request, decode)
        if (stored == null) {
            emit(LoadState.Loading)
        } else {
            val stale: Boolean = isStale(stored.second, maxAge)
            emit(LoadState.Ready(stored.first, stored.second, isRefreshing = stale, refreshError = null))
            if (!stale) return@flow
        }
        // One download per request: a second collector waits and then reads the stored copy.
        val result: LoadState<T> = locks.getOrPut(request.key) { Mutex() }.withLock {
            val fresh: Pair<T, Instant>? = readStored(request, decode)
            // A copy another collector downloaded while this one waited counts, even for a forced refresh.
            if (fresh != null && (fresh.second.isAfter(requestedAt) || !isStale(fresh.second, maxAge))) {
                LoadState.Ready(fresh.first, fresh.second, isRefreshing = false, refreshError = null)
            } else {
                download(request, decode, stored)
            }
        }
        emit(result)
    }

    private suspend fun <T> download(
        request: OpenF1Request,
        decode: (String) -> T,
        stored: Pair<T, Instant>?
    ): LoadState<T> = try {
        val body: String = client.getJson(request.path, request.query)
        // Decode before storing, so a captive portal page never reaches the cache.
        val value: T = withContext(Dispatchers.Default) { decode(body) }
        val fetchedAt: Instant = now()
        storeQuietly(request, body, fetchedAt)
        LoadState.Ready(value, fetchedAt, isRefreshing = false, refreshError = null)
    } catch (e: IOException) {
        Log.w(TAG, "request_failed request=${request.key}", e)
        if (stored == null) {
            LoadState.Failed(e.userMessage())
        } else {
            LoadState.Ready(stored.first, stored.second, isRefreshing = false, refreshError = e.userMessage())
        }
    }

    private fun isStale(fetchedAt: Instant, maxAge: Duration): Boolean =
        Duration.between(fetchedAt, now()) >= maxAge

    private suspend fun <T> readStored(request: OpenF1Request, decode: (String) -> T): Pair<T, Instant>? {
        val stored: StoredResponse = try {
            store.read(request.key) ?: return null
        } catch (e: IOException) {
            Log.w(TAG, "cache_read_failed request=${request.key}", e)
            return null
        }
        return try {
            withContext(Dispatchers.Default) { decode(stored.body) } to stored.fetchedAt
        } catch (e: OpenF1DecodeException) {
            // Written by an older version of the app: download it again.
            Log.w(TAG, "cache_entry_unreadable request=${request.key}", e)
            null
        }
    }

    /** A full disk must not discard data that was just downloaded. */
    private suspend fun storeQuietly(request: OpenF1Request, body: String, fetchedAt: Instant) {
        try {
            store.write(request.key, request.sessionKey, body, fetchedAt)
        } catch (e: IOException) {
            Log.w(TAG, "cache_write_failed request=${request.key}", e)
        }
    }
}

/** Meeting names are only labels, so a calendar that has loaded is not held back when they fail. */
private fun nameSessions(
    sessions: LoadState<List<Session>>,
    meetings: LoadState<List<MeetingDto>>
): LoadState<List<Session>> =
    if (sessions is LoadState.Ready && meetings is LoadState.Failed) {
        sessions.copy(
            data = withMeetingNames(sessions.data, emptyList()),
            refreshError = sessions.refreshError ?: meetings.message
        )
    } else {
        combineStates(sessions, meetings, ::withMeetingNames)
    }

private fun withMeetingNames(sessions: List<Session>, meetings: List<MeetingDto>): List<Session> {
    val names: Map<Int, String> = meetings.associate { it.meetingKey to it.meetingName }
    return sessions.map { it.copy(meetingName = names[it.meetingKey] ?: unlistedMeetingName(it)) }
}

/**
 * Adds another season's sessions. The first season stays usable when the other fails to load. The
 * failure then shows as a refresh error.
 */
private fun LoadState<List<Session>>.plusSeason(other: LoadState<List<Session>>): LoadState<List<Session>> =
    when {
        this !is LoadState.Ready -> this
        other is LoadState.Ready -> LoadState.Ready(
            data = (data + other.data).sortedBy { it.start },
            asOf = asOf,
            isRefreshing = isRefreshing || other.isRefreshing,
            refreshError = refreshError ?: other.refreshError
        )
        other is LoadState.Failed -> copy(refreshError = refreshError ?: other.message)
        else -> copy(isRefreshing = true)
    }

/** A date the app can't read makes the whole response unusable, like any other decoding error. */
private inline fun <T> convertDates(source: String, block: () -> T): T =
    try {
        block()
    } catch (e: DateTimeException) {
        throw OpenF1DecodeException(source, e)
    }
