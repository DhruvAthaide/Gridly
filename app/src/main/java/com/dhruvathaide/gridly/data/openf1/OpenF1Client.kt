package com.dhruvathaide.gridly.data.openf1

import android.util.Log
import com.dhruvathaide.gridly.data.net.networkBoundary
import io.ktor.client.HttpClient
import io.ktor.client.request.get
import io.ktor.client.request.parameter
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.client.statement.request
import io.ktor.http.HttpHeaders
import kotlinx.coroutines.delay
import java.io.IOException
import java.net.ConnectException
import java.net.UnknownHostException

data class QueryParam(val name: String, val value: String)

private const val TAG = "OpenF1"
private const val MAX_ATTEMPTS = 3
private const val RETRY_DELAY_MS = 2_000L
private const val RATE_LIMITED_DELAY_MS = 10_000L
private const val MAX_ERROR_BODY = 500

/** Connector for the OpenF1 REST API. Returns raw JSON so callers can cache exactly what arrived. */
class OpenF1Client(
    private val http: HttpClient,
    private val baseUrl: String,
    private val limiter: RateLimiter
) {
    suspend fun getJson(path: String, query: List<QueryParam>): String {
        var attempt = 1
        while (true) {
            try {
                return requestOnce(path, query)
            } catch (e: IOException) {
                if (!isRetryable(e) || attempt == MAX_ATTEMPTS) throw e
                Log.w(TAG, "request_retry path=$path attempt=$attempt", e)
                delay(retryDelayMs(e, attempt))
                attempt++
            }
        }
    }

    private suspend fun requestOnce(path: String, query: List<QueryParam>): String {
        val slot: Long = limiter.acquire()
        return try {
            send(path, query)
        } catch (e: UnknownHostException) {
            // Offline: nothing reached the server, so it doesn't count against the rate limit.
            limiter.release(slot)
            throw e
        } catch (e: ConnectException) {
            limiter.release(slot)
            throw e
        }
    }

    private suspend fun send(path: String, query: List<QueryParam>): String =
        networkBoundary("OpenF1 /$path") {
            val response: HttpResponse = http.get("$baseUrl/$path") {
                query.forEach { parameter(it.name, it.value) }
            }
            val status: Int = response.status.value
            val body: String = response.bodyAsText()
            when {
                status == 200 -> body
                // OpenF1 answers 404 "No results found" for a valid query with no rows.
                status == 404 && body.contains("No results found") -> "[]"
                else -> throw OpenF1HttpException(
                    url = response.request.url.toString(),
                    status = status,
                    body = body.take(MAX_ERROR_BODY),
                    retryAfterSeconds = response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()
                )
            }
        }

    private fun isRetryable(error: IOException): Boolean = when (error) {
        is OpenF1HttpException -> error.status == 429 || error.status >= 500
        else -> true
    }

    private fun retryDelayMs(error: IOException, attempt: Int): Long = when {
        error is OpenF1HttpException && error.retryAfterSeconds != null -> error.retryAfterSeconds * 1_000L
        error is OpenF1HttpException && error.status == 429 -> RATE_LIMITED_DELAY_MS * attempt
        else -> RETRY_DELAY_MS * attempt
    }
}
