/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

import androidx.compose.animation.core.*
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Leave queue ownership, assistive timeouts, live announcements and dismissal
 * with the native snackbar host. Only a completed reader check uses this art. */
internal class FeedSendOff(override val message: String, val finished: Boolean) : SnackbarVisuals {
    override val duration = SnackbarDuration.Short
    override val actionLabel = "Dismiss"
    override val withDismissAction = true
}

@Composable internal fun FeedFeedback(host: SnackbarHostState, modifier: Modifier) {
    SnackbarHost(host, modifier.testTag("Feed refresh feedback")) { data ->
        val note = data.visuals as? FeedSendOff
        if (note == null) Snackbar(data) else SendOffBubble(note, data::dismiss)
    }
}

@Composable internal fun SendOffBubble(note: FeedSendOff, dismiss: () -> Unit) {
    val pop = motionEnabled() && note.finished
    val lift = remember(note, pop) { Animatable(if (pop) 0f else 1f) }
    LaunchedEffect(lift) {
        if (pop) lift.animateTo(1f, spring(dampingRatio = .59f, stiffness = 380f))
    }
    val bubble = if (note.finished) BrandMint else Cream
    Row(Modifier.widthIn(max = 404.dp).fillMaxWidth().graphicsLayer {
        val t = lift.value
        translationY = (1f - t) * 22.dp.toPx()
        scaleX = .94f + .06f * t
        scaleY = .89f + .11f * t
    }.testTag("Feed send-off").drawWithCache {
        val rim = 1.5.dp.toPx()
        val edge = size.width - rim
        val bottom = size.height - 13.dp.toPx()
        val radius = minOf(23.dp.toPx(), (bottom - rim) / 2f, edge / 5f)
        val tail = minOf(37.dp.toPx(), edge * .3f)
        val tip = bottom + 9.dp.toPx()
        val outline = Path().apply {
            moveTo(radius + rim, rim)
            lineTo(edge - radius, rim)
            quadraticTo(edge, rim, edge, rim + radius)
            lineTo(edge, bottom - radius)
            quadraticTo(edge, bottom, edge - radius, bottom)
            lineTo(tail + 16.dp.toPx(), bottom)
            quadraticTo(tail + 9.dp.toPx(), tip, tail - 4.dp.toPx(), tip)
            quadraticTo(tail, tip - 4.dp.toPx(), tail, bottom)
            lineTo(radius + rim, bottom)
            quadraticTo(rim, bottom, rim, bottom - radius)
            lineTo(rim, rim + radius)
            quadraticTo(rim, rim, radius + rim, rim)
            close()
        }
        onDrawBehind {
            scale(if (layoutDirection == LayoutDirection.Rtl) -1f else 1f, 1f) {
                translate(top = 3.dp.toPx()) { drawPath(outline, BrandInk) }
                drawPath(outline, bubble)
                drawPath(outline, BrandInk, style = Stroke(rim, join = StrokeJoin.Round))
            }
        }
    }.padding(bottom = 13.dp)
        .semantics { if (note.finished) stateDescription = "Caught up" }
        .clickable(role = Role.Button, onClickLabel = note.actionLabel, onClick = dismiss)
        .padding(start = 10.dp, top = 12.dp, bottom = 12.dp, end = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(9.dp)) {
        if (note.finished) GoodbyeSeal(Modifier.size(54.dp)) else PressSeal(Modifier.size(46.dp))
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(if (note.finished) "Slop consumed!" else "No new posts.", color = BrandInk,
                fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, lineHeight = 20.sp, letterSpacing = (-.35).sp)
            Text(note.message, Modifier.testTag("Feed send-off line"), color = BrandInk,
                fontSize = 14.sp, lineHeight = 18.sp, letterSpacing = 0.sp)
        }
        Icon(Icons.Rounded.Close, null,
            Modifier.size(26.dp).background(BrandInk.copy(alpha = .09f), CircleShape).padding(5.dp),
            tint = BrandInk)
    }
}
