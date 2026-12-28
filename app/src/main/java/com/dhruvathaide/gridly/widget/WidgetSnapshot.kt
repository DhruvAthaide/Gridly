package com.dhruvathaide.gridly.widget

import kotlinx.serialization.Serializable

/** What the widgets draw. The worker fills it in. Widgets never touch the network themselves. */
@Serializable
data class WidgetSnapshot(
    val nextRace: Section<NextRaceCard>?,
    val drivers: Section<DriversCard>?,
    val teams: Section<TeamsCard>?,
    val pitWall: Section<PitWallCard>?,
    val news: Section<NewsCard>?,
    /** Widgets whose latest refresh didn't fully succeed. */
    val failed: Set<WidgetKind>
)

val EMPTY_SNAPSHOT = WidgetSnapshot(null, null, null, null, null, emptySet())

@Serializable
data class Section<T>(val card: T, val asOfMs: Long)

@Serializable
data class RaceSlot(val title: String, val startMs: Long, val endMs: Long, val trackOffsetSeconds: Int)

/** [nextSession] is set only when something else runs before the next Grand Prix. */
@Serializable
data class NextRaceCard(val grandPrix: RaceSlot?, val nextSession: RaceSlot?)

@Serializable
data class DriverLine(
    val number: Int,
    val position: Int,
    val code: String,
    val name: String,
    val colour: String?,
    val points: Double
)

/** [afterRace] is empty before the first race has been run. */
@Serializable
data class DriversCard(val afterRace: String, val sessionKey: Int?, val rows: List<DriverLine>)

@Serializable
data class TeamLine(val position: Int, val name: String, val colour: String?, val points: Double)

@Serializable
data class TeamsCard(val afterRace: String, val sessionKey: Int?, val rows: List<TeamLine>)

@Serializable
data class OrderLine(
    val number: Int,
    val position: Int?,
    val code: String,
    val colour: String?,
    /** The gap, race time or reason for retiring. */
    val detail: String
)

@Serializable
data class PitWallCard(
    val title: String,
    val sessionKey: Int?,
    val status: String,
    val isLive: Boolean,
    val rows: List<OrderLine>
)

@Serializable
data class Headline(val title: String, val source: String, val link: String, val publishedAtMs: Long?)

@Serializable
data class NewsCard(
    val headline: Headline?,
    /** The session the headline could give away. */
    val sessionKey: Int?,
    val isEverySourceOff: Boolean
)
