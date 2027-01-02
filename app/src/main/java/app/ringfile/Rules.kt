package app.ringfile

import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalDateTime

/** A day ends at 04:00, so a late evening still counts. */
fun dayOf(now: LocalDateTime): LocalDate = now.minusHours(4).toLocalDate()

fun isWorkoutDay(d: LocalDate) =
    d.dayOfWeek in listOf(DayOfWeek.MONDAY, DayOfWeek.WEDNESDAY, DayOfWeek.FRIDAY)

/** Days out of 7, from weekStart, on which any of the area's habits was done. */
fun areaDays(weekStart: LocalDate, habits: Set<String>, done: (LocalDate) -> Set<String>): Int =
    (0L..6L).count { i -> done(weekStart.plusDays(i)).any { it in habits } }

/** The page typed in, kept inside the book. Anything that isn't a number changes nothing. */
fun newPage(typed: String, now: Int, total: Int): Int {
    val page = typed.trim().toIntOrNull() ?: return now
    return page.coerceIn(0, if (total > 0) total else 100_000)
}

/** The next time a reminder is due, strictly after [now]. */
fun nextAt(now: LocalDateTime, minute: Int, workoutDaysOnly: Boolean): LocalDateTime {
    var next = now.toLocalDate().atTime(minute / 60, minute % 60)
    while (next <= now || (workoutDaysOnly && !isWorkoutDay(next.toLocalDate()))) next = next.plusDays(1)
    return next
}

/** Habits that were open yesterday, so today can say "don't miss twice". Nothing before the first day counts. */
fun missedYesterday(today: LocalDate, first: LocalDate, habits: (LocalDate) -> List<String>, done: (LocalDate) -> Set<String>): List<String> {
    val y = today.minusDays(1)
    return if (y < first) emptyList() else habits(y).filter { it !in done(y) }
}

/** Rough minutes left today. Water takes no sitting-down time. */
fun minutesLeft(open: List<String>): Int = open.sumOf { mapOf("learn" to 5, "med" to 10, "ex" to 40)[it] ?: 0 }

// Mind

/** Recall comes round at most once a week. */
fun recallDue(last: LocalDate?, today: LocalDate) = last == null || !last.plusDays(7).isAfter(today)

/** When the book would end at the pace of the last two weeks, or null if there is nothing to go on. */
fun finishBy(today: LocalDate, left: Int, read: List<Pair<LocalDate, Int>>): LocalDate? {
    val recent = read.filter { it.first > today.minusDays(14) && it.second > 0 }
    if (left <= 0 || recent.isEmpty()) return null
    val days = java.time.temporal.ChronoUnit.DAYS.between(recent.minOf { it.first }, today) + 1
    val pace = recent.sumOf { it.second }.toDouble() / days
    return today.plusDays(kotlin.math.ceil(left / pace).toLong())
}

// Spirit

val Feelings = listOf("Tense", "Busy", "Okay", "Calm")

class Sat(val sound: String, val minutes: Int, val after: String)

/** The sound and length that have left you calmest, once one of them has three sits behind it. */
fun calmest(sits: List<Sat>): Pair<String, Int>? =
    sits.filter { it.after in Feelings }.groupBy { it.sound to it.minutes }.filter { it.value.size >= 3 }
        .maxByOrNull { group -> group.value.map { Feelings.indexOf(it.after) }.average() }?.key

// Steps, water and sleep

fun waterGoal(d: LocalDate, base: Double = 2.0) = if (isWorkoutDay(d)) base + 0.3 else base

/**
 * The step goal and the day it was set, or null to leave it alone. It starts at your own average plus 1,000
 * and goes up 500 a week while you reach it on most days, never past 10,000.
 */
fun stepGoal(goal: Int, setOn: LocalDate?, today: LocalDate, steps: Map<LocalDate, Int>): Pair<Int, LocalDate>? {
    val week = (1L..7L).mapNotNull { steps[today.minusDays(it)]?.takeIf { n -> n > 0 } }
    if (setOn == null) {
        if (week.size < 3) return null
        return ((week.average().toInt() + 1000 + 250) / 500 * 500).coerceIn(3000, 10_000) to today
    }
    if (today < setOn.plusDays(7)) return null
    return (if (week.count { it >= goal } >= 4) minOf(goal + 500, 10_000) else goal) to today
}

/** Rough energy and distance for walking. */
fun kcal(steps: Int, kg: Double): Int = (steps * kg * 0.00055).toInt()
fun km(steps: Int, heightCm: Double): Double = steps * heightCm * 0.414 / 100_000

