package app.ringfile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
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
import java.time.LocalDate
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.sin

/**
 * The tree, from the middle out: eight weeks as solid wood, the thirteen days before this one as lines,
 * and today as the bold outer ring. Each ring has three thirds: Body, Spirit, Mind.
 */
@Composable
fun Tree(store: Store, today: LocalDate, grow: Boolean, glow: Boolean, side: Dp = 264.dp) {
    val grown = remember { Animatable(if (grow) 0f else 1f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(1800, easing = FastOutSlowInEasing)) }
    val warmth by animateFloatAsState(if (glow) 1f else 0f, tween(1200), label = "glow")
    val breath by rememberInfiniteTransition(label = "breath").animateFloat(
        1f, 1.015f, infiniteRepeatable(tween(5000, easing = FastOutSlowInEasing), RepeatMode.Reverse), label = "scale",
    )
    val first = store.first
    val areas = listOf(store.area("Body") to Clay, store.area("Spirit") to Sage, store.area("Mind") to Ochre)

    Canvas(
        Modifier.size(side).graphicsLayer {
            scaleX = breath
            scaleY = breath
        }.semantics {
            contentDescription = "Growth rings for Body, Spirit and Mind. Older weeks inside, today outside."
        }
    ) {
        val r = size.minDimension / 2 / 1.02f
        if (warmth > 0f) drawCircle(
            Brush.radialGradient(listOf(Ochre.copy(alpha = 0.22f * warmth), Color.Transparent), center, r),
            r, center,
        )
        val p = grown.value
        drawCircle(Soft.copy(alpha = 0.7f), r * 0.045f, center)
        // weeks
        for (k in 0..7) {
            val at = 0.12f + k * 0.052f
            if (at > p) continue
            val end = today.minusDays(14L + 7L * (7 - k))
            val dates = (0L..6L).map { end.minusDays(it) }.filter { it >= first }
            if (dates.isEmpty()) ring(r * at, k, 0f, 360f, Hair.copy(alpha = 0.55f), 1.dp.toPx())
            else areas.forEachIndexed { n, (ids, color) ->
                val days = dates.count { d -> store.done(d).any { it in ids } }
                ring(r * at, k, -90f + n * 120f + 3f, 114f, color.copy(alpha = 0.12f + 0.78f * days / 7f), r * 0.043f)
            }
        }
        // days
        for (i in 0..12) {
            val at = 0.545f + i * 0.025f
            if (at > p) continue
            val d = today.minusDays(13L - i)
            ring(r * at, 20 + i, 0f, 360f, Hair.copy(alpha = if (d < first) 0.4f else 0.8f), 0.8.dp.toPx())
            if (d >= first) {
                val done = store.done(d)
                areas.forEachIndexed { n, (ids, color) ->
                    if (done.any { it in ids }) ring(r * at, 20 + i, -90f + n * 120f + 3f, 114f, color, 2.4.dp.toPx())
                }
            }
        }
        // today
        if (p > 0.9f) {
            val done = store.done(today)
            areas.forEachIndexed { n, (ids, color) ->
                val due = ids.filter { it in store.habits(today) }
                val part = if (due.isEmpty()) 0f else due.count { it in done }.toFloat() / due.size
                val from = -90f + n * 120f + 5f
                ring(r * 0.92f, 40, from, 110f, color.copy(alpha = 0.2f), r * 0.085f)
                if (part > 0f) ring(r * 0.92f, 40, from, 110f * part, color, r * 0.085f)
            }
        }
    }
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
