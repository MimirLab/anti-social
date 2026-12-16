/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.*
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.unit.dp
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import app.antisocial.core.Platform
import app.antisocial.core.LocalLook
import app.antisocial.core.LocalMotif
import kotlin.math.PI
import kotlin.math.sin

private val Butter = Color(0xFFFFDE86)
private val Lilac = Color(0xFFB8ACFF)
private val Pine = Color(0xFF135D4D)
private val Midnight = Color(0xFF182633)

// The little machine from the refresh gesture, on its best corporate behaviour.
// A single bow and blink. Read the animation in draw only, never while laying out text.
@OptIn(ExperimentalLayoutApi::class)
@Composable internal fun PressIllustration(scene: ReaderScene, searchPlatform: Platform? = null) {
    val spot = remember(searchPlatform) { searchPlatform?.let(::searchSpot) }
    val prop = spot?.let { rememberVectorPainter(it.prop) }
    val reaction = spot?.let { rememberVectorPainter(it.reaction) }
    val motion = motionEnabled()
    val entry = remember(scene, motion, searchPlatform) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(entry) {
        if (motion) entry.animateTo(1f, tween(820, easing = LinearEasing))
    }
    // Backspace keeps the IME up. Leave enough of the viewport for the entire
    // welcome illustration without taking focus away from the next query.
    val discovery = scene == ReaderScene.SEARCH || scene == ReaderScene.EVENTS || scene == ReaderScene.BUSINESSES
    val width = when {
        discovery && WindowInsets.isImeVisible -> 132.dp
        discovery && (LocalConfiguration.current.screenHeightDp < 500 || LocalConfiguration.current.fontScale > 1.25f) -> 188.dp
        else -> 408.dp
    }
    Canvas(Modifier.widthIn(max = width).fillMaxWidth().aspectRatio(3.1f)
        .then(if (discovery) Modifier.testTag("Discovery artwork") else Modifier)
        .clip(RoundedCornerShape(if (width < 200.dp) 12.dp else 22.dp))) {
        withTransform({ scale(size.width / 320, size.width / 320, Offset.Zero) }) {
            val t = entry.value
            val nod = sin(t * PI).toFloat()
            val night = scene == ReaderScene.FEED || scene == ReaderScene.EVENTS || scene == ReaderScene.HISTORY
            val sky = when (scene) {
                ReaderScene.SEARCH -> spot?.sky ?: Lilac
                ReaderScene.SUBSCRIPTIONS -> Butter
                ReaderScene.BUSINESSES -> Color(0xFFA5DEEF)
                ReaderScene.LIBRARY -> BrandMint
                else -> Midnight
            }
            drawRect(sky, size = Size(320f, 104f))
            val glow = if (night) Butter else Cream
            drawCircle(glow, 67f, Offset(160f, 81f))
            // A little screen print grain at the edges of the sun.
            for (side in listOf(-1, 1)) {
                repeat(5) { x ->
                    repeat(6) { y ->
                        drawCircle(BrandInk.copy(alpha = .22f), (x + 1) * .23f,
                            Offset(160f + side * (39 + x * 5 + y % 2 * 2), 46f + y * 5))
                    }
                }
            }
            val glint = if (night) Cream else BrandInk
            spark(92f, 22f, 7f + nod * 2f, glint)
            spark(218f, 36f, 9f - nod * 3f, glint)
            spark(232f, 21f, 3f, glint)
            when (scene) {
                ReaderScene.FEED -> {
                    city()
                    // A very unfortunate quarter for engagement.
                    drawPath(Path().apply {
                        moveTo(-2f, 14f); lineTo(39f, 40f); lineTo(58f, 24f); lineTo(92f, 60f)
                        moveTo(92f, 40f); lineTo(92f, 60f); lineTo(72f, 60f)
                    }, Coral, style = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round))
                    rotate(10f, Offset(270f, 34f)) {
                        panel(246f, 14f, 48f, 36f, 10f, Cream, BrandInk)
                        heart(270f, 32f)
                    }
                }
                ReaderScene.SEARCH, ReaderScene.HISTORY -> if (prop != null && reaction != null) {
                    sticker(prop, 51f, 55f - 6f * nod, 51f, -13f + nod * 8f, Cream)
                    sticker(reaction, 269f, 53f + 4f * nod, 42f, 15f - nod * 10f, Butter)
                    spark(80f, 83f, 6f, BrandInk)
                    spark(290f, 19f, 5f, BrandInk)
                } else {
                    rotate(-20f, Offset(53f, 49f)) {
                        drawCircle(Coral, 23f, Offset(53f, 49f))
                        drawCircle(BrandInk, 23f, Offset(53f, 49f), style = Stroke(2f))
                        drawOval(BrandInk, Offset(11f, 44f), Size(84f, 13f), style = Stroke(2f))
                    }
                    spark(264f, 64f, 11f, glint)
                    drawCircle(glow, 5f, Offset(290f, 30f))
                    spark(26f, 87f, 4f, glint)
                }
                ReaderScene.EVENTS, ReaderScene.BUSINESSES -> {
                    city()
                    if (scene == ReaderScene.EVENTS) {
                        for (x in listOf(48f, 273f)) repeat(12) { i ->
                            rotate(i * 30f, Offset(x, 31f)) {
                                drawLine(if (i % 2 == 0) Coral else Butter, Offset(x, 17f),
                                    Offset(x, if (i % 2 == 0) 8f else 12f), 3f, StrokeCap.Round)
                            }
                        }
                    } else {
                        for (x in listOf(10f, 238f)) {
                            panel(x, 52f, 72f, 62f, 3f, Cream, BrandInk)
                            panel(x + 9, 69f, 54f, 44f, 2f, Pine, BrandInk)
                            repeat(6) { i ->
                                panel(x - 3 + 13 * i, 38f, 13f, 22f, 5f, if (i % 2 == 0) Coral else Butter, BrandInk)
                            }
                        }
                    }
                }
                ReaderScene.SUBSCRIPTIONS, ReaderScene.LIBRARY -> {
                    for (sign in listOf(-1, 1)) {
                        val x = 160f + 96 * sign
                        rotate(sign * (12f + 4f * nod), Offset(x, 55f)) {
                            panel(x - 20, 29f, 49f, 62f, 8f, BrandInk, BrandInk)
                            panel(x - 24, 25f, 49f, 62f, 8f, Cream, BrandInk)
                            if (scene == ReaderScene.SUBSCRIPTIONS) {
                                drawCircle(if (sign < 0) Coral else Lilac, 15f, Offset(x, 48f))
                                drawCircle(BrandInk, 5f, Offset(x, 44f))
                                drawOval(BrandInk, Offset(x - 9, 51f), Size(18f, 9f))
                            } else {
                                drawPath(Path().apply {
                                    moveTo(x - 10, 25f); lineTo(x + 10, 25f); lineTo(x + 10, 58f)
                                    lineTo(x, 51f); lineTo(x - 10, 58f); close()
                                }, if (sign < 0) Pine else BrandInk)
                            }
                            drawLine(BrandInk, Offset(x - 15, 70f), Offset(x + 15, 70f), 2f)
                            drawLine(BrandInk, Offset(x - 15, 76f), Offset(x + 5, 76f), 2f)
                        }
                    }
                }
            }
            withTransform({ translate(160f, 54f); scale(1.5f, 1.5f, Offset.Zero) }) {
                executive(t)
                if (scene == ReaderScene.SEARCH) {
                    drawLine(BrandInk, Offset(27f, 11f), Offset(37f, 23f), 5f, StrokeCap.Round)
                    drawCircle(Cream.copy(alpha = .25f), 12f, Offset(19f, 3f))
                    drawCircle(BrandInk, 12f, Offset(19f, 3f), style = Stroke(3f))
                }
            }
        }
    }
}

