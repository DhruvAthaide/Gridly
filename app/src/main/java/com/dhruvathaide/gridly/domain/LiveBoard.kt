package com.dhruvathaide.gridly.domain

import com.dhruvathaide.gridly.data.openf1.RaceControlDto
import com.dhruvathaide.gridly.data.openf1.parseApiInstantOrNull
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import java.time.Duration
import java.time.Instant
import java.time.ZoneOffset

/** Where the session is, as the feed itself reports it. */
enum class LiveStatus(val label: String) {
    NOT_RUNNING("Waiting"),
    RUNNING("Live"),
    SUSPENDED("Suspended"),
    FINISHED("Chequered flag");

    /** True while cars may still go out, whatever the timetable says. */
    val isOngoing: Boolean get() = this == RUNNING || this == SUSPENDED
}

/** The flag or safety car in force. */
enum class TrackCondition(val label: String, val kind: FlagKind) {
    CLEAR("Track clear", FlagKind.GREEN),
    YELLOW("Yellow flag", FlagKind.YELLOW),
    SAFETY_CAR("Safety car", FlagKind.SAFETY_CAR),
    RED("Red flag", FlagKind.RED),
    VIRTUAL_SAFETY_CAR("Virtual safety car", FlagKind.SAFETY_CAR),
    VIRTUAL_SAFETY_CAR_ENDING("VSC ending", FlagKind.SAFETY_CAR)
}

/** How a time compares: a driver's own best, or the best of anyone. */
enum class TimeMark { NONE, PERSONAL_BEST, OVERALL_BEST }

data class LiveTime(val value: String, val mark: TimeMark)

data class LiveDriver(
    val driver: Driver,
    val position: Int,
    /** To the leader in a race, to the fastest time otherwise. Empty for the driver in front. */
    val gap: String,
    val interval: String,
    val lastLap: LiveTime,
    val bestLap: String,
    val sectors: List<LiveTime>,
    val laps: Int?,
    val stops: Int,
    val stints: List<StintBar>,
    val inPit: Boolean,
    /** Retired, stopped on track or knocked out of qualifying. */
    val isOut: Boolean
)

/** The session clock as last sent; it counts down from [at] only while [isRunning]. */
data class SessionClock(val at: Instant, val remaining: Duration, val isRunning: Boolean) {
    fun remainingAt(now: Instant): Duration =
        if (!isRunning) remaining else (remaining - Duration.between(at, now)).coerceAtLeast(Duration.ZERO)
}

data class RadioClip(val driver: Driver, val time: Instant, val url: String)

data class LiveBoard(
    val sessionKey: Int,
    val meetingName: String,
    val sessionName: String,
    val isRace: Boolean,
    val trackOffset: ZoneOffset,
    val status: LiveStatus,
    val track: TrackCondition?,
    val lap: Int?,
    val totalLaps: Int?,
    val clock: SessionClock?,
    val rows: List<LiveDriver>,
    val messages: List<ControlMessage>,
    val summary: ControlSummary,
    val conditions: Conditions?,
    val radio: List<RadioClip>
)

/**
 * The feed's topics as a board, or null until they say which session this is. [staticBase] is where
 * the feed's recordings are served from.
 */
fun liveBoard(topics: Map<String, JsonElement>, staticBase: String): LiveBoard? {
    val info: JsonObject = topics["SessionInfo"].asObject() ?: return null
    val sessionKey: Int = info.int("Key") ?: return null
    val drivers: Map<Int, Driver> = liveDrivers(topics["DriverList"])
    val control: List<RaceControlDto> = liveRaceControl(topics["RaceControlMessages"])
    val path: String = info.text("Path")
    val timing: JsonObject? = topics["TimingData"].asObject()
    val laps: JsonObject? = topics["LapCount"].asObject()
    return LiveBoard(
        sessionKey = sessionKey,
        meetingName = info["Meeting"].asObject()?.text("Name").orEmpty(),
        sessionName = info.text("Name"),
        isRace = info.text("Type") == "Race",
        trackOffset = parseOffset(info.text("GmtOffset")),
        status = liveStatus(topics["SessionStatus"].asObject()?.text("Status").orEmpty()),
        track = trackCondition(topics["TrackStatus"].asObject()?.text("Status").orEmpty()),
        lap = laps?.int("CurrentLap"),
        totalLaps = laps?.int("TotalLaps"),
        clock = sessionClock(topics["ExtrapolatedClock"].asObject()),
        rows = liveRows(timing, topics["TimingAppData"].asObject(), drivers),
        messages = controlMessages(control),
        summary = controlSummary(control),
        conditions = liveConditions(topics["WeatherData"].asObject()),
        radio = liveRadio(topics["TeamRadio"].asObject(), drivers, staticBase + path)
    )
}

