package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.CarDataDto
import com.dhruvathaide.gridly.data.openf1.parseApiInstantOrNull
import java.time.Instant

/** One car data sample, [seconds] into the lap. */
data class TracePoint(
    val seconds: Double,
    val speed: Int?,
    val throttle: Int?,
    val brake: Int?,
    val gear: Int?
)

fun lapTrace(samples: List<CarDataDto>): List<TracePoint> {
    val timed: List<Pair<Instant, CarDataDto>> = samples
        .mapNotNull { sample -> parseApiInstantOrNull(sample.date)?.let { it to sample } }
        .sortedBy { it.first }
    val start: Instant = timed.firstOrNull()?.first ?: return emptyList()
    return timed.map { (time, sample) ->
        TracePoint(
            seconds = (time.toEpochMilli() - start.toEpochMilli()) / 1_000.0,
            speed = sample.speed,
            // The feed overshoots its own range (104 seen for throttle and brake).
            throttle = sample.throttle?.coerceIn(0, 100),
            brake = sample.brake?.coerceIn(0, 100),
            gear = sample.gear
        )
    }
}
