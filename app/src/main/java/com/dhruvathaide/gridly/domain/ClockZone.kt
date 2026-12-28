package com.dhruvathaide.gridly.domain

import java.time.ZoneId
import java.time.ZoneOffset

/** Whose clock session times are shown on. */
enum class ClockZone(val label: String, val shortLabel: String) {
    YOURS("Your time", "My time"),
    TRACK("Track time", "Track");

    fun zone(trackOffset: ZoneOffset): ZoneId = when (this) {
        YOURS -> ZoneId.systemDefault()
        TRACK -> trackOffset
    }
}
