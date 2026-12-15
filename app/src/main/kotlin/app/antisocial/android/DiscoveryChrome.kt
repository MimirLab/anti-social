/* anti social, GPL-3.0-or-later. Local search controls and live results. */
package app.antisocial.android

import androidx.compose.foundation.*
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.relocation.*
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.*
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.antisocial.core.*

internal enum class DiscoveryPanel { AREA, SEARCH_IN_AREA, COVERAGE }

/** A short landscape window barely fits the filters above the navigation bar.
 * Keep the deck independently scrollable alongside the controls there. */
@Composable internal fun DiscoveryLayout(controls: @Composable () -> Unit, results: @Composable ColumnScope.() -> Unit) {
    val screen = LocalConfiguration.current
    val modifier = Modifier.fillMaxSize().testTag("Discovery screen")
    if (screen.screenWidthDp >= 840 || (screen.screenHeightDp < 500 && screen.screenWidthDp >= 560)) {
        Row(modifier) {
            Column(Modifier.width((screen.screenWidthDp * .51f).coerceAtMost(380f).dp).verticalScroll(rememberScrollState())) {
                controls()
            }
            VerticalDivider(color = MaterialTheme.colorScheme.outlineVariant)
            Column(Modifier.weight(1f), content = results)
        }
    } else Column(modifier) {
        controls()
        results()
    }
}

