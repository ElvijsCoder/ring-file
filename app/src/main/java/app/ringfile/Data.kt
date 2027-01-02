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
        get() = read { days.getString("sound", null) ?: "Ocean" }
        set(v) = write(days) { putString("sound", v) }
    /** The day the weigh-in pop-up was last answered. */
    var asked: String
        get() = read { days.getString("asked", null) ?: "" }
        set(v) = write(days) { putString("asked", v) }

    // sick or travel: nothing counts and nothing is missed
    val away: List<Pair<LocalDate, LocalDate?>>
        get() = read { days.getString("away", null) ?: "" }.split(";").filter { it.isNotEmpty() }.map {
            val (from, to) = it.split("/")
            LocalDate.parse(from) to to.takeIf { end -> end.isNotEmpty() }?.let(LocalDate::parse)
        }
    val awaySince: LocalDate? get() = away.lastOrNull()?.takeIf { it.second == null }?.first
    fun setAway(on: Boolean, today: LocalDate) {
        val since = awaySince
        if (on == (since != null)) return
        val list = if (on) away + (today to null) else away.dropLast(1) + (since!! to today)
        if (since != null) blockStart = blockAfterPause(blockStart, since, today)
        write(days) { putString("away", list.joinToString(";") { "${it.first}/${it.second ?: ""}" }) }
    }
    var guide: String
        get() = read { days.getString("guide", null)?.replace("Guided + Words", "Words") ?: "Off" }
        set(v) = write(days) { putString("guide", v) }

    var theme: String
        get() = read { days.getString("theme", null) ?: "Calm" }
        set(v) = write(days) { putString("theme", v) }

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

    // steps, water, sleep
    private val health = context.getSharedPreferences("health", Context.MODE_PRIVATE)
    fun amounts(key: String): Map<LocalDate, Double> = entries(key).associate { it.date() to it.getDouble("v") }
    /** Puts the new days in and keeps about two months. */
    fun merge(key: String, new: Map<LocalDate, Double>) {
        val all = amounts(key) + new
        val kept = all.keys.sorted().takeLast(60).map { entry(it).put("v", all.getValue(it)) }
        setEntries(key, kept)
    }
    /** Steps counted by phone and watch, plus walks ticked by hand at about 100 steps a minute. */
    fun steps(d: LocalDate): Int = (amounts("steps")[d] ?: 0.0).toInt() +
        entries("walk").filter { it.date() == d }.sumOf { it.getInt("min") } * 100
    val goal: Int get() = read { health.getInt("goal", 6000) }
    val goalSet: LocalDate? get() = read { health.getString("goalSet", null)?.let(LocalDate::parse) }
    fun setGoal(goal: Int, on: LocalDate) = write(health) {
        putInt("goal", goal)
        putString("goalSet", on.toString())
    }

    var waterBase: Double
        get() = read { health.getFloat("waterBase", 2f).toDouble() }
        set(v) = write(health) { putFloat("waterBase", v.toFloat()) }

    // your own habits
    private val own = context.getSharedPreferences("mine", Context.MODE_PRIVATE)
    val mine: List<MyHabit>
        get() = entries("mine").map { o ->
            MyHabit(
                o.getString("id"), o.getString("name"), o.getString("area"), o.getString("after"), o.getString("small"),
                o.getString("days").map { it - '0' }.toSet(), o.getString("tick"), o.getInt("amount"), o.date(),
                o.getString("pauses").split(";").filter { it.isNotEmpty() }.map {
                    val (from, to) = it.split("/")
                    LocalDate.parse(from) to to.takeIf { end -> end.isNotEmpty() }?.let(LocalDate::parse)
                },
            )
        }
    private fun saveMine(list: List<MyHabit>) = setEntries("mine", list.map { h ->
        entry(h.added).put("id", h.id).put("name", h.name).put("area", h.area).put("after", h.after).put("small", h.small)
            .put("days", h.days.sorted().joinToString("")).put("tick", h.tick).put("amount", h.amount)
            .put("pauses", h.pauses.joinToString(";") { "${it.first}/${it.second ?: ""}" })
    })
    fun add(habit: MyHabit) = saveMine(mine + habit)
    fun remove(id: String) = saveMine(mine.filter { it.id != id })
    fun pause(id: String, today: LocalDate, on: Boolean) = saveMine(mine.map { h ->
        if (h.id != id) h
        else MyHabit(
            h.id, h.name, h.area, h.after, h.small, h.days, h.tick, h.amount, h.added,
            if (on) h.pauses + (today to null) else h.pauses.map { it.first to (it.second ?: today) },
        )
    })
    /** "After X, I do it" for the built-in habits. */
    fun after(id: String): String = read { own.getString("after:$id", null) ?: "" }
    fun setAfter(id: String, cue: String) = write(own) { putString("after:$id", cue) }
    fun name(id: String): String = when (id) {
        "learn" -> "Learn"
        "med" -> "Meditate"
        "water" -> "Water"
        "ex" -> "Exercise"
        else -> if (id.startsWith("my:")) mine.firstOrNull { it.id == id }?.name ?: "Removed habit" else id.removePrefix("focus:")
    }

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
    /** Lists where each entry has a date under "d". */
    fun entries(key: String): List<JSONObject> = list(prefsFor(key), key)
    fun setEntries(key: String, items: List<JSONObject>) = save(prefsFor(key), key, items)
    private fun prefsFor(key: String) = when (key) {
        "intention", "debriefs", "sits", "obstacles" -> spirit
        "steps", "water", "sleep" -> health
        "mine" -> own
        "learned" -> shelf
        else -> body
    }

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
        if (isAway(away, d)) emptyList() else listOfNotNull("learn", "med", "water", "ex".takeIf { isWorkoutDay(d) }) + focus.sorted().map { "focus:$it" } +
            mine.filter { it.on(d) }.map { it.id }
    /** Every habit that counts towards an area, paused ones too, so past days keep their rings. */
    fun area(name: String): Set<String> = when (name) {
        "Body" -> setOf("water", "ex") + focus.map { "focus:$it" }
        "Spirit" -> setOf("med")
        else -> setOf("learn")
    } + mine.filter { it.area == name }.map { it.id }
}

fun JSONObject.date(): LocalDate = LocalDate.parse(getString("d"))
fun entry(d: LocalDate): JSONObject = JSONObject().put("d", d.toString())
