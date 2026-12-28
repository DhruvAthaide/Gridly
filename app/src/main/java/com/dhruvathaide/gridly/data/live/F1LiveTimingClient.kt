package com.dhruvathaide.gridly.data.live

import com.dhruvathaide.gridly.data.net.networkBoundary
import io.ktor.client.HttpClient
import io.ktor.client.plugins.websocket.webSocket
import io.ktor.client.request.post
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsText
import io.ktor.http.encodeURLParameter
import io.ktor.websocket.Frame
import io.ktor.websocket.readText
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.channelFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException

private const val SEPARATOR = '\u001E'
private const val HANDSHAKE = """{"protocol":"json","version":1}"""
private const val PING = """{"type":6}"""
private const val PING_INTERVAL_MS = 15_000L

// The hub pings about every 15 s, so this much silence means the socket is dead.
private const val IDLE_TIMEOUT_MS = 45_000L

/** Anonymous connection to F1's live timing hub. Every failure surfaces as an IOException. */
class F1LiveTimingClient(private val client: HttpClient, private val baseUrl: String) {

    /** Runs until the connection fails; it never completes normally. */
    fun stream(topics: List<String>): Flow<HubEvent> = channelFlow {
        networkBoundary("F1 live timing") {
            val token: String = negotiate()
            val socketUrl: String = baseUrl.replaceFirst("http", "ws") + "?id=" + token.encodeURLParameter()
            client.webSocket(socketUrl) {
                send(Frame.Text(HANDSHAKE + SEPARATOR))
                send(Frame.Text(subscribeMessage(topics) + SEPARATOR))
                val keepAlive: Job = launch {
                    while (isActive) {
                        delay(PING_INTERVAL_MS)
                        send(Frame.Text(PING + SEPARATOR))
                    }
                }
                while (true) {
                    val received = withTimeoutOrNull(IDLE_TIMEOUT_MS) { incoming.receiveCatching() }
                        ?: throw IOException("F1 live timing sent nothing for $IDLE_TIMEOUT_MS ms")
                    val frame: Frame = received.getOrNull() ?: break
                    if (frame !is Frame.Text) continue
                    frame.readText()
                        .split(SEPARATOR)
                        .filter { it.isNotEmpty() }
                        .mapNotNull(::parseHubMessage)
                        .forEach { this@channelFlow.send(it) }
                }
                keepAlive.cancel()
            }
            throw IOException("F1 live timing socket closed")
        }
    }

    private suspend fun negotiate(): String {
        val response: HttpResponse = client.post("$baseUrl/negotiate?negotiateVersion=1")
        val body: String = response.bodyAsText()
        if (response.status.value != 200) {
            throw IOException("F1 live timing negotiate failed with HTTP ${response.status.value}: ${body.take(200)}")
        }
        return Json.parseToJsonElement(body).jsonObject["connectionToken"]?.jsonPrimitive?.content
            ?: throw IOException("F1 live timing negotiate reply had no token: ${body.take(200)}")
    }

    private fun subscribeMessage(topics: List<String>): String = buildJsonObject {
        put("type", JsonPrimitive(1))
        put("invocationId", JsonPrimitive("0"))
        put("target", JsonPrimitive("Subscribe"))
        put("arguments", JsonArray(listOf(JsonArray(topics.map { JsonPrimitive(it) }))))
    }.toString()
}
