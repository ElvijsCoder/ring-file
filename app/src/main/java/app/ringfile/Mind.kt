package app.ringfile

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.requiredWidth
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.time.LocalDate

private const val SESSION = 300

/** Books, courses and curiosities. [onRead] ticks Learn. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MindScreen(store: Store, today: LocalDate, active: Boolean, onRead: () -> Unit, onBack: () -> Unit) {
    var view by rememberSaveable { mutableStateOf("shelf") }
    var note by rememberSaveable { mutableStateOf("") }
    var shown by rememberSaveable { mutableStateOf(0L) }
    val books = store.books
    val current = books.firstOrNull { it.id == store.current && it.active } ?: books.firstOrNull { it.active }

    fun change(id: Long, edit: (Book) -> Book) {
        store.books = store.books.map { if (it.id == id) edit(it) else it }
    }
    val shelf = { view = "shelf" }
    var readFull by rememberSaveable { mutableStateOf(false) }
    BackHandler(view != "shelf", shelf)

    when {
        view == "add" -> AddBook(store, shelf)
        view == "read" && current != null -> ReadNow(store, today, active, current, onDone = { spent ->
            readFull = spent >= SESSION
            change(current.id) { b -> b.copy(time = b.time + (today to spent)) }
            view = "log"
        }, onBack = shelf)
        view == "log" && current != null -> Page("Where to?", "MIND", shelf) {
            var page by rememberSaveable { mutableStateOf(current.page.toString()) }
            var line by rememberSaveable { mutableStateOf("") }
            Label(current.title, 22, Soft, italic = true)
            Spacer(Modifier.height(8.dp))
            Field("I'm now on ${current.unit}", page, number = true) { page = it }
            Field("Anything that stuck? (optional)", line, lines = 3) { line = it }
            Pill("Save", Rust) {
                val now = newPage(page, current.page, current.total)
                change(current.id) { b ->
                    b.copy(
                        page = now,
                        read = if (now > b.page) b.read + (today to now - b.page) else b.read,
                        notes = if (line.isBlank()) b.notes else b.notes + Note(today.toString(), now, line.trim()),
                    )
                }
                // five minutes of reading, or moving forward, counts
                if (readFull || now > current.page) {
                    onRead()
                    note = "Saved. Learn is on the tree."
                } else note = "Saved. Five minutes or a ${current.unit} further ticks Learn."
                readFull = false
                view = if (current.total > 0 && now >= current.total) "finish" else "shelf"
            }
        }
        view == "finish" && current != null -> Page("Finished", "MIND", shelf) {
            var about by rememberSaveable { mutableStateOf("") }
            var idea by rememberSaveable { mutableStateOf("") }
            var recommend by rememberSaveable { mutableStateOf("") }
            Label(current.title, 24, bold = true)
            Spacer(Modifier.height(8.dp))
            Field("What was it about?", about, lines = 3) { about = it }
            Field("One idea to keep", idea, lines = 3) { idea = it }
            Label("Would you recommend it?", 17, Soft)
            Chips(listOf("Yes", "Maybe", "No"), recommend) { recommend = it }
            Spacer(Modifier.height(8.dp))
            Pill("Put it on the shelf", Rust) {
                change(current.id) { it.copy(finished = today.toString(), about = about.trim(), idea = idea.trim(), recommend = recommend) }
                note = "${current.title} is on the shelf."
                view = "shelf"
            }
        }
        view == "learned" -> Page("Learned", "MIND", shelf) {
            var what by rememberSaveable { mutableStateOf("") }
            var empty by rememberSaveable { mutableStateOf(false) }
            Field("What did you learn?", what, lines = 3) {
                what = it
                empty = false
            }
            if (empty) Label("A few words first.", 18, Rust)
            Pill("Save", Rust) {
                if (what.isBlank()) empty = true
                else {
                    store.setEntries("learned", store.entries("learned") + entry(today).put("text", what.trim()))
                    onRead()
                    note = "Saved. Learn is on the tree."
                    view = "shelf"
                }
            }
        }
        else -> Page("Mind", "TODAY", onBack) {
            if (note.isNotEmpty()) Label(note, 20, Green, italic = true)
            if (current == null) Label("Nothing on the go. Add what you want to read or learn.", 20, Soft)
            else Current(store, today, current, { view = it; note = ""; readFull = false }, ::change)

            val others = books.filter { it.active && it.id != current?.id }
            if (others.isNotEmpty()) {
                Section("ALSO ON THE GO")
                others.forEach { b -> Entry(b.title, "${b.unit} ${b.page} · tap to switch to it") { store.current = b.id } }
            }
            val queue = books.filter { it.queued }
            if (queue.isNotEmpty()) {
                Section("UP NEXT")
                queue.forEach { b ->
                    Entry(b.title, "${b.kind}${if (b.by.isNotEmpty()) " · ${b.by}" else ""} · tap to start") {
                        change(b.id) { it.copy(queued = false) }
                        store.current = b.id
                    }
                }
            }
            val done = books.filter { it.finished.isNotEmpty() }
            if (done.isNotEmpty()) {
                Section("SHELF")
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    done.forEach { b -> Spine(b) { shown = if (shown == b.id) 0L else b.id } }
                }
                done.firstOrNull { it.id == shown }?.let { b ->
                    Spacer(Modifier.height(10.dp))
                    Label(b.title, 22, bold = true)
                    Label("Finished ${short(LocalDate.parse(b.finished))}" + if (b.recommend.isNotEmpty()) " · recommend: ${b.recommend}" else "", 17, Soft)
                    if (b.about.isNotEmpty()) Label(b.about, 19)
                    if (b.idea.isNotEmpty()) Label("Idea to keep: ${b.idea}", 19)
                    if (b.time.isNotEmpty()) Label("Read in ${span(b.time.sumOf { it.second })}", 17, Soft)
                    b.notes.forEach { Label("${b.unit} ${it.page}: ${it.text}", 17, Soft) }
                    TextLink("Read it again", Rust) {
                        change(b.id) { it.copy(finished = "", page = 0, time = emptyList()) }
                        store.current = b.id
                        shown = 0L
                    }
                }
            }
            Spacer(Modifier.height(18.dp))
            Pill("Add something", if (current == null) Rust else Soft) {
                note = ""
                view = "add"
            }
            Pill("I learned something else today", Soft) {
                note = ""
                view = "learned"
            }
            val learned = store.entries("learned").reversed()
            if (learned.isNotEmpty()) {
                Section("THINGS I LEARNED")
                learned.forEach { Label("${short(it.date())} · ${it.getString("text")}", 20) }
            }
        }
    }
}

@Composable
private fun Current(store: Store, today: LocalDate, book: Book, show: (String) -> Unit, change: (Long, (Book) -> Book) -> Unit) {
    val scope = rememberCoroutineScope()
    val dir = LocalContext.current.filesDir
    var status by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var removing by rememberSaveable { mutableStateOf(0L) }

    Spacer(Modifier.height(8.dp))
    Cover(book.cover, Modifier.height(150.dp).padding(bottom = 8.dp))
    Label(book.title, 27, bold = true)
    if (book.by.isNotEmpty()) Label(book.by, 19, Soft, italic = true)
    Label("${book.unit.replaceFirstChar { it.uppercase() }} ${book.page}" + if (book.total > 0) " of ${book.total}" else "", 19, Soft)
    val filled = remember(book.id) { Animatable(0f) }
    LaunchedEffect(book.id, book.page, book.total) {
        if (book.total > 0) filled.animateTo(book.page.toFloat() / book.total, tween(800))
    }
    if (book.total > 0) LinearProgressIndicator(
        progress = { filled.value },
        modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
        color = Olive, trackColor = Hair,
        gapSize = 0.dp, drawStopIndicator = {},
    )
    val week = book.read.filter { it.first > today.minusDays(7) }.sumOf { it.second }
    val end = finishBy(today, book.total - book.page, book.read)
    if (week > 0) Label("$week ${book.unit}s this week" + if (end != null) " · about done by ${short(end)}" else "", 17, Soft)
    val spent = book.time.filter { it.first > today.minusDays(7) }.sumOf { it.second }
    if (spent >= 60) Label("${span(spent)} reading this week", 17, Soft)
    Spacer(Modifier.height(8.dp))
    Pill("Read", Olive) { show("read") }
    Pill("Log ${book.unit}s", Rust) { show("log") }
    TextLink("I finished it", Green) { show("finish") }
    Row(horizontalArrangement = Arrangement.spacedBy(22.dp)) {
        TextLink("Pause it", Soft) {
            change(book.id) { it.copy(queued = true) }
        }
        if (book.kind == "Book" && book.cover == 0) TextLink(if (busy) "Looking…" else "Find cover", Soft) {
            if (!busy) {
                busy = true
                status = "Looking…"
                scope.launch {
                    val result = lookUp(book.title, book.by, dir)
                    val found = result.getOrNull()
                    status = when {
                        result.isFailure -> "Couldn't reach Open Library."
                        found == null || found.cover == 0 -> "No cover found."
                        else -> ""
                    }
                    // keeps what you typed; only fills what is missing
                    if (found != null) change(book.id) { b ->
                        b.copy(cover = found.cover, by = b.by.ifBlank { found.by }, total = if (b.total > 0) b.total else found.pages)
                    }
                    busy = false
                }
            }
        }
        TextLink(if (removing == book.id) "Tap again to remove" else "Remove", if (removing == book.id) Rust else Soft) {
            if (removing == book.id) store.books = store.books.filter { it.id != book.id }
            removing = if (removing == book.id) 0L else book.id
        }
    }
    if (status.isNotEmpty()) Label(status, 17, Soft)
}

/** Recall first when it's due, then an open timer for as long as you read. */
@Composable
private fun ReadNow(store: Store, today: LocalDate, active: Boolean, book: Book, onDone: (Int) -> Unit, onBack: () -> Unit) {
    var started by rememberSaveable { mutableStateOf(0L) }
    var seconds by rememberSaveable { mutableStateOf(0) }
    var reveal by rememberSaveable { mutableStateOf(false) }
    var skipped by rememberSaveable { mutableStateOf(false) }
    // fixed for this visit, so the question doesn't vanish when its date is saved
    val due = remember { recallDue(store.lastRecall, today) }
    val recall = remember { book.notes.filter { it.date != today.toString() }.randomOrNull() }

    LaunchedEffect(started, active) {
        while (started > 0 && active) {
            seconds = ((System.currentTimeMillis() - started) / 1000).toInt()
            delay(1000)
        }
    }
    if (started > 0) StayAwake()

    Page("Read", "MIND", onBack) {
        Label(book.title, 22, Soft, italic = true)
        if (due && recall != null && !skipped && started == 0L) {
            Section("BEFORE YOU START")
            Label("From ${book.unit} ${recall.page}: what stayed with you?", 24)
            if (reveal) {
                Label("“${recall.text}”", 22, italic = true)
                Pill("Carry on", Rust) {
                    store.lastRecall = today
                    skipped = true
                }
            } else {
                Pill("Show my line", Olive) { reveal = true }
                TextLink("Skip", Soft) { skipped = true }
            }
        } else {
            Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
                Spacer(Modifier.height(20.dp))
                if (started == 0L) Label(
                    if (book.page > 0) "Start from ${book.unit} ${book.page}" else "Start from the beginning", 28, bold = true,
                )
                Canvas(Modifier.size(220.dp)) {
                    val width = 10.dp.toPx()
                    val inset = Offset(width, width)
                    val box = Size(size.width - width * 2, size.height - width * 2)
                    drawCircle(Hair, size.minDimension / 2 - width, style = Stroke(width))
                    drawArc(
                        Olive, -90f, 360f * (seconds % 60) / 60f, false,
                        inset, box, style = Stroke(width, cap = StrokeCap.Round),
                    )
                }
                Label("%d:%02d".format(seconds / 60, seconds % 60), 44, bold = true)
                Label(
                    if (started > 0) "Put the phone down. Read as long as you like." else "Book open, then press start.",
                    18, Soft,
                )
                Spacer(Modifier.height(16.dp))
            }
            if (started == 0L) Pill("Start", Olive) { started = System.currentTimeMillis() }
            // ponytail: a timer left running counts six hours at most
            else Pill("I'm done reading", Rust) { onDone(((System.currentTimeMillis() - started) / 1000).coerceAtMost(21_600L).toInt()) }
        }
    }
}

