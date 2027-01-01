package app.ringfile

import androidx.compose.foundation.clickable
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

fun short(d: LocalDate): String = d.format(DateTimeFormatter.ofPattern("d MMM", Locale.UK))
private fun hours(minutes: Int) = "${minutes / 60}h ${minutes % 60}m"
fun clean(x: Double): String = if (x % 1.0 == 0.0) x.toInt().toString() else "%.1f".format(Locale.UK, x)

@Composable
fun BodyScreen(store: Store, today: LocalDate, open: (String) -> Unit, startShort: () -> Unit, onBack: () -> Unit) {
    val since = ChronoUnit.DAYS.between(store.blockStart, today)
    val week = blockWeek(since)
    var next = today
    while (!isWorkoutDay(next) || "ex" in store.done(next)) next = next.plusDays(1)

    Page("Body", "TODAY", onBack) {
        if (since >= 91) Review(store, today, open)

        Section("THIS BLOCK")
        Label("Week ${week + 1} of 13 · ${setsFor(week, false)} sets · about ${minutesFor(week)} min", 20)
        if (week >= 12) Label("Easy week. Re-test your levels, and bring in the bands if you have them.", 18, Rust)
        Label(
            if (next == today) "Today is a workout day." else "Next workout: ${next.format(DateTimeFormatter.ofPattern("EEEE d MMMM", Locale.UK))}.",
            18, Soft,
        )
        Pill("Start session", Rust) { open("session") }
        Pill("10-minute version", Soft, onClick = startShort)
        if (!store.tested || week >= 12) Pill(if (store.tested) "Re-test my levels" else "Set my levels", Green) { open("test") }

        Section("TODAY")
        val protein = store.protein(today)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Column(Modifier.weight(1f)) {
                Label("Protein", 23, bold = true)
                Label("About 1.6 g per kg. Ask a doctor first if you have kidney trouble.", 15, Soft)
            }
            TextLink(if (protein) "Yes ✓" else "Not yet", if (protein) Green else Soft) { store.setProtein(today, !protein) }
        }

        Section("STEPS AND SLEEP")
        val steps = store.steps(today)
        val goal = store.goal
        Label("$steps of $goal steps", 27, if (steps >= goal) Green else Ink, bold = true)
        val walked = remember { Animatable(0f) }
        LaunchedEffect(steps, goal) { walked.animateTo((steps.toFloat() / goal).coerceAtMost(1f), tween(900)) }
        LinearProgressIndicator(
            progress = { walked.value },
            modifier = Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 6.dp),
            color = if (steps >= goal) Green else Clay, trackColor = Hair,
            gapSize = 0.dp, drawStopIndicator = {},
        )
        val kg = store.entries("weight").maxByOrNull { it.date() }?.getDouble("v")
        val about = listOfNotNull(
            kg?.let { "${kcal(steps, it)} kcal" },
            store.height.takeIf { it > 0 }?.let { "${"%.1f".format(km(steps, it))} km" },
        )
        Label(
            if (about.isEmpty()) "Add your weight and height in Measurements for estimates." else "About ${about.joinToString(" · ")}",
            17, Soft,
        )
        if (store.goalSet == null) Label("A starter goal. It moves to your own average after three days of steps.", 16, Soft)
        val sleeps = store.entries("sleep").filter { it.date() > today.minusDays(7) }
        val night = sleeps.firstOrNull { it.date() == today }
        if (night != null) {
            val naps = night.getInt("naps")
            Label("Last night: ${hours(night.getInt("night"))}" + if (naps > 0) " · naps ${hours(naps)}" else "", 20)
        }
        val nights = sleeps.map { it.getInt("night") }.filter { it > 0 }
        if (nights.size > 1) Label("7-day average: ${hours(nights.average().toInt())}", 17, Soft)
        if (!healthAllowed(LocalContext.current)) TextLink("Connect Health Connect in File ›", Green) { open("file") }
        val walks = store.entries("walk")
        Spacer(Modifier.height(10.dp))
        Label("Walked without your phone or watch?", 17, Soft)
        Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
            listOf(10, 30).forEach { minutes ->
                TextLink("+$minutes min", Rust) { store.setEntries("walk", walks + entry(today).put("min", minutes)) }
            }
            if (walks.lastOrNull()?.date() == today) TextLink("Undo", Soft) { store.setEntries("walk", walks.dropLast(1)) }
        }

        Section("RECORDS")
        val weights = store.entries("weight").map { it.date() to it.getDouble("v") }
        val average = weekAverage(weights, today)
        Entry("Measurements", if (average != null) "7-day weight ${"%.1f".format(average)} kg" else "Weight, tape and photos") { open("measure") }
        val blood = store.entries("blood").maxOfOrNull { it.date() }
        Entry("Blood results", if (blood != null) "Last ${short(blood)} · " +
            if (blood.plusMonths(6) <= today) "due now" else "next around ${short(blood.plusMonths(6))}" else "Every 6 months") { open("blood") }
        Entry("Exercise library", "${Library.size} moves with drawings") { open("library") }
        Entry("Past sessions", "${store.sessions.size} so far") { open("history") }
    }
}