private fun DrawScope.sticker(icon: Painter, x: Float, y: Float, width: Float, angle: Float, fill: Color) {
    rotate(angle, Offset(x, y)) {
        val r = width / 2
        panel(x - r + 2f, y - r + 3f, width, width, 13f, BrandInk, BrandInk)
        panel(x - r, y - r, width, width, 13f, fill, BrandInk)
        val side = width * .63f
        translate(x - side / 2, y - side / 2) {
            with(icon) { draw(Size(side, side), colorFilter = ColorFilter.tint(BrandInk)) }
        }
    }
}

private fun DrawScope.city() {
    repeat(12) { i ->
        val x = i * 28f - 6
        val top = 55f + ((i * 17) % 31)
        panel(x, top, 30f, 60f, 2f, if (i % 2 == 0) Pine else BrandInk, BrandInk)
        repeat(3) { column ->
            repeat(4) { row ->
                if ((row + i + column) % 3 != 0)
                    drawRect(BrandMint, Offset(x + 5 + 8 * column, top + 6 + 10 * row), Size(4f, 5f))
            }
        }
    }
}

private fun DrawScope.spark(x: Float, y: Float, radius: Float, color: Color) {
    drawPath(Path().apply {
        moveTo(x, y - radius)
        quadraticTo(x, y, x + radius, y)
        quadraticTo(x, y, x, y + radius)
        quadraticTo(x, y, x - radius, y)
        quadraticTo(x, y, x, y - radius)
    }, color)
}

