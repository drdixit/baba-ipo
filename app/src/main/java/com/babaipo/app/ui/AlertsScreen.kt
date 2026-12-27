package com.babaipo.app.ui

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
import com.babaipo.app.AlertChoices
import com.babaipo.app.Reminder
import com.babaipo.app.data.Ipo
import com.babaipo.app.data.nextStep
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
) = SubPage("Alerts", onBack) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant

    SectionTitle("Remind me 3 days before an IPO")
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
                Text(reminder.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                AppleSwitch(on)
            }
        }
    }
    // Remove this line once notifications are connected.
    Footnote("Alerts are not sent yet.")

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
