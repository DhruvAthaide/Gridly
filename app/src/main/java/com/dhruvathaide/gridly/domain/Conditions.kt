package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.WeatherDto

/** The typical weather over a session. */
data class Conditions(val airCelsius: Double?, val trackCelsius: Double?, val humidityPercent: Double?, val rained: Boolean)

fun conditionsOf(rows: List<WeatherDto>): Conditions? {
    if (rows.isEmpty()) return null
    return Conditions(
        airCelsius = mean(rows.mapNotNull { it.airTemperature }),
        trackCelsius = mean(rows.mapNotNull { it.trackTemperature }),
        humidityPercent = mean(rows.mapNotNull { it.humidity }),
        rained = rows.any { (it.rainfall ?: 0.0) > 0.0 }
    )
}

private fun mean(values: List<Double>): Double? = values.takeIf { it.isNotEmpty() }?.average()
