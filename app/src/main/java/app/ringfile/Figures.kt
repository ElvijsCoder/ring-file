package app.ringfile

import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

private class Pose(d: String, val head: Pair<Float, Float>, val bag: Pair<Float, Float>? = null) {
    val path: Path = PathParser().parsePathString(d).toPath()
}

private val Figures: Map<String, Pair<Pose, Pose?>> = mapOf(
    "pushup" to Pair<Pose, Pose?>(Pose("M50 206L140 175L232 145L237 177L240 208", 260f to 134f), Pose("M50 206L140 197L232 188L204 172L240 208", 261f to 182f)),
    "row" to Pair<Pose, Pose?>(Pose("M150 212L165 172L130 140L205 122L207 158L208 188", 232f to 110f, 208f to 188f), Pose("M150 212L165 172L130 140L205 122L168 112L192 142", 232f to 110f, 192f to 142f)),
    "split" to Pair<Pose, Pose?>(Pose("M200 212L182 174L150 140L155 90M150 140L126 178L100 208", 159f to 68f), Pose("M200 212L202 172L150 176L153 126M150 176L134 208L95 208", 157f to 104f)),
    "pike" to Pair<Pose, Pose?>(Pose("M90 210L165 96L208 140L226 174L240 210", 226f to 156f), Pose("M90 210L168 104L214 166L190 180L240 210", 240f to 184f)),
    "slbridge" to Pair<Pose, Pose?>(Pose("M92 208L152 208L196 162L216 212M152 208L200 180L248 158", 66f to 200f), Pose("M92 208L156 172L204 154L216 212M156 172L210 146L262 126", 66f to 200f)),
    "plank" to Pair<Pose, Pose?>(Pose("M70 210L150 185L222 170L224 208L258 208", 248f to 160f), null),
    "wallpush" to Pair<Pose, Pose?>(Pose("M80 200L129 138L176 82L218 90L262 92", 190f to 58f), Pose("M80 200L147 147L206 104L214 140L262 92", 225f to 85f)),
)

fun hasFigure(id: String) = id in Figures

private fun DrawScope.pose(p: Pose, alpha: Float) {
    val line = Stroke(5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
    val ink = Ink.copy(alpha = alpha)
    drawPath(p.path, ink, style = line)
    drawCircle(ink, 13f, Offset(p.head.first, p.head.second), style = line)
    p.bag?.let { drawRoundRect(ink, Offset(it.first - 14f, it.second), Size(28f, 22f), CornerRadius(6f), style = line) }
}

/** A stick figure that fades between the start and the end of the move. */
@Composable
fun Figure(id: String, name: String) {
    val (a, b) = Figures[id] ?: return
    val mix by rememberInfiniteTransition(label = "move").animateFloat(
        0f, 0f,
        infiniteRepeatable(keyframes {
            durationMillis = 5000
            0f at 1500
            1f at 2500
            1f at 4000
            0f at 5000
        }, RepeatMode.Restart),
        label = "mix",
    )
    // the wall drawing has its own frame
    val wall = id == "wallpush"
    val top = if (wall) 0f else 44f
    val height = if (wall) 226f else 176f
    Canvas(Modifier.fillMaxWidth().aspectRatio(334f / height).semantics { contentDescription = name }) {
        val s = size.width / 334f
        scale(s, pivot = Offset.Zero) {
            translate(top = -top) {
                val floor = if (wall) 208f else 214f
                drawLine(Soft, Offset(30f, floor), Offset(if (wall) 268f else 304f, floor), 2f)
                if (wall) drawLine(Soft, Offset(268f, 20f), Offset(268f, 208f), 2f)
                if (b == null) pose(a, 1f)
                else {
                    pose(a, 1f - 0.9f * mix)
                    pose(b, 0.1f + 0.9f * mix)
                }
            }
        }
    }
}
