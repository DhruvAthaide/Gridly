package com.dhruvathaide.gridly.widget.worker

import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import androidx.glance.appwidget.updateAll
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.appGraph
import com.dhruvathaide.gridly.widget.Loaded
import com.dhruvathaide.gridly.widget.Section
import com.dhruvathaide.gridly.widget.WidgetKind
import com.dhruvathaide.gridly.widget.WidgetSnapshot
import com.dhruvathaide.gridly.widget.loadDrivers
import com.dhruvathaide.gridly.widget.loadNews
import com.dhruvathaide.gridly.widget.loadNextRace
import com.dhruvathaide.gridly.widget.loadPitWall
import com.dhruvathaide.gridly.widget.loadTeams
import java.time.Duration
import java.time.Instant
import java.util.concurrent.TimeUnit

private const val PERIODIC_WORK = "gridly_widget_update_work"
private const val REFRESH_WORK = "gridly_widget_refresh"
private const val START_WORK = "gridly_widget_race_start"

// Android runs periodic work no more often than this.
private const val PERIOD_MINUTES = 15L
private const val BACKOFF_SECONDS = 30L

// Past this, the next periodic run is soon enough.
private const val MAX_ATTEMPTS = 3

/** Refreshes the data behind the widgets that are on a home screen, then redraws them. */
class WidgetUpdateWorker(context: Context, params: WorkerParameters) : CoroutineWorker(context, params) {

    override suspend fun doWork(): Result {
        val placed: List<WidgetKind> = WidgetKind.entries.filter { isPlaced(applicationContext, it) }
        if (placed.isEmpty()) {
            WorkManager.getInstance(applicationContext).cancelUniqueWork(PERIODIC_WORK)
            return Result.success()
        }
        val graph: AppGraph = applicationContext.appGraph
        // One after another: they share the rate limit, and each widget redraws as soon as it's ready.
        placed.forEach { kind ->
            refresh(graph, kind)
            kind.createWidget().updateAll(applicationContext)
        }
        val hasFailure: Boolean = graph.widgets.snapshot.value.failed.any { it in placed }
        return if (hasFailure && runAttemptCount < MAX_ATTEMPTS) Result.retry() else Result.success()
    }

    private suspend fun refresh(graph: AppGraph, kind: WidgetKind) {
        val now: Instant = Instant.now()
        when (kind) {
            WidgetKind.NEXT_RACE -> {
                val loaded = loadNextRace(graph, now)
                save(graph, kind, loaded) { snapshot, section -> snapshot.copy(nextRace = section) }
                loaded.section?.card?.grandPrix?.startMs?.let { redrawAt(applicationContext, Instant.ofEpochMilli(it)) }
            }
            WidgetKind.DRIVERS ->
                save(graph, kind, loadDrivers(graph)) { snapshot, section -> snapshot.copy(drivers = section) }
            WidgetKind.TEAMS ->
                save(graph, kind, loadTeams(graph)) { snapshot, section -> snapshot.copy(teams = section) }
            WidgetKind.PIT_WALL ->
                save(graph, kind, loadPitWall(graph, now)) { snapshot, section -> snapshot.copy(pitWall = section) }
            WidgetKind.NEWS ->
                save(graph, kind, loadNews(graph)) { snapshot, section -> snapshot.copy(news = section) }
        }
    }

    private fun <T> save(
        graph: AppGraph,
        kind: WidgetKind,
        loaded: Loaded<T>,
        put: (WidgetSnapshot, Section<T>) -> WidgetSnapshot
    ) {
        graph.widgets.update { old ->
            val next: WidgetSnapshot = loaded.section?.let { put(old, it) } ?: old
            next.copy(failed = if (loaded.isFailed) old.failed + kind else old.failed - kind)
        }
    }

    private fun isPlaced(context: Context, kind: WidgetKind): Boolean =
        AppWidgetManager.getInstance(context).getAppWidgetIds(ComponentName(context, kind.receiver)).isNotEmpty()

    companion object {
        private val online: Constraints =
            Constraints.Builder().setRequiredNetworkType(NetworkType.CONNECTED).build()

        fun schedule(context: Context) {
            val request = PeriodicWorkRequestBuilder<WidgetUpdateWorker>(PERIOD_MINUTES, TimeUnit.MINUTES)
                .setConstraints(online)
                .build()
            WorkManager.getInstance(context)
                .enqueueUniquePeriodicWork(PERIODIC_WORK, ExistingPeriodicWorkPolicy.KEEP, request)
        }

        fun refreshNow(context: Context, policy: ExistingWorkPolicy) {
            val request = OneTimeWorkRequestBuilder<WidgetUpdateWorker>()
                .setConstraints(online)
                .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, BACKOFF_SECONDS, TimeUnit.SECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(REFRESH_WORK, policy, request)
        }

        /** Redraws when the countdown reaches zero. No network needed: the start time is already saved. */
        private fun redrawAt(context: Context, moment: Instant) {
            val delay: Duration = Duration.between(Instant.now(), moment)
            if (delay.isNegative) return
            val request = OneTimeWorkRequestBuilder<WidgetUpdateWorker>()
                .setInitialDelay(delay.toMillis(), TimeUnit.MILLISECONDS)
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(START_WORK, ExistingWorkPolicy.REPLACE, request)
        }
    }
}
