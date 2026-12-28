package com.dhruvathaide.gridly.ui.common

import com.dhruvathaide.gridly.data.F1Repository
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.SessionSelection
import com.dhruvathaide.gridly.domain.combineStates
import com.dhruvathaide.gridly.domain.dataOrNull
import com.dhruvathaide.gridly.domain.driversByNumber
import com.dhruvathaide.gridly.domain.mapData
import com.dhruvathaide.gridly.domain.raceResult
import com.dhruvathaide.gridly.domain.selectSessions
import com.dhruvathaide.gridly.domain.sessionMaxAge
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.merge
import java.time.Instant

/** How long a screen's data keeps updating after it leaves the screen, to ride out rotation. */
const val KEEP_ALIVE_MS = 5_000L

data class Calendar(val sessions: List<Session>, val selection: SessionSelection)

data class ForSession<T>(val session: Session, val data: T)

/** Runs [source] again on every retry and whenever the connection comes back. */
@OptIn(ExperimentalCoroutinesApi::class)
fun <T> reloading(retries: Flow<Int>, online: Flow<Boolean>, source: () -> Flow<T>): Flow<T> =
    merge(retries, online.distinctUntilChanged().drop(1).filter { it }).flatMapLatest { source() }

fun F1Repository.calendarSelection(): Flow<LoadState<Calendar>> =
    calendar().map { state -> state.mapData { Calendar(it, selectSessions(it, Instant.now())) } }

/**
 * Loads something about one session once [pick] has found it, and loads it again on every retry and
 * reconnect even when the session stays the same. Ready(null) means there is no such session.
 */
@OptIn(ExperimentalCoroutinesApi::class)
fun <S, T> Flow<LoadState<S>>.forSession(
    retries: Flow<Int>,
    online: Flow<Boolean>,
    pick: (S) -> Session?,
    load: (Session, S) -> Flow<LoadState<T>>
): Flow<LoadState<ForSession<T>?>> =
    // A calendar refresh that picks the same session must not restart the download.
    distinctUntilChanged { old, new ->
        old::class == new::class && old.dataOrNull()?.let(pick)?.key == new.dataOrNull()?.let(pick)?.key
    }.flatMapLatest { state ->
        when (state) {
            LoadState.Loading -> flowOf(LoadState.Loading)
            is LoadState.Failed -> flowOf(state)
            is LoadState.Ready -> {
                val session: Session? = pick(state.data)
                if (session == null) {
                    flowOf(LoadState.Ready(null, state.asOf, isRefreshing = false, refreshError = null))
                } else {
                    reloading(retries, online) { load(session, state.data) }
                        .map { loaded -> loaded.mapData { ForSession(session, it) } }
                }
            }
        }
    }

/** The classification of a finished session, with driver names. */
fun F1Repository.result(session: Session): Flow<LoadState<List<ResultRow>>> {
    val maxAge = sessionMaxAge(session, Instant.now())
    return combine(sessionResult(session.key, maxAge), drivers(session.key, maxAge)) { rows, drivers ->
        combineStates(rows, drivers) { result, details -> raceResult(result, driversByNumber(details)) }
    }
}
