package com.dhruvathaide.gridly.widget

import android.util.AtomicFile
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import java.io.File
import java.io.FileOutputStream
import java.io.IOException

private const val TAG = "WidgetStore"

private val json = Json { ignoreUnknownKeys = true }

/** Connector for the saved widget snapshot. */
class WidgetStore(file: File) {
    private val atomic = AtomicFile(file)
    private val state = MutableStateFlow(read())
    val snapshot: StateFlow<WidgetSnapshot> = state.asStateFlow()

    @Synchronized
    fun update(change: (WidgetSnapshot) -> WidgetSnapshot) {
        val next: WidgetSnapshot = change(state.value)
        write(next)
        state.value = next
    }

    private fun read(): WidgetSnapshot {
        if (!atomic.baseFile.exists()) return EMPTY_SNAPSHOT
        return try {
            json.decodeFromString(WidgetSnapshot.serializer(), atomic.readFully().decodeToString())
        } catch (e: IOException) {
            Log.w(TAG, "snapshot_unreadable", e)
            EMPTY_SNAPSHOT
        } catch (e: SerializationException) {
            // Written by another version of the app. The next refresh replaces it.
            Log.w(TAG, "snapshot_unreadable", e)
            EMPTY_SNAPSHOT
        }
    }

    private fun write(snapshot: WidgetSnapshot) {
        val bytes: ByteArray = json.encodeToString(WidgetSnapshot.serializer(), snapshot).encodeToByteArray()
        val stream: FileOutputStream = atomic.startWrite()
        try {
            stream.write(bytes)
        } catch (e: IOException) {
            atomic.failWrite(stream)
            throw e
        }
        atomic.finishWrite(stream)
    }
}
