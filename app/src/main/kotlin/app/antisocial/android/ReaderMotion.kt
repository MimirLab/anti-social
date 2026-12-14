/* anti social, GPL-3.0-or-later. */
package app.antisocial.android

import android.animation.ValueAnimator
import androidx.compose.animation.core.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.progressSemantics
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshDefaults
import androidx.compose.material3.pulltorefresh.PullToRefreshState
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.*
import androidx.compose.ui.graphics.drawscope.*
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlin.math.PI
import kotlin.math.sin

// Read the clock only in draw/layer lambdas. No frame should recompose a list,
// start a request or postpone the first usable result.
@Composable private fun motionEnabled(): Boolean {
    val scale = rememberCoroutineScope().coroutineContext[MotionDurationScale]
    return (scale?.scaleFactor ?: 1f) > 0f && ValueAnimator.areAnimatorsEnabled()
}

@Composable private fun cycle(duration: Int, still: Float): State<Float> {
    if (!motionEnabled()) return rememberUpdatedState(still)
    return rememberInfiniteTransition(label = "Reader activity").animateFloat(
        initialValue = 0f, targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(duration, easing = LinearEasing)),
        label = "Work in progress"
    )
}

// Delay decoration only. A cache hit shouldn't briefly paint a loading scene.
// Controls and accessibility state are outside this layer.
@Composable internal fun Modifier.readerReveal(delayMs: Int = 0): Modifier {
    if (!motionEnabled()) return this
    val reveal = remember { Animatable(0f) }
    LaunchedEffect(reveal) { reveal.animateTo(1f, tween(155, delayMillis = delayMs, easing = LinearOutSlowInEasing)) }
    return graphicsLayer { alpha = reveal.value }
}

private fun wave(turns: Float) = sin(turns * (2 * PI).toFloat())

/** Three bouncing rollers for secondary work. Color and opacity stay steady. */
@Composable internal fun ReaderDots(
    modifier: Modifier = Modifier.size(20.dp),
    color: Color = MaterialTheme.colorScheme.primary
) {
    val clock = cycle(1250, .27f)
    Canvas(modifier.progressSemantics()) {
        val phase = clock.value
        val width = size.minDimension
        repeat(3) { i ->
            val arc = wave(phase - i * .14f).coerceAtLeast(0f)
            drawCircle(color, width * .105f,
                Offset(center.x + (i - 1) * width * .35f, center.y + width * (.095f - .26f * arc * arc)))
        }
    }
}

