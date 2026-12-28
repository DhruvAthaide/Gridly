package com.dhruvathaide.gridly.domain

import java.time.Instant

/** OpenF1 has no sessions before this season. */
const val FIRST_SEASON: Int = 2023

/** One race weekend or test, with the sessions of it that can be looked back on. */
data class PastEvent(val meetingKey: Int, val title: String, val place: String, val sessions: List<Session>)

/** Finished sessions grouped by weekend, latest weekend first and each weekend in running order. */
fun pastEvents(sessions: List<Session>, now: Instant): List<PastEvent> =
    sessions.filter { !it.isCancelled && it.phase(now) == SessionPhase.FINISHED }
        .sortedBy { it.start }
        .groupBy { it.meetingKey }
        .map { (meetingKey, held) ->
            val first: Session = held.first()
            // Test days are numbered, not named after a session.
            val testing: Boolean = held.all { it.name.startsWith("Day ") }
            val country: String = first.countryName.ifEmpty { first.location }
            PastEvent(
                meetingKey = meetingKey,
                title = if (testing) "$country Testing" else "$country Grand Prix",
                place = first.circuitName,
                sessions = held
            )
        }
        .sortedByDescending { it.sessions.first().start }