@Composable internal fun RowScope.DiscoveryHeading(controller: LocalDiscoveryController, open: (DiscoveryPanel) -> Unit) {
    val state by controller.state.collectAsStateWithLifecycle()
    val area = state.area
    if (state.mode == LocalSearchMode.POSTS || area == null) {
        Text("Search", style = MaterialTheme.typography.headlineSmall, modifier = Modifier.weight(1f).padding(start = 4.dp))
    } else Row(Modifier.weight(1f).heightIn(min = 48.dp).clip(MaterialTheme.shapes.medium)
        .clickable(role = Role.Button, onClickLabel = "Change search area") { open(DiscoveryPanel.AREA) }
        .testTag("Discovery area").padding(horizontal = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        Icon(Icons.Rounded.LocationOn, null, Modifier.size(20.dp), tint = BrandMint)
        Column(Modifier.weight(1f, fill = false)) {
            Text(area.name, fontSize = 18.sp, lineHeight = 22.sp, fontWeight = FontWeight.Bold,
                letterSpacing = (-.4).sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
            Text("Within " + state.unit.radius(area.radiusKm), fontSize = 12.sp,
                lineHeight = 15.sp, color = BrandMint, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
        Icon(Icons.Rounded.ExpandMore, null, Modifier.size(19.dp), tint = BrandMint)
    }
    if (state.mode != LocalSearchMode.POSTS) IconButton(onClick = { open(DiscoveryPanel.COVERAGE) }) {
        Icon(Icons.Rounded.Info, "Search coverage and sources", Modifier.size(22.dp))
    }
}

@Composable internal fun DiscoveryModes(selected: LocalSearchMode, onSelect: (LocalSearchMode) -> Unit) {
    val weights = remember { listOf(.88f, 1.25f, .87f) }
    Box(Modifier.fillMaxWidth().background(BrandInk).padding(start = 16.dp, end = 16.dp, top = 4.dp, bottom = 12.dp)) {
        Row(Modifier.fillMaxWidth().selectableGroup().background(Color(0xFF272E30), CircleShape)
            .padding(3.dp).selectionTrack(selected.ordinal, weights, BrandMint, 30.dp),
            verticalAlignment = Alignment.CenterVertically) {
            LocalSearchMode.entries.forEach { mode ->
                val active = mode == selected
                Box(Modifier.weight(weights[mode.ordinal]).clip(CircleShape)
                    .selectable(active, role = Role.Tab, onClick = { if (!active) onSelect(mode) })
                    .testTag("Search mode ${mode.name}").heightIn(min = 42.dp), contentAlignment = Alignment.Center) {
                    Text(mode.name.lowercase().replaceFirstChar(Char::titlecase),
                        color = if (active) BrandInk else Color(0xFFE1E9E6), style = MaterialTheme.typography.labelLarge,
                        fontWeight = FontWeight.Bold, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

/** Keep focus and typing on the same node while local results stream in. */
@Composable internal fun DiscoveryQuery(
    text: String, hint: String, onChange: (String) -> Unit, onSearch: () -> Unit,
    modifier: Modifier = Modifier, tag: String = "Discovery query", action: String = "Search",
    clearable: Boolean = text.isNotEmpty(), onClear: () -> Unit = { onChange("") }
) {
    val colors = MaterialTheme.colorScheme
    val source = remember { MutableInteractionSource() }
    val focused by source.collectIsFocusedAsState()
    val shape = RoundedCornerShape(20.dp)
    BasicTextField(text, onChange, modifier.fillMaxWidth().testTag(tag)
        .semantics { contentDescription = hint }, singleLine = true,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.onSurface),
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions = KeyboardActions(onSearch = { onSearch() }),
        interactionSource = source, cursorBrush = SolidColor(colors.primary),
        decorationBox = { field ->
            Row(Modifier.background(colors.surface, shape)
                .border(if (focused) 1.5.dp else 1.dp, if (focused) colors.primary else colors.outlineVariant, shape)
                .heightIn(min = 54.dp).padding(start = 16.dp, end = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f), contentAlignment = Alignment.CenterStart) {
                    if (text.isEmpty()) Text(hint, maxLines = 1, overflow = TextOverflow.Ellipsis,
                        color = colors.onSurfaceVariant, style = MaterialTheme.typography.bodyLarge)
                    field()
                }
                if (clearable) IconButton(onClick = onClear) {
                    Icon(Icons.Rounded.Cancel, "Clear search", Modifier.size(19.dp), tint = colors.onSurfaceVariant)
                }
                IconButton(onClick = onSearch, modifier = Modifier.testTag(if (action == "Search") "Run discovery search" else action)) {
                    Icon(Icons.Rounded.Search, action, modifier = Modifier.size(42.dp)
                        .background(BrandMint, RoundedCornerShape(16.dp)).padding(10.dp), tint = BrandInk)
                }
            }
        })
}

@OptIn(ExperimentalFoundationApi::class)
@Composable internal fun LocalDateControls(state: LocalDiscoveryState, controller: LocalDiscoveryController) {
    val colors = MaterialTheme.colorScheme
    // Keep the default range, tonight and the weekend together even at
    // increased font sizes. A selected date also scrolls into view.
    val options = remember { listOf(LocalEventWindow.WEEK to "7 days", LocalEventWindow.TONIGHT to "Tonight",
        LocalEventWindow.WEEKEND to "This weekend", LocalEventWindow.TODAY to "Today",
        LocalEventWindow.TOMORROW to "Tomorrow", LocalEventWindow.MONTH to "30 days") }
    Row(Modifier.fillMaxWidth().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).selectableGroup().readerScroll(colors.background)) {
            for ((window, label) in options) {
                val active = state.window == window
                val reveal = remember { BringIntoViewRequester() }
                LaunchedEffect(active) { if (active) reveal.bringIntoView() }
                Box(Modifier.heightIn(min = 48.dp).bringIntoViewRequester(reveal).clip(MaterialTheme.shapes.small)
                    .selectable(active, role = Role.RadioButton, onClick = { controller.browse(window) })
                    .testTag("Event window ${window.name}").semantics { contentDescription = window.label },
                    contentAlignment = Alignment.Center) {
                    Text(label, Modifier.background(if (active) BrandMint else Color.Transparent, CircleShape)
                        .padding(horizontal = 7.dp, vertical = 8.dp), maxLines = 1, fontSize = 13.sp, lineHeight = 16.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        color = if (active) BrandInk else colors.onSurfaceVariant)
                }
            }
        }
        VerticalDivider(Modifier.height(18.dp).padding(horizontal = 4.dp), color = colors.outlineVariant)
        FilterChip(selected = state.freeOnly, onClick = { controller.free(!state.freeOnly) },
            label = { Text("Free", fontSize = 12.sp) }, shape = CircleShape,
            colors = FilterChipDefaults.filterChipColors(selectedContainerColor = BrandMint, selectedLabelColor = BrandInk))
    }
}

@Composable internal fun LocalResultStatus(state: LocalDiscoveryState, stop: () -> Unit) {
    val count = if (state.mode == LocalSearchMode.BUSINESSES) state.groups.size else state.events.size
    val busy = state.loading || state.enriching
    if (count == 0 && state.phase == LocalSearchPhase.IDLE) return
    val colors = MaterialTheme.colorScheme
    val phase = when (state.phase) {
        LocalSearchPhase.FINDING -> "Finding matches…"
        LocalSearchPhase.ENRICHING -> "Adding details…"
        LocalSearchPhase.COMPLETE -> "Search complete"
        LocalSearchPhase.STOPPED -> "Search stopped"
        LocalSearchPhase.IDLE -> "From this device"
    }
    Row(Modifier.fillMaxWidth().heightIn(min = 48.dp).padding(start = 19.dp, end = if (busy) 8.dp else 19.dp)
        .testTag("Local search progress"), verticalAlignment = Alignment.CenterVertically) {
        if (count > 0) {
            val noun = if (state.mode == LocalSearchMode.EVENTS) "event" else "place"
            Text("$count $noun" + if (count == 1) "" else "s", Modifier.weight(1f), style = MaterialTheme.typography.titleSmall, maxLines = 1,
                overflow = TextOverflow.Ellipsis)
        }
        if (busy || state.phase == LocalSearchPhase.COMPLETE) ReaderActivityMark(busy,
            Modifier.size(16.dp).then(if (state.enriching) Modifier.testTag("Enriching discovery details") else Modifier))
        ReaderStatusLabel(phase, Modifier.padding(start = 6.dp).widthIn(max = 162.dp)) {
            Text(it, style = MaterialTheme.typography.bodySmall, color = colors.onSurfaceVariant)
        }
        if (busy) {
            if (count == 0) Spacer(Modifier.weight(1f))
            TextButton(onClick = stop) { Text("Stop") }
        }
    }
}

@Composable internal fun DiscoveryStart(
    state: LocalDiscoveryState, onSearch: () -> Unit, onArea: () -> Unit, onExample: (String) -> Unit
) {
    val events = state.mode == LocalSearchMode.EVENTS
    val scene = if (events) ReaderScene.EVENTS else ReaderScene.BUSINESSES
    val artwork = LocalConfiguration.current.screenHeightDp >= 560 && LocalConfiguration.current.fontScale <= 1.25f
    val inset = Modifier.padding(top = if (events) 2.dp else 12.dp)
    when {
        state.area == null -> ReaderWelcome(
            if (events) "Introducing Outside™" else "Meet your local economy.",
            if (events) "Find things to do in an area you choose. We’ve outsourced location tracking to you."
            else "Pick an area to find shops and services. Our location algorithm is you.",
            inset, scene = scene, showArtwork = artwork || state.cleared
        ) {
            Button(onClick = onArea, modifier = Modifier.testTag("Discovery area").heightIn(min = 48.dp)) {
                Icon(Icons.Rounded.LocationOn, null, Modifier.size(19.dp))
                Spacer(Modifier.width(7.dp))
                Text("Choose an area")
            }
        }
        state.loading || state.enriching -> ReaderWait(
            if (events) "Consulting the outside world…" else "Surveying the local economy…",
            if (events) "Checking nearby calendars and announcements." else "Checking public listings and business websites."
        )
        state.phase == LocalSearchPhase.COMPLETE || state.phase == LocalSearchPhase.STOPPED -> {
            Column(inset.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                if (state.message == null) {
                    if (artwork) PressSeal(Modifier.size(65.dp))
                    ReaderWelcome(
                        if (state.phase == LocalSearchPhase.STOPPED) "Ready when you are." else "No matches here.",
                        if (events) "Try a wider date range or a different area." else "Try a different category or a wider search radius.",
                        scene = scene, showArtwork = false
                    )
                }
                Row(Modifier.padding(top = 12.dp).readerScroll(MaterialTheme.colorScheme.background),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    OutlinedButton(onClick = onSearch) { Text("Search again") }
                    Button(onClick = onArea) { Text("Change area") }
                }
            }
        }
        else -> ReaderWelcome(
            if (events) "Give the group chat a plan." else "Real places. Zero ad spend.",
            if (events) "Tap a date to see what’s on. Our goal is to lose you for the evening." else "Search for a place by name or try a category.",
            inset.testTag("Discovery welcome"), scene = scene, showArtwork = artwork || state.cleared
        ) {
            if (state.text.isBlank()) Row(Modifier.readerScroll(MaterialTheme.colorScheme.background),
                horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (events) Button(onClick = onSearch, colors = ButtonDefaults.buttonColors(
                    containerColor = BrandMint, contentColor = BrandInk),
                    contentPadding = PaddingValues(horizontal = 16.dp)) { Text("Show all") }
                val topics = if (events) listOf("Live music", "Markets", "Kids", "Workshops", "Outdoors") else listOf("Coffee", "Pizza", "Books")
                topics.forEach { topic ->
                    OutlinedButton(onClick = { onExample(topic) }, contentPadding = PaddingValues(horizontal = 15.dp)) {
                        Text(topic)
                    }
                }
            } else Button(onClick = onSearch) { Text(if (events) "Find events" else "Find businesses") }
        }
    }
}
