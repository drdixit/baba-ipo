package com.babaipo.app.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import com.babaipo.app.R
import com.babaipo.app.data.Gmp
import com.babaipo.app.data.Ipo
import com.babaipo.app.data.ago
import com.babaipo.app.data.gmpPercent
import com.babaipo.app.data.isOld
import com.babaipo.app.data.minInvestment
import com.babaipo.app.data.nextStep
import com.babaipo.app.data.priceBand
import com.babaipo.app.data.rupees
import com.babaipo.app.data.short
import com.babaipo.app.data.signedPercent
import com.babaipo.app.data.signedRupees
import java.time.LocalDateTime

@Composable
fun DetailScreen(
    ipo: Ipo?,
    loaded: Boolean,
    failed: Boolean,
    onRefresh: () -> Unit,
    following: Boolean,
    onFollow: (Boolean) -> Unit,
    onBack: () -> Unit,
    now: LocalDateTime,
) = SubPage(ipo?.name.orEmpty(), onBack) {
    when {
        ipo != null -> Details(ipo, following, onFollow, now)
        loaded -> Message("IPO not found", "Go back and choose another one.")
        failed -> Message("Couldn't load this IPO", "Check your internet and try again.") {
            TextAction("Try again", onClick = onRefresh)
        }
        else -> Box(Modifier.fillMaxWidth(), Alignment.Center) {
            CircularProgressIndicator(color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun Details(ipo: Ipo, following: Boolean, onFollow: (Boolean) -> Unit, now: LocalDateTime) {
    val today = now.toLocalDate()
    val beforeListing = today <= ipo.lists
    Text(
        // SME IPOs work differently and cost far more to enter, so only they get a label.
        ipo.nextStep(today) + if (ipo.board == "SME") " · SME" else "",
        Modifier.padding(top = 4.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (beforeListing) {
        MainButton(
            text = if (following) "Reminder on" else "Remind me",
            icon = if (following) R.drawable.ic_bell_filled else R.drawable.ic_bell,
            filled = !following,
            modifier = Modifier.padding(top = 20.dp),
        ) { onFollow(!following) }
    }

    val gmp = ipo.gmp
    if (gmp != null) {
        SectionTitle("GMP")
        GmpCard(ipo, gmp, now)
        Footnote("GMP is a grey market price. It can be wrong.")
    } else if (beforeListing) {
        SectionTitle("GMP")
        Card {
            Text(
                "No GMP yet",
                Modifier.padding(16.dp),
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }

    Spacer(Modifier.height(24.dp))
    val canStillApply = today <= ipo.closes
    Facts(
        *listOfNotNull(
            if (canStillApply) "Minimum investment" to rupees(ipo.minInvestment) else null,
            "Price per share" to ipo.priceBand,
            ipo.timesSubscribed?.let { "Subscribed" to "$it times" },
        ).toTypedArray(),
        strong = if (canStillApply) 0 else -1,
    )

    // Finished dates no longer help, so only what is still to come is listed.
    val dates = listOf("Opens" to ipo.opens, "Closes" to ipo.closes, "Allotment" to ipo.allotment, "Lists" to ipo.lists)
        .filter { it.second >= today }
    if (dates.isNotEmpty()) {
        SectionTitle("Dates")
        Facts(*dates.map { it.first to it.second.short() }.toTypedArray(), strong = 0)
    }
}

/** Tap the number to see its sources, the same as on the list. */
@Composable
private fun GmpCard(ipo: Ipo, gmp: Gmp, now: LocalDateTime) = Card {
    var expanded by rememberSaveable(ipo.id) { mutableStateOf(false) }
    val old = gmp.checkedAt.isOld(now)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxWidth()
            .clickable(onClickLabel = if (expanded) "Hide sources" else "Show sources", role = Role.Button) { expanded = !expanded }
            .heightIn(min = 64.dp).padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Row(Modifier.weight(1f), Arrangement.spacedBy(8.dp)) {
            Text(
                signedRupees(gmp.rupees),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.headlineSmall,
                color = if (old) muted else amountColor(gmp.rupees),
            )
            Text(
                if (old) gmp.checkedAt.ago(now) else signedPercent(ipo.gmpPercent(gmp)),
                Modifier.alignByBaseline(),
                style = MaterialTheme.typography.bodyLarge,
                color = muted,
            )
        }
        ExpandArrow(expanded)
    }
    Expandable(expanded) { GmpSources(gmp, now) }
}
