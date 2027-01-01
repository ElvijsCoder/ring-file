package app.ringfile

import android.content.Context
import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private data class Habit(val id: String, val name: String, val sub: String, val color: Color)

// ponytail: SharedPreferences, one set per day. Move to Room when sessions and pages need storing.
class MainActivity : ComponentActivity() {
    private val store by lazy { getSharedPreferences("days", Context.MODE_PRIVATE) }
    private var today by mutableStateOf(dayOf(LocalDateTime.now()))
    private var changes by mutableStateOf(0)
    private var active by mutableStateOf(true)

    private fun done(d: LocalDate): Set<String> = store.getStringSet(d.toString(), null) ?: emptySet()

    private fun toggle(id: String) {
        val now = done(today)
        store.edit().putStringSet(today.toString(), if (id in now) now - id else now + id).apply()
        changes++
    }

    /** Ticks a habit off; never unticks. */
    private fun mark(id: String) {
        today = dayOf(LocalDateTime.now())
        if (id !in done(today)) toggle(id)
    }

    // targets and swaps live apart from the daily ticks
    private val training by lazy {
        val log = getSharedPreferences("training", Context.MODE_PRIVATE)
        Training(
            target = { log.getInt(it, Moves.getValue(it).start) },
            saveTarget = { id, n -> log.edit().putInt(id, n).apply() },
            hurt = { log.getStringSet("hurt", null) ?: emptySet() },
            saveHurt = { log.edit().putStringSet("hurt", (log.getStringSet("hurt", null) ?: emptySet()) + it).apply() },
            removeHurt = { log.edit().putStringSet("hurt", (log.getStringSet("hurt", null) ?: emptySet()) - it).apply() },
        )
    }

    private val shelf by lazy { getSharedPreferences("books", Context.MODE_PRIVATE) }
    private var books by mutableStateOf(emptyList<Book>())

    private fun saveBooks(list: List<Book>) {
        books = list
        shelf.edit().putString("list", list.toJson()).apply()
    }

    // the screen a notification asked for
    private var request by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        request = intent.getStringExtra("open")
    }

    override fun onStart() {
        super.onStart()
        scheduleReminders(this)
        active = true
    }

    override fun onStop() {
        active = false
        super.onStop()
    }

    private fun start(): LocalDate {
        store.getString("start", null)?.let { return LocalDate.parse(it) }
        store.edit().putString("start", today.toString()).apply()
        return today
    }

    override fun onResume() {
        super.onResume()
        today = dayOf(LocalDateTime.now())
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // dark icons on the light paper
        val bars = SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
        enableEdgeToEdge(statusBarStyle = bars, navigationBarStyle = bars)
        books = booksFrom(shelf.getString("list", null) ?: "[]")
        if (savedInstanceState == null) request = intent.getStringExtra("open")
        setContent {
            // saveable, so a rebuilt screen comes back to the same place
            var screen by rememberSaveable { mutableStateOf("today") }
            var quick by rememberSaveable { mutableStateOf(false) }
            LaunchedEffect(request) {
                val asked = request ?: return@LaunchedEffect
                // "today" leaves you where you are, so a running session isn't lost
                if (asked != "today" && !(screen == "session" && asked == "short")) {
                    quick = asked == "short"
                    screen = if (quick) "session" else asked
                }
                request = null
            }
            if (screen == "sit") {
                BackHandler { screen = "today" }
                SitScreen(
                    active,
                    store.getString("sound", null) ?: "Rain",
                    onSound = { store.edit().putString("sound", it).apply() },
                    onBack = { screen = "today" },
                    onDone = { mark("med") },
                )
            } else if (screen == "session") {
                val week = (ChronoUnit.DAYS.between(start(), today) / 7).toInt().coerceAtLeast(0)
                SessionScreen(active, quick, today.dayOfWeek, week, training, onBack = { screen = "today" }, onDone = { mark("ex") })
            } else if (screen == "learn") {
                BackHandler { screen = "today" }
                ReadingScreen(books, ::saveBooks, onRead = { mark("learn") }, onBack = { screen = "today" })
            } else if (screen == "reminders") {
                BackHandler { screen = "today" }
                RemindersScreen(active) { screen = "today" }
            } else {
                Today {
                    quick = false
                    screen = it
                }
            }
        }
    }

    @Composable
    private fun Today(open: (String) -> Unit) {
        @Suppress("UNUSED_VARIABLE") val redraw = changes
        val day = today
        val first = start()
        val dayNumber = ChronoUnit.DAYS.between(first, day).toInt().coerceAtLeast(0) + 1
        val habits = listOfNotNull(
            Habit("learn", "Learn", "Tap for your shelf · hold to tick", Olive),
            Habit("med", "Meditate", "Tap to sit · hold to tick", Green),
            Habit("water", "Water", "2 litres" + if (isWorkoutDay(day)) " · 2.3 on workout days" else "", Rust),
            if (isWorkoutDay(day)) Habit("ex", "Exercise", "Tap to train · hold to tick", Rust) else null,
        )
        val ticked = done(day)
        val left = habits.count { it.id !in ticked }

        Column(
            Modifier.fillMaxSize().background(Paper).safeDrawingPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            Stamp("RING FILE", Rust)
            Label("Day $dayNumber", 46)
            Label(day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.UK)), 20, Soft, italic = true)
            Spacer(Modifier.height(16.dp))
            Tree(first, day, ::done)
            Spacer(Modifier.height(12.dp))
            Label(if (left == 0) "Today is on the tree" else "$left left today", 22, bold = true)
            Spacer(Modifier.height(12.dp))
            habits.forEach { h ->
                val tap: () -> Unit = when (h.id) {
                    "med" -> ({ open("sit") })
                    "ex" -> ({ open("session") })
                    "learn" -> ({ open("learn") })
                    else -> ({ toggle(h.id) })
                }
                HabitRow(h, h.id in ticked, tap) { toggle(h.id) }
            }
            HorizontalDivider(color = Hair)
            TextLink("Reminders", Rust) { open("reminders") }
            Spacer(Modifier.height(16.dp))
        }
    }

    @OptIn(ExperimentalFoundationApi::class)
    @Composable
    private fun HabitRow(h: Habit, on: Boolean, tap: () -> Unit, hold: () -> Unit) {
        HorizontalDivider(color = Hair)
        Row(
            Modifier.fillMaxWidth()
                .combinedClickable(onClick = tap, onLongClick = hold)
                .semantics { stateDescription = if (on) "Done" else "Not done" }
                .padding(vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Label(h.name, 26, bold = true)
                Label(h.sub, 18, Soft)
            }
            Box(
                Modifier.size(32.dp).border(1.5.dp, h.color, CircleShape).padding(5.dp)
                    .background(if (on) h.color else Color.Transparent, CircleShape)
            )
        }
    }
}
