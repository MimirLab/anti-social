/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp

internal enum class ReaderScene { FEED, SEARCH, SUBSCRIPTIONS, LIBRARY, HISTORY }

/** Local artwork for the places a new reader sees before any data arrives. */
@Composable internal fun ReaderWelcome(
    title: String,
    description: String,
    modifier: Modifier = Modifier,
    scene: ReaderScene = ReaderScene.FEED,
    showArtwork: Boolean = true,
    action: (@Composable () -> Unit)? = null
) {
    Column(modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
        if (showArtwork) {
            ReaderArtwork(scene)
            Spacer(Modifier.height(14.dp))
        }
        Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
        Spacer(Modifier.height(7.dp))
        Text(description, Modifier.widthIn(max = 310.dp), style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
        if (action != null) {
            Spacer(Modifier.height(16.dp))
            action()
        }
    }
}

@Composable private fun ReaderArtwork(scene: ReaderScene) {
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    val paper = MaterialTheme.colorScheme.surface
    val card = RoundedCornerShape(13.dp)
    Box(Modifier.size(184.dp, 100.dp), contentAlignment = Alignment.Center) {
        Canvas(Modifier.matchParentSize()) {
            fun spark(x: Float, y: Float, r: Float, color: Color) {
                val cx = size.width * x
                val cy = size.height * y
                val radius = size.height * r
                drawPath(Path().apply {
                    moveTo(cx, cy - radius)
                    quadraticTo(cx, cy, cx + radius, cy)
                    quadraticTo(cx, cy, cx, cy + radius)
                    quadraticTo(cx, cy, cx - radius, cy)
                    quadraticTo(cx, cy, cx, cy - radius)
                }, color)
            }
            spark(.13f, .2f, .11f, accent)
            spark(.89f, .69f, .105f, ink)
            spark(.82f, .21f, .065f, accent)
            drawCircle(accent, 3.dp.toPx(), Offset(size.width*.17f, size.height*.78f), style = Stroke(1.5.dp.toPx()))
            drawCircle(ink, 1.6.dp.toPx(), Offset(size.width*.91f, size.height*.36f))
        }
        when (scene) {
            ReaderScene.SEARCH -> {
                // A small graticule and a lens drawn over the lower-right arc.
                Canvas(Modifier.size(96.dp)) {
                    val line = Stroke(1.8.dp.toPx())
                    val globe = Offset(43.dp.toPx(), 43.dp.toPx())
                    val radius = 36.dp.toPx()
                    drawCircle(BrandMint, radius, globe)
                    drawCircle(ink, radius, globe, style = line)
                    drawOval(BrandInk, Offset(globe.x-radius*.48f, globe.y-radius), Size(radius*.96f, radius*2), style = line)
                    for (y in listOf(-.46f, 0f, .46f)) {
                        val dx = radius * if (y == 0f) 1f else .88f
                        drawLine(BrandInk, globe + Offset(-dx, radius*y), globe + Offset(dx, radius*y), line.width)
                    }
                    val lens = Offset(63.dp.toPx(), 63.dp.toPx())
                    drawLine(ink, lens, Offset(89.dp.toPx(), 89.dp.toPx()), 8.dp.toPx(), StrokeCap.Round)
                    drawCircle(paper, 19.dp.toPx(), lens)
                    drawCircle(ink, 19.dp.toPx(), lens, style = Stroke(4.dp.toPx()))
                    drawArc(accent, 190f, 77f, false, lens - Offset(11.dp.toPx(), 11.dp.toPx()),
                        Size(22.dp.toPx(), 22.dp.toPx()), style = Stroke(2.dp.toPx(), cap = StrokeCap.Round))
                }
            }
            ReaderScene.SUBSCRIPTIONS -> {
                Canvas(Modifier.size(128.dp, 80.dp)) {
                    val join = Path().apply {
                        moveTo(0f, size.height*.65f)
                        quadraticTo(center.x, -size.height*.4f, size.width, size.height*.65f)
                        quadraticTo(center.x, size.height*1.22f, 0f, size.height*.65f)
                    }
                    drawPath(join, ink, style = Stroke(1.6.dp.toPx()))
                }
                for (side in listOf(-1, 1, 0)) {
                    val central = side == 0
                    Box(Modifier.offset((side * 48).dp, if (central) (-10).dp else 14.dp)
                        .size(if (central) 66.dp else 38.dp)
                        .background(if (central) BrandMint else paper, CircleShape)
                        .border(2.dp, ink, CircleShape), contentAlignment = Alignment.Center) {
                        Icon(if (central) Icons.Rounded.Person else if (side < 0) Icons.Rounded.RssFeed else Icons.Rounded.AlternateEmail,
                            null, Modifier.size(if (central) 43.dp else 22.dp), tint = if (central) BrandInk else ink)
                    }
                }
            }
            ReaderScene.LIBRARY, ReaderScene.HISTORY -> {
                Box(Modifier.offset(y = 6.dp).rotate(-6f).size(94.dp, 70.dp)
                    .background(BrandMint, card).border(1.8.dp, ink, card))
                Box(Modifier.offset(5.dp, (-10).dp).rotate(8f).size(74.dp, 66.dp)
                    .background(paper, card).border(1.8.dp, ink, card)) {
                    repeat(2) { i ->
                        Box(Modifier.offset(11.dp, (10 + i * 6).dp).size(34.dp, 2.dp).background(ink, CircleShape))
                    }
                }
                Box(Modifier.offset(y = 14.dp).size(100.dp, 56.dp).background(BrandMint, card)
                    .border(1.8.dp, BrandInk, card), contentAlignment = Alignment.Center) {
                    Icon(if (scene == ReaderScene.LIBRARY) Icons.Rounded.Bookmark else Icons.Rounded.History,
                        null, Modifier.size(31.dp), tint = BrandInk)
                }
            }
            ReaderScene.FEED -> {
                // Two article previews behind a tilted cover with the owner's emblem.
                for (side in listOf(-1, 1)) {
                    Column(Modifier.offset(x = (side * 27).dp, y = 5.dp).rotate(17f * side)
                        .size(58.dp, 70.dp).background(paper, card).border(1.5.dp, ink, card).padding(8.dp),
                        verticalArrangement = Arrangement.spacedBy(5.dp)) {
                        Box(Modifier.fillMaxWidth().height(21.dp).background(ink.copy(alpha = .13f), RoundedCornerShape(5.dp)))
                        repeat(3) { Box(Modifier.fillMaxWidth().height(2.dp).background(ink, CircleShape)) }
                    }
                }
                Box(Modifier.offset(y = (-4).dp).rotate(-6f), contentAlignment = Alignment.Center) {
                    Box(Modifier.offset(3.dp, 4.dp).size(64.dp, 75.dp).background(ink, card))
                    Box(Modifier.size(64.dp, 75.dp).background(BrandMint, card).border(1.5.dp, BrandInk, card),
                        contentAlignment = Alignment.Center) {
                        Icon(painterResource(R.drawable.ic_antisocial), null, Modifier.size(34.dp), tint = BrandInk)
                    }
                }
            }
        }
    }
}
