/* anti social, GPL-3.0-or-later. Shared by discovery and its saved items in Library. */
package app.antisocial.android

import androidx.compose.animation.core.*
import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.text
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antisocial.core.*
import java.time.*
import java.time.format.TextStyle

@Composable internal fun placeLook(place: LocalBusiness, details: Boolean = false): LocalLook =
    remember(place.category, place.name, place.evidence, place.keywords, place.description, details) {
        LocalMotif.look(place, details)
    }

/** The tray has the specific item, so the second symbol stays simple. */
@Composable internal fun PlacePassStamp(motif: LocalMotif) = ShopStamp(when {
    motif == LocalMotif.COFFEE || motif == LocalMotif.BOOKS -> motif
    motif.food || motif == LocalMotif.FOOD_TRUCK -> LocalMotif.DINING
    else -> LocalMotif.SHOP
})

private fun DrawScope.tile(
    x: Float, y: Float, w: Float, h: Float, r: Float, color: Color
) = drawRoundRect(color, Offset(x,y), Size(w,h), CornerRadius(r))

/** Miniatures of the high street on the search landing page. No thumbnail requests. */
@Composable internal fun ShopStamp(motif: LocalMotif) {
    val props = when (motif) {
        LocalMotif.PLAIN, LocalMotif.SHOP, LocalMotif.DINING, LocalMotif.BOOKS, LocalMotif.COFFEE -> null
        else -> remember(motif) { LocalProps.forLook(LocalLook(motif)) }
    }
    Canvas(Modifier.size(50.dp)) {
        scale(size.width / 50f, pivot = Offset.Zero) {
            val cream = Color(0xFFFFF8E6)
            val coral = Color(0xFFFF886E)
            if (props != null) {
                tile(0f,0f,50f,50f,16f, props.accent)
                translate(5f,4f) { props.item(this) }
                if (motif.food) panel(5f,40f,40f,4f,2f,Cream,BrandInk)
                return@scale
            }
            when (motif) {
                LocalMotif.BOOKS -> {
                    tile(0f,0f,50f,50f,16f, Color(0xFFB8ACFF))
                    for (i in 0..2) {
                        val x = if (i == 1) 8f else 12f
                        val y = 11f + i * 9f
                        tile(x,y,28f,11f,4f,BrandInk)
                        tile(x+2f,y+2f,24f,7f,2f,if (i == 1) BrandMint else coral)
                        tile(x+6f,y+2f,20f,7f,1f,cream)
                        if (i == 0) tile(x+18f,y+2f,4f,10f,1f,BrandInk)
                    }
                }
                LocalMotif.COFFEE -> {
                    tile(0f,0f,50f,50f,16f, Color(0xFFFFC6AC))
                    drawCircle(BrandInk, 7.5f, Offset(35f,24f))
                    drawCircle(cream, 5.5f, Offset(35f,24f))
                    drawCircle(BrandInk, 3f, Offset(35f,24f))
                    tile(10f,16f,26f,22f,9f,BrandInk)
                    tile(10f,16f,26f,10f,2f,BrandInk)
                    tile(12f,18f,22f,18f,7f,cream)
                    tile(12f,18f,22f,9f,1f,cream)
                    tile(14f,21f,18f,11f,5f,BrandInk)
                    for (x in listOf(19f,25f)) {
                        tile(x,24f,2f,5f,1f,BrandMint)
                        tile(x,8f,2f,6f,1f,BrandInk)
                    }
                    tile(8f,37f,31f,2f,1f,BrandInk)
                }
                LocalMotif.DINING -> {
                    tile(0f,0f,50f,50f,16f,Color(0xFFFFDE86))
                    drawCircle(BrandInk,14f,Offset(25f,25f))
                    drawCircle(cream,12f,Offset(25f,25f))
                    drawCircle(coral,8f,Offset(25f,25f))
                    drawCircle(BrandInk,8f,Offset(25f,25f),style=Stroke(1.5f))
                    for (x in listOf(5f,8f,11f)) tile(x,13f,2f,8f,1f,BrandInk)
                    tile(5f,19f,8f,3f,1f,BrandInk)
                    tile(8f,19f,2f,18f,1f,BrandInk)
                    tile(41f,13f,2f,24f,1f,BrandInk)
                    tile(39f,13f,5f,14f,2f,BrandInk)
                }
                else -> {
                    tile(0f,0f,50f,50f,16f,Color(0xFFBDE5FF))
                    tile(10f,17f,30f,23f,2f,BrandInk)
                    tile(12f,19f,26f,19f,1f,cream)
                    tile(15f,24f,9f,14f,1f,BrandInk)
                    tile(17f,26f,5f,12f,0f,BrandMint)
                    tile(26f,24f,9f,9f,1f,BrandInk)
                    tile(28f,26f,5f,5f,0f,BrandMint)
                    for (i in 0..4) {
                        val x = 10f + i * 6f
                        val color = if (i % 2 == 0) coral else cream
                        drawCircle(BrandInk,4f,Offset(x+3f,18f))
                        drawCircle(color,2.5f,Offset(x+3f,18f))
                        drawRect(color,Offset(x,11f),Size(6f,7f))
                    }
                    drawLine(BrandInk,Offset(10f,11f),Offset(40f,11f),2f,StrokeCap.Round)
                    for (x in listOf(10f,40f)) drawLine(BrandInk,Offset(x,11f),Offset(x,18f),2f)
                }
            }
        }
    }
}

