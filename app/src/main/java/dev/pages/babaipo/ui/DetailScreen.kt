package dev.pages.babaipo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import dev.pages.babaipo.R
import dev.pages.babaipo.data.Gmp
import dev.pages.babaipo.data.GmpHistory
import dev.pages.babaipo.data.GmpWebsite
import dev.pages.babaipo.data.Ipo
import dev.pages.babaipo.data.Stage
import dev.pages.babaipo.data.ago
import dev.pages.babaipo.data.gmpPercent
import dev.pages.babaipo.data.gmpWebsites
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
import dev.pages.babaipo.data.smeLabel
import dev.pages.babaipo.data.stage
import dev.pages.babaipo.data.stamp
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
    history: List<GmpHistory> = emptyList(),
    onNotifications: () -> Unit = {},
) = SubPage(ipo?.name.orEmpty(), onBack) {
    when {
        ipo != null -> Details(ipo, history, following, onFollow, now, notificationsOn, onNotifications)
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
    history: List<GmpHistory>,
    following: Boolean,
    onFollow: (Boolean) -> Unit,
    now: LocalDateTime,
    notificationsOn: Boolean,
    onNotifications: () -> Unit,
) {
    val today = now.toLocalDate()
    val beforeListing = ipo.stage(today) != Stage.Listed
    Text(
        ipo.nextStep(today) + ipo.smeLabel,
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
    val gmp = if (beforeListing) ipo.gmp else null
    val websites = ipo.gmpWebsites(history, today)
    if (beforeListing || websites.isNotEmpty()) {
        SectionTitle(if (beforeListing) "GMP" else "GMP before listing")
        Card {
            when {
                gmp != null -> GmpNow(ipo, gmp, now)
                beforeListing -> Text(
                    "No GMP yet",
                    Modifier.padding(16.dp),
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            FirstFew(websites, 3) { i, website ->
                key(website.now.site) {
                    if (i > 0 || beforeListing) Line()
                    Website(website, if (beforeListing) website.now.seenAt.ago(now) else website.now.seenAt.stamp())
                }
            }
        }
        if (websites.isNotEmpty()) Footnote("GMP is a grey market price. It can be wrong.")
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
        Card { OfficialPages(ipo.officialPages) }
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

@Composable
private fun GmpNow(ipo: Ipo, gmp: Gmp, now: LocalDateTime) = Row(Modifier.padding(16.dp), Arrangement.spacedBy(8.dp)) {
    val old = gmp.checkedAt.isOld(now)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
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

/** One website. Tapping it shows every number it had, newest first. */
@Composable
private fun Website(website: GmpWebsite, time: String) {
    var expanded by rememberSaveable { mutableStateOf(false) }
    val reveal = rememberReveal()
    val links = LocalUriHandler.current
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(reveal.modifier) {
        Row(
            Modifier.fillMaxWidth()
                .clickable(onClickLabel = if (expanded) "Hide history" else "Show history", role = Role.Button) {
                    expanded = !expanded
                    if (expanded) reveal.afterOpening()
                }
                .heightIn(min = 56.dp).padding(start = 16.dp, end = 12.dp, top = 8.dp, bottom = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp),
        ) {
            WebsiteNumbers(website.now, time, MaterialTheme.colorScheme.onSurface)
            ExpandArrow(expanded)
        }
        Expandable(expanded) {
            Inset {
                Spacer(Modifier.height(8.dp))
                FirstFew(website.points, 5, reveal::afterOpening) { _, point ->
                    Row(Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 6.dp).semantics(mergeDescendants = true) {}) {
                        Text(point.at.stamp(), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium, color = muted)
                        Text(signedRupees(point.rupees), style = MaterialTheme.typography.bodyMedium)
                    }
                }
                if (website.points.size < 2) {
                    Text("No changes yet", Modifier.padding(horizontal = 14.dp, vertical = 6.dp), style = MaterialTheme.typography.bodySmall, color = muted)
                }
                Spacer(Modifier.height(if (website.points.size > 5) 0.dp else 8.dp))
                HorizontalDivider(thickness = 0.7.dp)
                Box(
                    Modifier.fillMaxWidth().clickable(role = Role.Button) { links.open(website.now.url) }.heightIn(min = 48.dp),
                    Alignment.Center,
                ) { Text("Open website", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
            }
        }
    }
}
