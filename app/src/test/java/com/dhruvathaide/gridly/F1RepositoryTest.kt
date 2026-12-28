package com.dhruvathaide.gridly

import com.dhruvathaide.gridly.data.F1Repository
import com.dhruvathaide.gridly.data.cache.ResponseStore
import com.dhruvathaide.gridly.data.cache.StoredResponse
import com.dhruvathaide.gridly.data.openf1.DriverDto
import com.dhruvathaide.gridly.data.openf1.OpenF1Client
import com.dhruvathaide.gridly.data.openf1.RateLimiter
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.sessionMaxAge
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpResponseData
import io.ktor.http.HttpStatusCode
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

private class MemoryStore : ResponseStore {
    val entries: MutableMap<String, StoredResponse> = mutableMapOf()
    override suspend fun read(requestKey: String): StoredResponse? = entries[requestKey]
    override suspend fun write(requestKey: String, sessionKey: Int?, body: String, fetchedAt: Instant) {
        entries[requestKey] = StoredResponse(body, fetchedAt)
    }

    override suspend fun totalBytes(): Long = entries.values.sumOf { it.body.length.toLong() }
    override suspend fun clear(): Unit = entries.clear()
}

private typealias Reply = MockRequestHandleScope.() -> HttpResponseData

private fun reply(status: HttpStatusCode, body: String): Reply = { respond(body, status) }

class F1RepositoryTest {

    private val drivers: String = fixture("2026_race/drivers.json")

    /** Serves [replies] in order, repeating the last one. Counts the requests made. */
    private fun repository(store: ResponseStore, calls: MutableList<String>, vararg replies: Reply): F1Repository {
        val engine = MockEngine { request ->
            calls.add(request.url.toString())
            replies[minOf(calls.size, replies.size) - 1](this)
        }
        var clock = 0L
        val limiter = RateLimiter(100, 1_000) {
            clock += 10L
            clock
        }
        return F1Repository(OpenF1Client(HttpClient(engine), "https://example.test/v1", limiter), store) {
            Instant.parse("2026-12-28T12:00:00Z")
        }
    }

    private suspend fun load(repository: F1Repository, maxAge: Duration): List<LoadState<List<DriverDto>>> =
        repository.drivers(11436, maxAge).toList()

    @Test
    fun `a rate limited request is retried and then stored`() = runTest {
        val store = MemoryStore()
        val calls = mutableListOf<String>()
        val repository = repository(store, calls, reply(HttpStatusCode.TooManyRequests, "slow down"), reply(HttpStatusCode.OK, drivers))

        val states = load(repository, Duration.ofDays(1))

        assertEquals(LoadState.Loading, states.first())
        assertTrue(states.last() is LoadState.Ready)
        assertEquals(2, calls.size)
        assertEquals(1, store.entries.size)

        // A second read is served from storage without another request.
        load(repository, Duration.ofDays(1))
        assertEquals(2, calls.size)
    }

    @Test
    fun `no results is an empty list, not an error`() = runTest {
        val calls = mutableListOf<String>()
        val repository = repository(MemoryStore(), calls, reply(HttpStatusCode.NotFound, """{"detail":"No results found."}"""))

        val last = load(repository, Duration.ofDays(1)).last()

        assertEquals(emptyList<DriverDto>(), (last as LoadState.Ready).data)
        assertEquals(1, calls.size)
    }

    @Test
    fun `a sign-in page is reported and never cached`() = runTest {
        val store = MemoryStore()
        val repository = repository(store, mutableListOf(), reply(HttpStatusCode.OK, "<html>Sign in to Wi-Fi</html>"))

        val last = load(repository, Duration.ofDays(1)).last()

        assertTrue(last is LoadState.Failed)
        assertTrue(store.entries.isEmpty())
    }

    @Test
    fun `stored data survives a failed refresh`() = runTest {
        val store = MemoryStore()
        load(repository(store, mutableListOf(), reply(HttpStatusCode.OK, drivers)), Duration.ZERO)
        val offline = repository(store, mutableListOf(), { throw IOException("offline") })

        val last = load(offline, Duration.ZERO).last() as LoadState.Ready

        assertTrue(last.data.isNotEmpty())
        assertTrue(last.refreshError != null)
    }

    @Test
    fun `a calendar still loads when the meeting names fail`() = runTest {
        val engine = MockEngine { request ->
            if (request.url.encodedPath.endsWith("/meetings")) respond("down", HttpStatusCode.InternalServerError)
            else respond(fixture("sessions_2026.json"), HttpStatusCode.OK)
        }
        var clock = 0L
        val limiter = RateLimiter(100, 1_000) {
            clock += 10L
            clock
        }
        val repository = F1Repository(OpenF1Client(HttpClient(engine), "https://example.test/v1", limiter), MemoryStore()) {
            Instant.parse("2026-12-28T12:00:00Z")
        }

        val last = repository.sessions(2026, Duration.ofDays(1)).toList().last() as LoadState.Ready

        assertTrue(last.data.all { it.meetingName.endsWith("Grand Prix") || it.meetingName == "Testing" })
        assertTrue(last.refreshError != null)
    }

    @Test
    fun `data stored during a session is downloaded again after it`() = runTest {
        val store = MemoryStore()
        val calls = mutableListOf<String>()
        val repository = repository(store, calls, reply(HttpStatusCode.OK, drivers))
        val now = Instant.parse("2026-12-28T12:00:00Z")
        val session = session(start = now.minus(Duration.ofDays(2)), end = now.minus(Duration.ofDays(2)).plusSeconds(7200))
        store.write("drivers?session_key=11436", 11436, drivers, session.start.plusSeconds(3600))

        load(repository, sessionMaxAge(session, now))

        assertEquals(1, calls.size)
    }

    private fun session(start: Instant, end: Instant): Session = Session(
        key = 11436, meetingKey = 1302, meetingName = "Abu Dhabi Grand Prix", name = "Race", type = "Race", location = "Yas Island",
        countryName = "United Arab Emirates", circuitKey = 70, circuitName = "Yas Marina Circuit",
        start = start, end = end, trackOffset = ZoneOffset.ofHours(4), year = 2026, isCancelled = false
    )
}
