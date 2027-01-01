package app.ringfile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.LocalDate
import java.time.LocalDateTime

class HealthTest {
    private val day = LocalDate.of(2027, 1, 15)
    private fun week(n: Int) = (1L..7L).associate { day.minusDays(it) to n }

    @Test fun goalStartsFromYourAverageAndGrows() {
        assertEquals(null, stepGoal(0, null, day, mapOf(day.minusDays(1) to 5000)))
        assertEquals(5000 to day, stepGoal(0, null, day, week(4100)))
        assertEquals(null, stepGoal(5000, day.minusDays(3), day, week(9000)))
        assertEquals(5500 to day, stepGoal(5000, day.minusDays(7), day, week(5200)))
        assertEquals(5000 to day, stepGoal(5000, day.minusDays(7), day, week(3000)))
        assertEquals(10000 to day, stepGoal(10000, day.minusDays(7), day, week(20000)))
    }

    @Test fun nightAndNaps() {
        fun at(d: Int, h: Int, m: Int) = LocalDateTime.of(2027, 1, d, h, m)
        val sleeps = listOf(at(14, 22, 58) to at(15, 9, 0), at(15, 14, 28) to at(15, 15, 5), at(13, 1, 0) to at(13, 9, 0))
        assertEquals(602 to 37, sleepOf(sleeps, day))
        assertEquals(0 to 0, sleepOf(sleeps, day.plusDays(1)))
    }

    @Test fun ownHabits() {
        // 15 January 2027 is a Friday
        val h = MyHabit("my:1", "Stretch", "Body", "", "", setOf(5), "hand", 0, day, listOf(day.plusDays(7) to day.plusDays(21)))
        assertEquals(true, h.on(day))
        assertEquals(false, h.on(day.minusDays(7)))
        assertEquals(false, h.on(day.plusDays(1)))
        assertEquals(false, h.on(day.plusDays(7)))
        assertEquals(true, h.on(day.plusDays(21)))
        assertEquals(day, nextHabitFrom(emptyList(), day))
        assertEquals(day.plusDays(14), nextHabitFrom(listOf(day), day))
        assertEquals(null, nextHabitFrom(listOf(day, day), day))
    }

    @Test fun waterTitlesAndEstimates() {
        assertEquals(2.3, waterGoal(day), 0.001)
        assertEquals(2.0, waterGoal(day.plusDays(1)), 0.001)
        assertEquals("Atomic Habits", shortTitle("Atomic Habits: An Easy Way"))
        assertTrue(shortTitle("Allen Carr's Easy Way to Quit Smoking Without Willpower - Includes").length <= 31)
        assertEquals(440, kcal(10_000, 80.0))
    }

    @Test fun pagesMoveTheRightWay() {
        assertEquals(1, pageMove("today", "body"))
        assertEquals(1, pageMove("body", "measure"))
        assertEquals(-1, pageMove("intention", "spirit"))
        assertEquals(-1, pageMove("timer:my:1", "today"))
        assertEquals(1, pageMove("today", "file"))
        assertEquals(-1, pageMove("file", "rings"))
        assertEquals(0, pageMove("today", "today"))
    }
}
