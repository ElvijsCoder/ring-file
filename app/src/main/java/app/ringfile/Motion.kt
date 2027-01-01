package app.ringfile

import android.content.Context
import android.provider.Settings
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** True when animations are switched off in the phone's settings. */
fun motionOff(c: Context) = Settings.Global.getFloat(c.contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

/** Fades in and floats up a little, each [order] a beat after the one before. */
@Composable
fun Modifier.rise(order: Int = 0): Modifier {
    val shown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { shown.animateTo(1f, tween(420, delayMillis = order * 55, easing = FastOutSlowInEasing)) }
    return graphicsLayer {
        alpha = shown.value
        translationY = (1f - shown.value) * 18.dp.toPx()
    }
}

/**
 * The opening: starts looking like the icon the phone has just shown, then the three rings turn
 * against each other and settle, and the name comes up. A tap skips it.
 */
@Composable
fun Opening(onDone: () -> Unit) {
    val turn = remember { Animatable(0f) }
    val leave = remember { Animatable(1f) }
    LaunchedEffect(Unit) {
        turn.animateTo(1f, tween(1300, easing = FastOutSlowInEasing))
        delay(250)
        leave.animateTo(0f, tween(250))
        onDone()
    }
    Box(
        Modifier.fillMaxSize().background(Paper).clickable(onClick = onDone).semantics { contentDescription = "Ring File" },
        contentAlignment = Alignment.Center,
    ) {
        Canvas(Modifier.fillMaxSize().graphicsLayer { alpha = leave.value }) {
            listOf(12f, 22f, 31f).forEachIndexed { i, radius ->
                val spin = 360f * turn.value * if (i == 1) -1f else 1f
                listOf(Clay, Sage, Ochre).forEachIndexed { third, color ->
                    ring((radius * 2.6f).dp.toPx(), (radius).toInt(), -90f + third * 120f + 14f + spin, 92f, color, 13.dp.toPx())
                }
            }
        }
        Stamp(
            "RING FILE", Rust,
            Modifier.padding(top = 260.dp).graphicsLayer { alpha = ((turn.value - 0.5f) * 2.5f).coerceIn(0f, 1f) * leave.value },
        )
    }
}
