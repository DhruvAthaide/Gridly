package com.dhruvathaide.gridly.data.live

import android.util.Log
import com.dhruvathaide.gridly.domain.LoadState
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import java.io.IOException
import java.time.Instant

private const val TAG = "LiveFeed"

// Before anything has arrived, this many failures in a row are reported to the screen.
private const val MAX_FAILURES_WITHOUT_DATA = 5
private const val MAX_RETRY_SECONDS = 30L

private val TOPICS: List<String> = listOf(
    "Heartbeat", "SessionInfo", "SessionStatus", "TrackStatus", "LapCount", "ExtrapolatedClock",
    "DriverList", "TimingData", "TimingAppData", "RaceControlMessages", "WeatherData", "TeamRadio"
)

/** The hub's topics, each folded into its current state. */
typealias LiveTopics = Map<String, JsonElement>

/** Keeps one connection to live timing for as long as it is collected, reconnecting when it drops. */
class LiveFeed(
    private val client: F1LiveTimingClient,
    private val online: Flow<Boolean>,
    private val now: () -> Instant
) {

    fun topics(): Flow<LoadState<LiveTopics>> = flow {
        var held: LiveTopics = emptyMap()
        var heardAt: Instant? = null
        var failures = 0
        emit(LoadState.Loading)
        while (true) {
            try {
                client.stream(TOPICS).collect { event ->
                    held = when (event) {
                        is HubEvent.Snapshot -> event.topics
                        is HubEvent.Update -> {
                            if (event.topic == "SessionInfo" && changesSession(held, event.patch)) {
                                // Patches for the new session must not land on the old one's state.
                                held = emptyMap()
                                heardAt = null
                                throw IOException("F1 live timing moved to another session")
                            }
                            held + (event.topic to mergeTiming(held[event.topic], event.patch))
                        }
                    }
                    failures = 0
                    val at: Instant = now()
                    heardAt = at
                    emit(LoadState.Ready(held, at, isRefreshing = false, refreshError = null))
                }
            } catch (e: IOException) {
                failures++
                Log.w(TAG, "live_connection_lost failures=$failures", e)
                val at: Instant? = heardAt
                if (at != null) {
                    emit(LoadState.Ready(held, at, isRefreshing = false, refreshError = "Reconnecting to live timing."))
                } else if (failures >= MAX_FAILURES_WITHOUT_DATA) {
                    // Keeps trying: the screen recovers by itself when a later attempt succeeds.
                    emit(LoadState.Failed("Couldn't reach F1 live timing. Gridly keeps trying."))
                }
                awaitRetry(retryDelaySeconds(failures) * 1_000L)
            }
        }
    }

    /** Waits before the next attempt, cutting the wait short when the connection comes back. */
    private suspend fun awaitRetry(millis: Long) {
        withTimeoutOrNull(millis) { online.distinctUntilChanged().drop(1).first { it } }
    }

    private fun retryDelaySeconds(failures: Int): Long =
        (1L shl (failures - 1).coerceIn(0, 5)).coerceAtMost(MAX_RETRY_SECONDS)

    private fun changesSession(held: LiveTopics, patch: JsonElement): Boolean {
        val current: JsonElement? = (held["SessionInfo"] as? JsonObject)?.get("Key")
        val next: JsonElement? = (patch as? JsonObject)?.get("Key")
        return current != null && next != null && current != next
    }
}
