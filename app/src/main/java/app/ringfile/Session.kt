package app.ringfile

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.DayOfWeek

private const val INTRO = 0
private const val WARM = 1
private const val WORK = 2
private const val COOL = 3
private const val DONE = 4

/** What the session needs to remember between workouts. */
class Training(
    val target: (String) -> Int,
    val saveTarget: (String, Int) -> Unit,
    val hurt: () -> Set<String>,
    val saveHurt: (String) -> Unit,
    val removeHurt: (String) -> Unit,
)

@Composable
fun SessionScreen(active: Boolean, startShort: Boolean, day: DayOfWeek, week: Int, training: Training, onBack: () -> Unit, onDone: () -> Unit) {
    var phase by rememberSaveable { mutableStateOf(if (startShort) WARM else INTRO) }
    var short by rememberSaveable { mutableStateOf(startShort) }
    var i by rememberSaveable { mutableStateOf(0) }
    var rest by rememberSaveable { mutableStateOf(0) }
    var hold by rememberSaveable { mutableStateOf(0) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    // "move:FEEL" entries, applied only when the session is finished so undo stays easy
    var feels by rememberSaveable { mutableStateOf("") }
    var summary by rememberSaveable { mutableStateOf("") }
    var hurt by rememberSaveable { mutableStateOf(training.hurt().joinToString(",")) }

    val steps = plan(day, week, short)
    val step = steps[i.coerceAtMost(steps.lastIndex)]
    val planned = Moves.getValue(step.move)
    val move = if (planned.id in hurt.split(",")) Moves.getValue(planned.easier ?: planned.id) else planned
    val target = training.target(move.id)

    fun finish() {
        summary = feels.split(";").filter { it.isNotEmpty() }.joinToString("\n") {
            val (id, feel) = it.split(":")
            val m = Moves.getValue(id)
            val now = training.target(id)
            val next = nextTarget(now, m.timed, Feel.valueOf(feel))
            training.saveTarget(id, next)
            if (next == now) "${m.name}|stay at $now" else "${m.name}|$now → $next"
        }
        onDone()
        phase = DONE
    }

    fun advance() {
        hold = 0
        if (i >= steps.lastIndex) {
            rest = 0
            if (short) finish() else phase = COOL
        } else {
            rest = restAfter(steps, i, short)
            i++
        }
    }

    fun setDone() {
        if (step.set == step.sets) asking = true else advance()
    }

    LaunchedEffect(rest > 0, active) {
        if (rest > 0 && active) {
            while (rest > 0) {
                delay(1000)
                rest--
            }
            Sound("Bell").start()
        }
    }
    LaunchedEffect(hold > 0, active) {
        if (hold > 0 && active) {
            while (hold > 0) {
                delay(1000)
                hold--
            }
            Sound("Bell").start()
        }
    }
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
    val midway = phase == WARM || phase == WORK || phase == COOL
    BackHandler { if (midway && !leaving) leaving = true else onBack() }

    // a new scroll position for each set, so every one opens at the top
    val scroll = key(phase, i) { rememberScrollState() }
    Column(
        Modifier.fillMaxSize().background(Paper).safeDrawingPadding()
            .verticalScroll(scroll).padding(horizontal = 28.dp),
    ) {
        Stamp(
            if (leaving) "‹ TAP AGAIN TO LEAVE" else "‹ TODAY",
            Rust,
            Modifier.clickable { if (midway && !leaving) leaving = true else onBack() }.padding(vertical = 12.dp),
        )
        if (leaving) Label("Leaving loses this session.", 18, Rust)
        when (phase) {
            INTRO -> {
                Label("Session", 44)
                Label("Week ${week + 1} · warm-up, six moves in pairs, cool-down", 19, Soft)
                Spacer(Modifier.height(12.dp))
                plan(day, week, false).map { it.move }.distinct().forEach { id ->
                    val m = Moves.getValue(id)
                    val shown = if (id in hurt.split(",")) Moves.getValue(m.easier ?: id) else m
                    Line(shown.name, "${training.target(shown.id)} ${shown.unit.suffix}")
                }
                Spacer(Modifier.height(20.dp))
                Pill("Start · about ${if (week >= 4) 50 else 40} min", Rust) { phase = WARM }
                Spacer(Modifier.height(12.dp))
                Pill("Bad day? 10 minutes", Soft) {
                    short = true
                    phase = WARM
                }
            }
            WARM -> Timed("Warm-up", if (short) WarmUp.take(3) else WarmUp, active) { phase = WORK }
            WORK -> {
                Label("Pair ${step.pair} of ${step.pairs} · round ${step.set} of ${step.sets}", 18, Soft)
                Label(move.name, 36)
                steps.getOrNull(i + 1)?.let { after ->
                    val m = Moves.getValue(after.move)
                    val name = if (m.id in hurt.split(",")) Moves.getValue(m.easier ?: m.id).name else m.name
                    Label("Next: $name", 18, Soft, italic = true)
                }
                if (hasFigure(move.id)) Figure(move.id, move.name) else Label("No drawing yet. Follow the steps.", 17, Soft, italic = true)
                move.how.forEachIndexed { n, text ->
                    Label("${n + 1}  $text", 20, modifier = Modifier.padding(top = 6.dp))
                }
                Spacer(Modifier.height(12.dp))
                HorizontalDivider(color = Hair)
                Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                    Spacer(Modifier.height(10.dp))
                    Label(
                        when {
                            asking -> "How was it?"
                            rest > 0 -> "Rest · %d:%02d".format(rest / 60, rest % 60)
                            hold > 0 -> "Hold · $hold"
                            else -> "$target ${move.unit.suffix}"
                        },
                        32, bold = true,
                    )
                    Spacer(Modifier.height(10.dp))
                    when {
                        asking -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(Feel.EASY to "Easy", Feel.RIGHT to "Right", Feel.HARD to "Hard").forEach { (feel, name) ->
                                Pill(name, Rust, Modifier.weight(1f)) {
                                    feels += "${move.id}:${feel.name};"
                                    asking = false
                                    advance()
                                }
                            }
                        }
                        rest > 0 -> Pill("Skip rest", Soft) { rest = 0 }
                        else -> {
                            if (move.timed && hold == 0) {
                                Pill("Start the timer", Soft) { hold = target }
                                Spacer(Modifier.height(10.dp))
                            }
                            Pill("Set done", Rust) { setDone() }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        if (i > 0 && !asking) TextLink("Undo set", Soft) {
                            i--
                            rest = 0
                            hold = 0
                            val back = steps[i]
                            if (back.set == back.sets) feels = feels.split(";").filter { it.isNotEmpty() }.dropLast(1).joinToString("") { "$it;" }
                        }
                        if (move.easier != null) TextLink("This hurts", Rust) {
                            training.saveHurt(move.id)
                            hurt = "$hurt,${move.id}"
                            hold = 0
                        }
                        if (move.id != planned.id) TextLink("Undo swap", Soft) {
                            training.removeHurt(planned.id)
                            hurt = hurt.split(",").filter { it != planned.id }.joinToString(",")
                            hold = 0
                        }
                    }
                    Label("Sharp or lasting pain: stop and see a doctor.", 15, Soft)
                    Spacer(Modifier.height(20.dp))
                }
            }
            COOL -> Timed("Cool-down", CoolDown, active) { finish() }
            else -> {
                Label("Session done", 44)
                Label("Today is on the tree.", 20, Soft, italic = true)
                Spacer(Modifier.height(16.dp))
                Stamp("NEXT TIME", Rust)
                summary.split("\n").filter { it.isNotEmpty() }.forEach {
                    val (name, change) = it.split("|")
                    Line(name, change)
                }
                Spacer(Modifier.height(16.dp))
                Label("Drink a glass of water now.", 20)
                Spacer(Modifier.height(16.dp))
                Pill("Done", Rust, onClick = onBack)
            }
        }
    }
}

