package com.dhruvathaide.gridly.data.live

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import java.io.IOException

private val CONTROL_KEYS: Set<String> = setOf("_kf", "_deleted")

/** Applies one feed patch to the current state and returns a new value. */
fun mergeTiming(current: JsonElement?, patch: JsonElement): JsonElement = when {
    patch !is JsonObject -> patch
    current is JsonArray -> mergeIntoArray(current, patch)
    else -> mergeIntoObject(current as? JsonObject ?: JsonObject(emptyMap()), patch)
}

private fun mergeIntoObject(current: JsonObject, patch: JsonObject): JsonObject {
    val deleted: Set<String> = deletedKeys(patch)
    val updates: Map<String, JsonElement> = patch
        .filterKeys { it !in CONTROL_KEYS }
        .mapValues { (key, value) -> mergeTiming(current[key], value) }
    return JsonObject(current.filterKeys { it !in deleted } + updates)
}

/** The hub patches an array with an object keyed by index. */
private fun mergeIntoArray(current: JsonArray, patch: JsonObject): JsonArray {
    val updates: Map<Int, JsonElement> = patch
        .filterKeys { it !in CONTROL_KEYS }
        .mapKeys { index(it.key) }
    val deleted: Set<Int> = deletedKeys(patch).map(::index).toSet()
    val size: Int = maxOf(current.size, (updates.keys.maxOrNull() ?: -1) + 1)
    val merged: List<JsonElement> = List(size) { position ->
        val existing: JsonElement? = current.getOrNull(position)
        updates[position]?.let { mergeTiming(existing, it) } ?: existing ?: JsonNull
    }
    return JsonArray(merged.filterIndexed { position, _ -> position !in deleted })
}

private fun index(key: String): Int =
    key.toIntOrNull()?.takeIf { it >= 0 } ?: throw IOException("F1 live timing patched a list with key \"$key\"")

private fun deletedKeys(patch: JsonObject): Set<String> =
    (patch["_deleted"] as? JsonArray)?.map { it.jsonPrimitive.content }?.toSet() ?: emptySet()
