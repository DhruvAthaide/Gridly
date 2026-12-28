package com.dhruvathaide.gridly.data.net

import io.ktor.client.HttpClient
import io.ktor.client.engine.okhttp.OkHttp
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.plugins.cookies.HttpCookies
import io.ktor.client.plugins.websocket.WebSockets

private const val CONNECT_TIMEOUT_MS = 15_000L
private const val SOCKET_IDLE_TIMEOUT_MS = 30_000L
// Generous on purpose: a slow but progressing download must be allowed to finish.
private const val REQUEST_TIMEOUT_MS = 180_000L
private const val USER_AGENT = "Gridly/1.0 (Android)"

fun createRestHttpClient(): HttpClient = HttpClient(OkHttp) {
    expectSuccess = false
    install(UserAgent) { agent = USER_AGENT }
    install(HttpTimeout) {
        connectTimeoutMillis = CONNECT_TIMEOUT_MS
        socketTimeoutMillis = SOCKET_IDLE_TIMEOUT_MS
        requestTimeoutMillis = REQUEST_TIMEOUT_MS
    }
}

/** A client of its own: a WebSocket idles for longer than the REST timeouts allow. */
fun createLiveHttpClient(): HttpClient = HttpClient(OkHttp) {
    expectSuccess = false
    install(UserAgent) { agent = USER_AGENT }
    install(WebSockets)
    install(HttpCookies)
}
