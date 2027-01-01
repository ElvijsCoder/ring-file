package app.ringfile

import android.content.Context
import android.content.SharedPreferences
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import org.json.JSONArray
import org.json.JSONObject
import java.time.LocalDate

/**
 * Everything kept on the phone. Reading anything subscribes the screen, writing redraws it.
 * ponytail: SharedPreferences with JSON lists; move to Room if a list ever gets slow.
 */
class Store(context: Context) {
    private var version by mutableStateOf(0)
    private val days = context.getSharedPreferences("days", Context.MODE_PRIVATE)
    private val training = context.getSharedPreferences("training", Context.MODE_PRIVATE)
    private val body = context.getSharedPreferences("body", Context.MODE_PRIVATE)

    private fun <T> read(value: () -> T): T {
        version
        return value()
    }

    private fun write(prefs: SharedPreferences, change: SharedPreferences.Editor.() -> Unit) {
        val editor = prefs.edit()
        editor.change()
        editor.apply()
        version++
    }

    // days
    fun done(d: LocalDate): Set<String> = read { days.getStringSet(d.toString(), null)?.toSet() ?: emptySet() }
    fun toggle(d: LocalDate, id: String) {
        val now = done(d)
        write(days) { putStringSet(d.toString(), if (id in now) now - id else now + id) }
    }
    fun mark(d: LocalDate, id: String) {
        if (id !in done(d)) toggle(d, id)
    }
    /** The first day. Call [begin] once before drawing. */
    val first: LocalDate get() = read { days.getString("start", null)?.let(LocalDate::parse) ?: LocalDate.now() }
    fun begin(today: LocalDate) {
        if (days.getString("start", null) == null) write(days) { putString("start", today.toString()) }
    }
    var sound: String
        get() = read { days.getString("sound", null) ?: "Rain" }
        set(v) = write(days) { putString("sound", v) }
    /** True the first time it is asked on a given day, for the tree's growth. */
    fun firstLookToday(today: LocalDate): Boolean {
        if (days.getString("grown", null) == today.toString()) return false
        days.edit().putString("grown", today.toString()).apply()
        return true
    }

    // mind
    private val shelf = context.getSharedPreferences("books", Context.MODE_PRIVATE)
    var books: List<Book>
        get() = read { booksFrom(shelf.getString("list", null) ?: "[]") }
        set(v) = write(shelf) { putString("list", v.toJson()) }
    var current: Long
        get() = read { shelf.getLong("current", 0L) }
        set(v) = write(shelf) { putLong("current", v) }
    var lastRecall: LocalDate?
        get() = read { shelf.getString("recall", null)?.let(LocalDate::parse) }
        set(v) = write(shelf) { putString("recall", v?.toString()) }

    // spirit
    private val spirit = context.getSharedPreferences("spirit", Context.MODE_PRIVATE)
    var more: String
        get() = read { spirit.getString("more", null) ?: "" }
        set(v) = write(spirit) { putString("more", v) }

    // training
    fun target(moveId: String): Int = read { training.getInt(moveId, Moves.getValue(moveId).start) }
    fun setTarget(moveId: String, value: Int) = write(training) { putInt(moveId, value) }
    fun level(slot: String): Int = read { training.getInt("level:$slot", Slots.getValue(slot).start) }
    fun setLevel(slot: String, value: Int) = write(training) { putInt("level:$slot", value) }
    fun down(slot: String): Int = read { training.getInt("down:$slot", 0) }
    fun setDown(slot: String, value: Int) = write(training) { putInt("down:$slot", value.coerceAtLeast(0)) }
    var tested: Boolean
        get() = read { training.getBoolean("tested", false) }
        set(v) = write(training) { putBoolean("tested", v) }
    var blockStart: LocalDate
        get() = read { training.getString("block", null)?.let(LocalDate::parse) } ?: first
        set(v) = write(training) { putString("block", v.toString()) }

    // lists
    private fun list(prefs: SharedPreferences, key: String): List<JSONObject> = read {
        val a = JSONArray(prefs.getString(key, null) ?: "[]")
        (0 until a.length()).map { a.getJSONObject(it) }
    }
    private fun save(prefs: SharedPreferences, key: String, items: List<JSONObject>) =
        write(prefs) { putString(key, JSONArray(items).toString()) }

    var sessions: List<JSONObject>
        get() = list(training, "log")
        set(v) = save(training, "log", v)
    /** weight, tape, photos, blood, walk: each entry has a date under "d". */
    fun entries(key: String): List<JSONObject> = list(prefsFor(key), key)
    fun setEntries(key: String, items: List<JSONObject>) = save(prefsFor(key), key, items)
    private fun prefsFor(key: String) = if (key in setOf("intention", "debriefs", "sits")) spirit else body

    var height: Double
        get() = read { body.getFloat("height", 0f).toDouble() }
        set(v) = write(body) { putFloat("height", v.toFloat()) }
    var focus: Set<String>
        get() = read { body.getStringSet("focus", null)?.toSet() ?: emptySet() }
        set(v) = write(body) { putStringSet("focus", v) }
    fun protein(d: LocalDate): Boolean = read { body.getBoolean("protein:$d", false) }
    fun setProtein(d: LocalDate, yes: Boolean) = write(body) { putBoolean("protein:$d", yes) }

    // what counts for each day and area
    fun habits(d: LocalDate): List<String> =
        listOfNotNull("learn", "med", "water", "ex".takeIf { isWorkoutDay(d) }) + focus.sorted().map { "focus:$it" }
    fun bodyIds(): Set<String> = setOf("water", "ex") + focus.map { "focus:$it" }
}

fun JSONObject.date(): LocalDate = LocalDate.parse(getString("d"))
fun entry(d: LocalDate): JSONObject = JSONObject().put("d", d.toString())