@Composable
private fun Spine(book: Book, onClick: () -> Unit) {
    val color = listOf(Clay, Violet, Olive, Rust, Green)[(book.id % 5).toInt()]
    Box(Modifier.width(36.dp).height(150.dp).background(color).clickable(onClick = onClick), contentAlignment = Alignment.Center) {
        Text(
            book.title, Modifier.requiredWidth(138.dp).rotate(-90f),
            color = Paper, fontSize = 16.sp, fontFamily = Serif, maxLines = 1, overflow = TextOverflow.Ellipsis,
        )
    }
}

@Composable
private fun AddBook(store: Store, onBack: () -> Unit) {
    var kind by rememberSaveable { mutableStateOf("Book") }
    var title by rememberSaveable { mutableStateOf("") }
    var by by rememberSaveable { mutableStateOf("") }
    var total by rememberSaveable { mutableStateOf("") }
    var at by rememberSaveable { mutableStateOf("") }
    var cover by rememberSaveable { mutableStateOf(0) }
    var status by rememberSaveable { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    val scope = rememberCoroutineScope()
    val dir = LocalContext.current.filesDir

    fun add(queued: Boolean) {
        if (title.isBlank()) {
            status = "It needs a title."
            return
        }
        val book = Book(
            System.currentTimeMillis(), title.trim(), by.trim(), kind,
            page = newPage(at, 0, total.toIntOrNull()?.coerceAtLeast(0) ?: 0),
            total = total.toIntOrNull()?.coerceAtLeast(0) ?: 0, cover = if (kind == "Book") cover else 0, queued = queued,
        )
        store.books = store.books + book
        if (!queued) store.current = book.id
        onBack()
    }

    Page("Add", "MIND", onBack) {
        Chips(listOf("Book", "Course"), kind) { kind = it }
        Spacer(Modifier.height(10.dp))
        Field("Title", title) {
            title = it
            cover = 0
        }
        Field(if (kind == "Book") "Author" else "From whom", by) { by = it }
        if (kind == "Book") {
            Pill(if (busy) "Looking…" else "Look up", Green) {
                if (!busy && title.isNotBlank()) {
                    busy = true
                    status = "Looking…"
                    scope.launch {
                        val result = lookUp(title, by, dir)
                        val found = result.getOrNull()
                        if (found != null) {
                            title = found.title
                            by = found.by.ifBlank { by }
                            if (found.pages > 0) total = found.pages.toString()
                            cover = found.cover
                        }
                        status = when {
                            result.isFailure -> "Couldn't reach Open Library. Check your connection."
                            found == null -> "No match. Type the details yourself."
                            found.cover == 0 -> "Found it, but there's no cover."
                            else -> ""
                        }
                        busy = false
                    }
                }
            }
            Cover(cover, Modifier.height(140.dp).padding(vertical = 8.dp))
        }
        if (status.isNotEmpty()) Label(status, 17, Soft)
        Field(if (kind == "Course") "Lessons, if known" else "Pages, if known", total, number = true) { total = it }
        Field("Already on ${if (kind == "Course") "lesson" else "page"} (leave empty if new)", at, number = true) { at = it }
        Pill("Start it now", Rust) { add(false) }
        Pill("Add to Up next", Soft) { add(true) }
        HorizontalDivider(color = Hair)
    }
}
