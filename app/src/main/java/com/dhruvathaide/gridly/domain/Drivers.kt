package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.DriverDto

data class Driver(
    val number: Int,
    val acronym: String,
    val firstName: String,
    val lastName: String,
    val teamName: String,
    /** "RRGGBB", as OpenF1 sends it. */
    val teamColour: String?,
    val headshotUrl: String?
) {
    val fullName: String get() = "$firstName $lastName".trim().ifEmpty { "Driver $number" }
    val shortName: String get() = lastName.ifEmpty { acronym }
}

fun DriverDto.toDriver(): Driver {
    val names: List<String> = fullName.orEmpty().split(" ").filter { it.isNotBlank() }
    val last: String = lastName?.takeIf { it.isNotBlank() } ?: names.drop(1).joinToString(" ")
    return Driver(
        number = driverNumber,
        acronym = nameAcronym?.takeIf { it.isNotBlank() } ?: "$driverNumber",
        firstName = firstName?.takeIf { it.isNotBlank() } ?: names.firstOrNull().orEmpty(),
        lastName = last,
        teamName = teamName.orEmpty(),
        teamColour = teamColour,
        headshotUrl = headshotUrl
    )
}

/** Keyed by car number. With rows from several sessions, the later row wins. */
fun driversByNumber(rows: List<DriverDto>): Map<Int, Driver> =
    rows.associate { it.driverNumber to it.toDriver() }

/** A driver OpenF1 has a result for but no details. */
fun unknownDriver(number: Int): Driver = Driver(number, "$number", "", "", "", null, null)

fun Map<Int, Driver>.driver(number: Int): Driver = this[number] ?: unknownDriver(number)
