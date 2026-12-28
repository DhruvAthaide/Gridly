package com.dhruvathaide.gridly.domain

/** Lap length in kilometres by OpenF1 circuit key, the one stable identifier a circuit has. */
private val LENGTH_KM: Map<Int, Double> = mapOf(
    2 to 5.891, 4 to 4.381, 6 to 4.909, 7 to 7.004, 9 to 5.513, 10 to 5.278, 12 to 5.543, 14 to 4.309,
    15 to 4.657, 19 to 4.326, 22 to 3.337, 23 to 4.361, 39 to 5.793, 46 to 5.807, 49 to 5.451,
    55 to 4.259, 59 to 5.338, 61 to 4.927, 63 to 5.412, 65 to 4.304, 70 to 5.281, 144 to 6.003,
    147 to 4.653, 149 to 6.174, 150 to 5.419, 151 to 5.412, 152 to 6.201, 153 to 5.416
)

fun circuitLengthKm(circuitKey: Int?): Double? = circuitKey?.let { LENGTH_KM[it] }
