package app.ringfile

import android.content.Context
import android.graphics.Color as AndroidColor
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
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
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import java.time.LocalDate
import java.time.LocalDateTime
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private val Paper = Color(0xFFF5F1E6)
private val Ink = Color(0xFF33352B)
private val Soft = Color(0xFF5F5E50)
private val Hair = Color(0xFFCBC4AD)
private val Rust = Color(0xFF8A4C38)
private val Green = Color(0xFF456256)
private val Olive = Color(0xFF6D5C23)

private data class Habit(val id: String, val name: String, val sub: String, val color: Color)
private val Areas = listOf(setOf("water", "ex") to Rust, setOf("med") to Green, setOf("learn") to Olive)

// ponytail: SharedPreferences, one set per day. Move to Room when sessions and pages need storing.
class MainActivity : ComponentActivity() {
    private val store by lazy { getSharedPreferences("days", Context.MODE_PRIVATE) }
    private var today by mutableStateOf(dayOf(LocalDateTime.now()))
    private var changes by mutableStateOf(0)

    private fun done(d: LocalDate): Set<String> = store.getStringSet(d.toString(), null) ?: emptySet()

    private fun toggle(id: String) {
        val now = done(today)
        store.edit().putStringSet(today.toString(), if (id in now) now - id else now + id).apply()
        changes++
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
        setContent { Today() }
    }

    @Composable
    private fun Today() {
        @Suppress("UNUSED_VARIABLE") val redraw = changes
        val day = today
        val first = start()
        val dayNumber = ChronoUnit.DAYS.between(first, day).toInt().coerceAtLeast(0) + 1
        val habits = listOfNotNull(
            Habit("learn", "Learn", "Read, 5 min", Olive),
            Habit("med", "Meditate", "10 min", Green),
            Habit("water", "Water", "2 litres" + if (isWorkoutDay(day)) " · 2.3 on workout days" else "", Rust),
            if (isWorkoutDay(day)) Habit("ex", "Exercise", "Noon · 35 min", Rust) else null,
        )
        val ticked = done(day)
        val left = habits.count { it.id !in ticked }

        Column(
            Modifier.fillMaxSize().background(Paper).safeDrawingPadding()
                .verticalScroll(rememberScrollState()).padding(horizontal = 28.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Spacer(Modifier.height(12.dp))
            Label("RING FILE", 15, Rust)
            Label("Day $dayNumber", 36, Ink)
            Label(day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.UK)), 17, Soft)
            Spacer(Modifier.height(16.dp))
            Tree(first, day)
            Spacer(Modifier.height(12.dp))
            Label(if (left == 0) "Today is on the tree" else "$left left today", 20, Ink)
            Spacer(Modifier.height(12.dp))
            habits.forEach { HabitRow(it, it.id in ticked) }
            Spacer(Modifier.height(16.dp))
        }
    }

    @Composable
    private fun Label(text: String, size: Int, color: Color) =
        Text(text, fontSize = size.sp, color = color, fontFamily = FontFamily.Serif)

    /** Twelve weekly rings, inner is week one. Each third fills as the days add up. */
    @Composable
    private fun Tree(first: LocalDate, day: LocalDate) {
        val week = (ChronoUnit.DAYS.between(first, day) / 7).toInt().coerceAtLeast(0)
        val shownFrom = (week - 11).coerceAtLeast(0)
        val fills = (shownFrom..week).map { w ->
            Areas.mapIndexed { a, (ids, _) ->
                val days = areaDays(first.plusWeeks(w.toLong()), ids, ::done)
                val f by animateFloatAsState(days / 7f, tween(900), label = "ring$w-$a")
                f
            }
        }
        Canvas(Modifier.size(260.dp)) {
            val step = size.minDimension / 2 / 13
            val stroke = Stroke(step * 0.65f)
            for (ring in 0 until 12) {
                val r = step * (ring + 1.5f)
                val topLeft = Offset(center.x - r, center.y - r)
                val box = Size(r * 2, r * 2)
                Areas.forEachIndexed { a, (_, color) ->
                    val from = -90f + a * 120f + 1.5f
                    drawArc(Hair.copy(alpha = 0.45f), from, 117f, false, topLeft, box, style = stroke)
                    val fill = fills.getOrNull(ring)?.get(a) ?: 0f
                    if (fill > 0f) drawArc(color, from, 117f * fill, false, topLeft, box, style = stroke)
                }
            }
            drawCircle(Ink, step * 0.35f)
        }
    }

    @Composable
    private fun HabitRow(h: Habit, on: Boolean) {
        HorizontalDivider(color = Hair)
        Row(
            Modifier.fillMaxWidth().toggleable(value = on, role = Role.Checkbox) { toggle(h.id) }
                .padding(vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column {
                Text(h.name, fontSize = 22.sp, fontWeight = FontWeight.SemiBold, color = Ink, fontFamily = FontFamily.Serif)
                Label(h.sub, 15, Soft)
            }
            Box(
                Modifier.size(30.dp).border(1.5.dp, h.color, CircleShape).padding(5.dp)
                    .background(if (on) h.color else Color.Transparent, CircleShape)
            )
        }
    }
}