private fun DrawScope.heart(x: Float, y: Float) = translate(x, y) {
    drawPath(Path().apply {
        moveTo(0f, 11f)
        cubicTo(-24f, -5f, -7f, -16f, 0f, -7f)
        cubicTo(7f, -16f, 24f, -5f, 0f, 11f)
    }, Coral)
}

private fun DrawScope.executive(progress: Float, props: LocalProps? = null) {
    panel(-21f, 13f, 42f, 35f, 12f, BrandInk, BrandInk)
    drawPath(Path().apply {
        moveTo(-13f, 14f); lineTo(13f, 14f); lineTo(0f, 33f); close()
    }, Cream)
    if (props?.western == true) {
        for (side in -1..1 step 2) drawLine(BrandInk, Offset(0f,19f), Offset(side*3f,29f), 1.6f)
        drawCircle(BrandInk, 5f, Offset(0f,19f))
        spark(0f,19f,4.5f,Butter)
    } else if (props?.bowTie != null) {
        for (side in -1..1 step 2) rotate(side*18f, Offset(0f,21f)) {
            panel(if (side < 0) -10f else 0f,17f,10f,8f,3f,props.bowTie,BrandInk)
        }
        drawCircle(BrandInk,3.8f,Offset(0f,21f))
        drawCircle(Cream,1.8f,Offset(0f,21f))
    } else {
        drawPath(Path().apply {
            moveTo(-4f, 17f); lineTo(4f, 17f); lineTo(2f, 21f); lineTo(4f, 28f)
            lineTo(0f, 34f); lineTo(-4f, 28f); lineTo(-2f, 21f); close()
        }, Coral)
    }
    val bow = sin(progress * PI).toFloat()
    translate(0f, bow * 3f) {
        rotate(-5f + bow * 12f, Offset.Zero) {
            face(progress)
            props?.head(this, bow)
        }
    }
}

// A small seal for completed work. Keep it still inside scrolling lists.
@Composable internal fun PressSeal(modifier: Modifier = Modifier) {
    Canvas(modifier) {
        withTransform({ translate(center.x, center.y); scale(size.minDimension / 80, size.minDimension / 80, Offset.Zero) }) {
            drawCircle(Butter, 33f, Offset.Zero)
            rotate(-10f, Offset.Zero) { face(1f) }
            spark(31f, -25f, 8f, BrandMint)
            spark(-30f, 23f, 6f, Coral)
        }
    }
}

// One happy hop, a blink and a little fizz. Nothing runs after the bubbles pop.
@Composable internal fun GoodbyeSeal(modifier: Modifier = Modifier) {
    val motion = motionEnabled()
    val entry = remember(motion) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(entry) {
        if (motion) entry.animateTo(1f, tween(950, easing = LinearEasing))
    }
    Canvas(modifier) {
        val t = entry.value
        withTransform({ translate(center.x, center.y); scale(size.minDimension / 80, size.minDimension / 80, Offset.Zero) }) {
            drawCircle(BrandInk, 35f, Offset.Zero)
            val jump = sin(PI * (t * 1.6f).coerceAtMost(1f)).toFloat()
            translate(0f, 4f - 7f * jump) {
                rotate(-9f + 21f * jump, Offset.Zero) { face(t, Cream) }
            }
            spark(30f, -24f, 8f + 2f * jump, Butter)
            spark(-28f, 23f, 6f, Coral)
            if (t < 1f) repeat(6) { i ->
                val f = ((t - i * .07f) / .62f).coerceIn(0f, 1f)
                if (f > 0f && f < 1f) {
                    val side = if (i % 2 == 0) -1f else 1f
                    val c = Offset(side * (22f + 18f * f - i), -6f - 38f * f - (i % 3) * 6f)
                    val radius = (3.2f + i % 3) * sin(PI * f).toFloat()
                    drawCircle(BrandInk, radius + 1f, c)
                    drawCircle(when (i % 3) { 0 -> Butter; 1 -> Coral; else -> Cream }, radius, c)
                }
            }
        }
    }
}

