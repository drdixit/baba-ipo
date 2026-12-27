package com.babaipo.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.babaipo.app.FeedState
import com.babaipo.app.R
import com.babaipo.app.data.Gmp
import com.babaipo.app.data.Ipo
import com.babaipo.app.data.IpoFeed
import com.babaipo.app.data.Stage
import com.babaipo.app.data.ago
import com.babaipo.app.data.gmpPercent
import com.babaipo.app.data.isOld
import com.babaipo.app.data.nextStep
import com.babaipo.app.data.priceBand
import com.babaipo.app.data.signedPercent
import com.babaipo.app.data.signedRupees
import com.babaipo.app.data.stage
import java.time.LocalDateTime

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ListScreen(
    state: FeedState,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    onAlerts: () -> Unit,
    now: LocalDateTime = LocalDateTime.now(),
) {
    var tab by rememberSaveable { mutableStateOf(Stage.Open) }
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Baba IPO") },
                actions = {
                    IconButton(onClick = onAlerts) { Icon(painterResource(R.drawable.ic_bell), "Alerts") }
                },
            )
        },
    ) { insets ->
        Column(Modifier.padding(insets).fillMaxSize()) {
            PrimaryTabRow(selectedTabIndex = tab.ordinal) {
                Stage.entries.forEach { stage ->
                    Tab(
                        selected = tab == stage,
                        onClick = { tab = stage },
                        text = { Text(stage.label) },
                        unselectedContentColor = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            val feed = state.feed
            when {
                feed != null -> PullToRefreshBox(state.loading, onRefresh, Modifier.fillMaxSize()) {
                    IpoList(feed, tab, state.failed, now, onOpen)
                }
                state.failed -> Message("Couldn't load IPOs", "Check your internet and try again.") {
                    Button(onClick = onRefresh) { Text("Try again") }
                }
                else -> Box(Modifier.fillMaxSize(), Alignment.Center) {
                    CircularProgressIndicator(Modifier.semantics { contentDescription = "Loading IPOs" })
                }
            }
        }
    }
}

@Composable
private fun IpoList(feed: IpoFeed, tab: Stage, failed: Boolean, now: LocalDateTime, onOpen: (String) -> Unit) {
    val today = now.toLocalDate()
    val shown = feed.ipos.filter { it.stage(today) == tab }
        .sortedBy { if (tab == Stage.Upcoming) it.opens else it.closes }
        .let { if (tab == Stage.Past) it.reversed() else it }

    LazyColumn(Modifier.fillMaxSize(), horizontalAlignment = Alignment.CenterHorizontally) {
        item {
            Row(
                Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
            ) {
                val updated = feed.updatedAt.ago(now)
                Text(
                    when {
                        failed -> "No connection. Showing data from $updated"
                        feed.isSample -> "Sample data"
                        else -> "Updated $updated"
                    },
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                if (shown.any { it.gmp != null }) {
                    Text(
                        "Unofficial GMP",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }
        if (shown.isEmpty()) {
            item { Message("No ${tab.label.lowercase()} IPOs", "Pull down to check again.") }
        }
        items(shown, key = { it.id }) { ipo ->
            IpoRow(ipo, now, onOpen)
            HorizontalDivider(Modifier.widthIn(max = 640.dp).padding(horizontal = 16.dp))
        }
    }
}

@Composable
private fun IpoRow(ipo: Ipo, now: LocalDateTime, onOpen: (String) -> Unit) {
    var expanded by rememberSaveable(ipo.id) { mutableStateOf(false) }
    val gmp = ipo.gmp
    Column(Modifier.widthIn(max = 640.dp).fillMaxWidth()) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(
                Modifier.weight(1f)
                    .clickable(onClickLabel = "See details") { onOpen(ipo.id) }
                    .padding(start = 16.dp, top = 16.dp, bottom = 16.dp, end = 8.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp),
            ) {
                Text(ipo.name, style = MaterialTheme.typography.titleMedium)
                Text(ipo.nextStep(now.toLocalDate()), style = MaterialTheme.typography.bodyMedium)
                Text(ipo.priceBand, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            when {
                gmp != null -> GmpToggle(ipo, gmp, now, expanded) { expanded = !expanded }
                now.toLocalDate() <= ipo.lists -> Text(
                    "No GMP yet",
                    Modifier.padding(end = 16.dp),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        if (gmp != null) {
            AnimatedVisibility(expanded) {
                GmpSources(gmp, now, Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp))
            }
        }
    }
}

@Composable
private fun GmpToggle(ipo: Ipo, gmp: Gmp, now: LocalDateTime, expanded: Boolean, onToggle: () -> Unit) {
    val old = gmp.isOld(now)
    val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")
    Row(
        Modifier
            .clickable(onClickLabel = if (expanded) "Hide sources" else "Show sources", role = Role.Button, onClick = onToggle)
            .heightIn(min = 72.dp)
            .padding(start = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                signedRupees(gmp.rupees),
                style = MaterialTheme.typography.titleMedium,
                color = if (old) MaterialTheme.colorScheme.onSurfaceVariant else amountColor(gmp.rupees),
            )
            Text(
                if (old) gmp.checkedAt.ago(now) else signedPercent(ipo.gmpPercent(gmp)),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        Icon(painterResource(R.drawable.ic_expand), null, Modifier.rotate(turn), tint = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable
fun Message(title: String, detail: String, action: @Composable () -> Unit = {}) {
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 64.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Text(
            detail,
            Modifier.padding(bottom = 8.dp),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        action()
    }
}
