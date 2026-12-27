package dev.pages.babaipo.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.VisibilityThreshold
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.pages.babaipo.R
import dev.pages.babaipo.data.Gmp
import dev.pages.babaipo.data.ago
import dev.pages.babaipo.data.signedRupees
import java.time.LocalDateTime

val CardRadius = 20.dp

/** Page background with room for the status bar. Content may scroll under the bottom bar. */
@Composable
fun Page(content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalContentColor provides MaterialTheme.colorScheme.onBackground) {
        Column(
            Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)
                .windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top + WindowInsetsSides.Horizontal)),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

/** A page with a back button and a large title that scrolls with the content. */
@Composable
fun SubPage(title: String, onBack: () -> Unit, content: @Composable ColumnScope.() -> Unit) = Page {
    Box(Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 16.dp, vertical = 4.dp)) {
        RoundButton(R.drawable.ic_back, "Back", onBack)
    }
    Column(
        Modifier.weight(1f).verticalScroll(rememberScrollState()).widthIn(max = 640.dp).fillMaxWidth()
            .padding(start = 16.dp, end = 16.dp, top = 8.dp, bottom = 32.dp).navigationBarsPadding(),
    ) {
        Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.headlineLarge)
        content()
    }
}

@Composable
fun RoundButton(icon: Int, label: String, onClick: () -> Unit) {
    Box(
        Modifier.size(48.dp).clip(CircleShape).background(MaterialTheme.colorScheme.surface)
            .clickable(role = Role.Button, onClick = onClick),
        Alignment.Center,
    ) { Icon(painterResource(icon), label) }
}

@Composable
fun MainButton(text: String, icon: Int, filled: Boolean, modifier: Modifier = Modifier, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val back by animateColorAsState(if (filled) colors.primaryContainer else colors.secondaryContainer, label = "button")
    val front = if (filled) colors.onPrimaryContainer else colors.onSecondaryContainer
    Row(
        modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(back)
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 52.dp).padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(painterResource(icon), null, Modifier.size(20.dp), tint = front)
        Text(text, style = MaterialTheme.typography.labelLarge, color = front)
    }
}

/** The switch itself. The row or button around it handles the tap. */
@Composable
fun AppleSwitch(on: Boolean, onColor: Color = extraColors.switchOn, icon: Int? = null) {
    val x by animateDpAsState(if (on) 20.dp else 0.dp, label = "thumb")
    val track by animateColorAsState(if (on) onColor else extraColors.switchOff, label = "track")
    Box(Modifier.size(51.dp, 31.dp).background(track, CircleShape).padding(2.dp)) {
        Box(
            Modifier.offset(x = x).shadow(2.dp, CircleShape).background(Color.White, CircleShape).size(27.dp),
            Alignment.Center,
        ) {
            if (icon != null) Icon(painterResource(icon), null, Modifier.size(17.dp), tint = Color(0xFF3A3A3C))
        }
    }
}

@Composable
fun SegmentedControl(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    BoxWithConstraints(modifier.fillMaxWidth().height(48.dp)) {
        val segment = (maxWidth - 4.dp) / labels.size
        val x by animateDpAsState(segment * selected, label = "segment")
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(40.dp).background(extraColors.segmentTrack, RoundedCornerShape(12.dp)))
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 2.dp).offset(x = x).size(segment, 36.dp)
                .shadow(1.dp, RoundedCornerShape(10.dp)).background(extraColors.segmentThumb, RoundedCornerShape(10.dp)),
        )
        Row(Modifier.fillMaxSize().padding(horizontal = 2.dp).selectableGroup()) {
            labels.forEachIndexed { i, label ->
                Box(
                    Modifier.weight(1f).fillMaxHeight()
                        .selectable(i == selected, interactionSource = null, indication = null, role = Role.Tab) { onSelect(i) },
                    Alignment.Center,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                    )
                }
            }
        }
    }
}

