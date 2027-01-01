package app.ringfile

import org.junit.Assert.assertEquals
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class RulesTest {
    @Test fun lateNightBelongsToTheDayBefore() {
        assertEquals(LocalDate.of(2027, 1, 1), dayOf(LocalDateTime.of(2027, 1, 2, 3, 59)))
        assertEquals(LocalDate.of(2027, 1, 2), dayOf(LocalDateTime.of(2027, 1, 2, 4, 0)))
    }

    @Test fun typedPageStaysInsideTheBook() {
        assertEquals(40, newPage("40", 10, 300))
        assertEquals(300, newPage("999", 10, 300))
        assertEquals(10, newPage("abc", 10, 300))
    }

    @Test fun workoutReminderWaitsForAWorkoutDay() {
        val fridayAfternoon = LocalDateTime.of(2027, 1, 1, 13, 0)
        assertEquals(LocalDateTime.of(2027, 1, 4, 12, 0), nextAt(fridayAfternoon, 720, true))
        assertEquals(LocalDateTime.of(2027, 1, 1, 21, 0), nextAt(fridayAfternoon, 1260, false))
    }

    @Test fun aMissShowsTheNextDayOnly() {
        val first = LocalDate.of(2027, 1, 1)
        assertEquals(emptyList<String>(), missedYesterday(first, first, { listOf("learn") }, { emptySet() }))
        assertEquals(listOf("med"), missedYesterday(first.plusDays(1), first, { listOf("learn", "med") }, { setOf("learn") }))
        assertEquals(55, minutesLeft(listOf("learn", "med", "water", "ex")))
    }

    @Test fun twoHabitsOnOneDayCountOnce() {
        val start = LocalDate.of(2027, 1, 1)
        val log = mapOf(start to setOf("water", "ex"), start.plusDays(7) to setOf("water"))
        assertEquals(1, areaDays(start, setOf("water", "ex")) { log[it] ?: emptySet() })
    }
}
