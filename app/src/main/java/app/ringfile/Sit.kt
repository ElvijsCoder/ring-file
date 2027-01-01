package app.ringfile

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** active is false while the app is in the background: the sit and its sound pause. */
@Composable
fun SitScreen(
    active: Boolean, startSound: String, onSound: (String) -> Unit,
    onFelt: (String, Int, String, String) -> Unit, onBack: () -> Unit, onDone: () -> Unit,
) {
    var before by rememberSaveable { mutableStateOf("") }
    var after by rememberSaveable { mutableStateOf("") }
    var sound by rememberSaveable { mutableStateOf(startSound) }
    var minutes by rememberSaveable { mutableStateOf(10) }
    var left by rememberSaveable { mutableStateOf(600) }
    var running by rememberSaveable { mutableStateOf(false) }
    var finished by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(running, active) {
        if (running && active) {
            while (left > 0) {
                delay(1000)
                left--
            }
            onDone()
            Sound("Bell").start()
            finished = true
            running = false
        }
    }
    DisposableEffect(running, active, sound) {
        val playing = if (running && active && sound != "Silence") Sound(sound).also { it.start() } else null
        onDispose { playing?.stop() }
    }
    val view = LocalView.current
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    Column(
        Modifier.fillMaxSize().background(Paper).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
    ) {
        Stamp("‹ BACK", Green, Modifier.clickable(onClick = onBack).padding(vertical = 12.dp))
        Label("Sit", 44)
        Label("Sound", 20)
        Chips(Sounds, sound) { sound = it; onSound(it) }
        if (sound == "Binaural") Label("Needs headphones.", 16, Soft, italic = true)
        Spacer(Modifier.height(8.dp))
        Label("Minutes", 20)
        Chips(listOf("2", "5", "10"), minutes.toString()) {
            if (!running) {
                minutes = it.toInt()
                left = minutes * 60
                finished = false
                after = ""
            }
        }
        if (!running && !finished && left == minutes * 60) {
            Spacer(Modifier.height(8.dp))
            Label("How are you now?", 20)
            Chips(Feelings, before) { before = it }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Breath(running && active)
            Label("%d:%02d".format(left / 60, left % 60), 40, bold = true)
            Label(
                when {
                    finished -> "Done. Today is on the tree."
                    running -> "Breathe in, and longer out."
                    else -> "Press start, then close your eyes."
                },
                18, Soft,
            )
            if (finished) {
                Label("And now?", 20)
                // one tap, recorded once
                Chips(Feelings, after) {
                    if (after.isEmpty()) {
                        after = it
                        onFelt(sound, minutes, before, it)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(Green)
                    .clickable {
                        if (finished) onBack() else {
                            running = !running
                        }
                    },
                contentAlignment = Alignment.Center,
            ) { Label(if (finished) "Done" else if (running) "Pause" else "Start", 24, Paper, bold = true) }
            Spacer(Modifier.height(24.dp))
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun Chips(names: List<String>, picked: String, pick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEach { name ->
            val on = name == picked
            val shape = RoundedCornerShape(22.dp)
            Box(
                Modifier.clip(shape).background(if (on) Green else Paper).border(1.dp, Green, shape)
                    .clickable { pick(name) }.padding(horizontal = 16.dp, vertical = 10.dp),
            ) { Label(name, 19, if (on) Paper else Green) }
        }
    }
}

/** Rings that grow for four seconds and shrink for six. */
@Composable
fun Breath(on: Boolean) {
    val moving by rememberInfiniteTransition(label = "breath").animateFloat(
        initialValue = 0.6f,
        targetValue = 0.6f,
        animationSpec = infiniteRepeatable(
            keyframes {
                durationMillis = 10000
                0.6f at 0 using FastOutSlowInEasing
                1f at 4000 using FastOutSlowInEasing
                0.6f at 10000
            },
            RepeatMode.Restart,
        ),
        label = "size",
    )
    Canvas(Modifier.size(200.dp).padding(8.dp)) {
        val scale = if (on) moving else 0.7f
        for (i in 1..6) {
            drawCircle(Sage.copy(alpha = 1f - i * 0.12f), size.minDimension / 2 * scale * i / 6, style = Stroke(2.dp.toPx()))
        }
    }
}
