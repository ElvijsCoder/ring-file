package app.ringfile

import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.platform.LocalContext
import kotlinx.coroutines.launch
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import org.json.JSONArray
import org.json.JSONObject

data class Book(val title: String, val by: String, val course: Boolean, val page: Int, val total: Int, val cover: Int = 0) {
    val finished get() = total > 0 && page >= total
    val unit get() = if (course) "lesson" else "page"
}

fun booksFrom(json: String): List<Book> = JSONArray(json).let { a ->
    (0 until a.length()).map { a.getJSONObject(it) }
        .map { Book(it.getString("title"), it.getString("by"), it.getBoolean("course"), it.getInt("page"), it.getInt("total"), it.optInt("cover")) }
}

fun List<Book>.toJson(): String = JSONArray(
    map { JSONObject().put("title", it.title).put("by", it.by).put("course", it.course).put("page", it.page).put("total", it.total).put("cover", it.cover) }
).toString()

/** The shelf. [onRead] is called when a page moves forward, which ticks Learn. */
@Composable
fun ReadingScreen(books: List<Book>, save: (List<Book>) -> Unit, onRead: () -> Unit, onBack: () -> Unit) {
    var adding by rememberSaveable { mutableStateOf(false) }
    var open by rememberSaveable { mutableStateOf(-1) }
    var typed by rememberSaveable { mutableStateOf("") }
    var removing by rememberSaveable { mutableStateOf(false) }
    var title by rememberSaveable { mutableStateOf("") }
    var by by rememberSaveable { mutableStateOf("") }
    var total by rememberSaveable { mutableStateOf("") }
    var kind by rememberSaveable { mutableStateOf("Book") }
    var note by rememberSaveable { mutableStateOf("") }
    var cover by rememberSaveable { mutableStateOf(0) }
    var busy by remember { mutableStateOf(false) }
    var status by rememberSaveable { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    val dir = LocalContext.current.filesDir

    fun search(forTitle: String, forBy: String, use: (Found) -> Unit) {
        busy = true
        status = "Looking…"
        scope.launch {
            lookUp(forTitle, forBy, dir).fold(
                { found ->
                    if (found == null) status = "No match. Type the details yourself."
                    else {
                        status = if (found.cover > 0) "" else "Found it, but there's no cover."
                        use(found)
                    }
                },
                { status = "Couldn't reach Open Library. Check your connection." },
            )
            busy = false
        }
    }

    Column(
        Modifier.fillMaxSize().background(Paper).safeDrawingPadding()
            .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
    ) {
        Stamp("‹ TODAY", Rust, Modifier.clickable(onClick = onBack).padding(vertical = 12.dp))
        Label("Learn", 44)
        if (note.isNotEmpty()) Label(note, 20, Green, italic = true)
        Spacer(Modifier.height(8.dp))

        if (books.isEmpty() && !adding) Label("Your shelf is empty. Add what you're reading.", 20, Soft)
        // unfinished first, finished at the bottom
        books.withIndex().sortedBy { it.value.finished }.forEach { (n, book) ->
            HorizontalDivider(color = Hair)
            Column(
                Modifier.fillMaxWidth().clickable {
                    open = if (open == n) -1 else n
                    typed = book.page.toString()
                    removing = false
                    status = ""
                }.padding(vertical = 12.dp),
            ) {
                Cover(book.cover, Modifier.height(120.dp).padding(bottom = 8.dp))
                Label(book.title, 25, bold = true)
                if (book.by.isNotEmpty()) Label(book.by, 18, Soft, italic = true)
                Label(
                    if (book.finished) "Finished" else "${book.unit.replaceFirstChar { it.uppercase() }} ${book.page}" + if (book.total > 0) " of ${book.total}" else "",
                    18, if (book.finished) Green else Soft,
                )
                if (book.total > 0) LinearProgressIndicator(
                    progress = { book.page.toFloat() / book.total },
                    modifier = Modifier.fillMaxWidth().padding(top = 6.dp),
                    color = Olive, trackColor = Hair,
                    gapSize = 0.dp, drawStopIndicator = {},
                )
            }
            if (open == n) {
                Field("I'm now on ${book.unit}", typed, number = true) { typed = it }
                Pill("Save", Rust) {
                    val page = newPage(typed, book.page, book.total)
                    save(books.mapIndexed { i, b -> if (i == n) b.copy(page = page) else b })
                    if (page > book.page) {
                        onRead()
                        note = "${page - book.page} ${book.unit}${if (page - book.page == 1) "" else "s"} on. Learn is on the tree."
                    } else note = ""
                    open = -1
                }
                if (!book.course) {
                    TextLink(if (busy) "Looking…" else "Look up cover", Rust) {
                        // keeps what you typed; only fills what is missing
                        if (!busy) search(book.title, book.by) { f ->
                            save(books.mapIndexed { i, b ->
                                if (i == n) b.copy(cover = f.cover, by = b.by.ifBlank { f.by }, total = if (b.total > 0) b.total else f.pages) else b
                            })
                        }
                    }
                    if (status.isNotEmpty()) Label(status, 17, Soft)
                }
                TextLink(if (removing) "Tap again to remove" else "Remove from shelf", if (removing) Rust else Soft) {
                    if (removing) {
                        save(books.filterIndexed { i, _ -> i != n })
                        open = -1
                    }
                    removing = !removing
                }
            }
        }
        HorizontalDivider(color = Hair)
        Spacer(Modifier.height(16.dp))

        if (adding) {
            Chips(listOf("Book", "Course"), kind) { kind = it }
            Field("Title", title) {
                title = it
                cover = 0
            }
            Field(if (kind == "Book") "Author" else "From whom", by) { by = it }
            if (kind == "Book") {
                Pill(if (busy) "Looking…" else "Look up", Green) {
                    if (!busy && title.isNotBlank()) search(title, by) { f ->
                        title = f.title
                        by = f.by.ifBlank { by }
                        if (f.pages > 0) total = f.pages.toString()
                        cover = f.cover
                    }
                }
                if (status.isNotEmpty()) Label(status, 17, Soft)
                Cover(cover, Modifier.height(140.dp).padding(vertical = 8.dp))
            }
            Field(if (kind == "Book") "Pages" else "Lessons", total, number = true) { total = it }
            Pill("Add to shelf", Rust) {
                if (title.isNotBlank()) {
                    save(books + Book(title.trim(), by.trim(), kind == "Course", 0, total.toIntOrNull()?.coerceAtLeast(0) ?: 0, if (kind == "Book") cover else 0))
                    cover = 0
                    status = ""
                    title = ""
                    by = ""
                    total = ""
                    adding = false
                }
            }
            TextLink("Cancel", Soft) { adding = false }
        } else {
            Pill("Add a book or course", Rust) {
                adding = true
                open = -1
                status = ""
            }
            Spacer(Modifier.height(10.dp))
            Pill("I learned something else today", Soft) {
                onRead()
                note = "Learn is on the tree."
            }
        }
        Spacer(Modifier.height(24.dp))
    }
}

@Composable
private fun Field(name: String, value: String, number: Boolean = false, onChange: (String) -> Unit) {
    Label(name, 17, Soft)
    BasicTextField(
        value, onChange,
        Modifier.fillMaxWidth().padding(top = 4.dp, bottom = 12.dp).border(1.dp, Hair).padding(12.dp)
            .semantics { contentDescription = name },
        textStyle = TextStyle(color = Ink, fontFamily = Serif, fontSize = 22.sp),
        singleLine = true,
        keyboardOptions = if (number) KeyboardOptions(keyboardType = KeyboardType.Number) else KeyboardOptions.Default,
    )
}
