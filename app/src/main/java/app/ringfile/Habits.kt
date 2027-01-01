package app.ringfile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.delay
import java.time.LocalDate

private val Days = listOf("Mon", "Tue", "Wed", "Thu", "Fri", "Sat", "Sun")
private val Ticks = listOf("By hand" to "hand", "Timer" to "timer", "Steps" to "steps")

@Composable
fun HabitsScreen(store: Store, today: LocalDate, onBack: () -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    if (adding) {
        AddHabit(store, today) { adding = false }
        return
    }
    Page("Your habits", "FILE", onBack) {
        val mine = store.mine
        Label("Learn, Meditate, Water and Exercise are built in. You can add two of your own.", 19, Soft)
        mine.forEach { h ->
            Spacer(Modifier.height(12.dp))
            HorizontalDivider(color = Hair)
            Label(h.name, 26, bold = true)
            Label("${h.area} · ${h.days.sorted().joinToString { Days[it - 1] }}${if (h.paused) " · paused" else ""}", 18, Soft)
            if (h.after.isNotEmpty()) Label("After ${h.after}", 18)
            if (h.small.isNotEmpty()) Label("Smallest version: ${h.small}", 18)
            TextLink(if (h.paused) "Resume" else "Pause", Rust) { store.pause(h.id, today, !h.paused) }
            // only on the day it was made, while there is no history to lose
            if (h.added == today) TextLink("Remove", Soft) { store.remove(h.id) }
        }
        Section("YOUR PLANS")
        Label("After what do you do it? It shows on Today.", 18, Soft)
        listOf("med", "learn", "water", "ex").forEach { id ->
            Field("${store.name(id)}: after…", store.after(id)) { store.setAfter(id, it) }
        }
        Spacer(Modifier.height(16.dp))
        val from = nextHabitFrom(mine.map { it.added }, today)
        when {
            from == null -> Label("Both places are taken. Pause one if it isn't working.", 19, Soft, italic = true)
            from > today -> Label("You can add the next one on ${short(from)}. Give the first time to settle.", 19, Soft, italic = true)
            else -> Pill("Add a habit", Green) { adding = true }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddHabit(store: Store, today: LocalDate, done: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var area by rememberSaveable { mutableStateOf("Body") }
    var after by rememberSaveable { mutableStateOf("") }
    var small by rememberSaveable { mutableStateOf("") }
    var days by rememberSaveable { mutableStateOf("1234567") }
    var tick by rememberSaveable { mutableStateOf("By hand") }
    var amount by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf("") }

    Page("New habit", "BACK", done) {
        Field("Name", name) { name = it }
        Label("Area", 17, Soft)
        Chips(listOf("Body", "Spirit", "Mind"), area) { area = it }
        Field("After what? e.g. my morning coffee", after) { after = it }
        Field("Smallest version, for a bad day", small) { small = it }
        Label("Days", 17, Soft)
        FlowRow(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Days.forEachIndexed { i, day ->
                val n = '1' + i
                TextLink(if (n in days) "$day ✓" else day, if (n in days) Green else Soft) {
                    days = if (n in days) days.filter { it != n } else days + n
                }
            }
        }
        Label("How does it tick?", 17, Soft)
        Chips(Ticks.map { it.first }, tick) { tick = it }
        if (tick == "Timer") Field("Minutes", amount, number = true) { amount = it }
        if (tick == "Steps") Field("Steps in a day", amount, number = true) { amount = it }
        if (problem.isNotEmpty()) Label(problem, 18, Rust)
        Pill("Add it", Green) {
            val how = Ticks.first { it.first == tick }.second
            val count = amount.toIntOrNull() ?: 0
            problem = when {
                name.isBlank() -> "It needs a name."
                days.isEmpty() -> "Pick at least one day."
                how != "hand" && count <= 0 -> "Say how many ${if (how == "timer") "minutes" else "steps"}."
                else -> ""
            }
            if (problem.isEmpty()) {
                store.add(
                    MyHabit(
                        "my:${System.currentTimeMillis()}", name.trim(), area, after.trim(), small.trim(),
                        days.map { it - '0' }.toSet(), how, count, today,
                    )
                )
                done()
            }
        }
    }
}

/** A countdown that ticks the habit when it ends. */
@Composable
fun TimerScreen(store: Store, id: String, active: Boolean, onDone: () -> Unit, onBack: () -> Unit) {
    val habit = store.mine.firstOrNull { it.id == id }
    var started by rememberSaveable { mutableStateOf(0L) }
    var left by rememberSaveable { mutableStateOf((habit?.amount ?: 0) * 60) }
    var finished by rememberSaveable { mutableStateOf(false) }
    val context = LocalContext.current

    LaunchedEffect(started, active) {
        while (started > 0 && active && !finished) {
            left = ((habit?.amount ?: 0) * 60 - ((System.currentTimeMillis() - started) / 1000).toInt()).coerceAtLeast(0)
            if (left == 0) {
                finished = true
                signal(context)
                onDone()
            }
            delay(1000)
        }
    }
    if (started > 0 && !finished) StayAwake()

    Page(habit?.name ?: "Habit", "TODAY", onBack) {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            Spacer(Modifier.height(40.dp))
            Label("%d:%02d".format(left / 60, left % 60), 72, bold = true)
            Label(if (finished) "Done. It's on the tree." else habit?.small ?: "", 20, Soft)
            Spacer(Modifier.height(24.dp))
        }
        if (started == 0L) Pill("Start", Green) { started = System.currentTimeMillis() }
    }
}
