package dev.pages.babaipo

import android.app.Application
import android.app.UiModeManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.SavedStateHandle
import androidx.lifecycle.viewModelScope
import dev.pages.babaipo.data.FirestoreIpoRepository
import dev.pages.babaipo.data.GmpHistory
import dev.pages.babaipo.data.IpoFeed
import dev.pages.babaipo.data.IpoRepository
import dev.pages.babaipo.data.Reminder
import java.io.File
import java.io.IOException
import java.time.LocalDateTime
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** [justRefreshed] is true for a moment after a refresh someone asked for has worked. */
data class FeedState(
    val feed: IpoFeed? = null,
    val loading: Boolean = false,
    val failed: Boolean = false,
    val justRefreshed: Boolean = false,
)

/** Ready is not Available: the screen must notice a download that ends at once because the file was already there. */
enum class UpdateState { None, Available, Downloading, Ready, Failed }

class AppViewModel @JvmOverloads constructor(
    app: Application,
    private val saved: SavedStateHandle,
    private val repository: IpoRepository = FirestoreIpoRepository(),
) : AndroidViewModel(app) {
    private val prefs = app.alertPrefs

    private val _feed = MutableStateFlow(FeedState())
    val feed = _feed.asStateFlow()

    private val _alerts = MutableStateFlow(prefs.alertChoices())
    val alerts = _alerts.asStateFlow()

    /** Null means the user has not chosen yet, so follow the phone. */
    private val _dark = MutableStateFlow(if (prefs.contains("dark")) prefs.getBoolean("dark", false) else null)
    val dark = _dark.asStateFlow()

    private val _update = MutableStateFlow(UpdateState.None)
    val update = _update.asStateFlow()
    private var newVersion: String? = null
    private var apk: File? = null

    /** Someone tapped Update and has not seen Android's install screen yet. Survives Android closing the app meanwhile. */
    private var wantsUpdate: Boolean
        get() = saved["wantsUpdate"] ?: false
        set(value) { saved["wantsUpdate"] = value }
    private var lastUpdateCheck = LocalDateTime.MIN

    private var lastTry = LocalDateTime.MIN
    private var note: Job? = null

    init { load(byHand = false) }

    fun setDark(on: Boolean) {
        _dark.value = on
        prefs.edit().putBoolean("dark", on).apply()
        // Lets Android draw the launch screen in the chosen mode too.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getApplication<Application>().getSystemService(UiModeManager::class.java)
                .setApplicationNightMode(if (on) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO)
        }
    }

    fun refresh() = load(byHand = true)

    private fun load(byHand: Boolean) {
        if (_feed.value.loading) return
        note?.cancel()
        val started = TimeSource.Monotonic.markNow()
        // The answer often comes at once. Someone who pulled needs to see that something happened.
        suspend fun beSeen() { if (byHand) delay(1.seconds - started.elapsedNow()) }
        lastTry = LocalDateTime.now()
        // Old data keeps its "No connection" label until a refresh really works.
        _feed.update { it.copy(loading = true, failed = it.failed && it.feed != null, justRefreshed = false) }
        viewModelScope.launch {
            try {
                val feed = repository.load()
                beSeen()
                _feed.value = FeedState(feed, failed = feed.fromCache, justRefreshed = byHand && !feed.fromCache)
                note = viewModelScope.launch {
                    delay(3.seconds)
                    _feed.update { it.copy(justRefreshed = false) }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                beSeen()
                _feed.update { it.copy(loading = false, failed = true) }
            }
        }
    }

    /** Null when it could not be loaded: the page still works without it. */
    suspend fun gmpHistory(id: String): List<GmpHistory>? = try {
        repository.gmpHistory(id)
    } catch (e: CancellationException) {
        throw e
    } catch (_: Exception) {
        null
    }

    /** Called often while the app is on screen. Loads at most every 15 minutes, even when loading fails. */
    fun refreshIfStale(now: LocalDateTime) {
        if (lastTry.plusMinutes(15) < now) load(byHand = false)
    }

    fun checkForUpdate(now: LocalDateTime) {
        if (_update.value != UpdateState.None || lastUpdateCheck.plusHours(6) >= now) return
        lastUpdateCheck = now
        viewModelScope.launch {
            // No internet is fine here: the next check is soon enough.
            val version = try { Updates.newer() } catch (_: IOException) { null } ?: return@launch
            newVersion = version
            // A download that started meanwhile keeps its own state.
            _update.compareAndSet(UpdateState.None, UpdateState.Available)
        }
    }

    fun startUpdate() {
        wantsUpdate = true
        continueUpdate()
    }

    /** The next step after Update was tapped. Call it whenever the app is on screen: it waits for the "allow installs" switch. */
    fun continueUpdate() {
        val app = getApplication<Application>()
        if (!wantsUpdate || _update.value == UpdateState.Downloading || !app.packageManager.canRequestPackageInstalls()) return
        val ready = apk?.takeIf { it.exists() }
        if (ready != null) {
            wantsUpdate = false
            Updates.install(app, ready)
            return
        }
        _update.value = UpdateState.Downloading
        viewModelScope.launch {
            _update.value = try {
                val version = newVersion ?: Updates.newer()
                newVersion = version
                apk = version?.let { Updates.download(app, it) }
                if (version == null) wantsUpdate = false
                if (version == null) UpdateState.None else UpdateState.Ready
            } catch (_: IOException) {
                wantsUpdate = false
                UpdateState.Failed
            }
        }
    }

    fun setFollowed(id: String, on: Boolean) {
        _alerts.update { it.copy(followed = if (on) it.followed + id else it.followed - id) }
        prefs.edit().putStringSet("followed", _alerts.value.followed).apply()
    }

    fun setReminder(reminder: Reminder, on: Boolean) {
        _alerts.update { it.copy(reminders = if (on) it.reminders + reminder else it.reminders - reminder) }
        prefs.edit().putBoolean(reminder.name, on).apply()
    }
}
