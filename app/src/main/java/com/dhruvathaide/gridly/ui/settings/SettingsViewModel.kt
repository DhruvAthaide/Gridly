package com.dhruvathaide.gridly.ui.settings

import android.app.Application
import android.database.sqlite.SQLiteException
import android.util.Log
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.ClockZone
import com.dhruvathaide.gridly.domain.DistanceUnit
import com.dhruvathaide.gridly.domain.Driver
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.TemperatureUnit
import com.dhruvathaide.gridly.domain.driversByNumber
import com.dhruvathaide.gridly.domain.mapData
import com.dhruvathaide.gridly.domain.sessionMaxAge
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.common.KEEP_ALIVE_MS
import com.dhruvathaide.gridly.ui.common.calendarSelection
import com.dhruvathaide.gridly.ui.common.forSession
import com.dhruvathaide.gridly.ui.common.reloading
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.Instant

private const val TAG = "Settings"

class SettingsViewModel(application: Application) : AndroidViewModel(application) {
    private val graph: AppGraph = application.appGraph
    private val retries = MutableStateFlow(0)
    private val whileVisible: SharingStarted = SharingStarted.WhileSubscribed(KEEP_ALIVE_MS)

    val settings: StateFlow<Settings> = graph.settings.settings

    /** The drivers of the latest race, by team, to choose a favourite and a team colour from. */
    val drivers: StateFlow<LoadState<ForSession<List<Driver>>?>> =
        reloading(retries, graph.online) { graph.repository.calendarSelection() }
            .forSession(retries, graph.online, { it.selection.lastCompletedRace }) { session, _ ->
                graph.repository.drivers(session.key, sessionMaxAge(session, Instant.now())).map { state ->
                    state.mapData { rows ->
                        driversByNumber(rows).values.sortedWith(compareBy<Driver> { it.teamName }.thenBy { it.number })
                    }
                }
            }
            .stateIn(viewModelScope, whileVisible, LoadState.Loading)

    private val stored = MutableStateFlow<Long?>(null)

    /** Null until measured. */
    val savedBytes: StateFlow<Long?> = stored.asStateFlow()

    fun retry() {
        retries.update { it + 1 }
    }

    fun setUserName(name: String) {
        graph.settings.setUserName(name)
    }

    fun setFavouriteDriver(driverNumber: Int) {
        graph.settings.setFavouriteDriver(driverNumber)
    }

    fun setDistanceUnit(unit: DistanceUnit) {
        graph.settings.setDistanceUnit(unit)
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        graph.settings.setTemperatureUnit(unit)
    }

    fun setClockZone(zone: ClockZone) {
        graph.settings.setClockZone(zone)
    }

    fun setSpoilerFree(enabled: Boolean) {
        graph.settings.setSpoilerFree(enabled)
    }

    fun setReminders(enabled: Boolean) {
        graph.settings.setReminders(enabled)
    }

    fun setAccent(hex: String) {
        graph.settings.setAccent(hex)
    }

    fun setFeedMuted(name: String, muted: Boolean) {
        graph.settings.setFeedMuted(name, muted)
    }

    fun measureSavedData() {
        viewModelScope.launch { measure() }
    }

    fun clearSavedData() {
        viewModelScope.launch {
            try {
                graph.store.clear()
                graph.database.openedSessionDao().deleteAll()
            } catch (e: IOException) {
                Log.w(TAG, "cache_clear_failed", e)
            } catch (e: SQLiteException) {
                Log.w(TAG, "recent_clear_failed", e)
            }
            measure()
        }
    }

    private suspend fun measure() {
        stored.value = try {
            graph.store.totalBytes()
        } catch (e: IOException) {
            Log.w(TAG, "cache_size_failed", e)
            null
        }
    }
}
