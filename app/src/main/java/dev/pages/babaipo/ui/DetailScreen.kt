package dev.pages.babaipo.ui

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
import dev.pages.babaipo.R
import dev.pages.babaipo.data.Gmp
import dev.pages.babaipo.data.Ipo
import dev.pages.babaipo.data.Stage
import dev.pages.babaipo.data.ago
import dev.pages.babaipo.data.gmpPercent
import dev.pages.babaipo.data.isOld
import dev.pages.babaipo.data.listingPercent
import dev.pages.babaipo.data.lot
import dev.pages.babaipo.data.minInvestment
import dev.pages.babaipo.data.nextStep
import dev.pages.babaipo.data.officialPages
import dev.pages.babaipo.data.priceBand
import dev.pages.babaipo.data.rupees
import dev.pages.babaipo.data.short
import dev.pages.babaipo.data.signedPercent
import dev.pages.babaipo.data.signedRupees
import dev.pages.babaipo.data.stage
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
    notificationsOn: Boolean = true,
    onNotifications: () -> Unit = {},
) = SubPage(ipo?.name.orEmpty(), onBack) {
    when {
        ipo != null -> Details(ipo, following, onFollow, now, notificationsOn, onNotifications)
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
private fun Details(
    ipo: Ipo,
    following: Boolean,
    onFollow: (Boolean) -> Unit,
    now: LocalDateTime,
    notificationsOn: Boolean,
    onNotifications: () -> Unit,
) {
    val today = now.toLocalDate()
    val beforeListing = ipo.stage(today) != Stage.Listed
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
        if (following && !notificationsOn) NotificationsOff(onNotifications)
    }

    if (!beforeListing && ipo.listingPrice != null) {
        SectionTitle("Listed at")
        Card { ListingPrice(ipo, ipo.listingPrice) }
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
            "Lot" to ipo.lot,
            ipo.issueSize?.let { "Issue size" to "${rupees(it)} crore" },
            ipo.timesSubscribed?.let { "Subscribed" to "$it times" },
        ).toTypedArray(),
        strong = if (canStillApply) 0 else -1,
    )

    // Finished dates no longer help, so only what is still to come is listed.
    val dates = listOf("Opens" to ipo.opens, "Closes" to ipo.closes, "Allotment" to ipo.allotment, "Lists" to ipo.lists)
        .filter { beforeListing && it.second >= today }
    if (dates.isNotEmpty()) {
        SectionTitle("Dates")
        Facts(*dates.map { it.first to it.second.short() }.toTypedArray(), strong = 0)
    }

    if (ipo.officialPages.isNotEmpty()) {
        SectionTitle("Official pages")
        Card {
            ipo.officialPages.forEachIndexed { i, (name, url) ->
                if (i > 0) Line()
                LinkRow(name, url, MaterialTheme.typography.bodyLarge)
            }
        }
    }
}

@Composable
private fun ListingPrice(ipo: Ipo, price: Double) = Row(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
    Text(rupees(price), Modifier.alignByBaseline(), style = MaterialTheme.typography.headlineSmall)
    Text(
        signedPercent(ipo.listingPercent(price)),
        Modifier.alignByBaseline(),
        style = MaterialTheme.typography.bodyLarge,
        color = amountColor(price - ipo.priceHigh),
    )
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
