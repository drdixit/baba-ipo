package dev.pages.babaipo.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import dev.pages.babaipo.FeedState
import dev.pages.babaipo.R
import dev.pages.babaipo.UpdateState
import dev.pages.babaipo.data.Gmp
import dev.pages.babaipo.data.Ipo
import dev.pages.babaipo.data.IpoFeed
import dev.pages.babaipo.data.Stage
import dev.pages.babaipo.data.ago
import dev.pages.babaipo.data.gmpPercent
import dev.pages.babaipo.data.isOld
import dev.pages.babaipo.data.listingPercent
import dev.pages.babaipo.data.nextStep
import dev.pages.babaipo.data.officialPages
import dev.pages.babaipo.data.rupees
import dev.pages.babaipo.data.signedPercent
import dev.pages.babaipo.data.signedRupees
import dev.pages.babaipo.data.stage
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
    update: UpdateState = UpdateState.None,
    onUpdate: () -> Unit = {},
) {
    var tab by rememberSaveable { mutableStateOf(Stage.Open) }
    Page {
        Column(Modifier.widthIn(max = 640.dp).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 8.dp)) {
            Row(Modifier.fillMaxWidth().padding(bottom = 8.dp), Arrangement.SpaceBetween, Alignment.CenterVertically) {
                Box(
                    Modifier.heightIn(min = 48.dp)
                        .toggleable(dark, interactionSource = null, indication = null, role = Role.Switch, onValueChange = onDark)
                        .semantics { contentDescription = "Dark mode" },
                    Alignment.Center,
                ) {
                    // Stays grey: green is kept for gains and alerts that are on.
                    AppleSwitch(dark, onColor = extraColors.switchOff, icon = if (dark) R.drawable.ic_moon else R.drawable.ic_sun)
                }
                RoundButton(R.drawable.ic_bell, "Alerts", onAlerts)
            }
            SegmentedControl(Stage.entries.map { it.label }, tab.ordinal, { tab = Stage.entries[it] })
            when (update) {
                UpdateState.None -> {}
                UpdateState.Available, UpdateState.Ready -> Notice("New version available", "Update", onUpdate)
                UpdateState.Downloading -> Notice("Downloading update", null, onUpdate)
                UpdateState.Failed -> Notice("Update didn't download", "Try again", onUpdate)
            }
        }
        val feed = state.feed
        when {
            feed != null -> PullToRefreshBox(state.loading, onRefresh, Modifier.weight(1f)) {
                // Each tab starts from its own top.
                key(tab) { IpoList(feed, tab, state, now, onOpen) }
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
private fun IpoList(feed: IpoFeed, tab: Stage, state: FeedState, now: LocalDateTime, onOpen: (String) -> Unit) {
    val today = now.toLocalDate()
    val shown = feed.ipos.filter { it.stage(today) == tab }
        .sortedBy {
            when (tab) {
                Stage.Upcoming -> it.opens
                Stage.Listed -> it.lists
                else -> it.closes
            }
        }
        .let { if (tab >= Stage.Closed) it.reversed() else it }
    val (sme, mainboard) = shown.partition { it.board == "SME" }
    val bottomBar = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()

    LazyColumn(
        Modifier.fillMaxSize(),
        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, bottom = 24.dp + bottomBar),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        item { ListStatus(feed, state, now) }
        if (shown.isEmpty()) {
            item { Message("No ${tab.label.lowercase()} IPOs", "Pull down to check again.") }
        }
        group("Mainboard", mainboard, now, onOpen)
        group("SME", sme, now, onOpen)
    }
}

private fun LazyListScope.group(title: String, ipos: List<Ipo>, now: LocalDateTime, onOpen: (String) -> Unit) {
    if (ipos.isEmpty()) return
    item(key = title) { GroupHeader(
            title,
            when {
                ipos.any { it.stage(now.toLocalDate()) == Stage.Listed } -> "Listed at"
                ipos.any { it.gmp != null } -> "GMP"
                else -> null
            },
        ) }
    itemsIndexed(ipos, key = { _, ipo -> ipo.id }) { i, ipo ->
        // Rows join into one card: only the first and last have round corners.
        val top = if (i == 0) CardRadius else 0.dp
        val bottom = if (i == ipos.lastIndex) CardRadius else 0.dp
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

@Composable
private fun GroupHeader(title: String, numbers: String?) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.widthIn(max = 608.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 16.dp, bottom = 8.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.titleSmall, color = muted)
        if (numbers != null) Text(numbers, style = MaterialTheme.typography.titleSmall, color = muted)
    }
}

/** Fresh data needs no label; only say when it cannot be trusted as current, or right after someone refreshed. */
@Composable
private fun ListStatus(feed: IpoFeed, state: FeedState, now: LocalDateTime) {
    val updated = feed.updatedAt.ago(now)
    val text = when {
        state.failed -> "No connection. Showing data from $updated"
        feed.updatedAt.isOld(now) -> "Updated $updated"
        state.justRefreshed -> "Up to date"
        else -> null
    }
    // Keeps the words while the line folds away.
    var last by remember { mutableStateOf("") }
    if (text != null) last = text
    Expandable(text != null) {
        Text(
            last,
            Modifier.widthIn(max = 608.dp).fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 12.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
private fun IpoRow(ipo: Ipo, now: LocalDateTime, onOpen: (String) -> Unit) {
    var expanded by rememberSaveable(ipo.id) { mutableStateOf(false) }
    val today = now.toLocalDate()
    val listed = ipo.stage(today) == Stage.Listed
    // After listing the real price matters, not the GMP. Details still shows both.
    val gmp = if (listed) null else ipo.gmp
    val open = Modifier.clickable(onClickLabel = "See details") { onOpen(ipo.id) }
    // Both halves share one height, so a press fills the row from edge to edge.
    Row((if (gmp == null) open else Modifier).fillMaxWidth().heightIn(min = 72.dp).height(IntrinsicSize.Min)) {
        Column(
            (if (gmp == null) Modifier else open).weight(1f).fillMaxHeight()
                .padding(start = 16.dp, top = 12.dp, bottom = 12.dp, end = 8.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp, Alignment.CenterVertically),
        ) {
            val step = ipo.nextStep(today)
            val urgent = step.endsWith("today")
            Text(ipo.name, style = MaterialTheme.typography.titleMedium)
            Text(
                step,
                style = MaterialTheme.typography.bodyMedium,
                fontWeight = if (urgent) FontWeight.SemiBold else null,
                color = if (urgent) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
        when {
            gmp != null -> GmpToggle(ipo, gmp, now, expanded) { expanded = !expanded }
            listed -> ipo.listingPrice?.let { ListingPrice(ipo, it) }
            else -> Text(
                "No GMP yet",
                Modifier.align(Alignment.CenterVertically).padding(end = 16.dp),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
        }
    }
    if (gmp != null) {
        Expandable(expanded) { GmpSources(gmp, now, ipo.officialPages) }
    }
}

@Composable
private fun RowScope.ListingPrice(ipo: Ipo, price: Double) {
    val percent = ipo.listingPercent(price)
    Column(
        Modifier.align(Alignment.CenterVertically).padding(end = 16.dp),
        horizontalAlignment = Alignment.End,
        verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
        Text(rupees(price), style = MaterialTheme.typography.titleMedium)
        Text(signedPercent(percent), style = MaterialTheme.typography.bodyMedium, color = amountColor(price - ipo.priceHigh))
    }
}

@Composable
private fun GmpToggle(ipo: Ipo, gmp: Gmp, now: LocalDateTime, expanded: Boolean, onToggle: () -> Unit) {
    val old = gmp.checkedAt.isOld(now)
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Row(
        Modifier.fillMaxHeight()
            .clickable(onClickLabel = if (expanded) "Hide sources" else "Show sources", role = Role.Button, onClick = onToggle)
            .padding(horizontal = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(4.dp),
    ) {
        Column(horizontalAlignment = Alignment.End, verticalArrangement = Arrangement.spacedBy(2.dp)) {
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
        ExpandArrow(expanded)
    }
}