@Composable internal fun ReaderWorking(label: String, modifier: Modifier = Modifier) {
    Row(modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        ReaderDots()
        Text(label, color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
    }
}

// Real transfers keep both a measurable range for TalkBack and a visible number.
@Composable internal fun ReaderTransfer(fraction: Float?, modifier: Modifier = Modifier) {
    val progress = fraction?.coerceIn(0f, 1f)
    Row(modifier.then(if (progress == null) Modifier.progressSemantics() else Modifier.progressSemantics(progress))
        .background(MaterialTheme.colorScheme.secondaryContainer, CircleShape)
        .padding(horizontal = 12.dp, vertical = 4.dp), verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        if (progress != null) Text("${(progress * 100).toInt()}%", style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSecondaryContainer)
        Rollers()
    }
}

@Composable private fun Rollers() {
    val clock = cycle(1550, .25f)
    val tint = MaterialTheme.colorScheme.onSecondaryContainer
    val inset = MaterialTheme.colorScheme.secondaryContainer
    Canvas(Modifier.size(26.dp, 12.dp)) {
        val radius = size.height * .39f
        repeat(2) { i ->
            val c = Offset(size.width * (.25f + i * .5f), center.y)
            drawCircle(tint, radius, c)
            rotate(clock.value * 360f * (if (i == 0) 1 else -1), c) {
                drawCircle(inset, radius * .25f, c + Offset(radius * .49f, 0f))
            }
        }
    }
}

@Composable internal fun ReaderWait(
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    onStop: (() -> Unit)? = null
) {
    Column(modifier.fillMaxWidth().padding(vertical = 14.dp), horizontalAlignment = Alignment.CenterHorizontally) {
        Column(Modifier.progressSemantics().readerReveal(175), horizontalAlignment = Alignment.CenterHorizontally) {
            SlopPress()
            Spacer(Modifier.height(12.dp))
            Text(title, style = MaterialTheme.typography.titleLarge, textAlign = TextAlign.Center)
            Spacer(Modifier.height(5.dp))
            Text(detail, style = MaterialTheme.typography.bodyMedium, textAlign = TextAlign.Center,
                modifier = Modifier.widthIn(max = 312.dp), color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        if (onStop != null) {
            Spacer(Modifier.height(8.dp))
            OutlinedButton(onClick = onStop) { Text("Stop") }
        }
    }
}

private val Coral = Color(0xFFFF897B)
private val Cream = Color(0xFFFFFDF6)
private val MintShade = Color(0xFF4BB287)

private fun DrawScope.panel(x: Float, y: Float, w: Float, h: Float, r: Float, fill: Color, ink: Color) {
    drawRoundRect(fill, Offset(x, y), Size(w, h), CornerRadius(r))
    drawRoundRect(ink, Offset(x, y), Size(w, h), CornerRadius(r), style = Stroke(2.2f))
}

// The same little machine peeks out of the pull gesture. Eyes track the paper
// and a quick blink covers the change of direction.
private fun DrawScope.face(t: Float, antenna: Color = BrandInk) {
    drawLine(antenna, Offset(0f, -13f), Offset(0f, -21f), 2.8f)
    drawCircle(antenna, 4.6f, Offset(0f, -22f))
    drawCircle(Coral, 2.55f, Offset(0f, -22f))
    panel(-24f, -15f, 48f, 31f, 11f, BrandMint, BrandInk)
    drawRoundRect(BrandInk, Offset(-18f, -9f), Size(36f, 19f), CornerRadius(7f))
    val gaze = -3.4f * wave(t)
    val blink = 1f + 3.4f * (kotlin.math.abs(t - .44f) * 22f).coerceAtMost(1f)
    for (side in -1..1 step 2) {
        val x = side * 7.2f + gaze
        drawLine(BrandMint, Offset(x, .5f - blink), Offset(x, .5f + blink), 3.8f, StrokeCap.Round)
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable internal fun ReaderPull(state: PullToRefreshState, refreshing: Boolean, modifier: Modifier) {
    val raised by remember(state) { derivedStateOf { state.distanceFraction > 0f } }
    if (!raised && !refreshing) return
    val ready by remember(state) { derivedStateOf { state.distanceFraction >= 1f } }
    PullToRefreshDefaults.IndicatorBox(
        state = state, isRefreshing = refreshing, containerColor = BrandInk, shape = CircleShape,
        modifier = modifier.width(184.dp).height(48.dp).testTag("Feed refresh indicator")
    ) {
        Row(Modifier.fillMaxSize().padding(horizontal = 12.dp), verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.Center) {
            val clock = if (refreshing) cycle(1700, .25f) else null
            Canvas(Modifier.size(36.dp)
                .then(if (refreshing) Modifier.progressSemantics().semantics { contentDescription = "Refreshing feed" } else Modifier)) {
                val turn = clock?.value ?: (state.distanceFraction.coerceIn(0f, 1f) * .33f)
                translate(center.x, center.y + 2.dp.toPx()) {
                    rotate(if (refreshing) wave(turn) * 6f else -15f + turn * 45f, Offset.Zero) {
                        scale(size.width / 55f, pivot = Offset.Zero) { face(turn, BrandMint) }
                    }
                }
            }
            Spacer(Modifier.width(7.dp))
            Text(when { refreshing -> "Checking for slop…"; ready -> "Let go already!"; else -> "Pull for more" },
                color = Cream, fontWeight = FontWeight.SemiBold, fontSize = 12.sp,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** Likes in, plain posts out. All shapes are local and the loop has no cut. */
@Composable private fun SlopPress() {
    val clock = cycle(2850, 0f)
    val ink = MaterialTheme.colorScheme.onSurface
    val accent = MaterialTheme.colorScheme.primary
    Box(Modifier.widthIn(max = 246.dp).fillMaxWidth().aspectRatio(2.2f).testTag("Slop press").drawWithCache {
        // Older Android renderers cache paths at their unscaled size. Start with
        // a large outline so a sparkle never becomes an enlarged 2 x 2 texture.
        val sparkle = Path().apply {
            moveTo(0f, -48f)
            quadraticTo(0f, 0f, 48f, 0f)
            quadraticTo(0f, 0f, 0f, 48f)
            quadraticTo(0f, 0f, -48f, 0f)
            quadraticTo(0f, 0f, 0f, -48f)
        }
        val heart = Path().apply {
            moveTo(0f, 36f)
            cubicTo(-80f, -20f, -24f, -56f, 0f, -24f)
            cubicTo(24f, -56f, 80f, -20f, 0f, 36f)
        }
        onDrawBehind {
            // Put both the incoming like and outgoing post in the first frame.
            val t = (clock.value + .51f) % 1f
            scale(size.width / 242f, pivot = Offset.Zero) {
                // A moving belt with three rollers on either side of the press.
                panel(12f, 78f, 218f, 17f, 9f, MintShade, ink)
                for (i in 0..9) {
                    val c = Offset(26.5f + i * 21f, 86.5f)
                    drawCircle(BrandInk, 5.1f, c)
                    rotate(t * 720f, c) { drawCircle(BrandMint, 1.55f, c + Offset(2f, 0f)) }
                }
                val x = 17f + t * t * 101f
                val appear = (t * 8f).coerceAtMost(1f)
                if (appear > 0f) translate(x, 60f - 5f * wave(appear * .5f)) {
                    scale(appear, pivot = Offset.Zero) {
                        rotate(-10f * (1f - t), Offset.Zero) {
                            panel(-19f, -15f, 38f, 29f, 9f, Coral, ink)
                            scale(.25f, pivot = Offset.Zero) { drawPath(heart, BrandInk) }
                        }
                    }
                }
                val out = 225f - 102f * (1f - t) * (1f - t)
                val shrink = ((1f - t) * 7f).coerceAtMost(1f)
                if (shrink > 0f) translate(out, 55f - 6f * wave(shrink * .5f)) {
                    scale(shrink, pivot = Offset.Zero) {
                        rotate(9f * (1f - shrink), Offset.Zero) {
                            panel(-16f, -20f, 32f, 41f, 5f, Cream, ink)
                            drawCircle(MintShade, 4f, Offset(-7.5f, -10f))
                            drawLine(BrandInk, Offset(0f, -10f), Offset(10f, -10f), 2.4f, StrokeCap.Round)
                            repeat(3) { i -> drawLine(BrandInk, Offset(-10f, i * 6f),
                                Offset(if (i == 2) 3f else 10f, i * 6f), 2f, StrokeCap.Round) }
                        }
                    }
                }
                // The body occludes the join between the two editions.
                val lift = 2.4f * wave(2f * t)
                panel(79f, 53f, 84f, 48f, 10f, MintShade, ink)
                panel(79f, 21f + lift, 84f, 61f, 14f, BrandMint, ink)
                drawRoundRect(BrandInk, Offset(88f, 31f + lift), Size(66f, 41f), CornerRadius(10f))
                translate(121f, 52f + lift) { face(t) }
                repeat(3) { i -> drawLine(BrandInk, Offset(92f + i * 6f, 90f), Offset(92f + i * 6f, 94f), 2.4f, StrokeCap.Round) }
                drawCircle(BrandInk, 3f, Offset(150f, 92f))
                for (side in -1..1 step 2) {
                    translate(121f + side * 60f, 19f + side * 3f) {
                        scale((9f + side * 2.5f * wave(t)) / 48f, pivot = Offset.Zero) { drawPath(sparkle, accent) }
                    }
                    drawCircle(ink, 2f, Offset(121f + side * 77f, 28f + side * 5f))
                }
            }
        }
    })
}
