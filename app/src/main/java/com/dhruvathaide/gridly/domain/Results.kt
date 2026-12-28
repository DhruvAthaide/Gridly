package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.SessionResultDto
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.doubleOrNull

enum class FinishStatus { CLASSIFIED, DNF, DNS, DSQ }

data class ResultRow(
    /** Null when the driver wasn't classified. */
    val position: Int?,
    val driver: Driver,
    val status: FinishStatus,
    val laps: Int?,
    val points: Double,
    /** The winner's race time or pole lap, then each driver's gap to it. */
    val time: String
)

/** Classified drivers in finishing order, then the rest by distance covered. */
fun raceResult(rows: List<SessionResultDto>, drivers: Map<Int, Driver>): List<ResultRow> =
    rows.sortedWith(
        compareBy<SessionResultDto> { it.position ?: Int.MAX_VALUE }.thenByDescending { it.numberOfLaps ?: 0 }
    ).map { row ->
        val status: FinishStatus = when {
            row.dsq == true -> FinishStatus.DSQ
            row.dns == true -> FinishStatus.DNS
            row.dnf == true -> FinishStatus.DNF
            else -> FinishStatus.CLASSIFIED
        }
        ResultRow(
            position = row.position,
            driver = drivers.driver(row.driverNumber),
            status = status,
            laps = row.numberOfLaps,
            points = row.points ?: 0.0,
            time = if (status == FinishStatus.CLASSIFIED) resultTime(row) else status.name
        )
    }

private fun resultTime(row: SessionResultDto): String {
    val gap: JsonPrimitive? = lastValue(row.gapToLeader)
    val duration: Double? = lastValue(row.duration)?.doubleOrNull
    val gapSeconds: Double? = gap?.doubleOrNull
    return when {
        row.position == 1 -> duration?.let(::formatDuration).orEmpty()
        gapSeconds != null -> formatGap(gapSeconds)
        else -> gap?.contentOrNull.orEmpty()
    }
}

/** Qualifying sends one value per segment; the last one set is the one that counts. */
private fun lastValue(element: JsonElement?): JsonPrimitive? = when (element) {
    is JsonArray -> element.filterIsInstance<JsonPrimitive>().lastOrNull { it.contentOrNull != null }
    is JsonPrimitive -> element.takeIf { it.contentOrNull != null }
    else -> null
}
