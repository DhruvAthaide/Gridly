package com.dhruvathaide.gridly.ui.shell

import android.content.Context
import android.content.Intent
import android.net.Uri
import com.dhruvathaide.gridly.MainActivity

private const val EXTRA_OPEN = "com.dhruvathaide.gridly.OPEN"
private const val HEADLINE = "HEADLINE"
private const val DRIVERS_TABLE = "DRIVERS_TABLE"
private const val TEAMS_TABLE = "TEAMS_TABLE"

/** The two championship tables, in the order the Standings screen shows them. */
enum class Table { DRIVERS, TEAMS }

/** A screen asked for from outside the app. */
data class OpenRequest(val tab: Tab, val table: Table?, val articleUrl: String?)

fun openTabIntent(context: Context, tab: Tab): Intent = openIntent(context, tab.name)

fun openTableIntent(context: Context, table: Table): Intent = openIntent(
    context,
    when (table) {
        Table.DRIVERS -> DRIVERS_TABLE
        Table.TEAMS -> TEAMS_TABLE
    }
)

/** Opens the headline the news widget is showing. */
fun openHeadlineIntent(context: Context): Intent = openIntent(context, HEADLINE)

// The data URI keeps each target's pending intent separate; extras alone don't.
private fun openIntent(context: Context, target: String): Intent =
    Intent(context, MainActivity::class.java)
        .setData(Uri.parse("gridly://open/$target"))
        .putExtra(EXTRA_OPEN, target)

/**
 * Reads a request from a launch intent. The activity is exported, so only known targets are honoured
 * and no web address is taken from the intent: the headline's link comes from the app's own data.
 */
fun openRequest(intent: Intent, headlineLink: String?): OpenRequest? {
    // Reopening from recent apps replays the old intent.
    if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return null
    val target: String = intent.getStringExtra(EXTRA_OPEN) ?: return null
    return when (target) {
        HEADLINE -> headlineLink?.let { OpenRequest(Tab.HOME, null, it) }
        DRIVERS_TABLE -> OpenRequest(Tab.STANDINGS, Table.DRIVERS, null)
        TEAMS_TABLE -> OpenRequest(Tab.STANDINGS, Table.TEAMS, null)
        else -> Tab.entries.firstOrNull { it.name == target }?.let { OpenRequest(it, null, null) }
    }
}
