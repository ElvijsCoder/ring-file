package app.ringfile

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private fun JSONObject.text(key: String) = if (has(key)) getString(key) else ""

@Composable
fun SpiritScreen(store: Store, today: LocalDate, open: (String) -> Unit, onBack: () -> Unit) {
    Page("Spirit", "TODAY", onBack) {
        val first = store.first
        val weekStart = first.plusDays(ChronoUnit.DAYS.between(first, today).coerceAtLeast(0) / 7 * 7)
        val sat = areaDays(weekStart, setOf("med"), store::done)
        val best = calmest(store.entries("sits").map { Sat(it.getString("sound"), it.getInt("min"), it.getString("after")) })
        Label(
            "$sat ${if (sat == 1) "day" else "days"} sat this week." +
                if (best != null) " Calmest after ${best.first.lowercase()}, ${best.second} minutes." else "",
            22, bold = true,
        )
        Spacer(Modifier.height(12.dp))
        Pill("Sit", Violet) { open("sit") }
        Spacer(Modifier.height(8.dp))
        val intention = store.entries("intention").lastOrNull()
        Entry("Intention", if (intention != null) intention.text("want") else "Morning or weekly · 3 min", Modifier.rise(1)) { open("intention") }
        val closed = store.entries("debriefs").any { it.date() == today }
        Entry("Debrief", if (closed) "Today is closed" else "Evening · 2 min", Modifier.rise(2)) { open("debrief") }
        Entry("Settle", "When things are loud", Modifier.rise(3)) { open("settle") }
        Entry("Look back", "The week's good and hard, side by side", Modifier.rise(4)) { open("lookback") }
        Spacer(Modifier.height(16.dp))
        Label("Self-care, not therapy. If it stays heavy for days, talk to someone you trust or a doctor.", 16, Soft, italic = true)
    }
}

@Composable
fun IntentionScreen(store: Store, today: LocalDate, onBack: () -> Unit) {
    val current = store.entries("intention").lastOrNull()
    var writing by rememberSaveable { mutableStateOf(current == null) }
    var want by rememberSaveable { mutableStateOf("") }
    var picture by rememberSaveable { mutableStateOf("") }
    var obstacle by rememberSaveable { mutableStateOf("") }
    var then by rememberSaveable { mutableStateOf("") }

    Page("Intention", "SPIRIT", onBack) {
        Label("Picture it, then plan for what gets in the way.", 19, Soft)
        Spacer(Modifier.height(10.dp))
        if (writing || current == null) {
            Field("What do you want?", want, lines = 2) { want = it }
            Field("Picture it done. How does it feel?", picture, lines = 2) { picture = it }
            Field("What in you might stop it?", obstacle, lines = 2) { obstacle = it }
            Field("If that happens, I will", then, lines = 2) { then = it }
            Pill("Set it", Violet) {
                if (want.isNotBlank()) {
                    val new = entry(today).put("want", want.trim()).put("picture", picture.trim())
                        .put("obstacle", obstacle.trim()).put("then", then.trim())
                    store.setEntries("intention", store.entries("intention") + new)
                    writing = false
                }
            }
        } else {
            Label(current.text("want"), 30, bold = true)
            if (current.text("picture").isNotEmpty()) Label(current.text("picture"), 20, italic = true)
            if (current.text("obstacle").isNotEmpty()) {
                Section("IF")
                Label(current.text("obstacle"), 22)
                Section("I WILL")
                Label(current.text("then"), 22)
            }
            Spacer(Modifier.height(16.dp))
            Label("Set ${short(current.date())}", 16, Soft)
            Pill("Write a new one", Soft) {
                want = ""
                picture = ""
                obstacle = ""
                then = ""
                writing = true
            }
        }
    }
}

