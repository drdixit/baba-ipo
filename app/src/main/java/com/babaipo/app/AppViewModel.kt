package com.babaipo.app

import android.app.Application
import android.content.Context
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

data class FeedState(val feed: IpoFeed? = null, val loading: Boolean = false, val failed: Boolean = false)

enum class Reminder(val label: String) {
    Opens("An IPO opens"),
    Closes("An IPO closes"),
    Lists("Shares list"),
}

data class AlertChoices(val followed: Set<String> = emptySet(), val reminders: Set<Reminder> = Reminder.entries.toSet())

class AppViewModel(app: Application) : AndroidViewModel(app) {
    private val repository: IpoRepository = SampleIpoRepository()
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

    init { refresh() }

    fun refresh() {
        if (_feed.value.loading) return
        _feed.update { it.copy(loading = true, failed = false) }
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

    fun setFollowed(id: String, on: Boolean) {
        _alerts.update { it.copy(followed = if (on) it.followed + id else it.followed - id) }
        prefs.edit().putStringSet("followed", _alerts.value.followed).apply()
    }

    fun setReminder(reminder: Reminder, on: Boolean) {
        _alerts.update { it.copy(reminders = if (on) it.reminders + reminder else it.reminders - reminder) }
        prefs.edit().putBoolean(reminder.name, on).apply()
    }
}
