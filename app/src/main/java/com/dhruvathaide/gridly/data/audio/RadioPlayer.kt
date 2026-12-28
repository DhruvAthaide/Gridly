package com.dhruvathaide.gridly.data.audio

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.media.MediaPlayer
import android.util.Log
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.IOException

private const val TAG = "RadioPlayer"

enum class PlaybackStatus { LOADING, PLAYING, FAILED }

data class Playback(val url: String, val status: PlaybackStatus)

/** Connector for the system player: streams one team radio clip at a time. */
class RadioPlayer(context: Context) {
    private val audio: AudioManager? = context.applicationContext.getSystemService(AudioManager::class.java)
    private val attributes: AudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_MEDIA)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()
    private val focus: AudioFocusRequest = AudioFocusRequest.Builder(AudioManager.AUDIOFOCUS_GAIN_TRANSIENT)
        .setAudioAttributes(attributes)
        .setOnAudioFocusChangeListener { change -> if (change < 0) stop() }
        .build()
    private var player: MediaPlayer? = null

    private val state = MutableStateFlow<Playback?>(null)
    /** Null while nothing is loading, playing or failed. */
    val playback: StateFlow<Playback?> = state.asStateFlow()

    /** Starts [url], or stops it if it is the clip already loading or playing. */
    fun toggle(url: String) {
        val current: Playback? = state.value
        stop()
        if (current?.url == url && current.status != PlaybackStatus.FAILED) return
        start(url)
    }

    fun stop() {
        player?.release()
        player = null
        audio?.abandonAudioFocusRequest(focus)
        state.value = null
    }

    private fun start(url: String) {
        state.value = Playback(url, PlaybackStatus.LOADING)
        val next = MediaPlayer()
        player = next
        next.setAudioAttributes(attributes)
        next.setOnPreparedListener {
            audio?.requestAudioFocus(focus)
            it.start()
            state.value = Playback(url, PlaybackStatus.PLAYING)
        }
        next.setOnCompletionListener { stop() }
        next.setOnErrorListener { _, what, extra ->
            Log.w(TAG, "playback_failed url=$url what=$what extra=$extra")
            fail(url)
            true
        }
        try {
            next.setDataSource(url)
            next.prepareAsync()
        } catch (e: IOException) {
            Log.w(TAG, "playback_failed url=$url", e)
            fail(url)
        } catch (e: IllegalArgumentException) {
            Log.w(TAG, "playback_url_rejected url=$url", e)
            fail(url)
        }
    }

    private fun fail(url: String) {
        stop()
        state.value = Playback(url, PlaybackStatus.FAILED)
    }
}
