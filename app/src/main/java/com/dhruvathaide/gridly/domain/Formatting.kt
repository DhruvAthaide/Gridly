package com.dhruvathaide.gridly.domain

import java.time.Duration
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter
import java.util.Locale
import kotlin.math.roundToLong

/** How long ago something happened, short enough for a list row. */
fun ageLabel(from: Instant, now: Instant): String {
    val minutes: Long = Duration.between(from, now).toMinutes()
    return when {
        minutes < 1L -> "now"
        minutes < 60L -> "${minutes}m ago"
        minutes < 24L * 60L -> "${minutes / 60L}h ago"
        minutes < 7L * 24L * 60L -> "${minutes / (24L * 60L)}d ago"
        else -> "${minutes / (7L * 24L * 60L)}w ago"
    }
}

/** "1:34.265", "34.265" or "1:27:36.635". */
fun formatDuration(seconds: Double): String {
    val millis: Long = (seconds * 1_000).roundToLong()
    val hours: Long = millis / 3_600_000
    val minutes: Long = millis / 60_000 % 60
    val rest: String = String.format(Locale.US, "%06.3f", millis % 60_000 / 1_000.0)
    return when {
        hours > 0 -> String.format(Locale.US, "%d:%02d:%s", hours, minutes, rest)
        minutes > 0 -> "$minutes:$rest"
        else -> String.format(Locale.US, "%.3f", millis / 1_000.0)
    }
}

fun formatGap(seconds: Double): String = String.format(Locale.US, "+%.3f", seconds)

/** Championship points: whole numbers, except after a shortened race. */
fun formatPoints(points: Double): String =
    if (points == points.roundToLong().toDouble()) "${points.roundToLong()}" else String.format(Locale.US, "%.1f", points)

/** "Sun 6 Dec" in the given zone. */
fun formatDay(instant: Instant, zone: ZoneId): String =
    DateTimeFormatter.ofPattern("EEE d MMM", Locale.getDefault()).format(instant.atZone(zone))

/** "14:00" or "2:00 PM", following the device's clock setting. */
fun formatClock(instant: Instant, zone: ZoneId, is24Hour: Boolean): String =
    DateTimeFormatter.ofPattern(if (is24Hour) "HH:mm" else "h:mm a", Locale.getDefault()).format(instant.atZone(zone))

data class Countdown(val days: Long, val hours: Long, val minutes: Long, val seconds: Long)

fun countdown(now: Instant, target: Instant): Countdown {
    val left: Long = Duration.between(now, target).seconds.coerceAtLeast(0)
    return Countdown(left / 86_400, left / 3_600 % 24, left / 60 % 60, left % 60)
}
