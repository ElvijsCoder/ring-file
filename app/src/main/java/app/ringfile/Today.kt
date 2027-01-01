package app.ringfile

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.temporal.ChronoUnit
import java.util.Locale

private class Habit(val id: String, val name: String, val sub: String, val color: Color, val screen: String?)

private fun habit(store: Store, id: String, d: LocalDate): Habit {
    val h = plainHabit(store, id, d)
    val cue = if (id.startsWith("my:")) "" else store.after(id)
    return if (cue.isEmpty()) h else Habit(h.id, h.name, "After $cue · ${h.sub}", h.color, h.screen)
}

private fun plainHabit(store: Store, id: String, d: LocalDate) = when (id) {
    "learn" -> {
        val book = store.books.firstOrNull { it.id == store.current && it.active } ?: store.books.firstOrNull { it.active }
        Habit(id, "Learn", if (book == null) "Your shelf · 5 min" else "${shortTitle(book.title)}, ${book.unit} ${book.page} · 5 min", Olive, "learn")
    }
    "med" -> Habit(id, "Meditate", "Sit · 2 to 10 min", Green, "sit")
    "water" -> {
        val drunk = store.amounts("water")[d]
        val goal = clean(waterGoal(d, store.waterBase))
        Habit(id, "Water", if (drunk == null) "$goal litres" else "${"%.2f".format(drunk)} of $goal L in Health Connect", Rust, null)
    }
    "ex" -> Habit(id, "Exercise", "Noon · about ${minutesFor(blockWeek(ChronoUnit.DAYS.between(store.blockStart, d)))} min", Rust, "session")
    else -> {
        val own = store.mine.firstOrNull { it.id == id }
        if (own == null) Habit(id, store.name(id), "Body focus", Rust, null)
        else Habit(
            id, own.name,
            listOfNotNull(own.after.takeIf { it.isNotEmpty() }?.let { "After $it" }, own.small.takeIf { it.isNotEmpty() }).joinToString(" · ")
                .ifEmpty { own.area },
            when (own.area) { "Body" -> Rust; "Spirit" -> Green; else -> Olive },
            when (own.tick) { "timer" -> "timer:$id"; "steps" -> "body"; else -> null },
        )
    }
}

