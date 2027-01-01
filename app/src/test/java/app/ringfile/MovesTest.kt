package app.ringfile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek
import java.time.LocalDate

class MovesTest {
    @Test fun theLibraryIsComplete() {
        assertEquals(48, Library.size)
        assertEquals(48, Moves.size)
        Slots.values.forEach { s -> s.ladder.forEach { assertTrue(it in Moves) } }
        for (day in DayOfWeek.values()) for (short in listOf(true, false))
            plan(day, 0, short).forEach { assertTrue(it.slot in Slots) }
        assertEquals(6, WarmUp.size)
        assertEquals(6, CoolDown.size)
    }

    @Test fun pairsTakeTurns() {
        assertEquals(listOf("push", "pull", "push", "pull"), plan(DayOfWeek.MONDAY, 0, false).take(4).map { it.slot })
        assertEquals(18, plan(DayOfWeek.MONDAY, 0, false).size)
        assertEquals(24, plan(DayOfWeek.MONDAY, 4, false).size)
        assertEquals(12, plan(DayOfWeek.MONDAY, 12, false).size)
        assertEquals(6, plan(DayOfWeek.MONDAY, 0, true).size)
        assertEquals("side", plan(DayOfWeek.WEDNESDAY, 0, false).last().slot)
    }

    @Test fun restIsShortInsideAPair() {
        val steps = plan(DayOfWeek.MONDAY, 0, false)
        assertEquals(30, restAfter(steps, 0, false))
        assertEquals(75, restAfter(steps, 1, false))
        assertEquals(0, restAfter(steps, steps.lastIndex, false))
    }

    @Test fun levelsFollowTheBlockAndTheSwaps() {
        assertEquals("pushup", moveAt("push", rung("push", 3, 0, 0)).id)
        assertEquals("feetpush", moveAt("push", rung("push", 3, 0, 8)).id)
        assertEquals("kneepush", moveAt("push", rung("push", 3, 1, 0)).id)
        assertEquals("wallpush", moveAt("push", rung("push", 0, 5, 0)).id)
        assertEquals(0, blockWeek(6))
        assertEquals(12, blockWeek(200))
    }

    @Test fun targetsMoveWithHowItFelt() {
        assertEquals(13, nextTarget(12, false, Feel.RIGHT))
        assertEquals(10, nextTarget(12, false, Feel.HARD))
        assertEquals(45, nextTarget(35, true, Feel.EASY))
        assertEquals(20, nextTarget(20, false, Feel.EASY))
        assertTrue(movesUp(15, false, Feel.EASY, 3, 6))
        assertTrue(!movesUp(15, false, Feel.RIGHT, 3, 6))
        assertTrue(!movesUp(15, false, Feel.EASY, 5, 6))
    }

    @Test fun theTestPicksALevel() {
        assertEquals(2 to 10, fromTest("push", 3))
        assertEquals(3 to 9, fromTest("push", 12))
        assertEquals(4 to 8, fromTest("push", 30))
        assertEquals(2 to 30, fromTest("core", 40))
    }

    @Test fun bodyNumbers() {
        val today = LocalDate.of(2027, 1, 10)
        assertEquals(81.0, weekAverage(listOf(today to 80.0, today.minusDays(6) to 82.0, today.minusDays(7) to 99.0), today))
        assertEquals(null, weekAverage(emptyList(), today))
        assertEquals(0.5, waistToHeight(90.0, 180.0))
        assertTrue(outsideRange(4.0, 5.0, null))
        assertTrue(!outsideRange(5.0, null, null))
        assertEquals(12.5, number(" 12,5 "))
        assertEquals(null, number("abc"))
    }
}
