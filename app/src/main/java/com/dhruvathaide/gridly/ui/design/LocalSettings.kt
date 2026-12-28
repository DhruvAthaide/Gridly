package com.dhruvathaide.gridly.ui.design

import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.compositionLocalOf
import com.dhruvathaide.gridly.data.settings.Settings

/** The user's preferences, for any screen that formats or highlights by them. */
val LocalSettings: ProvidableCompositionLocal<Settings> =
    compositionLocalOf { error("MainActivity provides the settings") }
