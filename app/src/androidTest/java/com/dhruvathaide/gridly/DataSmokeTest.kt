package com.dhruvathaide.gridly

import android.util.Log
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.dhruvathaide.gridly.data.news.NEWS_SOURCES
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.selectSessions
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import java.time.Duration
import java.time.Instant

/** Reads the real services through the app's own objects on a device. */
@RunWith(AndroidJUnit4::class)
class DataSmokeTest {

    private val graph = InstrumentationRegistry.getInstrumentation().targetContext.appGraph

    @Test
    fun sessionsAndStandingsLoadFromOpenF1() = runBlocking {
        val sessions = graph.repository.sessions(2026, Duration.ZERO).last()
        assertTrue("sessions: $sessions", sessions is LoadState.Ready && sessions.data.isNotEmpty())
        val last = checkNotNull(
            selectSessions((sessions as LoadState.Ready).data, Instant.now()).lastCompletedRace
        )
        val standings = graph.repository.championshipDrivers(last.key, Duration.ZERO).last()
        assertTrue("standings: $standings", standings is LoadState.Ready && standings.data.size >= 20)
        assertTrue(graph.store.totalBytes() > 0L)
    }

    @Test
    fun newsLoadsFromTheFeeds() = runBlocking {
        val state = graph.news.news(NEWS_SOURCES, Duration.ZERO).last()
        assertTrue("news: $state", state is LoadState.Ready)
        val digest = (state as LoadState.Ready).data
        Log.i("DataSmokeTest", "news_loaded articles=${digest.articles.size} failed=${digest.failedSources}")
        Log.i("DataSmokeTest", "news_images=${digest.articles.count { it.imageUrl != null }} dated=${digest.articles.count { it.publishedAt != null }}")
        assertTrue("too few articles: ${digest.failedSources}", digest.articles.size >= 40)
    }
}
