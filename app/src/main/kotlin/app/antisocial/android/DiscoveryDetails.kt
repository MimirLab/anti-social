/* anti social, GPL-3.0-or-later. The same pass opens from a live result and from Library. */
package app.antisocial.android

import androidx.compose.foundation.*
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.EventNote
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.antisocial.core.*

@Composable internal fun DetailSave(saved: Boolean, onSave: () -> Unit) {
    val label = if (saved) "Remove saved copy" else "Save local copy"
    if (LocalDensity.current.fontScale > 1.2f || LocalConfiguration.current.screenWidthDp < 350) {
        DiscoveryBookmark(saved, label, onSave)
    } else {
        TextButton(onClick = onSave, contentPadding = PaddingValues(horizontal = 10.dp)) {
            Icon(if (saved) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder, null, Modifier.size(18.dp))
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelMedium)
        }
    }
}

@Composable internal fun DetailPass(
    title: String, subtitle: String, status: String, event: Boolean, look: LocalLook,
    badge: @Composable () -> Unit, content: @Composable ColumnScope.() -> Unit
) {
    val colors = MaterialTheme.colorScheme
    val compact = LocalConfiguration.current.screenHeightDp < 500
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(24.dp), color = colors.surface) {
        Column {
            if (!compact) Box(Modifier.fillMaxWidth().height(74.dp)) {
                DetailStrip(event, look, Modifier.fillMaxSize().clip(androidx.compose.ui.graphics.RectangleShape))
                Box(Modifier.align(Alignment.CenterStart).padding(start = 16.dp)) { badge() }
            }
            Column(Modifier.fillMaxWidth().background(BrandInk).padding(horizontal = 17.dp, vertical = 13.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(title, Modifier.semantics { heading() }, color = Cream, fontSize = 22.sp,
                    lineHeight = 25.sp, letterSpacing = (-.5).sp, fontWeight = FontWeight.Bold)
                if (subtitle.isNotBlank()) Text(subtitle, color = BrandMint, style = MaterialTheme.typography.labelLarge)
                if (status.isNotBlank()) Text(status, Modifier.padding(top = 3.dp)
                    .background(if (event) Coral else Color(0xFFFFDE86), RoundedCornerShape(8.dp))
                    .padding(horizontal = 9.dp, vertical = 4.dp), color = BrandInk, style = MaterialTheme.typography.labelLarge)
            }
            content()
        }
    }
}

@Composable internal fun TicketTear() {
    val colors = MaterialTheme.colorScheme
    Canvas(Modifier.fillMaxWidth().height(14.dp)) {
        drawLine(colors.outline, Offset(15.dp.toPx(), center.y), Offset(size.width-15.dp.toPx(), center.y),
            strokeWidth = 1.dp.toPx(), pathEffect = PathEffect.dashPathEffect(floatArrayOf(4.dp.toPx(), 4.dp.toPx())))
        drawCircle(colors.surfaceContainerLow, size.height/2, Offset(0f, center.y))
        drawCircle(colors.surfaceContainerLow, size.height/2, Offset(size.width, center.y))
    }
}

@Composable internal fun DetailGroup(title: String? = null, content: @Composable ColumnScope.() -> Unit) {
    Surface(Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp), color = MaterialTheme.colorScheme.surface) {
        Column(Modifier.padding(vertical = 4.dp)) {
            if (title != null) Text(title, Modifier.padding(horizontal = 16.dp, vertical = 10.dp).semantics { heading() },
                style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
            content()
        }
    }
}

@Composable internal fun DetailRow(
    icon: ImageVector, label: String, value: String, onClick: (() -> Unit)? = null,
    trailing: ImageVector = Icons.Rounded.ChevronRight
) {
    val colors = MaterialTheme.colorScheme
    Row(Modifier.fillMaxWidth().then(if (onClick == null) Modifier else Modifier.clickable(
        role = Role.Button, onClickLabel = label, onClick = onClick)).heightIn(min = 54.dp)
        .padding(horizontal = 15.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Icon(icon, null, Modifier.size(33.dp).background(colors.secondaryContainer, CircleShape).padding(7.dp),
            tint = colors.primary)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(label, style = MaterialTheme.typography.labelSmall, color = colors.onSurfaceVariant)
            Text(value, fontSize = 15.sp, lineHeight = 20.sp, fontWeight = FontWeight.Medium,
                color = if (onClick == null) colors.onSurface else colors.primary)
        }
        if (onClick != null) Icon(trailing, null, Modifier.size(18.dp), tint = colors.onSurfaceVariant)
    }
}

@Composable internal fun DetailAbout(description: String) {
    if (description.isBlank()) return
    DetailGroup("About") {
        Text(description, Modifier.padding(start=16.dp, end=16.dp, bottom=12.dp),
            style=MaterialTheme.typography.bodyMedium, lineHeight=22.sp)
    }
}

