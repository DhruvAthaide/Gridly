package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.SessionDto
import com.dhruvathaide.gridly.data.openf1.parseApiInstant
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/** A session with its dates parsed once, so screens never parse text. */
data class Session(
    val key: Int,
    val meetingKey: Int,
    val name: String,
    val type: String,
    val location: String,
    val countryName: String,
    val circuitKey: Int?,
    val circuitName: String,
    val start: Instant,
    val end: Instant,
    val trackOffset: ZoneOffset,
    val year: Int,
    val isCancelled: Boolean
) {
    /** True for Grands Prix and Sprints: both award points. */
    val awardsPoints: Boolean get() = type == "Race"
    val isQualifying: Boolean get() = type == "Qualifying"

    /** "Qatar Grand Prix", "Qatar Sprint", "Qatar Qualifying". */
    val title: String
        get() = "${countryName.ifEmpty { location }} ${if (name == "Race") "Grand Prix" else name}"
}

private val SETTLE_TIME: Duration = Duration.ofDays(1)

enum class SessionPhase { UPCOMING, IN_PROGRESS, FINISHED }

fun Session.phase(now: Instant): SessionPhase = when {
    now.isBefore(start) -> SessionPhase.UPCOMING
    now.isBefore(end) -> SessionPhase.IN_PROGRESS
    else -> SessionPhase.FINISHED
}

fun SessionDto.toSession(): Session = Session(
    key = sessionKey,
    meetingKey = meetingKey,
    name = sessionName,
    type = sessionType,
    location = location.orEmpty(),
    countryName = countryName.orEmpty(),
    circuitKey = circuitKey,
    circuitName = circuitShortName ?: location.orEmpty(),
    start = parseApiInstant(dateStart),
    end = parseApiInstant(dateEnd),
    trackOffset = parseOffset(gmtOffset),
    year = year,
    isCancelled = isCancelled == true
)

/** OpenF1 writes offsets as "04:00:00" or "-05:00:00". */
private fun parseOffset(value: String?): ZoneOffset {
    if (value.isNullOrBlank()) return ZoneOffset.UTC
    val signed: String = if (value.startsWith("-") || value.startsWith("+")) value else "+$value"
    return ZoneOffset.of(signed)
}

data class SessionSelection(
    /** The session in progress, or else the next one. */
    val current: Session?,
    val lastCompleted: Session?,
    /** The last completed Grand Prix or Sprint; standings are taken as of this session. */
    val lastCompletedRace: Session?
)

fun selectSessions(sessions: List<Session>, now: Instant): SessionSelection {
    val held: List<Session> = sessions.filter { !it.isCancelled }.sortedBy { it.start }
    val completed: List<Session> = held.filter { it.phase(now) == SessionPhase.FINISHED }
    return SessionSelection(
        current = held.firstOrNull { it.phase(now) != SessionPhase.FINISHED },
        lastCompleted = completed.lastOrNull(),
        lastCompletedRace = completed.lastOrNull { it.awardsPoints }
    )
}

/**
 * How long stored data for a session stays fresh. Results settle within a day of the flag, after
 * which they never change.
 */
fun sessionMaxAge(session: Session, now: Instant): Duration = when {
    session.phase(now) != SessionPhase.FINISHED -> Duration.ofMinutes(1)
    Duration.between(session.end, now) < SETTLE_TIME -> Duration.ofMinutes(5)
    // Anything stored before the data settled is stale; anything stored later stays fresh.
    else -> Duration.between(session.end.plus(SETTLE_TIME), now)
}

/** A season's calendar changes now and then while it runs; earlier seasons never do. */
fun sessionListMaxAge(year: Int, now: Instant): Duration =
    if (year >= now.atZone(ZoneOffset.UTC).year) Duration.ofHours(6) else Duration.ofDays(30)
