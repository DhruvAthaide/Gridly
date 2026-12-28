package com.dhruvathaide.gridly.data.openf1

import java.time.Instant
import java.time.OffsetDateTime
import java.time.format.DateTimeParseException

/** OpenF1 sends offsets such as "+00:00", which Instant.parse rejects before Java 12. */
fun parseApiInstant(value: String): Instant = OffsetDateTime.parse(value).toInstant()

/** For rows that can be left out of a list when their date is unreadable. */
fun parseApiInstantOrNull(value: String): Instant? = try {
    parseApiInstant(value)
} catch (e: DateTimeParseException) {
    null
}