@Composable internal fun Admission(event: LocalEvent) {
    val price = event.price
    val age = event.age
    if (price.isBlank() && age.isBlank()) return
    val split = price.isNotBlank() && age.isNotBlank()
    val tall = LocalDensity.current.fontScale > 1.15f || price.length + age.length > 25
    val ageLabel = if (age.firstOrNull()?.isDigit() == true) "Ages $age" else age
    val row: @Composable (Modifier, ImageVector, String) -> Unit = { modifier, icon, value ->
        Row(modifier.background(MaterialTheme.colorScheme.secondaryContainer, RoundedCornerShape(13.dp))
            .padding(horizontal = 11.dp, vertical = 10.dp), verticalAlignment=Alignment.CenterVertically,
            horizontalArrangement=Arrangement.spacedBy(8.dp)) {
            Icon(icon,null,Modifier.size(17.dp), tint = MaterialTheme.colorScheme.primary)
            Text(value, style=MaterialTheme.typography.labelLarge, fontWeight=FontWeight.Bold,
                color=MaterialTheme.colorScheme.onSecondaryContainer)
        }
    }
    val inset = Modifier.fillMaxWidth().padding(horizontal=15.dp,vertical=9.dp)
    if (split && !tall) Row(inset, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
        row(Modifier.weight(1f), Icons.Rounded.LocalActivity, price)
        row(Modifier.weight(1f), Icons.Rounded.People, ageLabel)
    } else Column(inset, verticalArrangement = Arrangement.spacedBy(6.dp)) {
        if (price.isNotBlank()) row(Modifier.fillMaxWidth(), Icons.Rounded.LocalActivity, price)
        if (age.isNotBlank()) row(Modifier.fillMaxWidth(), Icons.Rounded.People, ageLabel)
    }
}

@Composable internal fun PlaceHours(value: LocalBusiness, special: String?) {
    val schedule = remember(value.hours) {
        value.hours.replace(Regex("^\\s*(?:opening )?hours\\s*:\\s*", RegexOption.IGNORE_CASE), "")
            .replace(Regex("(\\d{1,2}:\\d{2}):00"), "$1")
            .split(" · ", "\n").map(String::trim).filter(String::isNotBlank).distinct()
    }
    var open by remember(value.id) { mutableStateOf(false) }
    if (schedule.size > 2) DetailRow(Icons.Rounded.Schedule, "Hours",
        if (open) schedule.joinToString("\n") else "View full schedule",
        onClick = { open = !open }, trailing = if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore)
    else if (schedule.isNotEmpty()) DetailRow(Icons.Rounded.Schedule, "Hours", schedule.joinToString("\n"))
    if (!special.isNullOrBlank()) DetailRow(Icons.AutoMirrored.Rounded.EventNote, "Special hours", special)
}

@Composable internal fun PlaceLocations(
    value: LocalBusiness, locations: List<LocalBusiness>, area: LocalArea?, unit: LocalDistanceUnit,
    select: (LocalBusiness) -> Unit
) {
    var open by remember(value.id) { mutableStateOf(false) }
    var count by remember(value.id) { mutableIntStateOf(12) }
    val colors = MaterialTheme.colorScheme
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 6.dp)) {
        Surface(onClick = { open = !open; count=12 }, shape = RoundedCornerShape(13.dp),
            color = colors.secondaryContainer, modifier = Modifier.testTag("Choose business location")) {
            Row(Modifier.fillMaxWidth().padding(horizontal=12.dp).heightIn(min=48.dp),
                verticalAlignment=Alignment.CenterVertically, horizontalArrangement=Arrangement.spacedBy(8.dp)) {
                Icon(Icons.Rounded.Storefront,null,Modifier.size(19.dp))
                Text("${locations.size} nearby locations",Modifier.weight(1f),style=MaterialTheme.typography.labelLarge)
                Icon(if (open) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore, null)
            }
        }
        if (!open) return@Column
        locations.take(count).forEach { branch ->
            key(branch.id) {
                Row(Modifier.fillMaxWidth().testTag("Business location ${branch.id}").clip(MaterialTheme.shapes.medium)
                    .clickable(role = Role.Button) { open = false; select(branch) }.padding(12.dp),
                    verticalAlignment=Alignment.CenterVertically) {
                    Column(Modifier.weight(1f), verticalArrangement=Arrangement.spacedBy(3.dp)) {
                        Text(branch.address.ifBlank { branch.locality.ifBlank { branch.name } },
                            style=MaterialTheme.typography.bodyMedium, fontWeight=FontWeight.Bold)
                        if (branch.name != value.name && branch.address.isNotBlank()) Text(branch.name, style=MaterialTheme.typography.bodySmall)
                        placeDistance(branch, area, unit)?.let { Text(it, style=MaterialTheme.typography.bodySmall, color=colors.primary) }
                        branch.phones.map { LocalBusinessContact.displayPhone(it,area?.countryCode) }.distinct().take(2)
                            .forEach { Text(it, style=MaterialTheme.typography.bodySmall) }
                    }
                    if (branch.id == value.id) Icon(Icons.Rounded.CheckCircle, "Selected location", Modifier.size(20.dp), tint=colors.primary)
                    else Icon(Icons.Rounded.ChevronRight, null, Modifier.size(18.dp), tint=colors.onSurfaceVariant)
                }
                HorizontalDivider(color=colors.outlineVariant)
            }
        }
        if (count < locations.size) TextButton(onClick={ count=(count+12).coerceAtMost(locations.size) }) { Text("Show more locations") }
    }
}
