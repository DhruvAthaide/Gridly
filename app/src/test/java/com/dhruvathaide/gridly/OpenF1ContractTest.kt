package com.dhruvathaide.gridly

import com.dhruvathaide.gridly.data.openf1.CarDataDto
import com.dhruvathaide.gridly.data.openf1.ChampionshipDriverDto
import com.dhruvathaide.gridly.data.openf1.ChampionshipTeamDto
import com.dhruvathaide.gridly.data.openf1.DriverDto
import com.dhruvathaide.gridly.data.openf1.IntervalDto
import com.dhruvathaide.gridly.data.openf1.LapDto
import com.dhruvathaide.gridly.data.openf1.PositionDto
import com.dhruvathaide.gridly.data.openf1.RaceControlDto
import com.dhruvathaide.gridly.data.openf1.SessionDto
import com.dhruvathaide.gridly.data.openf1.SessionResultDto
import com.dhruvathaide.gridly.data.openf1.StintDto
import com.dhruvathaide.gridly.data.openf1.TeamRadioDto
import com.dhruvathaide.gridly.data.openf1.WeatherDto
import com.dhruvathaide.gridly.data.openf1.decodeRows
import com.dhruvathaide.gridly.domain.selectSessions
import com.dhruvathaide.gridly.domain.toSession
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

fun fixture(path: String): String =
    checkNotNull(OpenF1ContractTest::class.java.getResource("/openf1/$path")) { "Missing fixture $path" }.readText()

/** Decodes responses recorded from OpenF1 for three seasons, whose null and missing fields differ. */
class OpenF1ContractTest {

    private val seasons = listOf("2023_race", "2023_quali", "2024_race", "2024_quali", "2026_race", "2026_quali")

    private inline fun <reified T> decode(season: String, name: String): List<T> =
        decodeRows<T>("$season/$name", fixture("$season/$name.json"))

    @Test
    fun `every recorded response decodes`() {
        seasons.forEach { season ->
            assertTrue(decode<DriverDto>(season, "drivers").isNotEmpty())
            assertTrue(decode<LapDto>(season, "laps").isNotEmpty())
            assertTrue(decode<StintDto>(season, "stints").isNotEmpty())
            assertTrue(decode<CarDataDto>(season, "car_data").isNotEmpty())
            assertTrue(decode<RaceControlDto>(season, "race_control").isNotEmpty())
            assertTrue(decode<WeatherDto>(season, "weather").isNotEmpty())
            assertTrue(decode<PositionDto>(season, "position").isNotEmpty())
            assertTrue(decode<SessionResultDto>(season, "session_result").isNotEmpty())
            decode<TeamRadioDto>(season, "team_radio")
            decode<IntervalDto>(season, "intervals")
            decode<ChampionshipDriverDto>(season, "championship_drivers")
            decode<ChampionshipTeamDto>(season, "championship_teams")
        }
    }

    @Test
    fun `between seasons the current session is next year's first and the last one is the finale`() {
        val sessions = listOf("sessions_2026", "sessions_2027")
            .flatMap { decodeRows<SessionDto>(it, fixture("$it.json")) }
            .map { it.toSession("Bahrain Grand Prix") }

        val selection = selectSessions(sessions, Instant.parse("2026-12-28T12:00:00Z"))

        assertEquals(2027, selection.current?.year)
        assertEquals(11436, selection.lastCompletedRace?.key)
        assertEquals(11436, selection.lastCompleted?.key)
    }

    @Test
    fun `titles follow the meeting name`() {
        val session = decodeRows<SessionDto>("sessions_2026", fixture("sessions_2026.json")).first().toSession("")

        val race = session.copy(meetingName = "Las Vegas Grand Prix", name = "Race")

        assertEquals("Las Vegas Grand Prix", race.title)
        assertEquals("Las Vegas Qualifying", race.copy(name = "Qualifying").title)
        assertEquals("Pre-Season Testing · Day 1", race.copy(meetingName = "Pre-Season Testing", name = "Day 1").title)
    }
}
