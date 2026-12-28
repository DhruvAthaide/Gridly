package com.dhruvathaide.gridly.data.settings

import android.content.Context
import android.content.SharedPreferences
import androidx.core.content.edit
import com.dhruvathaide.gridly.domain.ClockZone
import com.dhruvathaide.gridly.domain.DistanceUnit
import com.dhruvathaide.gridly.domain.TemperatureUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class Settings(
    /** The name on the profile card. Empty until the user sets one. */
    val userName: String,
    val favouriteDriver: Int?,
    val accentHex: String,
    /** Names of news sources the user switched off. Storing what is off keeps new sources on. */
    val mutedFeeds: Set<String>,
    val distanceUnit: DistanceUnit,
    val temperatureUnit: TemperatureUnit,
    val clockZone: ClockZone,
    val spoilerFree: Boolean,
    val reminders: Boolean,
    /** Sessions whose outcome the user has asked to see while spoiler-free. */
    val revealedSessions: Set<Int>
) {
    fun hides(sessionKey: Int): Boolean = spoilerFree && sessionKey !in revealedSessions
}

private const val PREFS_NAME = "gridly_settings"
private const val KEY_DRIVER = "favourite_driver_number"
private const val KEY_ACCENT = "accent_hex"
private const val KEY_MUTED_FEEDS = "muted_feeds"
private const val KEY_USER_NAME = "user_name"
private const val KEY_DISTANCE_UNIT = "distance_unit"
private const val KEY_TEMPERATURE_UNIT = "temperature_unit"
private const val KEY_CLOCK_ZONE = "clock_zone"
private const val KEY_SPOILER_FREE = "spoiler_free"
private const val KEY_REVEALED = "revealed_sessions"
private const val KEY_REMINDERS = "session_reminders"

// Where versions before 1.1 kept the profile name and team colour.
private const val OLD_PREFS_NAME = "gridly_prefs"
private const val OLD_KEY_NAME = "user_name"
private const val OLD_KEY_ACCENT = "theme_color"
private const val OLD_DEFAULT_NAME = "Guest User"
private const val OLD_DEFAULT_ACCENT = "FF1801"
const val DEFAULT_ACCENT_HEX = "FF2D20"

/** Connector for the app's saved preferences. */
class SettingsStore(context: Context) {
    private val prefs: SharedPreferences =
        context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    init {
        adoptOldSettings(context.applicationContext.getSharedPreferences(OLD_PREFS_NAME, Context.MODE_PRIVATE))
        // The name in it is personal data, so no second copy is kept.
        context.applicationContext.deleteSharedPreferences(OLD_PREFS_NAME)
    }

    private val state = MutableStateFlow(read())
    val settings: StateFlow<Settings> = state.asStateFlow()

    fun setUserName(name: String) {
        val trimmed: String = name.trim()
        prefs.edit { putString(KEY_USER_NAME, trimmed) }
        state.update { it.copy(userName = trimmed) }
    }

    fun setFavouriteDriver(driverNumber: Int) {
        prefs.edit { putInt(KEY_DRIVER, driverNumber) }
        state.update { it.copy(favouriteDriver = driverNumber) }
    }

    fun setAccent(hex: String) {
        prefs.edit { putString(KEY_ACCENT, hex) }
        state.update { it.copy(accentHex = hex) }
    }

    fun setFeedMuted(name: String, muted: Boolean) {
        val updated: Set<String> = state.value.mutedFeeds.let { if (muted) it + name else it - name }
        prefs.edit { putStringSet(KEY_MUTED_FEEDS, updated) }
        state.update { it.copy(mutedFeeds = updated) }
    }

    fun setDistanceUnit(unit: DistanceUnit) {
        prefs.edit { putString(KEY_DISTANCE_UNIT, unit.name) }
        state.update { it.copy(distanceUnit = unit) }
    }

    fun setTemperatureUnit(unit: TemperatureUnit) {
        prefs.edit { putString(KEY_TEMPERATURE_UNIT, unit.name) }
        state.update { it.copy(temperatureUnit = unit) }
    }

    fun setClockZone(zone: ClockZone) {
        prefs.edit { putString(KEY_CLOCK_ZONE, zone.name) }
        state.update { it.copy(clockZone = zone) }
    }

    fun setSpoilerFree(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_SPOILER_FREE, enabled) }
        state.update { it.copy(spoilerFree = enabled) }
    }

    fun setReminders(enabled: Boolean) {
        prefs.edit { putBoolean(KEY_REMINDERS, enabled) }
        state.update { it.copy(reminders = enabled) }
    }

    fun reveal(sessionKey: Int) {
        val updated: Set<Int> = state.value.revealedSessions + sessionKey
        prefs.edit { putStringSet(KEY_REVEALED, updated.map(Int::toString).toSet()) }
        state.update { it.copy(revealedSessions = updated) }
    }

    /** Copies the profile name and a chosen team colour once. The old favourite was a surname and is dropped. */
    private fun adoptOldSettings(old: SharedPreferences) {
        val name: String? = old.getString(OLD_KEY_NAME, null)?.takeIf { it != OLD_DEFAULT_NAME }
        val accent: String? = old.getString(OLD_KEY_ACCENT, null)?.takeIf { it != OLD_DEFAULT_ACCENT }
        // Written to disk before the old copy is deleted.
        prefs.edit(commit = true) {
            if (name != null && !prefs.contains(KEY_USER_NAME)) putString(KEY_USER_NAME, name)
            if (accent != null && !prefs.contains(KEY_ACCENT)) putString(KEY_ACCENT, accent)
        }
    }

    private fun read(): Settings = Settings(
        userName = prefs.getString(KEY_USER_NAME, null).orEmpty(),
        favouriteDriver = if (prefs.contains(KEY_DRIVER)) prefs.getInt(KEY_DRIVER, 0) else null,
        accentHex = prefs.getString(KEY_ACCENT, null) ?: DEFAULT_ACCENT_HEX,
        mutedFeeds = prefs.getStringSet(KEY_MUTED_FEEDS, null)?.toSet() ?: emptySet(),
        distanceUnit = prefs.getString(KEY_DISTANCE_UNIT, null)?.let(DistanceUnit::valueOf) ?: DistanceUnit.KILOMETRES,
        temperatureUnit = prefs.getString(KEY_TEMPERATURE_UNIT, null)?.let(TemperatureUnit::valueOf)
            ?: TemperatureUnit.CELSIUS,
        clockZone = prefs.getString(KEY_CLOCK_ZONE, null)?.let(ClockZone::valueOf) ?: ClockZone.YOURS,
        spoilerFree = prefs.getBoolean(KEY_SPOILER_FREE, false),
        reminders = prefs.getBoolean(KEY_REMINDERS, false),
        revealedSessions = prefs.getStringSet(KEY_REVEALED, null)?.map(String::toInt)?.toSet() ?: emptySet()
    )
}
