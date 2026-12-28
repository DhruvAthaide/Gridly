package com.dhruvathaide.gridly.domain

import kotlin.math.roundToInt

private const val MILES_PER_KILOMETRE = 0.621371

/** How speeds and distances are shown. [topSpeed] is the ceiling of a speed chart. */
enum class DistanceUnit(
    val speedLabel: String,
    val lengthLabel: String,
    val topSpeed: Float,
    private val perKilometre: Double
) {
    KILOMETRES("km/h", "km", 360f, 1.0),
    MILES("mph", "mi", 225f, MILES_PER_KILOMETRE);

    /** Converts a distance in kilometres, or a speed in km/h. */
    fun fromKilometres(kilometres: Double): Double = kilometres * perKilometre
}

enum class TemperatureUnit(val label: String) {
    CELSIUS("°C"),
    FAHRENHEIT("°F");

    /** "26 °C" or "79 °F". */
    fun format(celsius: Double): String {
        val value: Double = when (this) {
            CELSIUS -> celsius
            FAHRENHEIT -> celsius * 9.0 / 5.0 + 32.0
        }
        return "${value.roundToInt()} $label"
    }
}
