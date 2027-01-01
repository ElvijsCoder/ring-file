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
