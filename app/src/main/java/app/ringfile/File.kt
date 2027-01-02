package app.ringfile

import android.content.Intent
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.graphics.Color
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import java.time.format.DateTimeFormatter
import java.util.Locale
import androidx.compose.foundation.clickable
import java.time.LocalDate
import java.time.temporal.ChronoUnit

/** A page with the bottom bar, for Rings and File. */
@Composable
private fun Tab(here: String, title: String, open: (String) -> Unit, content: @Composable () -> Unit) {
    Column(Modifier.fillMaxSize().paper(wood = false).safeDrawingPadding()) {
        Column(Modifier.weight(1f).fillMaxWidth().paper().verticalScroll(rememberScrollState()).padding(horizontal = 28.dp)) {
            Label(title, 44, modifier = Modifier.padding(top = 16.dp))
            content()
        }
        BottomBar(here, open)
    }
}

@Composable
fun RingsScreen(store: Store, today: LocalDate, open: (String) -> Unit) {
    val first = store.first
    val areas = listOf(Triple("Body", store.area("Body"), Clay), Triple("Spirit", store.area("Spirit"), Violet), Triple("Mind", store.area("Mind"), Ochre))
    Tab("rings", "Rings", open) {
        Label("One ring for each week since ${short(first)}.", 18, Soft)
        val weeks = (ChronoUnit.DAYS.between(first, today).coerceAtLeast(0) / 7).toInt()
        YearTree(store, first, weeks, areas.map { it.second to it.third })
        var picked by rememberSaveable { mutableStateOf(-1) }
        Label("Tap a week to see its days.", 16, Soft, italic = true)
        // ponytail: the last year is plenty to scroll through
        for (w in weeks downTo maxOf(0, weeks - 52)) {
            val start = first.plusDays(7L * w)
            val counts = areas.map { areaDays(start, it.second, store::done) }
            Row(Modifier.fillMaxWidth().clickable { picked = if (picked == w) -1 else w }.padding(vertical = 12.dp), verticalAlignment = Alignment.CenterVertically) {
                val sweep = remember(w) { Animatable(0f) }
                LaunchedEffect(w) { sweep.animateTo(1f, tween(700, delayMillis = minOf(weeks - w, 8) * 90)) }
                Canvas(Modifier.size(64.dp)) {
                    areas.forEachIndexed { n, area ->
                        val from = -90f + n * 120f + 4f
                        ring(size.minDimension * 0.4f, w, from, 112f, area.third.copy(alpha = 0.18f), 9.dp.toPx())
                        if (counts[n] > 0) ring(size.minDimension * 0.4f, w, from, 112f * counts[n] / 7f * sweep.value, area.third, 9.dp.toPx())
                    }
                }
                Column(Modifier.padding(start = 16.dp)) {
                    Label("Week ${w + 1} · ${short(start)}", 21, bold = true)
                    Label(areas.indices.joinToString(" · ") { "${areas[it].first} ${counts[it]}" }, 17, Soft)
                }
            }
            if (picked == w) WeekDays(store, start, today)
            HorizontalDivider(color = Hair)
        }
    }
}

/** What was done on each day of a week. Only to look at. */
@Composable
private fun WeekDays(store: Store, start: LocalDate, today: LocalDate) {
    val sessions = store.sessions
    val sits = store.entries("sits")
    val learned = store.entries("learned")
    val books = store.books
    (0L..6L).map { start.plusDays(it) }.filter { it <= today && it >= store.first }.forEach { d ->
        val done = store.done(d).sorted().joinToString { store.name(it) }
        val extra = buildList {
            if (isAway(store.away, d)) add("Paused")
            if (sessions.any { it.date() == d }) add("Training session")
            sits.filter { it.date() == d }.forEach { add("Sat ${it.getInt("min")} min") }
            val read = books.sumOf { b -> b.time.filter { it.first == d }.sumOf { it.second } }
            if (read >= 60) add("Read ${span(read)}")
            learned.filter { it.date() == d }.forEach { add("Learned: ${it.getString("text")}") }
        }
        Label(d.format(DateTimeFormatter.ofPattern("EEEE d MMM", Locale.UK)), 19, bold = true)
        Label(done.ifEmpty { "Nothing ticked" }, 18, if (done.isEmpty()) Soft else Ink)
        extra.forEach { Label(it, 17, Soft) }
        Spacer(Modifier.height(8.dp))
    }
}

