package com.dhruvathaide.gridly.domain

/**
 * Each driver's gap to the race leader, in seconds, at each lap seen. The feed has no history, so this
 * is gathered while the app is connected.
 */
data class GapLog(val sessionKey: Int, val gaps: Map<Int, Map<Int, Float>>)

val EMPTY_GAP_LOG = GapLog(sessionKey = 0, gaps = emptyMap())

/** This log with the board's gaps added. A board from another session starts a new log. */
fun GapLog.record(board: LiveBoard): GapLog {
    val kept: Map<Int, Map<Int, Float>> = if (board.sessionKey == sessionKey) gaps else emptyMap()
    if (!board.isRace) return GapLog(board.sessionKey, kept)
    val seen: Map<Int, Map<Int, Float>> = board.rows.mapNotNull { row ->
        val lap: Int = row.laps?.takeIf { it > 0 } ?: return@mapNotNull null
        val seconds: Float = gapSeconds(row) ?: return@mapNotNull null
        val number: Int = row.driver.number
        number to kept[number].orEmpty() + (lap to seconds)
    }.toMap()
    return GapLog(board.sessionKey, kept + seen)
}

/** Null for a lapped or retired car, whose gap isn't a time. */
private fun gapSeconds(row: LiveDriver): Float? = when {
    row.isOut -> null
    row.position == 1 -> 0f
    else -> row.gap.removePrefix("+").toFloatOrNull()
}
