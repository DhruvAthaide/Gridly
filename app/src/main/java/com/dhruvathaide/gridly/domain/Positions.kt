package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.IntervalDto
import com.dhruvathaide.gridly.data.openf1.LapDto
import com.dhruvathaide.gridly.data.openf1.PositionDto
import com.dhruvathaide.gridly.data.openf1.parseApiInstantOrNull
import java.time.Instant

/** A driver's place at the end of a lap. Lap 0 is the starting order. */
data class LapPosition(val lap: Int, val position: Int)

/** Seconds behind the leader, [minutes] after the first reading of the session. */
data class GapPoint(val minutes: Double, val seconds: Double)

/**
 * The order at the end of each lap, read from OpenF1's position changes. A classified driver ends
 * on the official position, which includes penalties applied after the flag.
 */
fun positionHistory(
    positions: List<PositionDto>,
    laps: List<LapDto>,
    result: List<ResultRow>
): Map<Int, List<LapPosition>> {
    val changes: Map<Int, List<Pair<Instant, Int>>> = positions
        .mapNotNull { row ->
            val time: Instant = parseApiInstantOrNull(row.date) ?: return@mapNotNull null
            row.position?.let { Triple(row.driverNumber, time, it) }
        }
        .groupBy({ it.first }, { it.second to it.third })
        .mapValues { (_, rows) -> rows.sortedBy { it.first } }
    val lapsByDriver: Map<Int, List<LapDto>> = laps.groupBy { it.driverNumber }
    val official: Map<Int, Int?> = result.associate { it.driver.number to it.position }

    return changes.mapValues { (driver, history) ->
        val byLap: List<LapDto> = lapsByDriver[driver].orEmpty().sortedBy { it.lapNumber }
        val atLapEnd: List<LapPosition> = byLap.mapNotNull { lap ->
            val end: Instant = lapEnd(lap, byLap) ?: return@mapNotNull null
            val position: Int = history.lastOrNull { !it.first.isAfter(end) }?.second ?: return@mapNotNull null
            LapPosition(lap.lapNumber, position)
        }
        val points: List<LapPosition> = listOf(LapPosition(0, history.first().second)) + atLapEnd
        val finalPosition: Int? = official[driver]
        if (finalPosition == null || atLapEnd.isEmpty()) points
        else points.dropLast(1) + points.last().copy(position = finalPosition)
    }
}

/** When a lap ended: the next lap's start, or this one's start plus its time. */
private fun lapEnd(lap: LapDto, driverLaps: List<LapDto>): Instant? {
    val next: String? = driverLaps.firstOrNull { it.lapNumber == lap.lapNumber + 1 }?.dateStart
    if (next != null) return parseApiInstantOrNull(next)
    val start: Instant = lap.dateStart?.let(::parseApiInstantOrNull) ?: return null
    val duration: Double = lap.lapDuration ?: return null
    return start.plusMillis((duration * 1_000).toLong())
}

/**
 * One driver's gap to the leader over time. Readings given as text ("+1 LAP") have no value in
 * seconds and are left out.
 */
fun gapSeries(intervals: List<IntervalDto>, origin: Instant): List<GapPoint> =
    intervals.mapNotNull { row ->
        val seconds: Double = row.gapToLeader?.toDoubleOrNull() ?: return@mapNotNull null
        val time: Instant = parseApiInstantOrNull(row.date) ?: return@mapNotNull null
        GapPoint((time.toEpochMilli() - origin.toEpochMilli()) / 60_000.0, seconds)
    }.sortedBy { it.minutes }
