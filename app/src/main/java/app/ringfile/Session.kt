package app.ringfile

import android.content.Context
import android.os.VibrationEffect
import android.os.Vibrator
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private const val INTRO = 0
private const val WARM = 1
private const val WORK = 2
private const val COOL = 3
private const val DONE = 4

/** A bell and a buzz, so you notice with the phone on the floor. */
private fun signal(context: Context) {
    Sound("Bell").start()
    context.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createOneShot(500, VibrationEffect.DEFAULT_AMPLITUDE))
}

/** Keeps the screen on while you are training. */
@Composable
fun StayAwake() {
    val view = LocalView.current
    DisposableEffect(Unit) {
        view.keepScreenOn = true
        onDispose { view.keepScreenOn = false }
    }
}

@Composable
fun SessionScreen(
    store: Store, active: Boolean, startShort: Boolean, today: LocalDate,
    onTest: () -> Unit, onBack: () -> Unit, onDone: () -> Unit,
) {
    var phase by rememberSaveable { mutableStateOf(if (startShort) WARM else INTRO) }
    var short by rememberSaveable { mutableStateOf(startShort) }
    var i by rememberSaveable { mutableStateOf(0) }
    var rest by rememberSaveable { mutableStateOf(0) }
    var hold by rememberSaveable { mutableStateOf(0) }
    var asking by rememberSaveable { mutableStateOf(false) }
    var leaving by rememberSaveable { mutableStateOf(false) }
    // "slot:move:FEEL" entries, applied only when the session is finished so undo stays easy
    var feels by rememberSaveable { mutableStateOf("") }
    var summary by rememberSaveable { mutableStateOf("") }
    val context = LocalContext.current

    val week = blockWeek(ChronoUnit.DAYS.between(store.blockStart, today))
    val steps = plan(today.dayOfWeek, week, short)
    val step = steps[i.coerceIn(0, steps.lastIndex)]
    fun rungOf(slot: String) = rung(slot, store.level(slot), store.down(slot), week)
    fun moveOf(slot: String) = moveAt(slot, rungOf(slot))
    val move = moveOf(step.slot)
    val target = store.target(move.id)
    fun rated() = feels.split(";").filter { it.isNotEmpty() }

    fun finish() {
        val lines = mutableListOf<String>()
        val items = JSONArray()
        rated().forEach {
            val (slot, id, feel) = it.split(":")
            val m = Moves.getValue(id)
            val now = store.target(id)
            val rung = Slots.getValue(slot).ladder.indexOf(id)
            items.put(JSONObject().put("name", m.name).put("target", now).put("unit", m.unit.suffix).put("feel", feel))
            val normal = store.down(slot) == 0 && week !in 8..11
            if (normal && movesUp(now, m.timed, Feel.valueOf(feel), rung, Slots.getValue(slot).ladder.size)) {
                store.setLevel(slot, rung + 1)
                lines += "${m.name}|up to ${moveAt(slot, rung + 1).name}"
            } else {
                val next = nextTarget(now, m.timed, Feel.valueOf(feel))
                store.setTarget(id, next)
                lines += "${m.name}|" + if (next == now) "stay at $now" else "$now → $next"
            }
        }
        store.sessions = store.sessions + entry(today).put("week", week + 1).put("short", short).put("items", items)
        summary = lines.joinToString("\n")
        onDone()
        phase = DONE
    }

    fun advance() {
        hold = 0
        asking = false
        if (i >= steps.lastIndex) {
            rest = 0
            if (short) finish() else phase = COOL
        } else {
            rest = restAfter(steps, i, short)
            i++
        }
    }

    LaunchedEffect(rest > 0, active) {
        if (rest > 0 && active) {
            while (rest > 0) {
                delay(1000)
                rest--
            }
            signal(context)
        }
    }
    LaunchedEffect(hold > 0, active) {
        if (hold > 0 && active) {
            while (hold > 0) {
                delay(1000)
                hold--
            }
            signal(context)
        }
    }
    StayAwake()
    val midway = phase == WARM || phase == WORK || phase == COOL
    val leave = { if (midway && !leaving) leaving = true else onBack() }
    BackHandler { leave() }

    // a new scroll position for each set, so every one opens at the top
    val scroll = key(phase, i) { rememberScrollState() }
    Column(
        Modifier.fillMaxSize().background(Paper).safeDrawingPadding()
            .verticalScroll(scroll).padding(horizontal = 28.dp),
    ) {
        Stamp(if (leaving) "‹ TAP AGAIN TO LEAVE" else "‹ BACK", Rust, Modifier.clickable { leave() }.padding(vertical = 12.dp))
        if (leaving) Label("Leaving loses this session.", 18, Rust)
        when (phase) {
            INTRO -> {
                Label("Session", 44)
                Label("Week ${week + 1} of 13 · ${setsFor(week, false)} sets, moves in pairs", 19, Soft)
                Spacer(Modifier.height(12.dp))
                plan(today.dayOfWeek, week, false).map { it.slot }.distinct().forEach { slot ->
                    val m = moveOf(slot)
                    Pair2(m.name, "${store.target(m.id)} ${m.unit.suffix}")
                }
                Spacer(Modifier.height(16.dp))
                if (!store.tested) {
                    Label("Find your starting levels first. It takes about ten minutes.", 18, Soft)
                    Pill("Set my levels", Green, onClick = onTest)
                }
                Pill("Start · about ${minutesFor(week)} min", Rust) { phase = WARM }
                Pill("Bad day? 10 minutes", Soft) {
                    short = true
                    phase = WARM
                }
            }
            WARM -> Timed("Warm-up", if (short) WarmUp.take(3) else WarmUp, active) { phase = WORK }
            WORK -> {
                Label("Pair ${step.pair} of ${step.pairs} · round ${step.set} of ${step.sets}", 18, Soft)
                Label(move.name, 34)
                steps.getOrNull(i + 1)?.let { Label("Next: ${moveOf(it.slot).name}", 18, Soft, italic = true) }
                Figure(move.id, move.name)
                move.how.forEachIndexed { n, text -> Label("${n + 1}  $text", 20, modifier = Modifier.padding(top = 6.dp)) }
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
                    if (rest > 0 && step.slot == "shoulders") Label("Calf raises while you rest.", 18, Soft, italic = true)
                    else if (!asking && rest == 0) Label("Stop with a few left in you.", 16, Soft, italic = true)
                    Spacer(Modifier.height(6.dp))
                    when {
                        asking -> Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            listOf(Feel.EASY to "Easy", Feel.RIGHT to "Right", Feel.HARD to "Hard").forEach { (feel, name) ->
                                Pill(name, Rust, Modifier.weight(1f)) {
                                    feels += "${step.slot}:${move.id}:${feel.name};"
                                    advance()
                                }
                            }
                        }
                        rest > 0 -> Pill("Skip rest", Soft) { rest = 0 }
                        else -> {
                            if (move.timed && hold == 0) Pill("Start the timer", Soft) { hold = target }
                            Pill("Set done", Rust) { if (step.set == step.sets) asking = true else advance() }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                        if (i > 0 && !asking) TextLink("Undo set", Soft) {
                            i--
                            rest = 0
                            hold = 0
                            val again = steps[i]
                            // going back over a last set takes its rating back too
                            if (again.set == again.sets && rated().lastOrNull()?.startsWith("${again.slot}:") == true)
                                feels = rated().dropLast(1).joinToString("") { "$it;" }
                        }
                        TextLink("This hurts", Rust) {
                            hold = 0
                            if (rungOf(step.slot) > 0) store.setDown(step.slot, store.down(step.slot) + 1)
                            else advance()
                        }
                        if (store.down(step.slot) > 0) TextLink("Undo swap", Soft) {
                            hold = 0
                            store.setDown(step.slot, store.down(step.slot) - 1)
                        }
                    }
                    Label(
                        if (rungOf(step.slot) == 0) "Easiest version: This hurts skips it. Sharp or lasting pain, stop and see a doctor."
                        else "Sharp or lasting pain: stop and see a doctor.",
                        15, Soft,
                    )
                    Spacer(Modifier.height(24.dp))
                }
            }
            COOL -> Timed("Cool-down", CoolDown, active) { finish() }
            else -> {
                Label("Session done", 44)
                Label("Today is on the tree.", 20, Soft, italic = true)
                Section("NEXT TIME")
                summary.split("\n").filter { it.isNotEmpty() }.forEach {
                    val (name, change) = it.split("|")
                    Pair2(name, change)
                }
                Spacer(Modifier.height(16.dp))
                Label("Drink a glass of water now.", 20)
                Spacer(Modifier.height(10.dp))
                Pill("Done", Rust, onClick = onBack)
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

/** Warm-up and cool-down: fifty seconds each, moving on by itself. */
@Composable
private fun Timed(title: String, items: List<Move>, active: Boolean, onEnd: () -> Unit) {
    val context = LocalContext.current
    key(title) {
        var n by rememberSaveable { mutableStateOf(0) }
        var left by rememberSaveable { mutableStateOf(50) }
        val next: () -> Unit = {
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
                signal(context)
                next()
            }
        }
        val move = items[n.coerceAtMost(items.lastIndex)]
        Label("$title · ${n + 1} of ${items.size}", 18, Soft)
        Label(move.name, 34)
        Figure(move.id, move.name)
        move.how.forEach { Label(it, 20) }
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Label("0:%02d".format(left), 60, bold = true)
        }
        Pill("Next", Rust, onClick = next)
        Spacer(Modifier.height(24.dp))
    }
}
