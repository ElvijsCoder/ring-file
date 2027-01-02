package app.ringfile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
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

    @Test fun guidedSitFitsItsLength() {
        listOf(5, 10, 15, 20).forEach { minutes ->
            val times = guide(minutes).map { it.first }
            assertEquals(0, times.first())
            assertEquals(minutes * 60 - 20, times.last())
            assertTrue(times.zipWithNext().all { (a, b) -> b - a >= 10 })
        }
    }

    @Test fun guidedWordsFitEveryLength() {
        Words.keys.forEach { theme ->
            listOf(5, 10, 15, 20).forEach { minutes ->
                val sit = guideWords(minutes, theme)
                assertTrue(sit.map { it.first }.zipWithNext().all { (a, b) -> b - a >= 10 })
                val said = sit.map { it.second }.filter { it != Words.getValue(theme).first() }
                assertEquals(said.size, said.distinct().size)
                if (minutes > 5) assertTrue(said.containsAll(Words.getValue(theme).drop(1)))
                assertEquals(minutes * 60 - 20, sit.last().first)
            }
        }
    }

    @Test fun readingTime() {
        assertEquals("25 min", span(1500))
        assertEquals("2 h 40 min", span(9600))
    }

    @Test fun weighInAndTapeDays() {
        val monday = LocalDate.of(2027, 1, 4)
        assertTrue(weightDue(null, monday))
        assertTrue(!weightDue(monday, monday.plusDays(5)))
        assertTrue(weightDue(monday, monday.plusDays(6)))
        assertTrue(!weightDue(monday.plusDays(6), monday.plusDays(6)))
        assertTrue(weightDue(monday, monday.plusDays(8)))
        assertTrue(!tapeDue(monday, monday.plusDays(27)))
        assertTrue(tapeDue(monday, monday.plusDays(28)))
    }

    @Test fun pauseAndWeeklyBackup() {
        val from = LocalDate.of(2027, 2, 1)
        val away = listOf<Pair<LocalDate, LocalDate?>>(from to from.plusDays(5))
        assertTrue(isAway(away, from))
        assertTrue(!isAway(away, from.plusDays(5)))
        assertTrue(!isAway(away, from.minusDays(1)))
        assertTrue(isAway(listOf<Pair<LocalDate, LocalDate?>>(from to null), from.plusDays(400)))
        assertEquals(from.minusDays(9), blockAfterPause(from.minusDays(14), from, from.plusDays(5)))
        assertEquals(from.plusDays(5), blockAfterPause(from.plusDays(2), from, from.plusDays(5)))
        assertTrue(backupDue(null, from))
        assertTrue(!backupDue(from.minusDays(6), from))
        assertTrue(backupDue(from.minusDays(7), from))
    }
}
