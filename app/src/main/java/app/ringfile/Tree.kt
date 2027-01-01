package app.ringfile

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.temporal.ChronoUnit
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.sin

private val Areas = listOf(setOf("water", "ex") to Clay, setOf("med") to Sage, setOf("learn") to Ochre)
private const val PAST = 11

/** A slightly uneven arc, like a growth ring. Angles in degrees, 0 at the top. */
private fun DrawScope.ring(r: Float, seed: Int, from: Float, sweep: Float, color: Color, width: Float) {
    val path = Path()
    val steps = (sweep / 1.5f).toInt().coerceAtLeast(1)
    for (i in 0..steps) {
        val a = (from + sweep * i / steps - 90f) * (PI / 180).toFloat()
        val w = 1f + 0.016f * sin(3 * a + seed * 0.7f) + 0.011f * sin(5 * a + seed * 1.9f) + 0.002f * sin(11 * a + seed)
        val x = center.x + r * w * cos(a)
        val y = center.y + r * w * sin(a)
        if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
    }
    drawPath(path, color, style = Stroke(width, cap = StrokeCap.Round))
}

/** The bold outer ring is this week. Earlier weeks sit inside it, oldest nearest the middle. */
@Composable
fun Tree(first: LocalDate, day: LocalDate, done: (LocalDate) -> Set<String>) {
    val week = (ChronoUnit.DAYS.between(first, day) / 7).toInt().coerceAtLeast(0)
    val weeks = (maxOf(0, week - PAST)..week).toList()
    val fills = weeks.map { w ->
        key(w) {
            Areas.map { (ids, _) ->
                val days = areaDays(first.plusWeeks(w.toLong()), ids, done)
                val f by animateFloatAsState(days / 7f, tween(900), label = "ring")
                f
            }
        }
    }
    Canvas(Modifier.size(280.dp)) {
        val radius = size.minDimension / 2
        val past = fills.dropLast(1)
        for (slot in 0 until PAST) {
            val r = radius * (0.13f + slot * 0.058f)
            val fill = past.getOrNull(slot)
            if (fill == null) {
                ring(r, slot, 0f, 360f, Hair.copy(alpha = 0.45f), radius * 0.006f)
            } else {
                Areas.forEachIndexed { a, (_, color) ->
                    ring(r, slot, a * 120f + 2f, 116f, color.copy(alpha = 0.15f + 0.85f * fill[a]), radius * (0.012f + 0.03f * fill[a]))
                }
            }
        }
        Areas.forEachIndexed { a, (_, color) ->
            val r = radius * 0.89f
            val width = radius * 0.11f
            ring(r, 12, a * 120f + 6f, 108f, color.copy(alpha = 0.16f), width)
            val fill = fills.last()[a]
            if (fill > 0f) ring(r, 12, a * 120f + 6f, 108f * fill, color, width)
        }
        drawCircle(Ink, radius * 0.028f)
    }
}