private fun liveStatus(value: String): LiveStatus = when (value) {
    "Started" -> LiveStatus.RUNNING
    "Aborted" -> LiveStatus.SUSPENDED
    "Finished", "Finalised", "Ends" -> LiveStatus.FINISHED
    else -> LiveStatus.NOT_RUNNING
}

private fun trackCondition(code: String): TrackCondition? = when (code) {
    "1" -> TrackCondition.CLEAR
    "2" -> TrackCondition.YELLOW
    "4" -> TrackCondition.SAFETY_CAR
    "5" -> TrackCondition.RED
    "6" -> TrackCondition.VIRTUAL_SAFETY_CAR
    "7" -> TrackCondition.VIRTUAL_SAFETY_CAR_ENDING
    else -> null
}

private fun liveDrivers(list: JsonElement?): Map<Int, Driver> =
    list.asObject().orEmpty().mapNotNull { (key, value) ->
        val number: Int = key.toIntOrNull() ?: return@mapNotNull null
        val entry: JsonObject = value.asObject() ?: return@mapNotNull null
        number to Driver(
            number = number,
            acronym = entry.text("Tla").ifEmpty { key },
            firstName = entry.text("FirstName"),
            lastName = entry.text("LastName"),
            teamName = entry.text("TeamName"),
            teamColour = entry.text("TeamColour").ifEmpty { null },
            headshotUrl = entry.text("HeadshotUrl").ifEmpty { null }
        )
    }.toMap()

private fun liveRows(timing: JsonObject?, app: JsonObject?, drivers: Map<Int, Driver>): List<LiveDriver> {
    // Qualifying keeps one set of figures per part; this says which part is running.
    val part: Int? = timing?.int("SessionPart")
    val appLines: JsonObject? = app?.get("Lines").asObject()
    return timing?.get("Lines").asObject().orEmpty().mapNotNull { (key, value) ->
        val number: Int = key.toIntOrNull() ?: return@mapNotNull null
        val line: JsonObject = value.asObject() ?: return@mapNotNull null
        val position: Int = line.int("Position") ?: line.int("Line") ?: return@mapNotNull null
        val partStats: JsonObject? = part?.let { line["Stats"].items().getOrNull(it - 1).asObject() }
        val stints: List<StintBar> = liveStints(appLines?.get(key).asObject()?.get("Stints"))
        // In a race the leader's gap fields carry the lap count instead.
        val leads: Boolean = position == 1
        LiveDriver(
            driver = drivers.driver(number),
            position = position,
            gap = if (leads) "" else firstText(
                line.text("GapToLeader"),
                line.text("TimeDiffToFastest"),
                partStats?.text("TimeDiffToFastest")
            ),
            interval = if (leads) "" else firstText(
                line["IntervalToPositionAhead"].asObject()?.text("Value"),
                line.text("TimeDiffToPositionAhead"),
                partStats?.text("TimeDifftoPositionAhead")
            ),
            lastLap = liveTime(line["LastLapTime"]),
            bestLap = firstText(
                line["BestLapTime"].asObject()?.text("Value"),
                line["BestLapTimes"].items().mapNotNull { it.asObject()?.text("Value")?.ifEmpty { null } }.lastOrNull()
            ),
            sectors = line["Sectors"].items().map(::liveTime),
            laps = line.int("NumberOfLaps"),
            stops = line.int("NumberOfPitStops") ?: (stints.size - 1).coerceAtLeast(0),
            stints = stints,
            inPit = line.flag("InPit"),
            isOut = line.flag("Retired") || line.flag("Stopped") || line.flag("KnockedOut")
        )
    }.sortedBy { it.position }
}