/** The whole year at once: one ring a week, growing outward, darker for more days. */
@Composable
private fun YearTree(store: Store, first: LocalDate, weeks: Int, areas: List<Pair<Set<String>, Color>>) {
    val shown = (maxOf(0, weeks - 51)..weeks).map { w ->
        areas.map { areaDays(first.plusDays(7L * w), it.first, store::done) }
    }
    val grown = remember { Animatable(0f) }
    LaunchedEffect(Unit) { grown.animateTo(1f, tween(1600)) }
    Canvas(
        Modifier.fillMaxWidth().aspectRatio(1f).padding(vertical = 12.dp)
            .semantics { contentDescription = "Your year in rings, one for each week, oldest in the middle" }
    ) {
        val r = size.minDimension / 2 / 1.03f
        drawCircle(Soft.copy(alpha = 0.7f), r * 0.03f, center)
        // where the year will reach
        ring(r, 0, 0f, 360f, Hair, 1.dp.toPx())
        shown.forEachIndexed { i, counts ->
            if (i > grown.value * shown.size) return@forEachIndexed
            // one seed for all, so close rings never cross
            areas.forEachIndexed { n, area ->
                ring(r * (0.07f + i * 0.0176f), 0, -90f + n * 120f + 3f, 114f, area.second.copy(alpha = 0.12f + 0.78f * counts[n] / 7f), r * 0.013f)
            }
        }
    }
    Label("Each ring is a week, growing outward to a full year. Darker means more days.", 16, Soft, italic = true)
    HorizontalDivider(Modifier.padding(top = 10.dp), color = Hair)
}

private val Parts = listOf("Habits", "Training", "Books", "Body numbers", "Blood", "Notes and debriefs")

private fun plain(json: String) = json.filter { it !in "{}\"" }.replace(",", ", ")

