package com.dhruvathaide.gridly.data.openf1

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement

/**
 * OpenF1 leaves values out or sends null freely, above all in older seasons, so only the fields
 * that identify a row are required. explicitNulls=false reads a missing key as null.
 */
val openF1Json: Json = Json {
    ignoreUnknownKeys = true
    isLenient = true
    explicitNulls = false
}

inline fun <reified T> decodeRows(source: String, body: String): List<T> =
    try {
        openF1Json.decodeFromString<List<T>>(body)
    } catch (e: IllegalArgumentException) {
        // SerializationException is an IllegalArgumentException.
        throw OpenF1DecodeException(source, e)
    }

/** A race weekend or test, under the name it is known by. */
@Serializable
data class MeetingDto(
    @SerialName("meeting_key") val meetingKey: Int,
    @SerialName("meeting_name") val meetingName: String
)

@Serializable
data class SessionDto(
    @SerialName("session_key") val sessionKey: Int,
    @SerialName("meeting_key") val meetingKey: Int,
    @SerialName("session_name") val sessionName: String,
    @SerialName("session_type") val sessionType: String,
    @SerialName("date_start") val dateStart: String,
    @SerialName("date_end") val dateEnd: String,
    @SerialName("gmt_offset") val gmtOffset: String?,
    @SerialName("location") val location: String?,
    @SerialName("country_name") val countryName: String?,
    @SerialName("circuit_key") val circuitKey: Int?,
    @SerialName("circuit_short_name") val circuitShortName: String?,
    @SerialName("year") val year: Int,
    @SerialName("is_cancelled") val isCancelled: Boolean?
)

@Serializable
data class DriverDto(
    @SerialName("driver_number") val driverNumber: Int,
    @SerialName("name_acronym") val nameAcronym: String?,
    @SerialName("first_name") val firstName: String?,
    @SerialName("last_name") val lastName: String?,
    @SerialName("full_name") val fullName: String?,
    @SerialName("team_name") val teamName: String?,
    @SerialName("team_colour") val teamColour: String?,
    @SerialName("headshot_url") val headshotUrl: String?
)

@Serializable
data class LapDto(
    @SerialName("driver_number") val driverNumber: Int,
    @SerialName("lap_number") val lapNumber: Int,
    @SerialName("date_start") val dateStart: String?,
    @SerialName("lap_duration") val lapDuration: Double?,
    @SerialName("is_pit_out_lap") val isPitOutLap: Boolean?,
    @SerialName("duration_sector_1") val sector1: Double?,
    @SerialName("duration_sector_2") val sector2: Double?,
    @SerialName("duration_sector_3") val sector3: Double?,
    @SerialName("st_speed") val speedTrap: Double?
)

@Serializable
data class StintDto(
    @SerialName("driver_number") val driverNumber: Int,
    @SerialName("stint_number") val stintNumber: Int,
    @SerialName("compound") val compound: String?,
    @SerialName("lap_start") val lapStart: Int?,
    @SerialName("lap_end") val lapEnd: Int?,
    @SerialName("tyre_age_at_start") val tyreAgeAtStart: Int?
)

@Serializable
data class RaceControlDto(
    @SerialName("date") val date: String,
    @SerialName("category") val category: String?,
    @SerialName("flag") val flag: String?,
    @SerialName("lap_number") val lapNumber: Int?,
    @SerialName("message") val message: String?,
    @SerialName("scope") val scope: String?
)

@Serializable
data class TeamRadioDto(
    @SerialName("date") val date: String,
    @SerialName("driver_number") val driverNumber: Int,
    @SerialName("recording_url") val recordingUrl: String?
)

@Serializable
data class CarDataDto(
    @SerialName("date") val date: String,
    @SerialName("driver_number") val driverNumber: Int,
    @SerialName("speed") val speed: Int?,
    @SerialName("throttle") val throttle: Int?,
    @SerialName("brake") val brake: Int?,
    @SerialName("rpm") val rpm: Int?,
    @SerialName("n_gear") val gear: Int?,
    @SerialName("drs") val drs: Int?
)

@Serializable
data class WeatherDto(
    @SerialName("date") val date: String,
    @SerialName("air_temperature") val airTemperature: Double?,
    @SerialName("track_temperature") val trackTemperature: Double?,
    @SerialName("humidity") val humidity: Double?,
    @SerialName("rainfall") val rainfall: Double?,
    @SerialName("wind_speed") val windSpeed: Double?,
    @SerialName("wind_direction") val windDirection: Double?
)

/** Gaps arrive as numbers or as text such as "+1 LAP"; lenient parsing reads both as text. */
@Serializable
data class IntervalDto(
    @SerialName("date") val date: String,
    @SerialName("driver_number") val driverNumber: Int,
    @SerialName("gap_to_leader") val gapToLeader: String?,
    @SerialName("interval") val interval: String?
)

@Serializable
data class PositionDto(
    @SerialName("date") val date: String,
    @SerialName("driver_number") val driverNumber: Int,
    @SerialName("position") val position: Int?
)

/** In qualifying, duration and gap are arrays with one entry per segment. */
@Serializable
data class SessionResultDto(
    @SerialName("driver_number") val driverNumber: Int,
    @SerialName("position") val position: Int?,
    @SerialName("number_of_laps") val numberOfLaps: Int?,
    @SerialName("points") val points: Double?,
    @SerialName("dnf") val dnf: Boolean?,
    @SerialName("dns") val dns: Boolean?,
    @SerialName("dsq") val dsq: Boolean?,
    @SerialName("duration") val duration: JsonElement?,
    @SerialName("gap_to_leader") val gapToLeader: JsonElement?
)

@Serializable
data class ChampionshipDriverDto(
    @SerialName("driver_number") val driverNumber: Int,
    @SerialName("position_current") val positionCurrent: Int?,
    @SerialName("position_start") val positionStart: Int?,
    @SerialName("points_current") val pointsCurrent: Double?,
    @SerialName("points_start") val pointsStart: Double?
)

@Serializable
data class ChampionshipTeamDto(
    @SerialName("team_name") val teamName: String,
    @SerialName("position_current") val positionCurrent: Int?,
    @SerialName("points_current") val pointsCurrent: Double?,
    @SerialName("points_start") val pointsStart: Double?
)

@Serializable
data class LocationDto(
    @SerialName("date") val date: String,
    @SerialName("x") val x: Double?,
    @SerialName("y") val y: Double?
)
