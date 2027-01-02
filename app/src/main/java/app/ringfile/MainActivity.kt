package app.ringfile

import android.content.Intent
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import java.time.LocalDateTime
import kotlin.concurrent.thread

class MainActivity : ComponentActivity() {
    private val store by lazy { Store(applicationContext) }
    private var today by mutableStateOf(dayOf(LocalDateTime.now()))
    private var active by mutableStateOf(true)

    /** Ticks a habit off for the day it is now; never unticks. */
    private fun mark(id: String) {
        today = dayOf(LocalDateTime.now())
        store.mark(today, id)
    }

    // the screen a notification asked for
    private var request by mutableStateOf<String?>(null)

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        request = intent.getStringExtra("open")
    }

    private var locked by mutableStateOf(false)

    override fun onStart() {
        super.onStart()
        locked = Lock.needed(this)
        hideFromRecents(this)
        val app = applicationContext
        thread { autoBackup(app) }
        scheduleReminders(this)
        active = true
    }

    override fun onStop() {
        active = false
        Lock.left()
        drawWidgets(this)
        super.onStop()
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
        store.begin(today)
        if (savedInstanceState == null) request = intent.getStringExtra("open")
        // only on a fresh start, and not when a reminder or the widget asked for a page
        val fresh = savedInstanceState == null && request == null && !motionOff(this)
        setContent {
            var opening by rememberSaveable { mutableStateOf(fresh) }
            // saveable, so a rebuilt screen comes back to the same place
            var screen by rememberSaveable { mutableStateOf("today") }
            var quick by rememberSaveable { mutableStateOf(false) }
            // where Sit was opened from, to go back there
            var sitFrom by rememberSaveable { mutableStateOf("today") }
            LaunchedEffect(request) {
                val asked = request ?: return@LaunchedEffect
                // "today" leaves you where you are, so a running session isn't lost
                if (asked != "today" && !(screen == "session" && asked == "short")) {
                    quick = asked == "short"
                    sitFrom = "today"
                    screen = if (quick) "session" else asked
                }
                request = null
            }
            val open: (String) -> Unit = {
                quick = false
                if (it == "sit") sitFrom = if (screen == "spirit") "spirit" else "today"
                screen = it
            }
            val toToday: () -> Unit = { open("today") }
            val toBody: () -> Unit = { open("body") }
            // steps, water and sleep come in each time the app is opened
            LaunchedEffect(active, today) {
                if (active) syncHealth(applicationContext, store, today)
            }
            // the session asks before leaving, so it handles back itself
            BackHandler(screen != "today" && screen != "session") {
                open(
                    when (screen) {
                        "measure", "blood", "library", "history", "test" -> "body"
                        "reminders", "habits" -> "file"
                        "intention", "debrief", "settle", "lookback" -> "spirit"
                        "sit" -> sitFrom
                        else -> "today"
                    }
                )
            }
            Box(Modifier.fillMaxSize()) {
            // the opening waits for the lock, so you still see it
            if (opening) { if (!locked) Opening { opening = false } }
            else Box(Modifier.fillMaxSize().background(Paper)) {
                AnimatedContent(
                    targetState = screen,
                    transitionSpec = {
                        val way = pageMove(initialState, targetState)
                        (slideInHorizontally(tween(320)) { way * it / 5 } + fadeIn(tween(240, delayMillis = 60))) togetherWith
                            (slideOutHorizontally(tween(320)) { -way * it / 5 } + fadeOut(tween(140)))
                    },
                    label = "page",
                ) { page ->
                    when (page) {
                        "body" -> BodyScreen(
                            store, today, open,
                            startShort = {
                                quick = true
                                screen = "session"
                            },
                            onBack = toToday,
                        )
                        "session" -> SessionScreen(store, active, quick, today, onTest = { open("test") }, onBack = toToday, onDone = { mark("ex") })
                        "test" -> TestScreen(store, active, toBody)
                        "measure" -> MeasureScreen(store, today, toBody)
                        "blood" -> BloodScreen(store, today, toBody)
                        "library" -> LibraryScreen(toBody)
                        "history" -> HistoryScreen(store, toBody)
                        "sit" -> SitScreen(
                            active, store.sound, onSound = { store.sound = it },
                            startGuide = store.guide, onGuide = { store.guide = it },
                            startTheme = store.theme, onTheme = { store.theme = it },
                            onFelt = { sound, minutes, before, after ->
                                val sat = entry(today).put("sound", sound).put("min", minutes).put("before", before).put("after", after)
                                store.setEntries("sits", store.entries("sits") + sat)
                            },
                            onBack = { open(sitFrom) }, onDone = { mark("med") },
                        )
                        "learn" -> MindScreen(store, today, active, onRead = { mark("learn") }, onBack = toToday)
                        "spirit" -> SpiritScreen(store, today, open, toToday)
                        "intention" -> IntentionScreen(store, today) { open("spirit") }
                        "debrief" -> DebriefScreen(store, today) { open("spirit") }
                        "settle" -> SettleScreen { open("spirit") }
                        "lookback" -> LookBackScreen(store, today) { open("spirit") }
                        "reminders" -> RemindersScreen(active) { open("file") }
                        "rings" -> RingsScreen(store, today, open)
                        "file" -> FileScreen(store, today, open)
                        "habits" -> HabitsScreen(store, today) { open("file") }
                        else -> if (page.startsWith("timer:")) {
                            val id = page.removePrefix("timer:")
                            TimerScreen(store, id, active, onDone = { mark(id) }, onBack = toToday)
                        } else TodayScreen(store, today, open)
                    }
                }
            }
            // not over the lock or the opening: a dialog would show above both
            if (screen == "today" && !locked && !opening) CheckIn(store, today, open)
            // on top, so what you were doing is still there afterwards
            if (locked) LockScreen {
                Lock.opened()
                locked = false
            }
            }
        }
    }
}
