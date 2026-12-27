package com.babaipo.app

import android.app.Application
import android.app.UiModeManager
import android.content.Context
import android.os.Build
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.babaipo.app.data.IpoFeed
import com.babaipo.app.data.IpoRepository
import com.babaipo.app.data.SampleIpoRepository
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.time.LocalDateTime

data class FeedState(val feed: IpoFeed? = null, val loading: Boolean = false, val failed: Boolean = false)

enum class Reminder(val label: String) {
    Opens("Opens"),
    Closes("Closes"),
    Lists("Lists"),
}

data class AlertChoices(val followed: Set<String> = emptySet(), val reminders: Set<Reminder> = Reminder.entries.toSet())

class AppViewModel @JvmOverloads constructor(
    app: Application,
    private val repository: IpoRepository = SampleIpoRepository(),
) : AndroidViewModel(app) {
    private val prefs = app.getSharedPreferences("alerts", Context.MODE_PRIVATE)

    private val _feed = MutableStateFlow(FeedState())
    val feed = _feed.asStateFlow()

    private val _alerts = MutableStateFlow(
        AlertChoices(
            followed = prefs.getStringSet("followed", null).orEmpty().toSet(),
            reminders = Reminder.entries.filter { prefs.getBoolean(it.name, true) }.toSet(),
        ),
    )
    val alerts = _alerts.asStateFlow()

    /** Null means the user has not chosen yet, so follow the phone. */
    private val _dark = MutableStateFlow(if (prefs.contains("dark")) prefs.getBoolean("dark", false) else null)
    val dark = _dark.asStateFlow()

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
                _feed.value = FeedState(repository.load())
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

    fun setFollowed(id: String, on: Boolean) {
        _alerts.update { it.copy(followed = if (on) it.followed + id else it.followed - id) }
        prefs.edit().putStringSet("followed", _alerts.value.followed).apply()
    }

    fun setReminder(reminder: Reminder, on: Boolean) {
        _alerts.update { it.copy(reminders = if (on) it.reminders + reminder else it.reminders - reminder) }
        prefs.edit().putBoolean(reminder.name, on).apply()
    }
}