/** After 13 weeks: the first week beside the last, then a new block if you agree. */
@Composable
private fun Review(store: Store, today: LocalDate, open: (String) -> Unit) {
    val block = store.sessions.filter { it.date() >= store.blockStart }
    fun lines(s: JSONObject?): List<String> {
        val items = s?.getJSONArray("items") ?: return emptyList()
        return (0 until items.length()).map { items.getJSONObject(it) }.map { "${it.getString("name")}: ${it.getInt("target")} ${it.getString("unit")}" }
    }
    Section("13 WEEKS DONE")
    val full = block.filter { !it.getBoolean("short") }
    if (full.isNotEmpty()) {
        Label("First session", 20, bold = true)
        lines(full.first()).forEach { Label(it, 18) }
        Spacer(Modifier.height(8.dp))
        Label("Latest session", 20, bold = true)
        lines(full.last()).forEach { Label(it, 18) }
    }
    Label("The next 12 weeks keep your levels. Re-test first if you like.", 18, Soft)
    Pill("Re-test my levels", Green) { open("test") }
    Pill("Start the next block", Rust) { store.blockStart = today }
}

@Composable
fun LibraryScreen(onBack: () -> Unit) {
    var shown by rememberSaveable { mutableStateOf("") }
    Page("Library", "BODY", onBack) {
        Label("Easier to harder in each group. Tap a move.", 18, Soft)
        Library.groupBy { it.group }.forEach { (group, moves) ->
            Section(group.uppercase())
            moves.forEach { m ->
                Label(m.name, 23, modifier = Modifier.fillMaxWidth().clickable { shown = if (shown == m.id) "" else m.id }.padding(vertical = 8.dp), bold = shown == m.id)
                if (shown == m.id) {
                    Figure(m.id, m.name)
                    m.how.forEach { Label(it, 19, Soft) }
                }
                HorizontalDivider(color = Hair)
            }
        }
    }
}

@Composable
fun HistoryScreen(store: Store, onBack: () -> Unit) {
    var removing by rememberSaveable { mutableStateOf(-1) }
    Page("Sessions", "BODY", onBack) {
        val all = store.sessions
        if (all.isEmpty()) Label("Finished sessions show up here.", 20, Soft)
        val moves = all.flatMap { s ->
            val items = s.getJSONArray("items")
            if (s.getBoolean("short")) emptyList() else (0 until items.length()).map { items.getJSONObject(it) }
        }.groupBy { it.getString("name") }.filter { it.value.size > 1 }
        if (moves.isNotEmpty()) Section("PROGRESS")
        moves.forEach { (name, done) ->
            val values = done.map { it.getInt("target").toDouble() }
            Pair2(name, "${clean(values.first())} → ${clean(values.last())}")
            Line(values, name)
        }
        all.indices.reversed().forEach { n ->
            val s = all[n]
            Section("${short(s.date()).uppercase()} · WEEK ${s.getInt("week")}" + if (s.getBoolean("short")) " · 10 MIN" else "")
            val items = s.getJSONArray("items")
            for (k in 0 until items.length()) {
                val it = items.getJSONObject(k)
                Pair2(it.getString("name"), "${it.getInt("target")} · ${it.getString("feel").lowercase()}")
            }
            TextLink(if (removing == n) "Tap again to delete" else "Delete", if (removing == n) Rust else Soft) {
                if (removing == n) {
                    store.sessions = all.filterIndexed { i, _ -> i != n }
                    removing = -1
                } else removing = n
            }
        }
        Spacer(Modifier.height(8.dp))
    }
}
