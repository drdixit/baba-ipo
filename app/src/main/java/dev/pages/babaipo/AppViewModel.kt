package dev.pages.babaipo

import android.app.Application
import android.app.UiModeManager
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import dev.pages.babaipo.data.FirestoreIpoRepository
import dev.pages.babaipo.data.IpoFeed
import dev.pages.babaipo.data.IpoRepository
import dev.pages.babaipo.data.Reminder
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.IOException
import java.time.LocalDateTime

data class FeedState(val feed: IpoFeed? = null, val loading: Boolean = false, val failed: Boolean = false)

enum class UpdateState { None, Available, Downloading, Failed }

class AppViewModel @JvmOverloads constructor(
    app: Application,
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
    private var lastUpdateCheck = LocalDateTime.MIN

    private var lastTry = LocalDateTime.MIN

    init { refresh() }

    fun setDark(on: Boolean) {
        _dark.value = on
        prefs.edit().putBoolean("dark", on).apply()
        // Lets Android draw the launch screen in the chosen mode too.
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            getApplication<Application>().getSystemService(UiModeManager::class.java)
                .setApplicationNightMode(if (on) UiModeManager.MODE_NIGHT_YES else UiModeManager.MODE_NIGHT_NO)
        }
    }

    fun refresh() {
        if (_feed.value.loading) return
        lastTry = LocalDateTime.now()
        // Old data keeps its "No connection" label until a refresh really works.
        _feed.update { it.copy(loading = true, failed = it.failed && it.feed != null) }
        viewModelScope.launch {
            try {
                val feed = repository.load()
                _feed.value = FeedState(feed, failed = feed.fromCache)
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                _feed.update { it.copy(loading = false, failed = true) }
            }
        }
    }

    /** Called often while the app is on screen. Loads at most every 15 minutes, even when loading fails. */
    fun refreshIfStale(now: LocalDateTime) {
        if (lastTry.plusMinutes(15) < now) refresh()
    }

    fun checkForUpdate(now: LocalDateTime) {
        if (_update.value != UpdateState.None || lastUpdateCheck.plusHours(6) >= now) return
        lastUpdateCheck = now
        viewModelScope.launch {
            // No internet is fine here: the next check is soon enough.
            newVersion = try { Updates.newer() } catch (_: IOException) { null }
            if (newVersion != null) _update.value = UpdateState.Available
        }
    }

    fun installUpdate() {
        val version = newVersion ?: return
        if (_update.value == UpdateState.Downloading) return
        _update.value = UpdateState.Downloading
        viewModelScope.launch {
            _update.value = try {
                Updates.install(getApplication(), Updates.download(getApplication(), version))
                UpdateState.Available
            } catch (_: IOException) {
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
