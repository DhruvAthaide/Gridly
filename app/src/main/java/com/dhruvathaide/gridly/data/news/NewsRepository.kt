package com.dhruvathaide.gridly.data.news

import android.util.Log
import com.dhruvathaide.gridly.data.cache.ResponseStore
import com.dhruvathaide.gridly.data.cache.StoredResponse
import com.dhruvathaide.gridly.data.net.networkBoundary
import com.dhruvathaide.gridly.data.openf1.userMessage
import com.dhruvathaide.gridly.domain.LoadState
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.io.IOException
import java.time.Duration
import java.time.Instant

data class NewsSource(val name: String, val url: String)

val NEWS_SOURCES: List<NewsSource> = listOf(
    NewsSource("Motorsport", "https://www.motorsport.com/rss/f1/news/"),
    NewsSource("Autosport", "https://www.autosport.com/rss/feed/f1"),
    NewsSource("BBC Sport", "https://feeds.bbci.co.uk/sport/formula1/rss.xml"),
    NewsSource("Crash.net", "https://www.crash.net/rss/f1"),
    NewsSource("PlanetF1", "https://www.planetf1.com/feed")
)

data class NewsDigest(val articles: List<NewsArticle>, val failedSources: List<String>)

private const val TAG = "NewsRepository"
private const val MAX_ARTICLES = 40
private const val RETRY_DELAY_MS = 1_500L

private data class FeedResult(
    val source: NewsSource,
    val articles: List<NewsArticle>?,
    val fetchedAt: Instant?,
    val error: String?
)

class NewsRepository(
    private val http: HttpClient,
    private val store: ResponseStore,
    private val now: () -> Instant
) {
    /** Emits cached headlines at once, then the refreshed ones. One failing source doesn't hide the rest. */
    fun news(sources: List<NewsSource>, maxAge: Duration): Flow<LoadState<NewsDigest>> = flow {
        if (sources.isEmpty()) {
            emit(LoadState.Ready(NewsDigest(emptyList(), emptyList()), now(), isRefreshing = false, refreshError = null))
            return@flow
        }
        val cached: List<FeedResult> = sources.map { readCached(it) }
        val stale: Boolean = cached.any { it.fetchedAt == null || Duration.between(it.fetchedAt, now()) >= maxAge }
        val cachedState: LoadState.Ready<NewsDigest>? = digest(cached, isRefreshing = stale)
        emit(cachedState ?: LoadState.Loading)
        if (!stale) return@flow

        val fresh: List<FeedResult> = coroutineScope {
            cached.map { async { refresh(it) } }.awaitAll()
        }
        emit(
            digest(fresh, isRefreshing = false)
                ?: LoadState.Failed(fresh.firstNotNullOfOrNull { it.error } ?: "No news available.")
        )
    }.flowOn(Dispatchers.IO)

    private fun digest(results: List<FeedResult>, isRefreshing: Boolean): LoadState.Ready<NewsDigest>? {
        val available: List<FeedResult> = results.filter { it.articles != null }
        if (available.isEmpty()) return null
        val articles: List<NewsArticle> = available
            .flatMap { it.articles.orEmpty() }
            .distinctBy { it.title }
            .sortedByDescending { it.publishedAt ?: Instant.EPOCH }
            .take(MAX_ARTICLES)
        val failed: List<String> = results.filter { it.error != null }.map { it.source.name }
        return LoadState.Ready(
            data = NewsDigest(articles, failed),
            asOf = available.mapNotNull { it.fetchedAt }.minOrNull() ?: now(),
            isRefreshing = isRefreshing,
            refreshError = results.firstNotNullOfOrNull { it.error }
        )
    }

    private suspend fun readCached(source: NewsSource): FeedResult {
        return try {
            val stored: StoredResponse = store.read(cacheKey(source))
                ?: return FeedResult(source, null, null, null)
            FeedResult(source, parseRss(stored.body, source.name), stored.fetchedAt, null)
        } catch (e: IOException) {
            Log.w(TAG, "cached_feed_unreadable source=${source.name}", e)
            FeedResult(source, null, null, null)
        }
    }

    private suspend fun refresh(previous: FeedResult): FeedResult {
        val source: NewsSource = previous.source
        return try {
            val body: String = download(source)
            val articles: List<NewsArticle> = parseRss(body, source.name)
            val fetchedAt: Instant = now()
            try {
                store.write(cacheKey(source), null, body, fetchedAt)
            } catch (e: IOException) {
                Log.w(TAG, "cache_write_failed source=${source.name}", e)
            }
            FeedResult(source, articles, fetchedAt, null)
        } catch (e: IOException) {
            Log.w(TAG, "feed_failed source=${source.name} url=${source.url}", e)
            previous.copy(error = e.userMessage())
        }
    }

    private suspend fun download(source: NewsSource): String = try {
        downloadOnce(source)
    } catch (e: IOException) {
        Log.w(TAG, "feed_retry source=${source.name}", e)
        delay(RETRY_DELAY_MS)
        downloadOnce(source)
    }

    private suspend fun downloadOnce(source: NewsSource): String = networkBoundary("RSS ${source.name}") {
        val response: HttpResponse = http.get(source.url)
        if (response.status.value != 200) {
            throw IOException("RSS ${source.url} failed with HTTP ${response.status.value}")
        }
        response.bodyAsText()
    }

    private fun cacheKey(source: NewsSource): String = "rss:${source.url}"
}
