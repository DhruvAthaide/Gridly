package com.dhruvathaide.gridly.widget

import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.data.news.NEWS_SOURCES
import com.dhruvathaide.gridly.data.news.NewsArticle
import com.dhruvathaide.gridly.data.news.NewsDigest
import com.dhruvathaide.gridly.data.news.NewsSource
import com.dhruvathaide.gridly.domain.FinishStatus
import com.dhruvathaide.gridly.domain.LiveBoard
import com.dhruvathaide.gridly.domain.LiveDriver
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.ResultRow
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.SessionPhase
import com.dhruvathaide.gridly.domain.Tables
import com.dhruvathaide.gridly.domain.isInLiveWindow
import com.dhruvathaide.gridly.domain.latestStarted
import com.dhruvathaide.gridly.domain.liveBoard
import com.dhruvathaide.gridly.domain.mapData
import com.dhruvathaide.gridly.domain.mayBeRunning
import com.dhruvathaide.gridly.domain.phase
import com.dhruvathaide.gridly.ui.common.Calendar
import com.dhruvathaide.gridly.ui.common.calendarSelection
import com.dhruvathaide.gridly.ui.common.championshipTables
import com.dhruvathaide.gridly.ui.common.result
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.last
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.Instant

private const val HUB_WAIT_MS = 20_000L
private val NEWS_MAX_AGE: Duration = Duration.ofMinutes(15)

/** A refreshed section, or null when there is nothing newer than what the widget already has. */
data class Loaded<T>(val section: Section<T>?, val isFailed: Boolean)

/** Saved data still counts as a section. A refresh error marks it for another attempt. */
private fun <T, C> LoadState<T>.toLoaded(card: (T) -> C): Loaded<C> = when (this) {
    LoadState.Loading -> Loaded(null, true)
    is LoadState.Failed -> Loaded(null, true)
    is LoadState.Ready -> Loaded(Section(card(data), asOf.toEpochMilli()), refreshError != null)
}

private fun <C> Loaded<C>.failedIf(condition: Boolean): Loaded<C> = copy(isFailed = isFailed || condition)

private suspend fun <C> withCalendar(graph: AppGraph, load: suspend (Calendar) -> Loaded<C>): Loaded<C> =
    when (val state: LoadState<Calendar> = graph.repository.calendarSelection().last()) {
        LoadState.Loading -> Loaded(null, true)
        is LoadState.Failed -> Loaded(null, true)
        is LoadState.Ready -> load(state.data).failedIf(state.refreshError != null)
    }

suspend fun loadNextRace(graph: AppGraph, now: Instant): Loaded<NextRaceCard> =
    graph.repository.calendarSelection().last().toLoaded { nextRaceCard(it.sessions, now) }

private fun nextRaceCard(sessions: List<Session>, now: Instant): NextRaceCard {
    val ahead: List<Session> = sessions
        .filter { !it.isCancelled && it.phase(now) != SessionPhase.FINISHED }
        .sortedBy { it.start }
    val grandPrix: Session? = ahead.firstOrNull { it.name == "Race" }
    val next: Session? = ahead.firstOrNull()?.takeIf { it.key != grandPrix?.key }
    return NextRaceCard(grandPrix?.toSlot(), next?.toSlot())
}

private fun Session.toSlot(): RaceSlot =
    RaceSlot(title, start.toEpochMilli(), end.toEpochMilli(), trackOffset.totalSeconds)

private suspend fun <C> withTables(
    graph: AppGraph,
    card: (afterRace: String, sessionKey: Int?, Tables) -> C
): Loaded<C> = withCalendar(graph) { calendar ->
    val race: Session? = calendar.selection.lastCompletedRace
    if (race == null) {
        Loaded(Section(card("", null, Tables(emptyList(), emptyList())), Instant.now().toEpochMilli()), false)
    } else {
        graph.repository.championshipTables(race, calendar.sessions).last().toLoaded { card(race.title, race.key, it) }
    }
}

suspend fun loadDrivers(graph: AppGraph): Loaded<DriversCard> = withTables(graph) { afterRace, sessionKey, tables ->
    DriversCard(
        afterRace,
        sessionKey,
        tables.drivers.map {
            DriverLine(it.driver.number, it.position, it.driver.acronym, it.driver.shortName, it.driver.teamColour, it.points)
        }
    )
}

suspend fun loadTeams(graph: AppGraph): Loaded<TeamsCard> = withTables(graph) { afterRace, sessionKey, tables ->
    TeamsCard(afterRace, sessionKey, tables.teams.map { TeamLine(it.position, it.teamName, it.teamColour, it.points) })
}

