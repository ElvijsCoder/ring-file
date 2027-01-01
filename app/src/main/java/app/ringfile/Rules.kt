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
