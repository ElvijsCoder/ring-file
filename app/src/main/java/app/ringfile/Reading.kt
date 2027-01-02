package app.ringfile

import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/** A line that stuck, and where it came from. */
data class Note(val date: String, val page: Int, val text: String)

data class Book(
    val id: Long,
    val title: String,
    val by: String,
    val kind: String,
    val page: Int = 0,
    val total: Int = 0,
    val cover: Int = 0,
    val queued: Boolean = false,
    /** The date it was finished, or empty. */
    val finished: String = "",
    val notes: List<Note> = emptyList(),
    /** Pages or lessons moved forward, per session. */
    val read: List<Pair<LocalDate, Int>> = emptyList(),
    val about: String = "",
    val idea: String = "",
    val recommend: String = "",
    /** Seconds on the reading timer, per session. */
    val time: List<Pair<LocalDate, Int>> = emptyList(),
) {
    val unit get() = if (kind == "Course") "lesson" else "page"
    val active get() = !queued && finished.isEmpty()
}

private fun JSONObject.text(key: String) = if (has(key)) getString(key) else ""
private fun JSONObject.items(key: String): List<JSONObject> =
    optJSONArray(key)?.let { a -> (0 until a.length()).map { a.getJSONObject(it) } } ?: emptyList()

/** Reads the shelf, including books saved by earlier versions. */
fun booksFrom(json: String): List<Book> = JSONArray(json).let { a ->
    (0 until a.length()).map { i ->
        val o = a.getJSONObject(i)
        Book(
            id = if (o.has("id")) o.getLong("id") else i + 1L,
            title = o.getString("title"),
            by = o.text("by"),
            kind = o.text("kind").ifEmpty { if (o.has("course") && o.getBoolean("course")) "Course" else "Book" },
            page = o.optInt("page"),
            total = o.optInt("total"),
            cover = o.optInt("cover"),
            queued = o.has("queued") && o.getBoolean("queued"),
            finished = o.text("finished"),
            notes = o.items("notes").map { Note(it.getString("d"), it.optInt("page"), it.getString("text")) },
            read = o.items("read").map { it.date() to it.getInt("n") },
            about = o.text("about"),
            idea = o.text("idea"),
            recommend = o.text("recommend"),
            time = o.items("time").map { it.date() to it.getInt("n") },
        )
    }
}

fun List<Book>.toJson(): String = JSONArray(
    map { b ->
        JSONObject().put("id", b.id).put("title", b.title).put("by", b.by).put("kind", b.kind).put("page", b.page)
            .put("total", b.total).put("cover", b.cover).put("queued", b.queued).put("finished", b.finished)
            .put("notes", JSONArray(b.notes.map { JSONObject().put("d", it.date).put("page", it.page).put("text", it.text) }))
            .put("read", JSONArray(b.read.map { entry(it.first).put("n", it.second) }))
            .put("about", b.about).put("idea", b.idea).put("recommend", b.recommend)
            .put("time", JSONArray(b.time.map { entry(it.first).put("n", it.second) }))
    }
).toString()