/** The running order while a session is on, otherwise the latest result. */
suspend fun loadPitWall(graph: AppGraph, now: Instant): Loaded<PitWallCard> = withCalendar(graph) { calendar ->
    val around: List<Session> = calendar.sessions.filter { it.mayBeRunning(now) }
    val live: Loaded<PitWallCard>? = if (around.isEmpty()) null else loadLiveOrder(graph, around, now)
    live ?: loadLastResult(graph, calendar.selection.lastCompleted)
}

/** Null when live timing has nothing for the sessions on now, so the last result should show. */
private suspend fun loadLiveOrder(graph: AppGraph, around: List<Session>, now: Instant): Loaded<PitWallCard>? {
    val state: LoadState<LiveBoard?> = hubBoard(graph)
    val isOn: Boolean = around.any { it.isInLiveWindow(now) }
    if (state !is LoadState.Ready) return if (isOn) Loaded(null, true) else null
    val board: LiveBoard = state.data?.takeIf { shown -> around.any { it.key == shown.sessionKey } } ?: return null
    if (!isOn && !board.status.isOngoing) return null
    val title: String = around.first { it.key == board.sessionKey }.title
    return Loaded(Section(liveCard(title, board), state.asOf.toEpochMilli()), false)
}

/** One look at live timing: connect, take the first full picture, disconnect. */
private suspend fun hubBoard(graph: AppGraph): LoadState<LiveBoard?> {
    val topics = withTimeoutOrNull(HUB_WAIT_MS) { graph.live.topics().first { it !is LoadState.Loading } }
        ?: return LoadState.Failed("F1 live timing didn't answer in time.")
    return topics.mapData { liveBoard(it, graph.liveStaticBase) }
}

private fun liveCard(title: String, board: LiveBoard): PitWallCard {
    val laps: String? = board.lap?.let { lap -> board.totalLaps?.let { "Lap $lap/$it" } }
    return PitWallCard(
        title = title,
        sessionKey = board.sessionKey,
        status = listOfNotNull(board.status.label, laps).joinToString(" · "),
        isLive = board.status.isOngoing,
        rows = board.rows.map { liveLine(it, board.isRace) }
    )
}

private fun liveLine(row: LiveDriver, isRace: Boolean): OrderLine {
    val detail: String = when {
        row.isOut -> "Out"
        row.position == 1 -> if (isRace) "Leader" else row.bestLap
        else -> row.gap
    }
    return OrderLine(row.driver.number, row.position, row.driver.acronym, row.driver.teamColour, detail)
}

private suspend fun loadLastResult(graph: AppGraph, session: Session?): Loaded<PitWallCard> {
    if (session == null) {
        val empty = PitWallCard("", null, "No session has finished yet", false, emptyList())
        return Loaded(Section(empty, Instant.now().toEpochMilli()), false)
    }
    return graph.repository.result(session).last().toLoaded { rows ->
        PitWallCard(session.title, session.key, "Result", false, rows.map(::resultLine))
    }
}

private fun resultLine(row: ResultRow): OrderLine = OrderLine(
    number = row.driver.number,
    position = row.position.takeIf { row.status == FinishStatus.CLASSIFIED },
    code = row.driver.acronym,
    colour = row.driver.teamColour,
    detail = row.time
)

suspend fun loadNews(graph: AppGraph): Loaded<NewsCard> {
    val muted: Set<String> = graph.settings.settings.value.mutedFeeds
    val sources: List<NewsSource> = NEWS_SOURCES.filter { it.name !in muted }
    if (sources.isEmpty()) {
        return Loaded(Section(NewsCard(null, null, true), Instant.now().toEpochMilli()), false)
    }
    val state: LoadState<NewsDigest> = graph.news.news(sources, NEWS_MAX_AGE).last()
    val digest: NewsDigest = (state as? LoadState.Ready)?.data ?: return Loaded(null, true)
    // One feed being down is normal. Only a refresh that reached none of them needs another attempt.
    val isFailed: Boolean = digest.failedSources.size == sources.size
    val calendar: LoadState<Calendar> = graph.repository.calendarSelection().last()
    val latest: Session? = (calendar as? LoadState.Ready)?.data?.let { latestStarted(it.sessions, Instant.now()) }
    return state.toLoaded { NewsCard(it.articles.firstOrNull()?.toHeadline(), latest?.key, false) }
        .copy(isFailed = isFailed)
}

private fun NewsArticle.toHeadline(): Headline = Headline(title, source, link, publishedAt?.toEpochMilli())
