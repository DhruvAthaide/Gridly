package com.dhruvathaide.gridly

import android.app.Application
import android.content.Context
import androidx.appcompat.app.AppCompatDelegate
import androidx.work.ExistingWorkPolicy
import com.dhruvathaide.gridly.data.F1Repository
import com.dhruvathaide.gridly.data.assets.TrackOutlines
import com.dhruvathaide.gridly.data.cache.CacheDatabase
import com.dhruvathaide.gridly.data.cache.DiskResponseStore
import com.dhruvathaide.gridly.data.cache.ResponseStore
import com.dhruvathaide.gridly.data.cache.createCacheDatabase
import com.dhruvathaide.gridly.data.live.F1LiveTimingClient
import com.dhruvathaide.gridly.data.live.LiveFeed
import com.dhruvathaide.gridly.data.net.NetworkMonitor
import com.dhruvathaide.gridly.data.net.createLiveHttpClient
import com.dhruvathaide.gridly.data.net.createRestHttpClient
import com.dhruvathaide.gridly.data.news.NewsRepository
import com.dhruvathaide.gridly.data.openf1.OpenF1Client
import com.dhruvathaide.gridly.data.openf1.RateLimiter
import com.dhruvathaide.gridly.data.settings.SettingsStore
import com.dhruvathaide.gridly.reminders.SessionReminders
import com.dhruvathaide.gridly.widget.WidgetStore
import com.dhruvathaide.gridly.widget.worker.WidgetUpdateWorker
import io.ktor.client.HttpClient
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.shareIn
import java.io.File
import java.time.Instant

private const val MAX_CACHE_BYTES = 80L * 1024L * 1024L

// OpenF1's free tier, kept one request below the minute limit to allow for clock differences.
private const val REQUESTS_PER_SECOND = 3
private const val REQUESTS_PER_MINUTE = 29

/** The app's shared objects. The activity, the widgets and their worker use the same instances. */
class AppGraph(context: Context) {
    init {
        // Where versions before 1.1 kept their data.
        context.deleteSharedPreferences("gridly_widget_prefs")
        context.deleteSharedPreferences("gridly_general_prefs")
        context.deleteDatabase("gridly_database")
    }

    private val http: HttpClient = createRestHttpClient()
    private val limiter = RateLimiter(REQUESTS_PER_SECOND, REQUESTS_PER_MINUTE) { System.nanoTime() / 1_000_000L }

    val database: CacheDatabase = createCacheDatabase(context)
    val store: ResponseStore = DiskResponseStore(
        directory = File(context.noBackupFilesDir, "responses"),
        dao = database.cacheDao(),
        maxBytes = MAX_CACHE_BYTES
    )
    val repository = F1Repository(OpenF1Client(http, BuildConfig.OPENF1_BASE_URL, limiter), store, Instant::now)
    val news = NewsRepository(http, store, Instant::now)
    val settings = SettingsStore(context)
    val outlines = TrackOutlines(context.assets)
    val widgets = WidgetStore(File(context.noBackupFilesDir, "widgets.json"))

    /** Where live timing serves team radio clips. */
    val liveStaticBase: String = BuildConfig.LIVE_HUB_URL.removeSuffix("/signalrcore") + "/static/"

    val scope: CoroutineScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    val reminders = SessionReminders(context, repository, settings)

    /** One system callback shared by every screen that watches the connection. */
    val online: Flow<Boolean> =
        NetworkMonitor(context).online.shareIn(scope, SharingStarted.WhileSubscribed(5_000), replay = 1)

    init {
        // Widgets only redraw by themselves while Glance is composing them, and a reminder's alarm
        // has to follow the settings too.
        settings.settings
            .map { it.copy(userName = "") } // no widget shows the name
            .distinctUntilChanged()
            .drop(1)
            .onEach {
                WidgetUpdateWorker.refreshNow(context, ExistingWorkPolicy.REPLACE)
                reminders.schedule()
            }
            .launchIn(scope)
    }

    /** Built on first use, so starting the app doesn't pay for a second HTTP client. */
    val live: LiveFeed by lazy {
        LiveFeed(F1LiveTimingClient(createLiveHttpClient(), BuildConfig.LIVE_HUB_URL), online, Instant::now)
    }
}

class GridlyApp : Application() {
    val graph: AppGraph by lazy { AppGraph(this) }

    override fun onCreate() {
        super.onCreate()
        // Dark whatever the phone is set to, so dialog and sheet windows get dark system bars too.
        AppCompatDelegate.setDefaultNightMode(AppCompatDelegate.MODE_NIGHT_YES)
    }
}

val Context.appGraph: AppGraph get() = (applicationContext as GridlyApp).graph
