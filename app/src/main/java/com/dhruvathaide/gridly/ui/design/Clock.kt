package com.dhruvathaide.gridly.ui.design

import android.text.format.DateFormat
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.platform.LocalContext
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import kotlinx.coroutines.delay
import java.time.Instant

/** The current time, updated every second while the screen is on show. */
@Composable
fun rememberNow(): Instant {
    val owner = LocalLifecycleOwner.current
    val now: Instant by produceState(initialValue = Instant.now(), owner) {
        owner.repeatOnLifecycle(Lifecycle.State.STARTED) {
            while (true) {
                value = Instant.now()
                delay(1_000L - value.toEpochMilli() % 1_000L)
            }
        }
    }
    return now
}

@Composable
fun is24HourClock(): Boolean = DateFormat.is24HourFormat(LocalContext.current)