private fun DrawScope.finale(cx: Float, pop: Float) {
    repeat(12) { i ->
        rotate(i * 30f + 8f * pop, Offset(cx, 25f)) {
            drawLine(if (i%2 == 0) Coral else Butter, Offset(cx, 15f),
                Offset(cx, (if (i%2 == 0) 6f else 10f) - pop*3f), 2.5f, StrokeCap.Round)
        }
    }
}

private val bat by lazy {
    Path().apply { addSvg("M-14 -4Q-5 -6 -2 0L-2 -4L0 -2L2 -4L2 0Q5 -6 14 -4Q9 -2 10 2Q3 0 0 6Q-3 0 -10 2Q-9 -2 -14 -4Z") }
}

private fun DrawScope.season(motif: LocalMotif, width: Float, x: Float, pop: Float) {
    when (motif) {
        LocalMotif.YULE, LocalMotif.WINTER -> {
            repeat((width/13).toInt()) { i ->
                drawCircle(Cream, if (i%3 == 0) 1.6f else 1f,
                    Offset(6f+i*13, 3f+i*17%43+pop*3))
            }
            if (motif == LocalMotif.YULE) {
                val wire = Path().apply { moveTo(0f,1f) }
                repeat((width/80).toInt()+1) { i ->
                    wire.quadraticTo(i*80+40f,19f,i*80+80f,1f)
                }
                drawPath(wire, BrandInk, style = Stroke(2f))
                repeat((width/16).toInt()) { i ->
                    val u = (i%5 + .5f)/5
                    drawCircle(when (i%3) { 0 -> Coral; 1 -> Butter; else -> BrandMint },
                        2.7f, Offset(8f+i*16f, 4f+36*u*(1-u)))
                }
            }
        }
        LocalMotif.HALLOWEEN -> {
            for (i in 0..1) translate(width-39f+i*17f, 16f+14*i-pop*4f) {
                rotate(-12f+i*25f, Offset.Zero) {
                    drawPath(bat, BrandInk)
                }
            }
        }
        LocalMotif.HEART -> {
            translate(width-32, 24f-pop*3) { heart(0f,0f) }
            translate(width-54, 13f+pop*3) { scale(.48f, Offset.Zero) { heart(0f,0f) } }
        }
        LocalMotif.PLAIN, LocalMotif.FIREWORKS -> {
            if (motif == LocalMotif.PLAIN && x > 169f) finale(x-81f, pop)
            finale(width-34f, pop)
        }
        else -> spark(width-28f, 18f, 6f+pop*3, Butter)
    }
}

internal fun DrawScope.town(motif: LocalMotif, width: Float, x: Float, pop: Float, event: Boolean, showProp: Boolean, tint: Color?): Color {
    val sky = tint ?: when (motif) {
        LocalMotif.HALLOWEEN -> Lilac
        LocalMotif.YULE -> Color(0xFF144A40)
        LocalMotif.WINTER -> Color(0xFF3A5984)
        LocalMotif.HEART -> Color(0xFFFFB5C9)
        else -> if (event) Midnight else Color(0xFF9BDDF5)
    }
    drawRect(sky, size = Size(width, 74f))
    drawCircle(if (event) Butter else Cream, 51f, Offset(x, 65f))
    for (i in 0..(width / 24f).toInt()) {
        val left = i * 24f - 4f
        val top = 33f + i * 17 % 27
        panel(left, top, 26f, 50f, 2f, if (i % 2 == 0) Pine else BrandInk, BrandInk)
        repeat(3) { a -> repeat(3) { b ->
            if ((a+b+i)%3 != 0) drawRect(if (motif == LocalMotif.HALLOWEEN) Butter else BrandMint,
                Offset(left+4+a*7, top+6+b*8), Size(3f,4f))
        } }
    }
    if (event) season(motif, width, x, pop) else {
        for (left in listOf(if (showProp) x-165f else x-133f, width-63f)) {
            panel(left, 41f, 63f, 43f, 2f, Cream, BrandInk)
            panel(left+8, 52f, 47f, 25f, 2f, Pine, BrandInk)
            repeat(6) { i -> panel(left-2+i*11f, 29f, 11f, 20f, 5f,
                if (i%2 == 0) Coral else Butter, BrandInk) }
        }
    }
    return if (event) Cream else BrandInk
}