/** Warm-up and cool-down: fifty seconds each, moving on by itself. */
@Composable
private fun Timed(title: String, items: List<Pair<String, String>>, active: Boolean, onEnd: () -> Unit) {
    key(title) {
        var n by rememberSaveable { mutableStateOf(0) }
        var left by rememberSaveable { mutableStateOf(50) }
        val next = {
            if (n < items.lastIndex) {
                n++
                left = 50
            } else onEnd()
        }
        LaunchedEffect(n, active) {
            if (active) {
                while (left > 0) {
                    delay(1000)
                    left--
                }
                Sound("Bell").start()
                next()
            }
        }
        val (name, how) = items[n.coerceAtMost(items.lastIndex)]
        Label("$title · ${n + 1} of ${items.size}", 18, Soft)
        Label(name, 40)
        Label(how, 22)
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(32.dp))
            Label("0:%02d".format(left), 72, bold = true)
            Spacer(Modifier.height(32.dp))
        }
        Pill("Next", Rust, onClick = next)
    }
}

@Composable
private fun Line(name: String, value: String) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), horizontalArrangement = Arrangement.SpaceBetween) {
        Label(name, 21)
        Label(value, 21, bold = true)
    }
}

@Composable
fun Pill(text: String, color: androidx.compose.ui.graphics.Color, modifier: Modifier = Modifier.fillMaxWidth(), onClick: () -> Unit) {
    val shape = RoundedCornerShape(28.dp)
    Box(
        modifier.height(56.dp).clip(shape).background(color).border(1.dp, color, shape).clickable(onClick = onClick),
        contentAlignment = Alignment.Center,
    ) { Label(text, 23, Paper, bold = true) }
}

@Composable
fun TextLink(text: String, color: androidx.compose.ui.graphics.Color, onClick: () -> Unit) =
    Label(text, 19, color, Modifier.clickable(onClick = onClick).padding(vertical = 14.dp))
