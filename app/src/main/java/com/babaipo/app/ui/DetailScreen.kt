package com.babaipo.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.babaipo.app.R
import com.babaipo.app.data.Gmp
import com.babaipo.app.data.Ipo
import com.babaipo.app.data.ago
import com.babaipo.app.data.gmpPercent
import com.babaipo.app.data.grouped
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
    loading: Boolean,
    following: Boolean,
    onFollow: (Boolean) -> Unit,
    onBack: () -> Unit,
    now: LocalDateTime = LocalDateTime.now(),
) = SubPage(ipo?.name.orEmpty(), onBack) {
    when {
        ipo != null -> Details(ipo, following, onFollow, now)
        loading -> CircularProgressIndicator()
        else -> Message("IPO not found", "Go back and choose another one.")
    }
}

@Composable
private fun Details(ipo: Ipo, following: Boolean, onFollow: (Boolean) -> Unit, now: LocalDateTime) {
    val today = now.toLocalDate()
    val beforeListing = today <= ipo.lists
    Text(
        "${ipo.nextStep(today)} · ${ipo.board}",
        Modifier.padding(start = 4.dp, top = 4.dp),
        style = MaterialTheme.typography.bodyLarge,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
    if (beforeListing) {
        MainButton(
            text = if (following) "Following" else "Remind me",
            icon = if (following) R.drawable.ic_bell_filled else R.drawable.ic_bell,
            filled = !following,
            modifier = Modifier.padding(top = 20.dp),
        ) { onFollow(!following) }
    }

    SectionTitle("To apply")
    Facts(
        "Minimum investment" to rupees(ipo.minInvestment),
        "Price per share" to ipo.priceBand,
        "Minimum shares" to grouped(ipo.lotSize * ipo.minLots),
        strong = 0,
    )

    val gmp = ipo.gmp
    if (gmp != null) {
        SectionTitle("Unofficial GMP")
        GmpCard(ipo, gmp, now)
        Footnote("Grey market prices are not verified and can be wrong.")
    } else if (beforeListing) {
        SectionTitle("Unofficial GMP")
        Facts("No GMP yet" to "")
    }

    SectionTitle("Dates")
    val dates = listOf("Opens" to ipo.opens, "Closes" to ipo.closes, "Allotment" to ipo.allotment, "Lists" to ipo.lists)
    Facts(*dates.map { it.first to it.second.short() }.toTypedArray(), strong = dates.indexOfFirst { it.second >= today })

    SectionTitle("About this IPO")
    Facts(
        *listOfNotNull(
            "Issue size" to "${rupees(ipo.issueSizeCrore)} crore",
            ipo.timesSubscribed?.let { "Subscribed" to "$it times" },
        ).toTypedArray(),
    )
}

@Composable
private fun GmpCard(ipo: Ipo, gmp: Gmp, now: LocalDateTime) = Card {
    var showSources by rememberSaveable(ipo.id) { mutableStateOf(false) }
    val old = gmp.isOld(now)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 2.dp), Arrangement.spacedBy(8.dp)) {
        Text(
            signedRupees(gmp.rupees),
            Modifier.alignByBaseline(),
            style = MaterialTheme.typography.headlineSmall,
            color = if (old) muted else amountColor(gmp.rupees),
        )
        Text(
            if (old) "Old, from ${gmp.checkedAt.ago(now)}" else signedPercent(ipo.gmpPercent(gmp)),
            Modifier.alignByBaseline(),
            style = MaterialTheme.typography.bodyLarge,
            color = muted,
        )
    }
    TextAction(if (showSources) "Hide sources" else "Show sources") { showSources = !showSources }
    AnimatedVisibility(showSources) {
        Column {
            GmpSources(gmp, now)
            gmp.history.forEach {
                Line()
                Fact(it.date.short(), rupees(it.rupees))
            }
        }
    }
}
