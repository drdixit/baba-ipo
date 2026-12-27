package dev.pages.babaipo.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import dev.pages.babaipo.data.AlertChoices
import dev.pages.babaipo.data.Ipo
import dev.pages.babaipo.data.Reminder
import dev.pages.babaipo.data.nextStep
import java.time.LocalDate

@Composable
fun AlertsScreen(
    /** Null until the IPO list has loaded. */
    ipos: List<Ipo>?,
    failed: Boolean,
    choices: AlertChoices,
    onReminder: (Reminder, Boolean) -> Unit,
    onUnfollow: (String) -> Unit,
    onBack: () -> Unit,
    today: LocalDate,
    notificationsOn: Boolean = true,
    onNotifications: () -> Unit = {},
) = SubPage("Alerts", onBack) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    SectionTitle("Remind me")
    Card {
        Reminder.entries.forEachIndexed { i, reminder ->
            val on = reminder in choices.reminders
            if (i > 0) Line()
            Row(
                Modifier.fillMaxWidth()
                    .toggleable(on, role = Role.Switch) { onReminder(reminder, it) }
                    .heightIn(min = 54.dp).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                val days = if (reminder.days == 1L) "1 day" else "${reminder.days} days"
                Text("$days before it ${reminder.label.lowercase()}", Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                AppleSwitch(on)
            }
        }
    }
    if (!notificationsOn) NotificationsOff(onNotifications)

    SectionTitle("Your reminders")
    Card {
        if (ipos.isNullOrEmpty()) {
            Text(
                when {
                    ipos != null -> "None yet. Open an IPO and tap Remind me."
                    failed -> "Couldn't load your reminders. Check your internet."
                    else -> "Loading"
                },
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = muted,
            )
        }
        ipos?.forEachIndexed { i, ipo ->
            if (i > 0) Line()
            Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).padding(start = 16.dp, top = 8.dp, bottom = 8.dp)) {
                    Text(ipo.name, style = MaterialTheme.typography.bodyLarge)
                    Text(ipo.nextStep(today), style = MaterialTheme.typography.bodyMedium, color = muted)
                }
                TextAction("Remove", label = "Remove ${ipo.name}") { onUnfollow(ipo.id) }
            }
        }
    }
}
