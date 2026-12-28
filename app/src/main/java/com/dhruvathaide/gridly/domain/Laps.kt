package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.LapDto
import com.dhruvathaide.gridly.data.openf1.parseApiInstantOrNull
import java.time.Instant

/** Laps slower than the median by more than this are pit, safety car or problem laps. */
private const val RACING_LIMIT = 1.07

/** The time span of one lap, as OpenF1's date filters take it. */
data class LapWindow(val from: String, val to: String)

fun fastestLap(laps: List<LapDto>): LapDto? =
    laps.filter { it.lapDuration != null && it.isPitOutLap != true }.minByOrNull { requireNotNull(it.lapDuration) }

/** The best time through each of the three sectors. */
fun bestSectors(laps: List<LapDto>): List<Double?> = listOf(
    laps.mapNotNull { it.sector1 }.minOrNull(),
    laps.mapNotNull { it.sector2 }.minOrNull(),
    laps.mapNotNull { it.sector3 }.minOrNull()
)

/** Null when OpenF1 has no start or duration for the lap, or a start the app can't read. */
fun lapWindow(lap: LapDto): LapWindow? {
    val start: String = lap.dateStart ?: return null
    val duration: Double = lap.lapDuration ?: return null
    val from: Instant = parseApiInstantOrNull(start) ?: return null
    return LapWindow(from.toString(), from.plusMillis((duration * 1_000).toLong()).toString())
}

/** In practice and qualifying only laps within 107% of the best are flying laps; the rest set the tyres up. */
fun flyingLapLimit(times: List<Double>): Double? = times.minOrNull()?.let { it * RACING_LIMIT }

/** The highest lap time worth keeping on a chart's axis, so that slow laps don't flatten the rest. */
fun racingLimit(times: List<Double>): Double? {
    if (times.isEmpty()) return null
    val median: Double = times.sorted()[times.size / 2]
    return minOf(times.max(), median * RACING_LIMIT)
}
