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
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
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
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.platform.UriHandler
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import dev.pages.babaipo.R
import dev.pages.babaipo.data.Gmp
import dev.pages.babaipo.data.GmpSource
import dev.pages.babaipo.data.ago
import dev.pages.babaipo.data.byImportance
import dev.pages.babaipo.data.signedRupees
import java.time.LocalDateTime
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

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

/** Each part is as wide as its word needs, and all words shrink together when a phone is narrow or uses large text. */
@Composable
fun SegmentedControl(labels: List<String>, selected: Int, onSelect: (Int) -> Unit, modifier: Modifier = Modifier) {
    val measurer = rememberTextMeasurer()
    val style = MaterialTheme.typography.labelMedium
    BoxWithConstraints(modifier.fillMaxWidth().height(48.dp)) {
        val words = with(LocalDensity.current) {
            labels.map { measurer.measure(it, style.copy(fontWeight = FontWeight.SemiBold), softWrap = false).size.width.toDp() + 1.dp }
        }
        val room = maxWidth - 4.dp
        val all = words.fold(0.dp) { sum, word -> sum + word }
        val scale = ((room - 8.dp * labels.size) / all).coerceAtMost(1f)
        val space = (room - all * scale) / labels.size
        val widths = words.map { it * scale + space }
        val x by animateDpAsState(widths.take(selected).fold(0.dp) { sum, width -> sum + width }, label = "segment")
        val width by animateDpAsState(widths[selected], label = "width")
        Box(Modifier.align(Alignment.Center).fillMaxWidth().height(40.dp).background(extraColors.segmentTrack, RoundedCornerShape(12.dp)))
        Box(
            Modifier.align(Alignment.CenterStart).padding(start = 2.dp).offset(x = x).size(width, 36.dp)
                .shadow(1.dp, RoundedCornerShape(10.dp)).background(extraColors.segmentThumb, RoundedCornerShape(10.dp)),
        )
        Row(Modifier.fillMaxSize().padding(horizontal = 2.dp).selectableGroup()) {
            labels.forEachIndexed { i, label ->
                Box(
                    Modifier.width(widths[i]).fillMaxHeight()
                        .selectable(i == selected, interactionSource = null, indication = null, role = Role.Tab) { onSelect(i) },
                    Alignment.Center,
                ) {
                    Text(
                        label,
                        style = style,
                        fontSize = style.fontSize * scale,
                        fontWeight = if (i == selected) FontWeight.SemiBold else FontWeight.Medium,
                        maxLines = 1,
                        softWrap = false,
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

/** A grey box inside a card, so what unrolls reads as part of the row above it. */
@Composable
fun Inset(content: @Composable ColumnScope.() -> Unit) = Column(
    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 14.dp).fillMaxWidth()
        .clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.surfaceContainer),
    content = content,
)

/** The first [few] items, and one button for the rest. */
@Composable
fun <T> ColumnScope.FirstFew(items: List<T>, few: Int, onOpen: () -> Unit = {}, row: @Composable (Int, T) -> Unit) {
    var all by rememberSaveable { mutableStateOf(false) }
    items.take(few).forEachIndexed { i, item -> row(i, item) }
    if (items.size <= few) return
    Expandable(all) { Column { items.drop(few).forEachIndexed { i, item -> row(few + i, item) } } }
    Box(
        Modifier.fillMaxWidth().clickable(role = Role.Button) {
            all = !all
            if (all) onOpen()
        }.heightIn(min = 48.dp),
        Alignment.Center,
    ) {
        Text(
            if (all) "Show less" else "Show all ${items.size}",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.primary,
        )
    }
}

/** The websites a GMP came from, each opening its page about this IPO. */
@Composable
fun GmpSources(gmp: Gmp, now: LocalDateTime, officialPages: List<Pair<String, String>>, onMore: () -> Unit) = Inset {
    val links = LocalUriHandler.current
    FirstFew(gmp.byImportance(), 3, onMore) { _, source ->
        Row(
            Modifier.fillMaxWidth().clickable(onClickLabel = "Open website", role = Role.Button) { links.open(source.url) }
                .padding(horizontal = 14.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) { WebsiteNumbers(source, source.seenAt.ago(now), MaterialTheme.colorScheme.primary) }
    }
    if (officialPages.isNotEmpty()) {
        HorizontalDivider(thickness = 0.7.dp)
        OfficialPages(officialPages)
    }
}

/** Website and time on the left, its number and the one before it on the right. */
@Composable
fun RowScope.WebsiteNumbers(source: GmpSource, time: String, color: Color) {
    val muted = MaterialTheme.colorScheme.onSurfaceVariant
    Column(Modifier.weight(1f).padding(end = 12.dp)) {
        Text(source.site, style = MaterialTheme.typography.bodyMedium, color = color, maxLines = 1, overflow = TextOverflow.Ellipsis)
        Text(time, style = MaterialTheme.typography.bodySmall, color = muted)
    }
    Column(horizontalAlignment = Alignment.End) {
        Text(signedRupees(source.rupees), style = MaterialTheme.typography.bodyMedium)
        if (source.was != null) Text("was ${signedRupees(source.was)}", style = MaterialTheme.typography.bodySmall, color = muted)
    }
}

/** NSE and BSE side by side: they are only links. */
@Composable
fun OfficialPages(pages: List<Pair<String, String>>) {
    val links = LocalUriHandler.current
    Row(Modifier.fillMaxWidth().height(IntrinsicSize.Min)) {
        pages.forEachIndexed { i, (name, url) ->
            if (i > 0) VerticalDivider(Modifier.padding(vertical = 12.dp), thickness = 0.7.dp)
            Box(
                Modifier.weight(1f).clickable(onClickLabel = "Open website", role = Role.Button) { links.open(url) }.heightIn(min = 48.dp),
                Alignment.Center,
            ) { Text(name, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.primary) }
        }
    }
}

/** A phone without a browser must not crash the app. */
fun UriHandler.open(url: String) { runCatching { openUri(url) } }

/** Scrolls something that just grew into view, so what unrolled is not hidden below the screen. */
class Reveal(private val scope: CoroutineScope, private val bottomBar: Float) {
    private val requester = BringIntoViewRequester()
    private var size = IntSize.Zero
    val modifier = Modifier.bringIntoViewRequester(requester).onSizeChanged { size = it }

    fun afterOpening() {
        scope.launch {
            // Waits for the unrolling, or only half of it would be scrolled to.
            delay(350)
            requester.bringIntoView(Rect(0f, 0f, size.width.toFloat(), size.height + bottomBar))
        }
    }
}

@Composable
fun rememberReveal(): Reveal {
    val scope = rememberCoroutineScope()
    val bottomBar = WindowInsets.navigationBars.getBottom(LocalDensity.current) + with(LocalDensity.current) { 16.dp.toPx() }
    return remember(scope, bottomBar) { Reveal(scope, bottomBar) }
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