@Composable
fun TodayScreen(store: Store, today: LocalDate, open: (String) -> Unit) {
    var yesterday by rememberSaveable { mutableStateOf(false) }
    val first = store.first
    val back = yesterday && today.minusDays(1) >= first
    val day = if (back) today.minusDays(1) else today
    val ids = store.habits(day)
    val ticked = store.done(day)
    val left = ids.filter { it !in ticked }
    val grow = remember(today) { store.firstLookToday(today) }
    val haptic = LocalHapticFeedback.current
    val tick: (String) -> Unit = {
        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        store.toggle(day, it)
    }

    Column(Modifier.fillMaxSize().background(Paper).safeDrawingPadding()) {
        Column(
            Modifier.weight(1f).fillMaxWidth().verticalScroll(rememberScrollState()).padding(horizontal = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(Modifier.fillMaxWidth().padding(top = 10.dp), horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically) {
                Stamp("RING FILE", Rust)
                if (today.minusDays(1) >= first) Label(
                    if (back) "back to today" else "yesterday", 18, Soft,
                    Modifier.clickable { yesterday = !back }.padding(8.dp),
                )
            }
            Label(if (back) "Yesterday" else "Day ${ChronoUnit.DAYS.between(first, today).toInt().coerceAtLeast(0) + 1}", 44)
            Label(day.format(DateTimeFormatter.ofPattern("EEEE, d MMMM", Locale.UK)), 19, Soft, italic = true)
            Spacer(Modifier.height(10.dp))
            Tree(store, today, grow, glow = !back && left.isEmpty() && !isAway(store.away, day))
            Spacer(Modifier.height(8.dp))
            val minutes = minutesLeft(left)
            val paused = isAway(store.away, day)
            Label(
                when {
                    paused -> "Paused. Nothing counts, nothing is missed."
                    left.isEmpty() -> if (back) "Yesterday is on the tree" else "Today is on the tree"
                    back -> "Tap what you did"
                    minutes > 0 -> "${left.size} left · about $minutes min"
                    else -> "${left.size} left"
                },
                22, bold = true,
            )
            if (!back && paused) TextLink("I'm back", Green) { store.setAway(false, today) }
            if (!back) {
                val missed = missedYesterday(today, first, store::habits, store::done)
                val still = missed.filter { it in left }
                if (still.isNotEmpty()) Label(
                    "Missed yesterday: ${still.joinToString { store.name(it) }}. Don't miss twice.",
                    17, Rust, Modifier.padding(top = 4.dp), italic = true,
                )
            }
            Spacer(Modifier.height(14.dp))
            AreaCards(store, today, first, open)
            Spacer(Modifier.height(10.dp))
            ids.forEachIndexed { i, id ->
                val h = habit(store, id, day)
                val screen = h.screen
                // on yesterday a tap just ticks; today it takes you to the place
                val tap: () -> Unit = if (back || screen == null) ({ tick(id) }) else ({ open(screen) })
                Column(Modifier.rise(i + 3)) {
                    HabitRow(h, id in ticked, if (back || screen == null) h.sub else "${h.sub} · hold to tick", tap, { tick(id) })
                }
            }
            Spacer(Modifier.height(16.dp))
        }
        BottomBar("today", open)
    }
}

@Composable
private fun AreaCards(store: Store, today: LocalDate, first: LocalDate, open: (String) -> Unit) {
    val weekStart = first.plusDays(ChronoUnit.DAYS.between(first, today).coerceAtLeast(0) / 7 * 7)
    val cards = listOf(
        Triple("Body", store.area("Body"), "body") to Clay,
        Triple("Spirit", store.area("Spirit"), "spirit") to Sage,
        Triple("Mind", store.area("Mind"), "learn") to Ochre,
    )
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        cards.forEachIndexed { i, (card, color) ->
            val (name, habits, screen) = card
            val days = areaDays(weekStart, habits, store::done)
            val shape = RoundedCornerShape(16.dp)
            Column(
                Modifier.weight(1f).rise(i).background(color.copy(alpha = days * 0.028f), shape).border(1.dp, color, shape)
                    .clickable { open(screen) }.padding(vertical = 12.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Label("$name ›", 20, bold = true)
                Label("$days of 7 days", 16, Soft)
            }
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun HabitRow(h: Habit, on: Boolean, sub: String, tap: () -> Unit, hold: () -> Unit) {
    // the ink spreads from the middle when ticked
    val ink by animateFloatAsState(if (on) 1f else 0f, tween(450), label = "ink")
    HorizontalDivider(color = Hair)
    Row(
        Modifier.fillMaxWidth()
            .combinedClickable(onClick = tap, onLongClick = hold)
            .semantics { stateDescription = if (on) "Done" else "Not done" }
            .padding(vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Column(Modifier.weight(1f)) {
            Label(h.name, 25, bold = true)
            Label(sub, 17, Soft)
        }
        Canvas(Modifier.size(32.dp)) {
            drawCircle(h.color, size.minDimension / 2 - 1.dp.toPx(), style = Stroke(1.5.dp.toPx()))
            if (ink > 0f) drawCircle(h.color, (size.minDimension / 2 - 5.dp.toPx()) * ink, Offset(size.width / 2, size.height / 2))
        }
    }
}

@Composable
fun BottomBar(here: String, open: (String) -> Unit) {
    HorizontalDivider(color = Hair)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceEvenly) {
        listOf("today" to "TODAY", "rings" to "RINGS", "file" to "FILE").forEach { (screen, name) ->
            Column(
                Modifier.clickable { open(screen) }.padding(horizontal = 20.dp, vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                Stamp(name, if (screen == here) Rust else Soft)
                val line = remember { Animatable(0f) }
                LaunchedEffect(Unit) { line.animateTo(1f, tween(350)) }
                Spacer(Modifier.height(3.dp).width(if (screen == here) (28f * line.value).dp else 0.dp).background(Rust))
            }
        }
    }
}
