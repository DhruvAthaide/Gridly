package com.dhruvathaide.gridly.reminders

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.dhruvathaide.gridly.AppGraph
import com.dhruvathaide.gridly.appGraph
import kotlinx.coroutines.launch

internal const val EXTRA_SESSION = "session_key"

/** A reminder alarm, or a restart or app update, both of which remove the alarms Android held. */
class ReminderReceiver : BroadcastReceiver() {
    override fun onReceive(context: Context, intent: Intent) {
        val pending: PendingResult = goAsync()
        val graph: AppGraph = context.appGraph
        graph.scope.launch {
            try {
                if (intent.hasExtra(EXTRA_SESSION)) {
                    graph.reminders.remind(intent.getIntExtra(EXTRA_SESSION, 0))
                } else {
                    graph.reminders.schedule()
                }
            } finally {
                pending.finish()
            }
        }
    }
}