@Composable
fun SectionTitle(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, top = 28.dp, bottom = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Small explanation under a card. */
@Composable
fun Footnote(text: String) {
    Text(
        text,
        Modifier.padding(start = 16.dp, end = 16.dp, top = 8.dp),
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

@Composable
fun Card(content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), RoundedCornerShape(CardRadius), MaterialTheme.colorScheme.surface) { Column(content = content) }
}

@Composable
fun Line() = HorizontalDivider(Modifier.padding(start = 16.dp), thickness = 0.7.dp)

/** A card of label and value rows. */
@Composable
fun Facts(vararg facts: Pair<String, String>, strong: Int = -1) = Card {
    facts.forEachIndexed { i, (label, value) ->
        if (i > 0) Line()
        Fact(label, value, i == strong)
    }
}

@Composable
fun Fact(label: String, value: String, strong: Boolean = false) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 50.dp).padding(horizontal = 16.dp, vertical = 12.dp)
            .semantics(mergeDescendants = true) {},
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val weight = if (strong) FontWeight.SemiBold else null
        Text(label, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge, fontWeight = weight)
        Text(
            value,
            style = MaterialTheme.typography.bodyLarge,
            fontWeight = weight,
            color = if (strong) MaterialTheme.colorScheme.onSurface else MaterialTheme.colorScheme.onSurfaceVariant,
        )
    }
}

@Composable
fun amountColor(amount: Double): Color = when {
    amount > 0 -> extraColors.gain
    amount < 0 -> extraColors.loss
    else -> MaterialTheme.colorScheme.onSurface
}

/** Content unrolls downward from the row above it, which stays still. */
@Composable
fun Expandable(open: Boolean, content: @Composable () -> Unit) {
    val size = spring(stiffness = Spring.StiffnessMediumLow, visibilityThreshold = IntSize.VisibilityThreshold)
    val fade = spring<Float>(stiffness = Spring.StiffnessMediumLow)
    AnimatedVisibility(
        open,
        enter = expandVertically(size, expandFrom = Alignment.Top) + fadeIn(fade),
        exit = shrinkVertically(size, shrinkTowards = Alignment.Top) + fadeOut(fade),
    ) { content() }
}

/** The arrow that turns together with an [Expandable]. */
@Composable
fun ExpandArrow(open: Boolean) {
    val turn by animateFloatAsState(if (open) 180f else 0f, spring(stiffness = Spring.StiffnessMediumLow), label = "arrow")
    Icon(
        painterResource(R.drawable.ic_expand),
        null,
        Modifier.size(20.dp).rotate(turn),
        tint = MaterialTheme.colorScheme.onSurfaceVariant,
    )
}

/** Where a GMP number came from, set into the card so it reads as part of the row above. */
@Composable
fun GmpSources(gmp: Gmp, now: LocalDateTime, officialPages: List<Pair<String, String>> = emptyList()) {
    Column(
        Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp).fillMaxWidth()
            .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer),
    ) {
        gmp.sources.forEach { source ->
            LinkRow(source.site, source.url, MaterialTheme.typography.bodyMedium, 14.dp) {
                Text(
                    source.seenAt.ago(now),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(signedRupees(source.rupees), style = MaterialTheme.typography.bodyMedium)
            }
        }
        officialPages.forEach { (name, url) -> LinkRow(name, url, MaterialTheme.typography.bodyMedium, 14.dp) }
    }
}

/** Opens a website. */
@Composable
fun LinkRow(text: String, url: String, style: TextStyle, side: Dp = 16.dp, end: @Composable RowScope.() -> Unit = {}) {
    val links = LocalUriHandler.current
    Row(
        Modifier.fillMaxWidth()
            // A phone without a browser must not crash the app.
            .clickable(onClickLabel = "Open website", role = Role.Button) { runCatching { links.openUri(url) } }
            .heightIn(min = 48.dp).padding(horizontal = side, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(
            text,
            Modifier.weight(1f),
            style = style,
            color = MaterialTheme.colorScheme.primary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
        end()
    }
}

/** Shown wherever a reminder is on but Android would not show it. */
@Composable
fun NotificationsOff(onTurnOn: () -> Unit) = Notice("Notifications are off", "Turn on", onTurnOn)

/** One line and at most one action. */
@Composable
fun Notice(text: String, action: String?, onAction: () -> Unit) {
    Surface(Modifier.padding(top = 12.dp).fillMaxWidth(), RoundedCornerShape(CardRadius), MaterialTheme.colorScheme.surface) {
        Row(Modifier.heightIn(min = 54.dp).padding(start = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            Text(text, Modifier.weight(1f), style = MaterialTheme.typography.bodyLarge)
            if (action != null) TextAction(action, onClick = onAction)
        }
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

@Composable
fun TextAction(text: String, label: String = text, onClick: () -> Unit) {
    Box(
        Modifier.clip(RoundedCornerShape(12.dp)).clickable(onClickLabel = label, role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp).padding(horizontal = 16.dp),
        Alignment.Center,
    ) { Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.primary) }
}