@Composable
fun DebriefScreen(store: Store, today: LocalDate, onBack: () -> Unit) {
    val saved = store.entries("debriefs").lastOrNull { it.date() == today }
    var mood by rememberSaveable { mutableStateOf(saved?.text("mood") ?: "") }
    var good by rememberSaveable { mutableStateOf(saved?.text("good") ?: "") }
    var hard by rememberSaveable { mutableStateOf(saved?.text("hard") ?: "") }
    var showed by rememberSaveable { mutableStateOf(saved?.text("showed") ?: "") }
    var tomorrow by rememberSaveable { mutableStateOf(saved?.text("tomorrow") ?: "") }
    var closed by rememberSaveable { mutableStateOf(false) }
    val obstacle = store.entries("intention").lastOrNull()?.text("obstacle") ?: ""

    Page("Debrief", "SPIRIT", onBack) {
        Label("How was today?", 21)
        Chips(listOf("Rough", "Flat", "Okay", "Good", "Great"), mood, Violet) { mood = it }
        Spacer(Modifier.height(10.dp))
        Field("One good thing", good, lines = 2) { good = it }
        Field("One hard thing", hard, lines = 2) { hard = it }
        if (obstacle.isNotEmpty()) {
            Label("Did “$obstacle” show up?", 19)
            Chips(listOf("No", "Yes, I managed", "Yes, it won"), showed, Violet) { showed = it }
            Spacer(Modifier.height(10.dp))
        }
        Field("One thing for tomorrow", tomorrow, lines = 2) { tomorrow = it }
        Pill("Close the day", Violet) {
            val new = entry(today).put("mood", mood).put("good", good.trim()).put("hard", hard.trim())
                .put("showed", showed).put("tomorrow", tomorrow.trim())
            store.setEntries("debriefs", store.entries("debriefs").filter { it.date() != today } + new)
            closed = true
        }
        if (closed) Label("Saved. Rest well.", 22, Violet)
    }
}

@Composable
fun LookBackScreen(store: Store, today: LocalDate, onBack: () -> Unit) {
    var more by rememberSaveable { mutableStateOf(store.more) }
    var kept by rememberSaveable { mutableStateOf(false) }
    Page("Look back", "SPIRIT", onBack) {
        val week = store.entries("debriefs").filter { it.date() > today.minusDays(7) }.sortedBy { it.date() }
        if (week.isEmpty()) Label("Close a few days with the debrief and they show up here.", 20, Soft)
        listOf("good" to "GOOD", "hard" to "HARD", "tomorrow" to "FOR TOMORROW").forEach { (key, title) ->
            val lines = week.filter { it.text(key).isNotEmpty() }
            if (lines.isNotEmpty()) {
                Section(title)
                lines.forEach { Label("${short(it.date())} · ${it.text(key)}", 20) }
            }
        }
        Section("WHAT GOT IN THE WAY THIS WEEK?")
        val all = store.entries("obstacles")
        val thisWeek = all.filter { it.date() > today.minusDays(7) }
        thisWeek.lastOrNull()?.let { Label(it.getString("text"), 20) }
        var obstacle by rememberSaveable { mutableStateOf("") }
        Field("One honest line", obstacle, lines = 2) { obstacle = it }
        Pill("Note it", Violet) {
            if (obstacle.isNotBlank()) {
                // one a week; a second one replaces it
                store.setEntries("obstacles", all - thisWeek.toSet() + entry(today).put("text", obstacle.trim()))
                obstacle = ""
            }
        }
        Section("WHAT DO YOU WANT MORE OF?")
        Field("In your words", more, lines = 3) {
            more = it
            kept = false
        }
        Pill("Keep it", Violet) {
            store.more = more.trim()
            kept = true
        }
        if (kept) Label("Kept.", 20, Violet)
    }
}

/** Breathe, ground, or unload. Nothing typed here is ever saved. */
@Composable
fun SettleScreen(onBack: () -> Unit) {
    var tab by rememberSaveable { mutableStateOf("Breathe") }
    var sense by rememberSaveable { mutableStateOf(0) }
    // remember, not rememberSaveable: this is meant to be gone
    var text by remember { mutableStateOf("") }
    var gone by remember { mutableStateOf(false) }
    val senses = listOf(5 to "things you can see", 4 to "things you can feel", 3 to "things you can hear", 2 to "things you can smell", 1 to "thing you can taste")

    Page("Settle", "SPIRIT", onBack) {
        Chips(listOf("Breathe", "Ground", "Unload"), tab, Violet) { tab = it }
        Spacer(Modifier.height(16.dp))
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            when (tab) {
                "Breathe" -> {
                    StayAwake()
                    Breath(true)
                    Label("Breathe in for 4, out for 6.", 24)
                    Label("Follow the rings for a minute.", 18, Soft)
                }
                "Ground" -> if (sense < senses.size) {
                    Label("${senses[sense].first}", 80, Violet, bold = true)
                    Label(senses[sense].second, 26)
                    Spacer(Modifier.height(24.dp))
                    Pill("Next", Violet) { sense++ }
                } else {
                    Label("You're here.", 30)
                    Spacer(Modifier.height(24.dp))
                    Pill("Again", Soft) { sense = 0 }
                }
                else -> {
                    Field("Whatever is on your mind", text, lines = 8) {
                        text = it
                        gone = false
                    }
                    Pill("Let it go", Violet) {
                        text = ""
                        gone = true
                    }
                    Label(if (gone) "Gone." else "Nothing here is saved.", 18, Soft)
                }
            }
        }
        HorizontalDivider(color = Hair)
    }
}
