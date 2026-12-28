package com.dhruvathaide.gridly.ui.settings

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings as SystemSettings
import android.text.format.Formatter
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.app.NotificationManagerCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LifecycleEventEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dhruvathaide.gridly.BuildConfig
import com.dhruvathaide.gridly.data.news.NEWS_SOURCES
import com.dhruvathaide.gridly.data.settings.DEFAULT_ACCENT_HEX
import com.dhruvathaide.gridly.data.settings.Settings
import com.dhruvathaide.gridly.domain.ClockZone
import com.dhruvathaide.gridly.domain.DistanceUnit
import com.dhruvathaide.gridly.domain.Driver
import com.dhruvathaide.gridly.domain.LoadState
import com.dhruvathaide.gridly.domain.TemperatureUnit
import com.dhruvathaide.gridly.ui.common.ForSession
import com.dhruvathaide.gridly.ui.design.CONTENT_MAX_WIDTH
import com.dhruvathaide.gridly.ui.design.DriverAvatar
import com.dhruvathaide.gridly.ui.design.LoadContent
import com.dhruvathaide.gridly.ui.design.SCREEN_PADDING
import com.dhruvathaide.gridly.ui.design.SectionHeader
import com.dhruvathaide.gridly.ui.design.SegmentedTabs
import com.dhruvathaide.gridly.ui.design.Skeleton
import com.dhruvathaide.gridly.ui.design.TeamLogo
import com.dhruvathaide.gridly.ui.design.TeamStripe
import com.dhruvathaide.gridly.ui.design.cardSurface
import com.dhruvathaide.gridly.ui.design.teamColor
import com.dhruvathaide.gridly.ui.theme.CarbonFiber
import com.dhruvathaide.gridly.ui.theme.TextPrimary
import com.dhruvathaide.gridly.ui.theme.TextSecondary
import com.dhruvathaide.gridly.ui.theme.TextTertiary
import com.dhruvathaide.gridly.ui.theme.colorFromHex

private const val MAX_NAME_LENGTH = 24
private const val FONT_LICENCE_ASSET = "licenses/titillium_web_ofl.txt"

private data class Accent(val name: String, val hex: String)

