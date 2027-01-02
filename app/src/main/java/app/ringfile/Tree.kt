package app.ringfile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/** What the tree has already shown while the app is running, so a new tick fills from where it was. */
private object Shown {
    val parts = mutableMapOf<String, Float>()
    val grown = mutableSetOf<LocalDate>()
}

/** True the first time the tree is shown since the app was started. */
fun firstGrowth(today: LocalDate) = Shown.grown.add(today)

/**
 * The tree, from the middle out: eight weeks as solid wood, the thirteen days before this one as lines,
 * and today as the bold outer ring. Each ring has three thirds: Body, Spirit, Mind.
 */
@Composable
fun Tree(store: Store, today: LocalDate, grow: Boolean, glow: Boolean, side: Dp = 264.dp) {
    val grown = remember { Animatable(if (grow) 0f else 1f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(1800, easing = FastOutSlowInEasing)) }
    val warmth by animateFloatAsState(if (glow) 1f else 0f, tween(1200), label = "glow")
    // a slow breath for the whole tree, and a ripple that travels out through the inner rings
    val motion = rememberInfiniteTransition(label = "breath")
    val breath by motion.animateFloat(
        1f, 1.035f, infiniteRepeatable(tween(5000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "scale",
    )
    val ripple = motion.animateFloat(
        0f, (2 * PI).toFloat(), infiniteRepeatable(tween(10000, easing = LinearEasing), RepeatMode.Restart), label = "ripple",
    )
    val first = store.first
    val areas = listOf(store.area("Body") to Clay, store.area("Spirit") to Violet, store.area("Mind") to Ochre)

    // today's three arcs fill slowly, starting from what you last saw
    val filled = areas.mapIndexed { n, (ids, _) ->
        val due = ids.filter { it in store.habits(today) }
        val done = store.done(today)
        val target = if (due.isEmpty()) 0f else due.count { it in done }.toFloat() / due.size
        val key = "$today:$n"
        val part = remember(key) { Animatable(Shown.parts[key] ?: 0f) }
        val flow = remember(key) { Animatable(0f) } // 1 while water is running, 0 once it is still
        LaunchedEffect(key, target) {
            // wait for the page (or the growing tree) to arrive, so the filling is seen
            delay(if (grow && key !in Shown.parts) 1700L else 450L)
            if (target != part.value) {
                flow.animateTo(1f, tween(400))
                part.animateTo(target, tween(2600, easing = FastOutSlowInEasing))
                Shown.parts[key] = target
            }
            flow.animateTo(0f, tween(2000)) // the surface settles
        }
        part to flow
    }

    Canvas(
        Modifier.size(side).graphicsLayer {
            scaleX = breath
            scaleY = breath
        }.semantics {
            contentDescription = "Growth rings for Body, Spirit and Mind. Older weeks inside, today outside."
        }
    ) {
        val r = size.minDimension / 2 / 1.04f
        fun swell(at: Float) = r * at * (1f + 0.018f * sin(ripple.value - at * 9f))
        if (warmth > 0f) drawCircle(
            Brush.radialGradient(listOf(Ochre.copy(alpha = 0.22f * warmth), Color.Transparent), center, r),
            r, center,
        )
        val p = grown.value
        // each ring fades in as the growth reaches it, instead of popping
        fun seen(at: Float) = ((p - at) / 0.1f + 1f).coerceIn(0f, 1f)
        drawCircle(Soft.copy(alpha = 0.7f), r * 0.045f, center)
        // weeks
        for (k in 0..7) {
            val at = 0.12f + k * 0.052f
            val a = seen(at)
            if (a == 0f) continue
            val end = today.minusDays(14L + 7L * (7 - k))
            val dates = (0L..6L).map { end.minusDays(it) }.filter { it >= first }
            if (dates.isEmpty()) ring(swell(at), k, 0f, 360f, Hair.copy(alpha = 0.55f * a), 1.dp.toPx())
            else areas.forEachIndexed { n, (ids, color) ->
                val days = dates.count { d -> store.done(d).any { it in ids } }
                ring(swell(at), k, -90f + n * 120f + 3f, 114f, color.copy(alpha = (0.12f + 0.78f * days / 7f) * a), r * 0.043f)
            }
        }
        // days
        for (i in 0..12) {
            val at = 0.545f + i * 0.025f
            val a = seen(at)
            if (a == 0f) continue
            val d = today.minusDays(13L - i)
            ring(swell(at), 20 + i, 0f, 360f, Hair.copy(alpha = (if (d < first) 0.4f else 0.8f) * a), 0.8.dp.toPx())
            if (d >= first) {
                val done = store.done(d)
                areas.forEachIndexed { n, (ids, color) ->
                    if (done.any { it in ids }) ring(swell(at), 20 + i, -90f + n * 120f + 3f, 114f, color.copy(alpha = a), 2.4.dp.toPx())
                }
            }
        }
        // today
        val a = seen(0.92f)
        if (a > 0f) areas.forEachIndexed { n, (_, color) ->
            val from = -90f + n * 120f + 5f
            val part = filled[n].first.value
            ring(r * 0.92f, 40, from, 110f, color.copy(alpha = 0.2f * a), r * 0.085f)
            if (part > 0f) water(r * 0.92f, 40, from, 110f * part, color.copy(alpha = a), r * 0.085f, filled[n].second.value, ripple.value)
        }
    }
}

/**
 * The same arc as [ring], filled like water: while [flow] is above 0 waves run along both banks
 * and the front is a rounded drop. At 0 it is exactly the wooden ring.
 */
private fun DrawScope.water(r: Float, seed: Int, from: Float, sweep: Float, color: Color, width: Float, flow: Float, phase: Float) {
    if (flow <= 0f) return ring(r, seed, from, sweep, color, width)
    val steps = ceil(sweep / 1.5f).toInt().coerceAtLeast(1)
    val outer = Path()
    val inner = mutableListOf<Offset>()
    var tip = center
    for (i in 0..steps) {
        val a = ((from + sweep * i / steps) * PI / 180).toFloat()
        val mid = r * (1f + 0.013f * sin(3 * a + seed * 0.7f) + 0.008f * sin(5 * a + seed * 1.9f))
        // whole multiples of phase, so the waves never jump when it starts over
        val top = mid + width * (0.5f + 0.3f * flow * sin(a * 17f - phase * 9f))
        val bottom = mid - width * (0.5f + 0.18f * flow * sin(a * 23f - phase * 13f))
        if (i == 0) outer.moveTo(center.x + top * cos(a), center.y + top * sin(a))
        else outer.lineTo(center.x + top * cos(a), center.y + top * sin(a))
        inner += Offset(center.x + bottom * cos(a), center.y + bottom * sin(a))
        tip = Offset(center.x + mid * cos(a), center.y + mid * sin(a))
    }
    inner.asReversed().forEach { outer.lineTo(it.x, it.y) }
    outer.close()
    drawPath(outer, color)
    // one shape for the drop would show a seam while fading, so it is only drawn with the water
    drawCircle(color, width * 0.62f * flow, tip)
}

/** An arc that wobbles a little, like real wood. */
fun DrawScope.ring(r: Float, seed: Int, from: Float, sweep: Float, color: Color, width: Float) {
    val steps = ceil(sweep / 2f).toInt().coerceAtLeast(1)
    val path = Path()
    for (i in 0..steps) {
        val a = ((from + sweep * i / steps) * PI / 180).toFloat()
        val wobble = 1f + 0.013f * sin(3 * a + seed * 0.7f) + 0.008f * sin(5 * a + seed * 1.9f)
        val x = center.x + r * wobble * cos(a)
        val y = center.y + r * wobble * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Butt))
}