@Composable internal fun EventStamp(event: LocalEvent, area: LocalArea?, motif: LocalMotif = LocalMotif.PLAIN) {
    val locale = LocalConfiguration.current.locales[0]
    val day = remember(event.start, area?.zoneId) {
        runCatching {
            val start = event.start
            if (start.allDay) start.date() else start.instant()
                ?.atZone(ZoneId.of(area?.zoneId ?: start.zoneId ?: "UTC"))?.toLocalDate() ?: start.date()
        }.getOrNull()
    }
    // The adjacent time label announces the entire date for accessibility.
    Box(Modifier.size(50.dp,54.dp).clearAndSetSemantics {}, contentAlignment = Alignment.BottomCenter) {
        Canvas(Modifier.fillMaxSize()) {
            scale(size.width / 50f, pivot = Offset.Zero) {
                val r = CornerRadius(10f)
                drawRoundRect(BrandInk, Offset(0f,5f),Size(50f,49f),r)
                drawRoundRect(Color(0xFFFFFAED), Offset(1f,5f),Size(48f,47f),r)
                drawRoundRect(Color(0xFFFFD573),Offset(1f,5f),Size(48f,19f),r)
                drawRect(Color(0xFFFFD573),Offset(1f,15f),Size(48f,9f))
                drawRoundRect(BrandInk,Offset(1f,5f),Size(48f,47f),r,style=Stroke(1.8f))
                drawLine(BrandInk,Offset(1f,24f),Offset(49f,24f),1.5f)
                for (x in listOf(13f,37f)) drawLine(BrandInk,Offset(x,2f),Offset(x,9f),3f,StrokeCap.Round)
            }
        }
        if (day != null) {
            // Text inside this decorative stamp scales with the illustration. The time label scales with the reader.
            with(LocalDensity.current) {
                Text(day.month.getDisplayName(TextStyle.SHORT,locale).uppercase(locale).trimEnd('.'),
                    Modifier.align(Alignment.TopCenter).padding(top=8.dp), color=BrandInk,
                    fontWeight=FontWeight.ExtraBold, fontSize=11.dp.toSp(), lineHeight=15.dp.toSp(), maxLines=1)
                Text(day.dayOfMonth.toString(),Modifier.padding(bottom=3.dp), color=BrandInk,
                    fontSize=22.dp.toSp(), lineHeight=25.dp.toSp(), fontWeight=FontWeight.Black)
            }
        }
        // Use the existing gutter. The date, time, title and bookmark keep
        // their positions when a richer calendar record arrives.
        if (motif != LocalMotif.PLAIN) {
            val prop = remember(motif) { LocalProps.forLook(LocalLook(motif)) }
            Canvas(Modifier.align(Alignment.BottomEnd).offset(x=10.dp,y=6.dp).size(22.dp)) {
                scale(size.width / 50f, pivot = Offset.Zero) {
                    drawCircle(BrandInk,25f,Offset(25f,25f))
                    drawCircle(Cream,22f,Offset(25f,25f))
                    translate(5f,5f) { prop.item(this) }
                }
            }
        }
    }
}

@Composable internal fun DiscoveryBookmark(saved: Boolean, action: String, onSave: () -> Unit) {
    val scale = if (motionEnabled()) animateFloatAsState(if (saved) 1.12f else 1f,
        spring(dampingRatio = .49f, stiffness = 530f), label = "Saved place or event") else null
    IconButton(onClick = onSave) {
        Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, action,
            Modifier.graphicsLayer { scaleX = scale?.value ?: 1f; scaleY = scaleX },
            tint = if (saved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

@Composable private fun ResultCard(
    tag: String, title: String, subtitle: String, saved: Boolean, onOpen: () -> Unit, onSave: () -> Unit,
    stamp: @Composable () -> Unit, subtitleDescription: String = subtitle, content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    OutlinedCard(onClick = onOpen, modifier = Modifier.fillMaxWidth().testTag(tag),
        shape = MaterialTheme.shapes.large, border = BorderStroke(.5.dp, colors.outlineVariant),
        colors = CardDefaults.outlinedCardColors(containerColor = colors.surface)) {
        Row(Modifier.fillMaxWidth().padding(start = 15.dp, end = 5.dp, top = 14.dp, bottom = 10.dp),
            verticalAlignment = Alignment.CenterVertically) {
            stamp()
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(title, fontSize = 18.sp, lineHeight = 21.sp, fontWeight = FontWeight.Bold, letterSpacing = (-.4).sp)
                if (subtitle.isNotBlank()) {
                    // Expose the date stamp and the time as one searchable text label.
                    // A card-level content description can hide the rest of its text.
                    val time = if (subtitle == subtitleDescription) Modifier else Modifier.clearAndSetSemantics {
                        text = AnnotatedString(subtitleDescription)
                    }
                    Text(subtitle, time, style = MaterialTheme.typography.labelMedium, color = colors.primary)
                }
            }
            DiscoveryBookmark(saved, if (saved) "Remove saved $title" else "Save $title", onSave)
        }
        Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp), content = content)
    }
}

