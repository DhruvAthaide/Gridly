package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.ChampionshipDriverDto
import com.dhruvathaide.gridly.data.openf1.ChampionshipTeamDto

data class DriverStanding(
    val position: Int,
    val driver: Driver,
    val points: Double,
    /** Points scored in the race the table was taken after. */
    val pointsGained: Double,
    /** Championship places gained in that race. Negative when places were lost. */
    val placesGained: Int,
    val gapToLeader: Double
)

data class TeamStanding(
    val position: Int,
    val teamName: String,
    val teamColour: String?,
    val points: Double,
    val pointsGained: Double,
    val gapToLeader: Double
)

fun driverStandings(rows: List<ChampionshipDriverDto>, drivers: Map<Int, Driver>): List<DriverStanding> {
    val ranked: List<ChampionshipDriverDto> = rows.filter { it.positionCurrent != null }.sortedBy { it.positionCurrent }
    val leader: Double = ranked.firstOrNull()?.pointsCurrent ?: 0.0
    return ranked.map { row ->
        val position: Int = requireNotNull(row.positionCurrent)
        val points: Double = row.pointsCurrent ?: 0.0
        DriverStanding(
            position = position,
            driver = drivers.driver(row.driverNumber),
            points = points,
            pointsGained = points - (row.pointsStart ?: points),
            placesGained = row.positionStart?.let { it - position } ?: 0,
            gapToLeader = leader - points
        )
    }
}

fun teamStandings(rows: List<ChampionshipTeamDto>, drivers: Map<Int, Driver>): List<TeamStanding> {
    val ranked: List<ChampionshipTeamDto> = rows.filter { it.positionCurrent != null }.sortedBy { it.positionCurrent }
    val leader: Double = ranked.firstOrNull()?.pointsCurrent ?: 0.0
    val colours: Map<String, String?> = drivers.values.associate { it.teamName to it.teamColour }
    return ranked.map { row ->
        val points: Double = row.pointsCurrent ?: 0.0
        TeamStanding(
            position = requireNotNull(row.positionCurrent),
            teamName = row.teamName,
            teamColour = colours[row.teamName],
            points = points,
            pointsGained = points - (row.pointsStart ?: points),
            gapToLeader = leader - points
        )
    }
}

data class Tables(val drivers: List<DriverStanding>, val teams: List<TeamStanding>)

/** Car numbers in the championship table that the given drivers don't cover. */
fun missingDrivers(rows: List<ChampionshipDriverDto>, drivers: Map<Int, Driver>): List<Int> =
    rows.map { it.driverNumber }.filter { it !in drivers }.sorted()
