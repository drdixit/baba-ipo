package com.babaipo.app.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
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
    dark: Boolean,
    onDark: (Boolean) -> Unit,
    onRefresh: () -> Unit,
    onOpen: (String) -> Unit,
    onAlerts: () -> Unit,
    now: LocalDateTime = LocalDateTime.now(),
) {
    var tab by rememberSaveable { mutableStateOf(Stage.Open) }
    Page {
        Column(Modifier.widthIn(max = 640.dp).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Box(
                    Modifier.clip(CircleShape)
                        .toggleable(dark, role = Role.Switch, onValueChange = onDark)
                        .semantics { contentDescription = "Dark mode" }
                        .size(59.dp, 48.dp),
                    Alignment.Center,
                ) { AppleSwitch(dark, icon = if (dark) R.drawable.ic_moon else R.drawable.ic_sun) }
                RoundButton(R.drawable.ic_bell, "Alerts", onAlerts)
            }
            SegmentedControl(Stage.entries.map { it.label }, tab.ordinal, { tab = Stage.entries[it] })
        }
        val feed = state.feed
        when {
            feed != null -> PullToRefreshBox(state.loading, onRefresh, Modifier.weight(1f)) {
                IpoList(feed, tab, state.failed, now, onOpen)
            }
            state.failed -> Message("Couldn't load IPOs", "Check your internet and try again.") {
                TextAction("Try again", onClick = onRefresh)
            }
            else -> Box(Modifier.weight(1f), Alignment.Center) {
                CircularProgressIndicator(
                    Modifier.size(28.dp).semantics { contentDescription = "Loading IPOs" },
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    strokeWidth = 3.dp,
                )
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
    val bottomBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp + bottomBar),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { ListHeader(feed, failed, showGmp = shown.any { it.gmp != null }, now) }
        if (shown.isEmpty()) {
            item { Message("No ${tab.label.lowercase()} IPOs", "Pull down to check again.") }
        }
        itemsIndexed(shown, key = { _, ipo -> ipo.id }) { i, ipo ->
            // Rows join into one card: only the first and last have round corners.
            val top = if (i == 0) CardRadius else 0.dp
            val bottom = if (i == shown.lastIndex) CardRadius else 0.dp
            Surface(
                Modifier.widthIn(max = 608.dp).fillMaxWidth(),
                RoundedCornerShape(top, top, bottom, bottom),
                MaterialTheme.colorScheme.surface,
            ) {
                Column {
                    if (i > 0) Line()
                    IpoRow(ipo, now, onOpen)
                }
            }
        }
    }
}

@Composable
private fun ListHeader(feed: IpoFeed, failed: Boolean, showGmp: Boolean, now: LocalDateTime) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.widthIn(max = 608.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp, bottom = 8.dp),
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
            style = MaterialTheme.typography.bodySmall,
            color = muted,
        )
        if (showGmp) Text("Unofficial GMP", style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

@Composable
private fun IpoRow(ipo: Ipo, now: LocalDateTime, onOpen: (String) -> Unit) {
    var expanded by rememberSaveable(ipo.id) { mutableStateOf(false) }
    val gmp = ipo.gmp
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(verticalAlignment = Alignment.CenterVertically) {
        Column(
            Modifier.weight(1f)
                .clickable(onClickLabel = "See details") { onOpen(ipo.id) }
                .padding(start = 16.dp, top = 14.dp, bottom = 14.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp),
        ) {
            Text(ipo.name, style = MaterialTheme.typography.titleMedium)
            Text(ipo.nextStep(now.toLocalDate()), style = MaterialTheme.typography.bodyMedium)
            Text(ipo.priceBand, style = MaterialTheme.typography.bodyMedium, color = muted)
        }
        when {
            gmp != null -> GmpToggle(ipo, gmp, now, expanded) { expanded = !expanded }
            now.toLocalDate() <= ipo.lists ->
                Text("No GMP yet", Modifier.padding(end = 16.dp), style = MaterialTheme.typography.bodyMedium, color = muted)
        }
    }
    if (gmp != null) {
        AnimatedVisibility(expanded) { GmpSources(gmp, now) }
    }
}

@Composable
private fun GmpToggle(ipo: Ipo, gmp: Gmp, now: LocalDateTime, expanded: Boolean, onToggle: () -> Unit) {
    val old = gmp.isOld(now)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    val turn by animateFloatAsState(if (expanded) 180f else 0f, label = "arrow")
    Row(
        Modifier
            .clickable(onClickLabel = if (expanded) "Hide sources" else "Show sources", role = Role.Button, onClick = onToggle)
            .heightIn(min = 90.dp)
            .padding(start = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.End) {
            Text(
                signedRupees(gmp.rupees),
                style = MaterialTheme.typography.titleMedium,
                color = if (old) muted else amountColor(gmp.rupees),
            )
            Text(
                if (old) gmp.checkedAt.ago(now) else signedPercent(ipo.gmpPercent(gmp)),
                style = MaterialTheme.typography.bodyMedium,
                color = muted,
            )
        }
        Icon(painterResource(R.drawable.ic_expand), null, Modifier.size(20.dp).rotate(turn), tint = muted)
    }
}