@Composable
fun SettingsScreen() {
    val viewModel: SettingsViewModel = viewModel()
    val settings: Settings by viewModel.settings.collectAsStateWithLifecycle()
    val drivers: LoadState<ForSession<List<Driver>>?> by viewModel.drivers.collectAsStateWithLifecycle()
    val savedBytes: Long? by viewModel.savedBytes.collectAsStateWithLifecycle()
    var editingName: Boolean by rememberSaveable { mutableStateOf(false) }
    var choosingDriver: Boolean by rememberSaveable { mutableStateOf(false) }
    var confirmingClear: Boolean by rememberSaveable { mutableStateOf(false) }
    var showingLicence: Boolean by rememberSaveable { mutableStateOf(false) }
    val field: List<Driver> = (drivers as? LoadState.Ready)?.data?.data.orEmpty()
    val favourite: Driver? = field.firstOrNull { it.number == settings.favouriteDriver }
    val context = LocalContext.current
    LaunchedEffect(Unit) { viewModel.measureSavedData() }

    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.TopCenter) {
        LazyColumn(
            modifier = Modifier.widthIn(max = CONTENT_MAX_WIDTH).fillMaxSize(),
            contentPadding = PaddingValues(SCREEN_PADDING),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "title") {
                Text("SETTINGS", style = MaterialTheme.typography.headlineSmall, color = TextPrimary)
            }
            item(key = "profile") { Profile(settings.userName, favourite) { editingName = true } }
            item(key = "driver-header") { SectionHeader("Favourite driver", Modifier) {} }
            item(key = "driver") {
                LoadContent(drivers, viewModel::retry, Modifier.fillMaxWidth(), loading = {
                    Skeleton(56.dp, Modifier.fillMaxWidth())
                }) {
                    OutlinedButton(onClick = { choosingDriver = true }, modifier = Modifier.fillMaxWidth()) {
                        Text(favourite?.fullName?.uppercase() ?: "CHOOSE A DRIVER", textAlign = TextAlign.Center)
                    }
                }
            }
            item(key = "colour-header") { SectionHeader("Team colour", Modifier) {} }
            item(key = "colour") { AccentPicker(field, settings.accentHex, viewModel::setAccent) }
            item(key = "units-header") { SectionHeader("Units", Modifier) {} }
            item(key = "units") { Units(settings, viewModel::setDistanceUnit, viewModel::setTemperatureUnit) }
            item(key = "clock-header") { SectionHeader("Session times", Modifier) {} }
            item(key = "clock") {
                SegmentedTabs(
                    labels = ClockZone.entries.map { it.shortLabel },
                    selected = settings.clockZone.ordinal,
                    onSelect = { viewModel.setClockZone(ClockZone.entries[it]) },
                    modifier = Modifier
                )
            }
            item(key = "reminder-header") { SectionHeader("Reminders", Modifier) {} }
            item(key = "reminder") { ReminderSwitch(settings.reminders, viewModel::setReminders) }
            item(key = "spoiler-header") { SectionHeader("Spoilers", Modifier) {} }
            item(key = "spoiler") {
                SwitchCard(
                    title = "Spoiler-free",
                    description = "Keeps results, standings and headlines covered until you ask to see them.",
                    checked = settings.spoilerFree,
                    onChange = viewModel::setSpoilerFree
                )
            }
            item(key = "news-header") { SectionHeader("News sources", Modifier) {} }
            item(key = "news") { Sources(settings.mutedFeeds, viewModel::setFeedMuted) }
            item(key = "data-header") { SectionHeader("Saved data", Modifier) {} }
            item(key = "data") {
                Column(Modifier.fillMaxWidth().cardSurface().padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    val size: String = savedBytes?.let { Formatter.formatShortFileSize(context, it) } ?: "…"
                    Text(
                        "$size of races, standings and news is kept on this device so it opens without a connection.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                    OutlinedButton(onClick = { confirmingClear = true }) { Text("CLEAR SAVED DATA") }
                }
            }
            item(key = "about") {
                Column(Modifier.fillMaxWidth().padding(vertical = 8.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                    Text("Gridly ${BuildConfig.VERSION_NAME}", style = MaterialTheme.typography.labelMedium, color = TextSecondary)
                    Text(
                        "Made by Dhruv Athaide. Data from OpenF1 and the F1 live timing service. " +
                            "An unofficial app, not affiliated with Formula 1.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextTertiary,
                        textAlign = TextAlign.Center
                    )
                    TextButton(onClick = { showingLicence = true }) { Text("FONT LICENCE") }
                }
            }
        }
    }

    if (editingName) {
        NameDialog(
            settings.userName,
            {
                viewModel.setUserName(it)
                editingName = false
            }
        ) { editingName = false }
    }
    if (choosingDriver) {
        val choose: (Int) -> Unit = {
            viewModel.setFavouriteDriver(it)
            choosingDriver = false
        }
        DriverChooser(field, settings.favouriteDriver, choose) {
            choosingDriver = false
        }
    }
    if (confirmingClear) {
        AlertDialog(
            onDismissRequest = { confirmingClear = false },
            title = { Text("Clear saved data?") },
            text = { Text("Races and news will be downloaded again the next time you open them.") },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.clearSavedData()
                    confirmingClear = false
                }) { Text("CLEAR") }
            },
            dismissButton = { TextButton(onClick = { confirmingClear = false }) { Text("KEEP") } }
        )
    }
    if (showingLicence) {
        val licence: String = remember {
            context.assets.open(FONT_LICENCE_ASSET).bufferedReader().use { it.readText() }
        }
        AlertDialog(
            onDismissRequest = { showingLicence = false },
            title = { Text("Titillium Web") },
            text = {
                Column(Modifier.verticalScroll(rememberScrollState())) {
                    Text(licence, style = MaterialTheme.typography.bodySmall)
                }
            },
            confirmButton = { TextButton(onClick = { showingLicence = false }) { Text("CLOSE") } }
        )
    }
}

