package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.StintDto

enum class Compound { SOFT, MEDIUM, HARD, INTERMEDIATE, WET, UNKNOWN }

data class StintBar(val compound: Compound, val startLap: Int, val endLap: Int, val tyreAgeAtStart: Int) {
    val laps: Int get() = endLap - startLap + 1
}

data class StrategyRow(val driver: Driver, val position: Int?, val stints: List<StintBar>) {
    val stops: Int get() = (stints.size - 1).coerceAtLeast(0)
}

fun compoundOf(name: String?): Compound =
    Compound.entries.firstOrNull { it.name == name?.uppercase() } ?: Compound.UNKNOWN

/**
 * One row per driver who has stints, in finishing order. Without a result (a session still running)
 * the rows are ordered by car number.
 */
fun strategyRows(stints: List<StintDto>, result: List<ResultRow>, drivers: Map<Int, Driver>): List<StrategyRow> {
    val byDriver: Map<Int, List<StintBar>> = stints.groupBy { it.driverNumber }.mapValues { (_, rows) ->
        rows.sortedBy { it.stintNumber }.mapNotNull(::stintBar)
    }.filterValues { it.isNotEmpty() }

    val finishing: List<Int> = result.map { it.driver.number }.filter { it in byDriver }
    val others: List<Int> = (byDriver.keys - finishing.toSet()).sorted()
    val positions: Map<Int, Int?> = result.associate { it.driver.number to it.position }
    return (finishing + others).map { number ->
        StrategyRow(drivers.driver(number), positions[number], byDriver.getValue(number))
    }
}

/** Null for a stint OpenF1 reports without a usable lap range. */
private fun stintBar(stint: StintDto): StintBar? {
    val start: Int = stint.lapStart ?: return null
    val end: Int = stint.lapEnd ?: start
    if (end < start) return null
    return StintBar(compoundOf(stint.compound), start, end, stint.tyreAgeAtStart ?: 0)
}
