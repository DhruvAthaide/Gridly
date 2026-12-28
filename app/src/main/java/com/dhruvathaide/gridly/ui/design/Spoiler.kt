package com.dhruvathaide.gridly.ui.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary

/** Records that the user asked to see a session's outcome. */
val LocalReveal: ProvidableCompositionLocal<(Int) -> Unit> =
    staticCompositionLocalOf { error("MainActivity provides the reveal action") }

/** Stands where an outcome would, until the user asks to see the session's. */
@Composable
fun SpoilerCover(sessionKey: Int, message: String, modifier: Modifier) {
    val reveal: (Int) -> Unit = LocalReveal.current
    Column(
        modifier = modifier.cardSurface().padding(20.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Text("SPOILER-FREE", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        Text(message, style = MaterialTheme.typography.bodyMedium, color = TextSecondary, textAlign = TextAlign.Center)
        OutlinedButton(onClick = { reveal(sessionKey) }) { Text("SHOW") }
    }
}
