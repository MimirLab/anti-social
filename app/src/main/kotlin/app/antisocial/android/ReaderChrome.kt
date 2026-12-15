/* anti social, GPL-3.0-or-later. Platform marks retain their own licenses. */
package app.antisocial.android

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.Dp
import androidx.compose.runtime.remember
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antisocial.core.Platform

@Composable internal fun ReaderMasthead(content: @Composable ColumnScope.() -> Unit) {
    CompositionLocalProvider(LocalContentColor provides Color.White) {
        Column(Modifier.fillMaxWidth().background(BrandInk).statusBarsPadding(), content = content)
    }
}

// Keep every tab composed, including tabs outside the viewport. Material handles
// selected-tab reveal, keyboard focus and accessibility scrolling.
@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ReaderPlatforms(
    platforms: List<Platform>, selected: Platform?, onSelect: (Platform?) -> Unit
) {
    PrimaryScrollableTabRow(
        selectedTabIndex = platforms.indexOf(selected) + 1,
        modifier = Modifier.padding(bottom = 6.dp),
        containerColor = BrandInk, contentColor = Color.White,
        minTabWidth = 52.dp, edgePadding = 12.dp, indicator = {}, divider = {}
    ) {
        @Composable fun Source(platform: Platform?) {
            val active = selected == platform
            val foreground = if (active) BrandInk else Color(0xFFD3DBD8)
            Tab(
                selected = active, onClick = { onSelect(platform) },
                modifier = Modifier.height(48.dp).testTag("Platform tab ${platform?.id ?: "all"}")
            ) {
                Row(
                    Modifier.padding(horizontal = 3.dp).height(38.dp)
                        .background(if (active) BrandMint else Color(0xFF24292B), CircleShape)
                        .padding(horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(7.dp)
                ) {
                    Icon(
                        painterResource(if (platform == null) R.drawable.ic_antisocial else platformIcon(platform)),
                        platform?.label ?: "All platforms", Modifier.size(21.dp), tint = foreground
                    )
                    if (platform == null) Text("All", color = foreground, style = MaterialTheme.typography.labelLarge)
                }
            }
        }
        Source(null)
        platforms.forEach { Source(it) }
    }
}

@Composable internal fun ReaderNavigation(section: String, onSelect: (String) -> Unit) {
    val colors = MaterialTheme.colorScheme
    Column(Modifier.background(colors.surface).navigationBarsPadding().testTag("Primary navigation")) {
        HorizontalDivider(thickness = 0.5.dp, color = colors.outlineVariant)
        val destinations = remember {
            listOf(
                Triple("feed", "Following", Icons.Rounded.DynamicFeed),
                Triple("discover", "Search", Icons.Rounded.Search),
                Triple("follows", "Subscriptions", Icons.Rounded.PeopleOutline),
                Triple("saved", "Library", Icons.Rounded.BookmarkBorder)
            )
        }
        val current = if (section == "subscription") "follows" else section
        val index = destinations.indexOfFirst { it.first == current }
        val weights = remember { destinations.map { if (it.first == "follows") 1.24f else 1f } }
        Row(
            Modifier.fillMaxWidth().selectableGroup()
                .selectionTrack(index, weights, colors.secondaryContainer, 16.dp, 52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            destinations.forEachIndexed { i, (key, label, icon) ->
                val active = i == index
                val tint = if (active) colors.primary else colors.onSurfaceVariant
                Column(
                    Modifier.weight(weights[i])
                        .testTag("Primary destination $key")
                        .selectable(selected = active, role = Role.Tab, onClick = { onSelect(key) })
                        .padding(vertical = 8.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Box(
                        Modifier.size(48.dp, 30.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        val mark = when {
                            active && key == "saved" -> Icons.Rounded.Bookmark
                            active && key == "follows" -> Icons.Rounded.People
                            else -> icon
                        }
                        Icon(mark, label, Modifier.size(23.dp), tint = if (active) colors.onSecondaryContainer else tint)
                    }
                    Text(label, color = tint, fontSize = 11.sp, lineHeight = 15.sp,
                        fontWeight = if (active) FontWeight.Bold else FontWeight.Medium,
                        maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
            }
        }
    }
}

// Travel behind the buttons without moving their hit boxes, focus or selection.
// The mode switch fills its selected segment. Navigation only marks the icon.
@Composable internal fun Modifier.selectionTrack(
    selected: Int, weights: List<Float>, color: Color, radius: Dp, iconWidth: Dp? = null
): Modifier {
    if (selected !in weights.indices) return this
    val total = weights.sum()
    val fraction = (weights.take(selected).sum() + weights[selected] / 2f) / total
    val position = if (motionEnabled()) animateFloatAsState(fraction, tween(230), label = "Selection") else null
    return drawBehind {
        val x = position?.value ?: fraction
        val cx = size.width * if (layoutDirection == LayoutDirection.Rtl) 1f - x else x
        val width = minOf(iconWidth?.toPx() ?: size.width, size.width * weights[selected] / total)
        val height = if (iconWidth == null) size.height else 30.dp.toPx()
        val top = if (iconWidth == null) 0f else 8.dp.toPx()
        drawRoundRect(color, Offset(cx - width / 2, top), Size(width, height), CornerRadius(radius.toPx()))
    }
}

@Composable internal fun readerQueryColors(): TextFieldColors {
    val colors = MaterialTheme.colorScheme
    return OutlinedTextFieldDefaults.colors(
        unfocusedContainerColor = colors.surface,
        focusedContainerColor = colors.surface,
        unfocusedBorderColor = colors.outlineVariant,
        focusedBorderColor = colors.primary,
        unfocusedLabelColor = colors.onSurfaceVariant
    )
}

// Indicate more content only at an edge that actually scrolls. Drawing here
// keeps full names, source actions and filters available without extra layers.
@Composable internal fun Modifier.readerScroll(surface: Color): Modifier {
    val scroll = rememberScrollState()
    return drawWithCache {
        val width = minOf(15.dp.toPx(), size.width / 4f)
        val clear = surface.copy(alpha = 0f)
        val left = Brush.horizontalGradient(listOf(surface, clear), endX = width)
        val right = Brush.horizontalGradient(listOf(clear, surface), startX = size.width - width)
        val rtl = layoutDirection == LayoutDirection.Rtl
        onDrawWithContent {
            drawContent()
            if (scroll.canScrollBackward) drawRect(if (rtl) right else left)
            if (scroll.canScrollForward) drawRect(if (rtl) left else right)
        }
    }.horizontalScroll(scroll)
}
