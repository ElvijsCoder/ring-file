package app.ringfile

import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import java.io.File
import java.time.LocalDate
import java.time.temporal.ChronoUnit

private val Tape = listOf("waist" to "Waist", "chest" to "Chest", "hips" to "Hips", "arm" to "Upper arm", "thigh" to "Thigh")

@Composable
fun MeasureScreen(store: Store, today: LocalDate, onBack: () -> Unit) {
    var kg by rememberSaveable { mutableStateOf("") }
    var height by rememberSaveable { mutableStateOf(if (store.height > 0) clean(store.height) else "") }
    var tape by rememberSaveable { mutableStateOf(List(Tape.size) { "" }.joinToString("|")) }

    Page("Measurements", "BODY", onBack) {
        Section("WEIGHT")
        val weights = store.entries("weight").sortedBy { it.date() }
        val points = weights.map { it.date() to it.getDouble("v") }
        val average = weekAverage(points, today)
        if (average != null) Pair2("7-day average", "${"%.1f".format(average)} kg")
        if (points.isNotEmpty()) {
            Pair2("Latest, ${short(points.last().first)}", "${clean(points.last().second)} kg")
            if (points.size > 1) {
                Pair2("Since ${short(points.first().first)}", "%+.1f kg".format(points.last().second - points.first().second))
                Line(points.map { it.second }, "Weight")
            }
        }
        Label("Sunday mornings are best.", 16, Soft, italic = true)
        Field("Weight, kg", kg, number = true) { kg = it }
        Pill("Save weight", Rust) {
            number(kg)?.takeIf { it > 0 }?.let { v ->
                // one weight a day; a second one replaces the first
                store.setEntries("weight", weights.filter { it.date() != today } + entry(today).put("v", v))
                kg = ""
            }
        }
        if (points.lastOrNull()?.first == today) TextLink("Remove today's weight", Soft) {
            store.setEntries("weight", weights.filter { it.date() != today })
        }

        Section("TAPE")
        val taken = store.entries("tape").sortedBy { it.date() }
        val last = taken.lastOrNull()
        Label(
            when {
                last == null -> "Measure now, then every 4 weeks."
                ChronoUnit.DAYS.between(last.date(), today) >= 28 -> "Due: the last one was ${short(last.date())}."
                else -> "Next around ${short(last.date().plusWeeks(4))}."
            },
            18, Soft,
        )
        Tape.forEach { (key, name) ->
            val now = taken.lastOrNull { it.has(key) }?.getDouble(key)
            val start = taken.firstOrNull { it.has(key) }?.getDouble(key)
            if (now != null && start != null) Pair2(name, "${clean(now)} cm" + if (now != start) "  (%+.1f)".format(now - start) else "")
        }
        val waists = taken.filter { it.has("waist") }.map { it.getDouble("waist") }
        if (waists.size > 1) {
            Label("Waist", 17, Soft)
            Line(waists, "Waist")
        }
        val waist = taken.lastOrNull { it.has("waist") }?.getDouble("waist")
        val ratio = waist?.let { waistToHeight(it, store.height) }
        if (ratio != null) Pair2("Waist to height (aim under 0.50)", "%.2f".format(ratio), if (ratio < 0.5) Green else Rust)
        Spacer(Modifier.height(8.dp))
        val values = tape.split("|")
        Tape.forEachIndexed { n, (_, name) ->
            Field("$name, cm", values[n], number = true) { typed ->
                tape = values.toMutableList().also { it[n] = typed.replace("|", "") }.joinToString("|")
            }
        }
        Field("Your height, cm", height, number = true) { height = it }
        Pill("Save measurements", Rust) {
            number(height)?.let { store.height = it }
            // add to today's entry if there already is one
            val now = taken.lastOrNull { it.date() == today } ?: entry(today)
            var any = false
            Tape.forEachIndexed { n, (key, _) ->
                number(values[n])?.takeIf { it > 0 }?.let {
                    now.put(key, it)
                    any = true
                }
            }
            if (any) {
                store.setEntries("tape", taken.filter { it.date() != today } + now)
                tape = List(Tape.size) { "" }.joinToString("|")
            }
        }

        Photos(store, today)
    }
}

/** A plain line of the values, oldest to newest. */
@Composable
fun Line(values: List<Double>, what: String) {
    val low = values.min()
    val span = (values.max() - low).coerceAtLeast(1.0)
    Canvas(Modifier.fillMaxWidth().height(90.dp).padding(vertical = 8.dp).semantics { contentDescription = "$what over time" }) {
        val points = values.mapIndexed { i, v ->
            Offset(size.width * i / (values.size - 1), size.height - (size.height * ((v - low) / span)).toFloat())
        }
        points.zipWithNext { a, b -> drawLine(Clay, a, b, 2.dp.toPx()) }
        drawCircle(Clay, 4.dp.toPx(), points.last())
    }
}

/** Reads a saved photo small enough to show, the right way up. */
private fun load(file: File): Bitmap? = runCatching {
    ImageDecoder.decodeBitmap(ImageDecoder.createSource(file)) { decoder, info, _ ->
        decoder.setTargetSampleSize((maxOf(info.size.width, info.size.height) / 900).coerceAtLeast(1))
    }
}.getOrNull()

/** Progress photos stay in the app's own storage and are never exported. */
@Composable
private fun Photos(store: Store, today: LocalDate) {
    val context = LocalContext.current
    var removing by rememberSaveable { mutableStateOf("") }
    val photos = store.entries("photos").sortedBy { it.date() }
    val pick = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) runCatching {
            val name = "photo-${System.currentTimeMillis()}.jpg"
            // shrunk to what a screen can show, which also keeps backups small
            val small = ImageDecoder.decodeBitmap(ImageDecoder.createSource(context.contentResolver, uri)) { decoder, info, _ ->
                decoder.setTargetSampleSize((maxOf(info.size.width, info.size.height) / 1600).coerceAtLeast(1))
                decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
            }
            File(context.filesDir, name).outputStream().use { small.compress(Bitmap.CompressFormat.JPEG, 85, it) }
            store.setEntries("photos", store.entries("photos") + entry(today).put("file", name))
        }
    }

    Section("PHOTOS")
    Label("Same place, same light, every 4 weeks. They stay inside the app.", 18, Soft)
    // first beside latest, then the rest
    if (photos.size > 1) Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        listOf(photos.first(), photos.last()).forEach { p ->
            Column(Modifier.weight(1f)) {
                Photo(context.filesDir, p.getString("file"))
                Label(short(p.date()), 17, Soft)
            }
        }
    }
    photos.asReversed().forEach { p ->
        val name = p.getString("file")
        Spacer(Modifier.height(8.dp))
        if (photos.size == 1) Photo(context.filesDir, name)
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            Label(short(p.date()), 20, modifier = Modifier.padding(vertical = 12.dp))
            TextLink(if (removing == name) "Tap again to delete" else "Delete", if (removing == name) Rust else Soft) {
                if (removing == name) {
                    File(context.filesDir, name).delete()
                    store.setEntries("photos", photos.filter { it.getString("file") != name })
                    removing = ""
                } else removing = name
            }
        }
    }
    Pill("Add photo", Rust) { pick.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) }
}

@Composable
private fun Photo(dir: File, name: String) {
    val image = remember(name) { load(File(dir, name))?.asImageBitmap() }
    if (image != null) Image(image, "Progress photo", Modifier.fillMaxWidth().aspectRatio(3f / 4f), contentScale = ContentScale.Crop)
}
