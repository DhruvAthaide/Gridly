package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.RaceControlDto
import com.dhruvathaide.gridly.data.openf1.parseApiInstantOrNull
import java.time.Instant

enum class FlagKind { GREEN, YELLOW, RED, BLUE, CHEQUERED, SAFETY_CAR, PENALTY, NOTE }

data class ControlMessage(val time: Instant, val lap: Int?, val kind: FlagKind, val text: String)

data class ControlSummary(val safetyCars: Int, val virtualSafetyCars: Int, val redFlags: Int)

/** Newest first. */
fun controlMessages(rows: List<RaceControlDto>): List<ControlMessage> =
    rows.mapNotNull { row ->
        val text: String = row.message?.takeIf { it.isNotBlank() } ?: return@mapNotNull null
        val time: Instant = parseApiInstantOrNull(row.date) ?: return@mapNotNull null
        ControlMessage(time, row.lapNumber, flagKind(row), text)
    }.sortedByDescending { it.time }

fun controlSummary(rows: List<RaceControlDto>): ControlSummary {
    val deployments: List<String> = rows.mapNotNull { it.message?.uppercase() }.filter { "DEPLOYED" in it }
    val virtual: Int = deployments.count { "VIRTUAL SAFETY CAR" in it || "VSC" in it }
    return ControlSummary(
        safetyCars = deployments.count { "SAFETY CAR" in it && "VIRTUAL" !in it },
        virtualSafetyCars = virtual,
        redFlags = rows.count { it.flag == "RED" && it.scope == "Track" }
    )
}

private fun flagKind(row: RaceControlDto): FlagKind {
    val message: String = row.message.orEmpty().uppercase()
    return when {
        row.category == "SafetyCar" -> FlagKind.SAFETY_CAR
        "PENALTY" in message -> FlagKind.PENALTY
        row.flag == "RED" -> FlagKind.RED
        row.flag == "YELLOW" || row.flag == "DOUBLE YELLOW" || row.flag == "BLACK AND WHITE" -> FlagKind.YELLOW
        row.flag == "GREEN" || row.flag == "CLEAR" -> FlagKind.GREEN
        row.flag == "BLUE" -> FlagKind.BLUE
        row.flag == "CHEQUERED" -> FlagKind.CHEQUERED
        else -> FlagKind.NOTE
    }
}