private fun DrawScope.pin(prop: LocalProps, x: Float, y: Float, angle: Float, pop: Float) {
    val size = 12.5f + pop
    val center = Offset(x, y)
    drawCircle(BrandInk, size + 1.3f, center + Offset(0f, 1f))
    drawCircle(Cream, size, center)
    withTransform({
        translate(x, y)
        rotate(angle + angle * pop * .4f, Offset.Zero)
        scale(size / 25f, size / 25f, Offset.Zero)
        translate(-20f, -20f)
    }) { prop.item(this) }
}

/** A short, edge-to-edge scene for an opened pass. Late facts can update
 * the prop without restarting the entry animation or moving the text. */
@Composable internal fun DetailStrip(event: Boolean, look: LocalLook, modifier: Modifier = Modifier) {
    val motif = look.motif
    val scene = remember(look) { LocalScenery.forLook(look) }
    val props = remember(motif, look.hat, look.occasion) {
        if (motif == LocalMotif.PLAIN) null else LocalProps.forLook(look.copy(extras = emptyList(), light = null))
    }
    val pins = remember(look.extras) { look.extras.map { LocalProps.forLook(LocalLook(it)) } }
    val motion = motionEnabled()
    val entry = remember(event, motion) { Animatable(if (motion) 0f else 1f) }
    LaunchedEffect(entry) { if (motion) entry.animateTo(1f, tween(760, easing = LinearEasing)) }
    Canvas(modifier) {
        val t = entry.value
        val pop = sin(t * PI).toFloat()
        val unit = size.height / 74f
        val width = size.width / unit
        withTransform({ scale(unit, unit, Offset.Zero) }) {
            val showProp = props != null && width >= 200f
            // The date / shop stamp occupies the first 66 dp. On narrow
            // sheets move the mascot over, then omit just the tray if needed.
            val x = if (showProp) maxOf(157f, width*.63f) else width*.63f
            val ink = scenery(scene, look.occasion, width, x, pop, event, showProp, look.light)
            spark(x-46f, if (showProp) 12f else 19f, 5f+pop*2f, ink)
            spark(x+44f, 24f, 7f-3f*pop, ink)
            spark(x+53f, 10f, 3f, ink)
            withTransform({ translate(x,41f+6f*(1f-t)); scale(1.17f,1.17f,Offset.Zero) }) { executive(t, props) }
            if (props != null && showProp) {
                val y = 57f + 5f*(1f-t) - pop*4f
                val hand = Offset(x-60f,y+7f)
                drawLine(BrandInk, Offset(x-17f,71f), hand, 13f, StrokeCap.Round)
                drawLine(Cream, Offset(x-33f,67f), hand, 3f, StrokeCap.Round)
                panel(hand.x-9,y+1,18f,11f,5.5f,BrandMint,BrandInk)
                val half = if (motif.food) 23f else 15f
                panel(hand.x-half,y,half*2,5f,2.5f,Cream,BrandInk)
                translate(hand.x-20,y-36) { props.item(this) }
                if (pins.isNotEmpty()) {
                    // Keep a clear lane for the stamp (ends at 66), the hat and the tray.
                    // Prefer the food pairing above the plate. Tall items need more room.
                    val trayX = x - if (motif.food) 77f else 83f
                    val trayFits = trayX >= 83f
                    val shoulderX = x + 56f
                    val shoulderFits = shoulderX + 17f <= width
                    val trayFirst = trayFits && (motif.food || !shoulderFits ||
                        scene == LocalScenery.ORBIT || scene == LocalScenery.REEF || scene == LocalScenery.STANDS)
                    val next = if (pins.size > 1 && trayFits && shoulderFits) pins[1] else null
                    val aboveTray = if (trayFirst) pins.first() else next
                    val shoulder = if (trayFirst) next else pins.first()
                    if (trayFits && aboveTray != null) pin(aboveTray, trayX, 17f - pop, -12f, pop)
                    if (shoulderFits && shoulder != null) pin(shoulder, shoulderX, 48f - pop*6, 11f, pop)
                }
            }
        }
    }
}
