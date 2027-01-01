package app.ringfile

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import org.json.JSONObject
import java.time.LocalDate

private fun JSONObject.limit(key: String): Double? = if (has(key)) getDouble(key) else null

@Composable
fun BloodScreen(store: Store, today: LocalDate, onBack: () -> Unit) {
    var name by rememberSaveable { mutableStateOf("") }
    var value by rememberSaveable { mutableStateOf("") }
    var low by rememberSaveable { mutableStateOf("") }
    var high by rememberSaveable { mutableStateOf("") }
    var date by rememberSaveable { mutableStateOf(today.toString()) }
    var focus by rememberSaveable { mutableStateOf("") }
    var problem by rememberSaveable { mutableStateOf("") }
    var removing by rememberSaveable { mutableStateOf("") }

    Page("Blood results", "BODY", onBack) {
        Label("Type in results with the lab's own ranges. The app does not diagnose; talk them through with your doctor.", 18, Soft)
        val all = store.entries("blood").sortedBy { it.date() }
        all.groupBy { it.getString("name") }.forEach { (test, results) ->
            val last = results.last()
            val v = last.getDouble("v")
            val out = outsideRange(v, last.limit("low"), last.limit("high"))
            Section(test.uppercase())
            Pair2(short(last.date()), clean(v), if (out) Rust else Green)
            val from = last.limit("low")?.let { clean(it) } ?: "…"
            val to = last.limit("high")?.let { clean(it) } ?: "…"
            Label("Lab range $from to $to" + if (out) " · outside it" else "", 16, if (out) Rust else Soft)
            if (results.size > 1) Label("Before: " + results.dropLast(1).takeLast(4).joinToString { "${clean(it.getDouble("v"))} (${short(it.date())})" }, 16, Soft)
            TextLink(if (removing == test) "Tap again to delete latest" else "Delete latest", if (removing == test) Rust else Soft) {
                if (removing == test) {
                    store.setEntries("blood", all.filter { it !== last })
                    removing = ""
                } else removing = test
            }
        }

        Section("ADD A RESULT")
        Field("Date of the test, year-month-day", date) { date = it }
        Field("What was measured", name) { name = it }
        Field("Result", value, number = true) { value = it }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            Field("Range from", low, Modifier.weight(1f), number = true) { low = it }
            Field("Range to", high, Modifier.weight(1f), number = true) { high = it }
        }
        if (problem.isNotEmpty()) Label(problem, 17, Rust)
        Pill("Save result", Rust) {
            val day = runCatching { LocalDate.parse(date.trim()) }.getOrNull()
            val v = number(value)
            problem = when {
                day == null -> "Write the date like 2027-01-01."
                name.isBlank() -> "Say what was measured."
                v == null -> "The result needs to be a number."
                else -> ""
            }
            if (day != null && v != null && name.isNotBlank()) {
                val item = entry(day).put("name", name.trim()).put("v", v)
                number(low)?.let { item.put("low", it) }
                number(high)?.let { item.put("high", it) }
                store.setEntries("blood", all + item)
                name = ""
                value = ""
                low = ""
                high = ""
            }
        }

        Section("FOCUS POINTS")
        Label("Up to 3, agreed with your doctor. Each becomes a daily Body habit.", 18, Soft)
        store.focus.sorted().forEach { point ->
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Label(point, 22, modifier = Modifier.weight(1f), bold = true)
                TextLink("Remove", Soft) { store.focus = store.focus - point }
            }
        }
        if (store.focus.size < 3) {
            Spacer(Modifier.height(8.dp))
            Field("New focus, for example Vitamin D with lunch", focus) { focus = it }
            Pill("Add focus", Green) {
                if (focus.isNotBlank()) {
                    store.focus = store.focus + focus.trim()
                    focus = ""
                }
            }
        }
    }
}