@Composable
private fun Profile(name: String, favourite: Driver?, onEdit: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .cardSurface()
            .clickable(onClickLabel = "Change your name", role = Role.Button, onClick = onEdit)
            .padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (favourite != null) {
            DriverAvatar(favourite, 64.dp, Modifier)
        } else {
            Box(
                Modifier.size(64.dp).clip(CircleShape).background(MaterialTheme.colorScheme.primary.copy(alpha = 0.3f)),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name.trim().take(1).uppercase().ifEmpty { "+" },
                    style = MaterialTheme.typography.headlineSmall,
                    color = TextPrimary
                )
            }
        }
        Column(Modifier.weight(1f)) {
            Text("SUPER LICENCE", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
            Text(
                text = name.ifEmpty { "Add your name" },
                style = MaterialTheme.typography.titleLarge,
                color = if (name.isEmpty()) TextTertiary else TextPrimary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = favourite?.let { "Supports ${it.shortName} · ${it.teamName}" } ?: "No favourite driver yet",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

/** The default red, then each team in the latest race. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPicker(field: List<Driver>, selected: String, onSelect: (String) -> Unit) {
    val teams: List<Accent> = field
        .mapNotNull { driver -> driver.teamColour?.let { Accent(driver.teamName, it.uppercase()) } }
        .distinctBy { it.name }
    FlowRow(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        (listOf(Accent("Gridly red", DEFAULT_ACCENT_HEX)) + teams).forEach { accent ->
            AccentSwatch(accent, accent.hex.equals(selected, ignoreCase = true)) { onSelect(accent.hex) }
        }
    }
}

@Composable
private fun AccentSwatch(accent: Accent, selected: Boolean, onSelect: () -> Unit) {
    val colour: Color = colorFromHex(accent.hex, TextTertiary)
    val ring: Color by animateColorAsState(if (selected) TextPrimary else Color.Transparent, label = "ring")
    Box(
        modifier = Modifier
            .size(56.dp)
            .clip(CircleShape)
            .border(2.dp, ring, CircleShape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onSelect)
            .semantics { contentDescription = accent.name }
            .padding(6.dp)
            .clip(CircleShape)
            .background(colour.copy(alpha = 0.28f))
            .border(3.dp, colour, CircleShape),
        contentAlignment = Alignment.Center
    ) {
        if (accent.hex == DEFAULT_ACCENT_HEX) {
            Text("G", style = MaterialTheme.typography.titleMedium, color = TextPrimary)
        } else {
            TeamLogo(accent.name, 26.dp, Modifier)
        }
    }
}

@Composable
private fun Units(
    settings: Settings,
    onDistance: (DistanceUnit) -> Unit,
    onTemperature: (TemperatureUnit) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SegmentedTabs(
            labels = DistanceUnit.entries.map { it.speedLabel },
            selected = settings.distanceUnit.ordinal,
            onSelect = { onDistance(DistanceUnit.entries[it]) },
            modifier = Modifier
        )
        SegmentedTabs(
            labels = TemperatureUnit.entries.map { it.label },
            selected = settings.temperatureUnit.ordinal,
            onSelect = { onTemperature(TemperatureUnit.entries[it]) },
            modifier = Modifier
        )
    }
}

/** Shows off while Android blocks notifications, whatever was chosen, and offers the way to allow them. */
@Composable
private fun ReminderSwitch(enabled: Boolean, onChange: (Boolean) -> Unit) {
    val context: Context = LocalContext.current
    val manager: NotificationManagerCompat = NotificationManagerCompat.from(context)
    var allowed: Boolean by remember { mutableStateOf(manager.areNotificationsEnabled()) }
    var refused: Boolean by rememberSaveable { mutableStateOf(false) }
    // The permission can change in system settings while the app is in the background.
    LifecycleEventEffect(Lifecycle.Event.ON_RESUME) { allowed = manager.areNotificationsEnabled() }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        allowed = granted
        refused = !granted
        onChange(granted)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        SwitchCard(
            title = "Session reminders",
            description = "A notification one to two hours before each session starts.",
            checked = enabled && allowed
        ) { wanted ->
            if (wanted && !allowed && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                ask.launch(Manifest.permission.POST_NOTIFICATIONS)
            } else {
                onChange(wanted)
            }
        }
        if (!allowed && (enabled || refused)) {
            TextButton(onClick = {
                context.startActivity(
                    Intent(SystemSettings.ACTION_APP_NOTIFICATION_SETTINGS)
                        .putExtra(SystemSettings.EXTRA_APP_PACKAGE, context.packageName)
                )
            }) { Text("ALLOW NOTIFICATIONS IN SYSTEM SETTINGS") }
        }
    }
}

@Composable
private fun SwitchCard(title: String, description: String, checked: Boolean, onChange: (Boolean) -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .cardSurface()
            .toggleable(value = checked, role = Role.Switch, onValueChange = onChange)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.bodyLarge, color = TextPrimary)
            Text(description, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Switch(checked = checked, onCheckedChange = null)
    }
}

@Composable
private fun Sources(muted: Set<String>, onChange: (String, Boolean) -> Unit) {
    Column(Modifier.fillMaxWidth().cardSurface().padding(horizontal = 16.dp, vertical = 4.dp)) {
        NEWS_SOURCES.forEach { source ->
            val shown: Boolean = source.name !in muted
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .toggleable(value = shown, role = Role.Switch) { onChange(source.name, !it) }
                    .heightIn(min = 48.dp)
                    .padding(vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(source.name, style = MaterialTheme.typography.bodyLarge, color = TextPrimary, modifier = Modifier.weight(1f))
                Switch(checked = shown, onCheckedChange = null)
            }
        }
    }
}

@Composable
private fun NameDialog(current: String, onSave: (String) -> Unit, onDismiss: () -> Unit) {
    var name: String by rememberSaveable { mutableStateOf(current) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Your name") },
        text = {
            OutlinedTextField(value = name, onValueChange = { name = it.take(MAX_NAME_LENGTH) }, singleLine = true)
        },
        confirmButton = { TextButton(onClick = { onSave(name) }) { Text("SAVE") } },
        dismissButton = { TextButton(onClick = onDismiss) { Text("CANCEL") } }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DriverChooser(drivers: List<Driver>, selected: Int?, onPick: (Int) -> Unit, onDismiss: () -> Unit) {
    ModalBottomSheet(onDismissRequest = onDismiss, modifier = Modifier.statusBarsPadding(), containerColor = CarbonFiber) {
        LazyColumn(Modifier.fillMaxWidth().padding(bottom = 16.dp)) {
            items(drivers, key = { it.number }) { driver ->
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .selectable(selected = driver.number == selected, role = Role.RadioButton) { onPick(driver.number) }
                        .height(IntrinsicSize.Min)
                        .padding(horizontal = 20.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TeamStripe(teamColor(driver.teamColour))
                    DriverAvatar(driver, 40.dp, Modifier)
                    Column(Modifier.weight(1f)) {
                        Text(driver.fullName, style = MaterialTheme.typography.titleSmall, color = TextPrimary)
                        Text(driver.teamName, style = MaterialTheme.typography.bodySmall, color = TextTertiary)
                    }
                    if (driver.number == selected) {
                        Text("✓", fontSize = 20.sp, color = MaterialTheme.colorScheme.primary)
                    }
                }
            }
        }
    }
}
