package com.babaipo.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.unit.dp
import com.babaipo.app.R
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
) {
    Scaffold(topBar = { BackBar(ipo?.name.orEmpty(), onBack) }) { insets ->
        Box(Modifier.padding(insets).fillMaxSize(), Alignment.TopCenter) {
            when {
                ipo != null -> Details(ipo, following, onFollow, now)
                loading -> CircularProgressIndicator(Modifier.align(Alignment.Center))
                else -> Message("IPO not found", "Go back and choose another one.")
            }
        }
    }
}

@Composable
private fun Details(ipo: Ipo, following: Boolean, onFollow: (Boolean) -> Unit, now: LocalDateTime) {
    val today = now.toLocalDate()
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(
        Modifier.verticalScroll(rememberScrollState()).widthIn(max = 640.dp).fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp),
    ) {
        Text(ipo.nextStep(today), style = MaterialTheme.typography.headlineSmall)
        Text("${ipo.board} IPO", style = MaterialTheme.typography.bodyLarge, color = muted)

        if (today <= ipo.lists) FollowButton(following, onFollow)

        SectionTitle("To apply")
        Fact("Minimum investment", rupees(ipo.minInvestment), strong = true)
        Fact("Price per share", ipo.priceBand)
        Fact("Minimum shares", grouped(ipo.lotSize * ipo.minLots))

        val gmp = ipo.gmp
        if (gmp != null || today <= ipo.lists) SectionTitle("Unofficial GMP")
        if (gmp != null) {
            val old = gmp.isOld(now)
            Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            Text(
                "Grey market prices are not verified and can be wrong.",
                Modifier.padding(top = 4.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
            var showSources by rememberSaveable(ipo.id) { mutableStateOf(false) }
            TextButton(onClick = { showSources = !showSources }, contentPadding = PaddingValues(0.dp)) {
                Text(if (showSources) "Hide sources" else "Show sources")
            }
            AnimatedVisibility(showSources) {
                Column {
                    GmpSources(gmp, now)
                    if (gmp.history.isNotEmpty()) {
                        Text("Earlier", Modifier.padding(top = 16.dp), style = MaterialTheme.typography.bodyMedium, color = muted)
                        gmp.history.forEach { Fact(it.date.short(), rupees(it.rupees)) }
                    }
                }
            }
        } else if (today <= ipo.lists) {
            Text("No trusted source has a number yet.", style = MaterialTheme.typography.bodyLarge, color = muted)
        }

        SectionTitle("Dates")
        val dates = listOf("Opens" to ipo.opens, "Closes" to ipo.closes, "Allotment" to ipo.allotment, "Lists" to ipo.lists)
        val next = dates.firstOrNull { it.second >= today }
        dates.forEach { Fact(it.first, it.second.short(), strong = it == next) }

        SectionTitle("About this IPO")
        Fact("Issue size", "${rupees(ipo.issueSizeCrore)} crore")
        ipo.timesSubscribed?.let { Fact("Subscribed", "$it times") }
    }
}

@Composable
private fun FollowButton(following: Boolean, onFollow: (Boolean) -> Unit) {
    val modifier = Modifier.padding(top = 20.dp).fillMaxWidth().heightIn(min = 52.dp)
    if (following) {
        FilledTonalButton(onClick = { onFollow(false) }, modifier) {
            Icon(painterResource(R.drawable.ic_bell_filled), null, Modifier.size(20.dp))
            Text("Following", Modifier.padding(start = 8.dp))
        }
    } else {
        Button(onClick = { onFollow(true) }, modifier) {
            Icon(painterResource(R.drawable.ic_bell), null, Modifier.size(20.dp))
            Text("Remind me", Modifier.padding(start = 8.dp))
        }
    }
}