@Composable internal fun placeDistance(place: LocalBusiness, area: LocalArea?, unit: LocalDistanceUnit): String? {
    val point = place.point ?: return null
    val km = area?.point?.distanceKm(point) ?: return null
    // The origin is the chosen search area, never a live device coordinate.
    return if (unit.fromKm(km) < .05) "Near area center" else unit.away(km, LocalConfiguration.current.locales[0])
}

@Composable internal fun BusinessCard(
    place: LocalBusiness, area: LocalArea?, unit: LocalDistanceUnit, saved: Boolean, onOpen: () -> Unit,
    onSave: () -> Unit, onSocial: (String) -> Unit, activity: (@Composable () -> Unit)? = null,
    locations: Int = 1, label: String = place.name
) {
    val colors = MaterialTheme.colorScheme
    val subtitle = listOfNotNull(LocalBusinessContact.category(place.category).takeIf { it.isNotBlank() },
        placeDistance(place, area, unit)).joinToString(" · ")
    ResultCard("Business ${place.id}", label, subtitle, saved, onOpen, onSave, stamp = { ShopStamp(placeLook(place).motif) }) {
        val address = if (locations > 1) "$locations nearby locations" else place.address
        val compact = place.socials.isEmpty() && activity != null && address.length <= 26 &&
            LocalDensity.current.fontScale <= 1.15f
        val addressLine: @Composable () -> Unit = {
            if (address.isNotBlank()) Row(Modifier.padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.LocationOn, null, Modifier.size(16.dp), tint = colors.primary)
                Spacer(Modifier.width(6.dp))
                Text(address, Modifier.weight(1f, fill = false), style = MaterialTheme.typography.bodyMedium,
                    maxLines = 2, overflow = TextOverflow.Ellipsis)
                if (locations > 1) Icon(Icons.Rounded.ChevronRight, null, Modifier.size(17.dp), tint = colors.primary)
            }
        }
        if (!compact) addressLine()
        if (place.socials.isNotEmpty() || activity != null) {
            CardFooter(activity) { if (compact) addressLine() else SocialAccounts(place.socials, onSocial) }
        } else Spacer(Modifier.height(12.dp))
    }
}

@Composable internal fun EventCard(
    event: LocalEvent, area: LocalArea?, saved: Boolean, unknowns: List<String> = emptyList(),
    now: Long? = null, unit: LocalDistanceUnit = LocalDistanceUnit.KILOMETRES,
    onOpen: () -> Unit, onSave: () -> Unit, activity: (@Composable () -> Unit)? = null
) {
    val colors = MaterialTheme.colorScheme
    val motif = remember(event.title,event.description,event.evidence) { LocalMotif.stamp(event) }
    ResultCard("Event ${event.id}", event.title, eventTime(event,area,compact=true), saved, onOpen, onSave,
        stamp = { EventStamp(event,area,motif) }, subtitleDescription = eventTime(event,area)) {
        if (event.status != "scheduled") Text(event.status.replaceFirstChar(Char::titlecase),
            color = colors.error, fontWeight = FontWeight.SemiBold)
        val where = listOf(event.venue,event.locality,event.price).filter(String::isNotBlank).distinct().joinToString(" · ")
        if (where.isNotBlank()) Text(where, Modifier.padding(vertical = 3.dp),
            style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.SemiBold)
        if (unknowns.isNotEmpty()) Text(unknowns.joinToString(" · "), style = MaterialTheme.typography.bodySmall,
            color = colors.onSurfaceVariant)
        if (event.description.isNotBlank()) Text(event.description, Modifier.padding(top = 3.dp),
            style = MaterialTheme.typography.bodyMedium, color = colors.onSurfaceVariant,
            maxLines = 2, overflow = TextOverflow.Ellipsis)
        val timing = now?.let { outingCountdown(event, area, it) }
        val distance = remember(event.point, area?.point, unit) {
            area?.point?.let { center -> event.point?.let { venue ->
                val km = center.distanceKm(venue)
                if (km.isFinite() && km > 0.05) String.format("%.1f %s from center", unit.fromKm(km), unit.symbol) else null
            } }
        }
        if (activity != null || timing != null || distance != null) CardFooter(activity) {
            if (timing != null || distance != null) Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(if (timing != null) Icons.Rounded.Schedule else Icons.Rounded.Place, null,
                    Modifier.size(15.dp), tint = colors.primary)
                Text(listOfNotNull(timing, distance).joinToString(" · "), Modifier.padding(horizontal = 5.dp),
                    style = MaterialTheme.typography.labelSmall, color = colors.primary, fontWeight = FontWeight.Bold)
            }
        } else Spacer(Modifier.height(14.dp))
    }
}

@Composable private fun CardFooter(activity: (@Composable () -> Unit)?, links: @Composable () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(bottom = 2.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) { links() }
        activity?.invoke()
    }
}