private fun liveTime(element: JsonElement?): LiveTime {
    val entry: JsonObject? = element.asObject()
    val mark: TimeMark = when {
        entry?.flag("OverallFastest") == true -> TimeMark.OVERALL_BEST
        entry?.flag("PersonalFastest") == true -> TimeMark.PERSONAL_BEST
        else -> TimeMark.NONE
    }
    return LiveTime(entry?.text("Value").orEmpty(), mark)
}

/** The feed counts each tyre's total age, so the laps of this stint are that less what it started with. */
private fun liveStints(element: JsonElement?): List<StintBar> {
    var next = 1
    return element.items().mapNotNull { item ->
        val stint: JsonObject = item.asObject() ?: return@mapNotNull null
        val age: Int = stint.int("StartLaps") ?: 0
        // A tyre fitted moments ago has no laps yet; it still needs to show.
        val run: Int = ((stint.int("TotalLaps") ?: 0) - age).coerceAtLeast(1)
        val bar = StintBar(compoundOf(stint.text("Compound")), next, next + run - 1, age)
        next += run
        bar
    }
}

private fun liveRaceControl(element: JsonElement?): List<RaceControlDto> =
    element.asObject()?.get("Messages").items().mapNotNull { item ->
        val message: JsonObject = item.asObject() ?: return@mapNotNull null
        RaceControlDto(
            date = withZone(message.text("Utc")),
            category = message.text("Category"),
            flag = message.text("Flag"),
            lapNumber = message.int("Lap"),
            message = message.text("Message"),
            scope = message.text("Scope")
        )
    }

private fun liveConditions(weather: JsonObject?): Conditions? {
    if (weather == null) return null
    return Conditions(
        airCelsius = weather.text("AirTemp").toDoubleOrNull(),
        trackCelsius = weather.text("TrackTemp").toDoubleOrNull(),
        humidityPercent = weather.text("Humidity").toDoubleOrNull(),
        rained = (weather.text("Rainfall").toDoubleOrNull() ?: 0.0) > 0.0
    )
}

private fun liveRadio(radio: JsonObject?, drivers: Map<Int, Driver>, sessionUrl: String): List<RadioClip> =
    radio?.get("Captures").items().mapNotNull { item ->
        val capture: JsonObject = item.asObject() ?: return@mapNotNull null
        val number: Int = capture.int("RacingNumber") ?: return@mapNotNull null
        val time: Instant = parseApiInstantOrNull(withZone(capture.text("Utc"))) ?: return@mapNotNull null
        val path: String = capture.text("Path").ifEmpty { return@mapNotNull null }
        RadioClip(drivers.driver(number), time, sessionUrl + path)
    }.sortedByDescending { it.time }

private fun sessionClock(clock: JsonObject?): SessionClock? {
    if (clock == null) return null
    val at: Instant = parseApiInstantOrNull(withZone(clock.text("Utc"))) ?: return null
    val parts: List<Long> = clock.text("Remaining").split(":").mapNotNull { it.toLongOrNull() }
    if (parts.size != 3) return null
    val remaining: Duration = Duration.ofHours(parts[0]).plusMinutes(parts[1]).plusSeconds(parts[2])
    return SessionClock(at, remaining, clock.flag("Extrapolating"))
}

/** The feed leaves the zone off some UTC times. */
private fun withZone(utc: String): String = if (utc.endsWith("Z") || '+' in utc) utc else "${utc}Z"

private fun firstText(vararg candidates: String?): String = candidates.firstOrNull { !it.isNullOrEmpty() }.orEmpty()

private fun JsonElement?.asObject(): JsonObject? = this as? JsonObject

/** A list, which arrives keyed by index when it was first sent as a patch. */
private fun JsonElement?.items(): List<JsonElement> = when (this) {
    is JsonArray -> this
    is JsonObject -> entries.mapNotNull { (key, value) -> key.toIntOrNull()?.let { it to value } }
        .sortedBy { it.first }.map { it.second }
    else -> emptyList()
}

private fun JsonObject.text(key: String): String = (this[key] as? JsonPrimitive)?.contentOrNull.orEmpty()

private fun JsonObject.int(key: String): Int? = text(key).toIntOrNull()

private fun JsonObject.flag(key: String): Boolean = text(key) == "true"