/** Minutes of the night and of naps among the sleeps that ended on [day]. The longest, if 3 hours or more, is the night. */
fun sleepOf(sleeps: List<Pair<LocalDateTime, LocalDateTime>>, day: LocalDate): Pair<Int, Int> {
    val minutes = sleeps.filter { it.second.toLocalDate() == day }
        .map { java.time.temporal.ChronoUnit.MINUTES.between(it.first, it.second).toInt() }
    val night = minutes.maxOrNull()?.takeIf { it >= 180 } ?: 0
    return night to minutes.sum() - night
}

// Your own habits

class MyHabit(
    val id: String, val name: String, val area: String, val after: String, val small: String,
    /** 1 is Monday. */
    val days: Set<Int>,
    /** "hand", "timer" or "steps", with [amount] minutes or steps. */
    val tick: String, val amount: Int, val added: LocalDate,
    /** From (included) to (not included); an open pause has no end. */
    val pauses: List<Pair<LocalDate, LocalDate?>> = emptyList(),
) {
    val paused get() = pauses.any { it.second == null }
    fun on(d: LocalDate) = d >= added && d.dayOfWeek.value in days &&
        pauses.none { d >= it.first && (it.second == null || d < it.second!!) }
}

/** The day another habit may be added: at most two, two weeks apart. Null when both places are taken. */
fun nextHabitFrom(added: List<LocalDate>, today: LocalDate): LocalDate? =
    if (added.size >= 2) null else maxOf(today, added.maxOfOrNull { it.plusDays(14) } ?: today)

/** A long book title cut to fit one line. */
fun shortTitle(title: String): String {
    val main = title.substringBefore(" - ").substringBefore(":").trim()
    return if (main.length <= 32) main else main.take(30).trim() + "…"
}

// Guided sit

/** What the guide says, and at which second. Longer sits get more, with more quiet between. */
fun guide(minutes: Int): List<Pair<Int, String>> {
    val total = minutes * 60
    val opening = listOf(
        0 to "Sit comfortably. Let your shoulders drop, and close your eyes.",
        12 to "Breathe in through your nose, and let the breath out slowly.",
        30 to "Let breathing be easy now. Just notice it.",
        55 to "Count each breath out, up to ten. Then start again.",
    )
    val middle = when {
        minutes >= 10 -> listOf(
            120 to "If your mind wandered, that is normal. Come back to one.",
            180 to "Notice your forehead and jaw. Let them soften.",
            230 to "Now your shoulders, arms and hands. Heavy and still.",
            285 to "Your chest and belly, rising and falling.",
            340 to "Your legs and feet, resting on the ground.",
            400 to "Stay with the whole body, breathing.",
            480 to "Thoughts can come and go. No need to follow them.",
            540 to "Think of one thing you are glad of today.",
        )
        minutes >= 5 -> listOf(
            100 to "If your mind wandered, that is normal. Come back to one.",
            150 to "Soften your forehead, jaw and shoulders.",
            200 to "Feel your body resting, and the breath moving through it.",
            250 to "Think of one thing you are glad of today.",
        )
        else -> emptyList()
    }
    return opening + middle + (total - 20 to "Gently notice the room again. Open your eyes when you are ready.")
}

// Weigh-in and tape

/** Weight: Sundays, and any day once a week has gone by. Tape: every 4 weeks. Both at the start. */
fun weightDue(last: LocalDate?, today: LocalDate) =
    last == null || (last != today && (today.dayOfWeek == DayOfWeek.SUNDAY || !last.plusDays(7).isAfter(today)))

fun tapeDue(last: LocalDate?, today: LocalDate) = last == null || !last.plusDays(28).isAfter(today)

// Sick or travel

/** Inside a pause: from (included) to (not included); an open pause has no end. */
fun isAway(away: List<Pair<LocalDate, LocalDate?>>, d: LocalDate) =
    away.any { d >= it.first && (it.second == null || d < it.second!!) }

/** The training block waits for you: its start moves by the days you were away. */
fun blockAfterPause(block: LocalDate, from: LocalDate, today: LocalDate): LocalDate =
    minOf(today, block.plusDays(java.time.temporal.ChronoUnit.DAYS.between(maxOf(from, block), today).coerceAtLeast(0)))

fun backupDue(last: LocalDate?, today: LocalDate) = last == null || !last.plusDays(7).isAfter(today)

// Moving between pages

private val Tabs = listOf("today", "rings", "file")

/** How far in a page sits: tabs, then the areas and settings, then what opens from those. */
private fun depth(page: String) = when {
    page in Tabs -> 0
    page in listOf("body", "spirit", "learn", "habits", "reminders") -> 1
    else -> 2
}

/** 1 when going further in (or to a tab on the right), -1 when coming back, 0 for neither. */
fun pageMove(from: String, to: String): Int {
    val deeper = depth(to).compareTo(depth(from))
    return when {
        deeper != 0 -> deeper
        depth(to) == 0 -> Tabs.indexOf(to).compareTo(Tabs.indexOf(from))
        else -> 0
    }
}
