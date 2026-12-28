package com.dhruvathaide.gridly.reminders

import android.Manifest
import android.app.AlarmManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.SharedPreferences
import android.content.pm.PackageManager
import android.os.Build
import android.text.format.DateFormat
import android.util.Log
import androidx.core.app.NotificationChannelCompat
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import androidx.core.content.edit
import com.dhruvathaide.gridly.R
import com.dhruvathaide.gridly.data.F1Repository
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.data.settings.SettingsStore
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.Session
import com.dhruvathaide.gridly.domain.formatClock
import com.dhruvathaide.gridly.ui.shell.Tab
import com.dhruvathaide.gridly.ui.shell.openTabIntent
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeoutOrNull
import java.time.Duration
import java.time.Instant

private const val TAG = "SessionReminders"
private const val CHANNEL_ID = "session_reminders"
private const val NOTIFICATION_ID = 1
private const val PREFS_NAME = "gridly_reminders"
private const val KEY_REMINDED = "reminded_session"
private const val NO_SESSION = -1

// A broadcast receiver has about ten seconds to finish.
private const val LOAD_LIMIT_MS = 8_000L

// From Android 12 an inexact alarm can arrive up to an hour late. Aiming two hours ahead keeps every
// reminder before the start without asking for the exact alarm permission.
private val LEAD: Duration = Duration.ofHours(2)

/** Connector for the alarm and notification behind session reminders. Only the next one is ever set. */
class SessionReminders(
    private val context: Context,
    private val repository: F1Repository,
    private val settings: SettingsStore
) {
    private val alarms: AlarmManager = context.getSystemService(AlarmManager::class.java)
    private val prefs: SharedPreferences = context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val lock = Mutex()

    /** Sets the alarm for the next session not yet reminded about, or removes it when reminders are off. */
    suspend fun schedule() {
        lock.withLock { setNextAlarm() }
    }

    /** The alarm for [sessionKey] has arrived. The calendar is read again in case it has changed. */
    suspend fun remind(sessionKey: Int) {
        lock.withLock {
            val session: Session? = sessions()?.firstOrNull { it.key == sessionKey }
            val now: Instant = Instant.now()
            if (session != null && isDue(session, now)) {
                post(session, now)
                prefs.edit { putInt(KEY_REMINDED, session.key) }
            }
            setNextAlarm()
        }
    }

    private fun isDue(session: Session, now: Instant): Boolean =
        settings.settings.value.reminders &&
            !session.isCancelled &&
            session.key != prefs.getInt(KEY_REMINDED, NO_SESSION) &&
            now >= session.start.minus(LEAD) &&
            now < session.start

    private suspend fun setNextAlarm() {
        if (!settings.settings.value.reminders) {
            alarms.cancel(alarmIntent(NO_SESSION))
            return
        }
        val reminded: Int = prefs.getInt(KEY_REMINDED, NO_SESSION)
        val now: Instant = Instant.now()
        val next: Session = sessions()
            ?.filter { !it.isCancelled && it.start > now && it.key != reminded }
            ?.minByOrNull { it.start }
            ?: return
        setAlarm(next.start.minus(LEAD).toEpochMilli(), alarmIntent(next.key))
    }

    private fun setAlarm(triggerAtMs: Long, intent: PendingIntent) {
        // Before Android 12 an inexact alarm's delay grows with the wait, to days or weeks. Those
        // versions allow an exact one without a permission.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            alarms.setAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, intent)
        } else {
            alarms.setExactAndAllowWhileIdle(AlarmManager.RTC_WAKEUP, triggerAtMs, intent)
        }
    }

    private suspend fun sessions(): List<Session>? {
        val state: LoadState<List<Session>>? =
            withTimeoutOrNull(LOAD_LIMIT_MS) {
                // One season can arrive before the next, so a calendar with nothing ahead isn't final yet.
                repository.calendar().first { state ->
                    state is LoadState.Failed || state is LoadState.Ready &&
                        (!state.isRefreshing || state.data.any { it.start > Instant.now() })
                }
            }
        if (state !is LoadState.Ready) {
            // The next app launch sets the alarm again.
            Log.w(TAG, "calendar_unavailable")
            return null
        }
        return state.data
    }

    private fun alarmIntent(sessionKey: Int): PendingIntent = PendingIntent.getBroadcast(
        context,
        0,
        Intent(context, ReminderReceiver::class.java).putExtra(EXTRA_SESSION, sessionKey),
        PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
    )

    private fun post(session: Session, now: Instant) {
        val manager: NotificationManagerCompat = NotificationManagerCompat.from(context)
        // Before Android 13 this asks whether the app's notifications are switched on.
        val permission: Int = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS)
        if (permission != PackageManager.PERMISSION_GRANTED) return
        manager.createNotificationChannel(
            NotificationChannelCompat.Builder(CHANNEL_ID, NotificationManagerCompat.IMPORTANCE_HIGH)
                .setName("Session reminders")
                .build()
        )
        val chosen: Settings = settings.settings.value
        val start: String = formatClock(
            session.start,
            chosen.clockZone.zone(session.trackOffset),
            DateFormat.is24HourFormat(context)
        )
        val open: PendingIntent =
            PendingIntent.getActivity(context, 0, openTabIntent(context, Tab.HOME), PendingIntent.FLAG_IMMUTABLE)
        manager.notify(
            NOTIFICATION_ID,
            NotificationCompat.Builder(context, CHANNEL_ID)
                .setSmallIcon(R.drawable.ic_flag_checkered)
                .setContentTitle(session.title)
                .setContentText("Starts at $start ${chosen.clockZone.label.lowercase()}")
                .setContentIntent(open)
                .setTimeoutAfter(Duration.between(now, session.end).toMillis())
                .setAutoCancel(true)
                .build()
        )
    }
}
