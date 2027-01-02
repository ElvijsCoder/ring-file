package app.ringfile

import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import androidx.compose.runtime.rememberUpdatedState
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

private const val WithWords = "Words"

/** active is false while the app is in the background: the sit and its sound pause. */
@Composable
fun SitScreen(
    active: Boolean, startSound: String, onSound: (String) -> Unit,
    startGuide: String, onGuide: (String) -> Unit,
    startTheme: String, onTheme: (String) -> Unit,
    onFelt: (String, Int, String, String) -> Unit, onBack: () -> Unit, onDone: () -> Unit,
) {
    var guide by rememberSaveable { mutableStateOf(startGuide) }
    var theme by rememberSaveable { mutableStateOf(startTheme) }
    var before by rememberSaveable { mutableStateOf("") }
    var after by rememberSaveable { mutableStateOf("") }
    var sound by rememberSaveable { mutableStateOf(if (startSound in Sounds) startSound else "Silence") }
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
    val script = when (guide) {
        "Guided" -> guide(minutes)
        WithWords -> guideWords(minutes, theme)
        else -> emptyList()
    }
    // by position, so a line that comes round again is spoken again
    val at = script.indexOfLast { it.first <= minutes * 60 - left }
    val cue = script.getOrNull(at)?.second
    val context = LocalContext.current
    val voice = remember { Voice(context.applicationContext) }
    DisposableEffect(Unit) { onDispose { voice.stop() } }
    LaunchedEffect(at, running && active, guide) {
        if (running && active && cue != null) voice.cue(cue)
        // the last line may finish after the bell
        else if (!finished && guide != "Breath") voice.stop()
    }
    val view = LocalView.current
    DisposableEffect(running) {
        view.keepScreenOn = running
        onDispose { view.keepScreenOn = false }
    }

    Column(
        Modifier.fillMaxSize().paper().safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
    ) {
        Stamp("‹ BACK", Violet, Modifier.clickable(onClick = onBack).padding(vertical = 12.dp))
        Label("Sit", 44)
        Label("Guide", 20)
        Chips(listOf("Off", "Guided", WithWords, "Breath"), guide, Violet) {
            guide = it
            onGuide(it)
        }
        if (guide == WithWords) {
            Spacer(Modifier.height(8.dp))
            Label("Words for", 20)
            Chips(Words.keys.toList(), theme, Violet) {
                theme = it
                onTheme(it)
            }
        }
        Spacer(Modifier.height(8.dp))
        Label("Sound", 20)
        Chips(Sounds, sound, Violet) { sound = it; onSound(it) }
        if (sound == "Binaural") Label("Needs headphones.", 16, Soft, italic = true)
        Spacer(Modifier.height(8.dp))
        Label("Minutes", 20)
        Chips(listOf("5", "10", "15", "20"), minutes.toString(), Violet) {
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
            Chips(Feelings, before, Violet) { before = it }
        }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Breath(running && active) { goingIn -> if (guide == "Breath") voice.breath(goingIn) }
            Label("%d:%02d".format(left / 60, left % 60), 40, bold = true)
            Label(
                when {
                    finished -> "Done. Today is on the tree."
                    running -> cue ?: "Breathe in, and longer out."
                    else -> "Press start, then close your eyes."
                },
                18, Soft,
            )
            if (finished) {
                Label("And now?", 20)
                // one tap, recorded once
                Chips(Feelings, after, Violet) {
                    if (after.isEmpty()) {
                        after = it
                        onFelt(sound, minutes, before, it)
                    }
                }
            }
            Spacer(Modifier.height(16.dp))
            Box(
                Modifier.fillMaxWidth().height(56.dp).clip(RoundedCornerShape(28.dp)).background(Violet)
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
fun Chips(names: List<String>, picked: String, color: Color = Green, pick: (String) -> Unit) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        names.forEach { name ->
            val on = name == picked
            val shape = RoundedCornerShape(22.dp)
            Box(
                Modifier.clip(shape).background(if (on) color else Paper).border(1.dp, color, shape)
                    .clickable { pick(name) }.padding(horizontal = 13.dp, vertical = 10.dp),
            ) { Label(name, 19, if (on) Paper else color) }
        }
    }
}

/** Rings that grow for four seconds and shrink for six. [onTurn] is told as each half starts. */
@Composable
fun Breath(on: Boolean, onTurn: (Boolean) -> Unit = {}) {
    val grow = remember { Animatable(0.6f) }
    val turn by rememberUpdatedState(onTurn)
    LaunchedEffect(on) {
        grow.snapTo(0.6f)
        // paced by delay, so it keeps time even with animations turned off
        while (on) {
            turn(true)
            launch { grow.animateTo(1f, tween(4000, easing = FastOutSlowInEasing)) }
            delay(4000)
            turn(false)
            launch { grow.animateTo(0.6f, tween(6000, easing = FastOutSlowInEasing)) }
            delay(6000)
        }
    }
    Canvas(Modifier.size(200.dp).padding(8.dp)) {
        val scale = if (on) grow.value else 0.7f
        for (i in 1..6) {
            drawCircle(Violet.copy(alpha = 1f - i * 0.12f), size.minDimension / 2 * scale * i / 6, style = Stroke(2.dp.toPx()))
        }
    }
}