/** Plain text of the parts you picked. Photos are never included. */
private fun report(store: Store, today: LocalDate, weeks: Int?, parts: Set<String>): String {
    val from = weeks?.let { today.minusWeeks(it.toLong()) }?.let { maxOf(it, store.first) } ?: store.first
    val out = StringBuilder("Ring File, ${short(from)} to ${short(today)} ${today.year}\n")
    if ("Habits" in parts) {
        out.append("\nHABITS\n")
        var d = from
        while (d <= today) {
            val away = if (isAway(store.away, d)) "paused; " else ""
            out.append("$d: $away${store.done(d).sorted().joinToString { store.name(it) }.ifEmpty { "nothing" }}\n")
            d = d.plusDays(1)
        }
    }
    if ("Training" in parts) {
        out.append("\nTRAINING\n")
        store.sessions.filter { it.date() >= from }.forEach { s ->
            val items = s.getJSONArray("items")
            val moves = (0 until items.length()).map { items.getJSONObject(it) }
                .joinToString { "${it.getString("name")} ${it.getInt("target")} (${it.getString("feel").lowercase()})" }
            out.append("${s.getString("d")} week ${s.getInt("week")}: $moves\n")
        }
    }
    if ("Books" in parts) {
        out.append("\nBOOKS AND COURSES\n")
        store.books.forEach { out.append("${it.title}: ${it.unit} ${it.page} of ${it.total}, ${span(it.time.sumOf { t -> t.second })} on the timer${if (it.finished.isNotEmpty()) ", finished ${it.finished}" else ""}\n") }
        store.entries("learned").filter { it.date() >= from }.forEach { out.append("Learned ${it.getString("d")}: ${it.getString("text")}\n") }
    }
    if ("Notes and debriefs" in parts) {
        out.append("\nNOTES AND DEBRIEFS\n")
        store.books.forEach { b ->
            b.notes.forEach { out.append("${b.title}, ${b.unit} ${it.page}: ${it.text}\n") }
            if (b.idea.isNotEmpty()) out.append("${b.title}, idea to keep: ${b.idea}\n")
        }
        (store.entries("intention") + store.entries("debriefs") + store.entries("obstacles")).filter { it.date() >= from }.sortedBy { it.date() }
            .forEach { out.append(plain(it.toString())).append('\n') }
    }
    if ("Body numbers" in parts) {
        out.append("\nWEIGHT AND TAPE\n")
        (store.entries("weight") + store.entries("tape")).filter { it.date() >= from }.sortedBy { it.date() }
            .forEach { out.append(plain(it.toString())).append('\n') }
        out.append("\nSTEPS AND SLEEP\n")
        val nights = store.entries("sleep").associate { it.date() to it.getInt("night") }
        var d = from
        while (d <= today) {
            val steps = store.steps(d)
            val night = nights[d] ?: 0
            if (steps > 0 || night > 0) out.append("$d: $steps steps, slept ${night / 60}h ${night % 60}m\n")
            d = d.plusDays(1)
        }
    }
    if ("Blood" in parts) {
        out.append("\nBLOOD\n")
        store.entries("blood").filter { it.date() >= from }.sortedBy { it.date() }.forEach { out.append(plain(it.toString())).append('\n') }
    }
    return out.toString()
}

@Composable
fun FileScreen(store: Store, today: LocalDate, open: (String) -> Unit) {
    val context = LocalContext.current
    var picked by rememberSaveable { mutableStateOf("Habits|Training") }
    var period by rememberSaveable { mutableStateOf("4 weeks") }
    Tab("file", "File", open) {
        Section("SETTINGS")
        Entry("Reminders", "Morning, workout and evening") { open("reminders") }
        Entry("Your habits", "Add up to two, plans, or pause one") { open("habits") }
        Label("Water a day, litres (+0.3 on workout days)", 17, Soft, Modifier.padding(top = 10.dp))
        Chips(listOf("1.5", "2", "2.5", "3"), clean(store.waterBase)) { store.waterBase = it.toDouble() }
        val since = store.awaySince
        Label(
            if (since == null) "Ill or travelling? Pause, and nothing is counted as missed." else "Paused since ${short(since)}.",
            17, Soft, Modifier.padding(top = 10.dp),
        )
        TextLink(if (since == null) "Pause Ring File" else "I'm back", Rust) { store.setAway(since == null, today) }
        LockSetting()
        HealthSection(store, today)

        Section("SHARE A REPORT")
        Label("Nothing is sent unless you press Share.", 18, Soft)
        Spacer(Modifier.height(8.dp))
        Chips(listOf("4 weeks", "12 weeks", "All"), period) { period = it }
        Spacer(Modifier.height(8.dp))
        val on = picked.split("|").filter { it.isNotEmpty() }.toSet()
        Parts.forEach { part ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Label(part, 22, modifier = Modifier.padding(vertical = 12.dp))
                TextLink(if (part in on) "Included ✓" else "Left out", if (part in on) Green else Soft) {
                    picked = (if (part in on) on - part else on + part).joinToString("|")
                }
            }
        }
        Pill("Share", Rust) {
            val weeks = when (period) { "4 weeks" -> 4; "12 weeks" -> 12; else -> null }
            val send = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, report(store, today, weeks, on))
            context.startActivity(Intent.createChooser(send, "Share report"))
        }
        BackupSection()
        val version = context.packageManager.getPackageInfo(context.packageName, 0).versionName
        Label("Ring File $version", 16, Soft, Modifier.padding(vertical = 16.dp))
    }
}
