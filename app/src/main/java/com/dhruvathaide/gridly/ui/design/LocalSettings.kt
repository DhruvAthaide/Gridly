package com.dhruvathaide.gridly.ui.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import com.dhruvathaide.gridly.data.settings.Settings
import java.time.ZoneId
import java.time.ZoneOffset

/** The user's preferences, for any screen that formats or highlights by them. */
val LocalSettings: ProvidableCompositionLocal<Settings> =
    compositionLocalOf { error("MainActivity provides the settings") }

/** The zone to show a session's times in, by the user's choice. */
@Composable
fun sessionZone(trackOffset: ZoneOffset): ZoneId = LocalSettings.current.clockZone.zone(trackOffset)
