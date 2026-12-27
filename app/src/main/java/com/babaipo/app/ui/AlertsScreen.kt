package com.babaipo.app.ui

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.babaipo.app.AlertChoices
import com.babaipo.app.Reminder
import com.babaipo.app.data.Ipo
import com.babaipo.app.data.nextStep
import java.time.LocalDate

@Composable
fun AlertsScreen(
    ipos: List<Ipo>,
    choices: AlertChoices,
    onReminder: (Reminder, Boolean) -> Unit,
    onUnfollow: (String) -> Unit,
    onBack: () -> Unit,
    today: LocalDate = LocalDate.now(),
) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Scaffold(topBar = { BackBar("Alerts", onBack) }) { insets ->
        Box(Modifier.padding(insets).fillMaxSize(), Alignment.TopCenter) {
            Column(
                Modifier.verticalScroll(rememberScrollState()).widthIn(max = 640.dp).fillMaxWidth()
                    .padding(start = 16.dp, end = 16.dp, bottom = 32.dp),
            ) {
                // Remove this line once notifications are connected.
                Text("Preview: your choices are saved, but alerts are not sent yet.", style = MaterialTheme.typography.bodyMedium, color = muted)

                SectionTitle("Remind me 3 days before")
                Reminder.entries.forEach { reminder ->
                    val on = reminder in choices.reminders
                    Row(
                        Modifier.fillMaxWidth()
                            .toggleable(on, role = Role.Switch) { onReminder(reminder, it) }
                            .heightIn(min = 56.dp),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Text(reminder.label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
                        Switch(checked = on, onCheckedChange = null)
                    }
                }

                SectionTitle("IPOs you follow")
                if (ipos.isEmpty()) {
                    Text("None yet. Open an IPO and tap Remind me.", style = MaterialTheme.typography.bodyLarge, color = muted)
                }
                ipos.forEach { ipo ->
                    Row(Modifier.fillMaxWidth().heightIn(min = 64.dp), verticalAlignment = Alignment.CenterVertically) {
                        Column(Modifier.weight(1f)) {
                            Text(ipo.name, style = MaterialTheme.typography.bodyLarge)
                            Text(ipo.nextStep(today), style = MaterialTheme.typography.bodyMedium, color = muted)
                        }
                        TextButton(
                            onClick = { onUnfollow(ipo.id) },
                            Modifier.semantics { contentDescription = "Remove ${ipo.name}" },
                        ) { Text("Remove") }
                    }
                }
            }
        }
    }
}
