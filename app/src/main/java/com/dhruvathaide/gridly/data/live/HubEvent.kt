package com.dhruvathaide.gridly.data.live

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException

/** What the live timing hub sends that changes the picture. */
sealed interface HubEvent {
    /** The whole current state of every topic, sent on subscribing. */
    data class Snapshot(val topics: Map<String, JsonElement>) : HubEvent

    /** A change to one topic. */
    data class Update(val topic: String, val patch: JsonElement) : HubEvent
}

/** Null for messages that carry no timing, such as pings and the handshake reply. */
fun parseHubMessage(text: String): HubEvent? {
    val message: JsonObject = Json.parseToJsonElement(text).jsonObject
    message["error"]?.let { throw IOException("F1 live timing hub error: ${it.jsonPrimitive.content}") }
    return when (message["type"]?.jsonPrimitive?.int) {
        1 -> {
            val arguments = message.getValue("arguments").jsonArray
            if (arguments.size < 2) throw IOException("F1 live timing update without data: $text")
            HubEvent.Update(arguments[0].jsonPrimitive.content, arguments[1])
        }
        3 -> HubEvent.Snapshot(message.getValue("result").jsonObject)
        7 -> throw IOException("F1 live timing hub closed the connection: $text")
        else -> null
    }
}
