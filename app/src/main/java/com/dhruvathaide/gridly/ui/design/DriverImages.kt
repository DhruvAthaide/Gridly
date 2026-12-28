package com.dhruvathaide.gridly.ui.design

import android.annotation.SuppressLint
import android.content.Context
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import coil.compose.SubcomposeAsyncImage
import com.dhruvathaide.gridly.domain.Driver
import com.dhruvathaide.gridly.ui.theme.SurfaceHighlight
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.colorFromHex
import java.text.Normalizer

// Bundled file names that don't follow "driver_<surname>".
private val PORTRAIT_FILES: Map<String, String> = mapOf(
    "perez" to "checo",
    "russell" to "russel",
    "lindblad" to "lindbad",
    "bortoleto" to "bortoletto",
    "piastri" to "oscar",
    "sainz_jr." to "sainz"
)

private val LOGO_FILES: Map<String, String> = mapOf(
    "haas" to "haas_f1_team",
    "cadillac_f1_team" to "cadillac"
)

/** The car's team colour, or a neutral when OpenF1 sends none. */
fun teamColor(hex: String?): Color = colorFromHex(hex, SurfaceHighlight)

/** The driver's photo: from OpenF1, else the bundled portrait, else their initials. */
@Composable
fun DriverAvatar(driver: Driver, size: Dp, modifier: Modifier) {
    val context = LocalContext.current
    val portrait: Int? = remember(driver.lastName) {
        drawableId(context, "driver_", driver.lastName, PORTRAIT_FILES)
    }
    val offline: @Composable () -> Unit = {
        if (portrait != null) {
            Image(painterResource(portrait), null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop)
        } else {
            Initials(driver, size)
        }
    }
    Box(modifier.size(size).clip(CircleShape).background(teamColor(driver.teamColour).copy(alpha = 0.35f))) {
        if (driver.headshotUrl == null) {
            offline()
        } else {
            SubcomposeAsyncImage(
                model = driver.headshotUrl,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                alignment = Alignment.TopCenter,
                contentScale = ContentScale.Crop,
                loading = { offline() },
                error = { offline() }
            )
        }
    }
}

@Composable
private fun Initials(driver: Driver, size: Dp) {
    val letters: String = listOf(driver.firstName, driver.lastName)
        .mapNotNull { it.firstOrNull()?.toString() }.joinToString("").ifEmpty { "#" }
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        // Sized from the circle, so large accessibility fonts can't overflow it.
        Text(
            text = letters,
            fontSize = with(LocalDensity.current) { (size * 0.36f).toSp() },
            fontWeight = FontWeight.Bold,
            color = TextPrimary,
            style = MaterialTheme.typography.titleMedium
        )
    }
}

/** Draws nothing for a team without a bundled logo. */
@Composable
fun TeamLogo(teamName: String, size: Dp, modifier: Modifier) {
    val context = LocalContext.current
    val logo: Int? = remember(teamName) { drawableId(context, "logo_", teamName, LOGO_FILES) }
    if (logo != null) Image(painterResource(logo), null, modifier.size(size))
}

// Looked up by name because teams and drivers arrive as data.
@SuppressLint("DiscouragedApi")
private fun drawableId(context: Context, prefix: String, name: String, files: Map<String, String>): Int? {
    val plain: String = Normalizer.normalize(name.trim().lowercase(), Normalizer.Form.NFD)
        .replace(Regex("\\p{M}"), "")
        .replace(" ", "_")
    if (plain.isEmpty()) return null
    val id: Int = context.resources.getIdentifier(prefix + (files[plain] ?: plain), "drawable", context.packageName)
    return id.takeIf { it != 0 }
}
