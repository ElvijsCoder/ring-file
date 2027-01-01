package app.ringfile

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay

/** One honest set of each move, to start at the right level. */
@Composable
fun TestScreen(store: Store, active: Boolean, onBack: () -> Unit) {
    var n by rememberSaveable { mutableStateOf(0) }
    var typed by rememberSaveable { mutableStateOf("") }
    var timing by rememberSaveable { mutableStateOf(false) }
    var seconds by rememberSaveable { mutableStateOf(0) }
    LaunchedEffect(timing, active) {
        while (timing && active) {
            delay(1000)
            seconds++
            typed = seconds.toString()
        }
    }
    StayAwake()

    Page("Your levels", "BACK", onBack) {
        if (n >= Tested.size) {
            Label("Set. The first sessions start here, and move as you rate them.", 20, Soft)
            Section("STARTING AT")
            Tested.forEach {
                val m = moveAt(it, store.level(it))
                Pair2(m.name, "${store.target(m.id)} ${m.unit.suffix}")
            }
            Spacer(Modifier.height(12.dp))
            Pill("Done", Rust, onClick = onBack)
        } else {
            val slot = Tested[n]
            val move = moveAt(slot, Slots.getValue(slot).start)
            Label("Move ${n + 1} of ${Tested.size} · warm up first", 18, Soft)
            Label(move.name, 32)
            Figure(move.id, move.name)
            move.how.forEach { Label(it, 20) }
            Spacer(Modifier.height(12.dp))
            Label(
                if (move.timed) "Hold as long as your form is good, then stop." else "Do as many clean reps as you can. Stop when the form goes.",
                19, bold = true,
            )
            if (move.timed) Pill(if (timing) "Stop" else "Start the clock", Soft) {
                if (!timing) seconds = 0
                timing = !timing
            }
            Spacer(Modifier.height(8.dp))
            Field(if (move.timed) "Seconds held" else "Clean reps" + if (move.unit == Count.LEG) ", each leg" else "", typed, number = true) { typed = it }
            Pill("Next", Rust) {
                val count = number(typed)?.toInt()
                if (count != null) {
                    val (level, target) = fromTest(slot, count)
                    store.setLevel(slot, level)
                    store.setDown(slot, 0)
                    store.setTarget(moveAt(slot, level).id, target)
                    timing = false
                    typed = ""
                    n++
                    if (n >= Tested.size) store.tested = true
                }
            }
            TextLink("Skip this one", Soft) {
                timing = false
                typed = ""
                n++
                if (n >= Tested.size) store.tested = true
            }
        }
    }
}
