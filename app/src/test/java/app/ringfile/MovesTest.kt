package app.ringfile

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.DayOfWeek

class MovesTest {
    @Test fun everyPlannedAndEasierMoveExists() {
        for (day in DayOfWeek.values()) for (short in listOf(true, false))
            plan(day, 0, short).forEach { assertTrue(it.move in Moves) }
        Moves.values.forEach { m -> m.easier?.let { assertTrue(it in Moves) } }
    }

    @Test fun pairsTakeTurns() {
        assertEquals(listOf("pushup", "row", "pushup", "row"), plan(DayOfWeek.MONDAY, 0, false).take(4).map { it.move })
        assertEquals(18, plan(DayOfWeek.MONDAY, 0, false).size)
        assertEquals(24, plan(DayOfWeek.MONDAY, 4, false).size)
        assertEquals(6, plan(DayOfWeek.MONDAY, 0, true).size)
    }

    @Test fun restIsShortInsideAPair() {
        val steps = plan(DayOfWeek.MONDAY, 0, false)
        assertEquals(30, restAfter(steps, 0, false))
        assertEquals(75, restAfter(steps, 1, false))
        assertEquals(0, restAfter(steps, steps.lastIndex, false))
    }

    @Test fun targetsMoveWithHowItFelt() {
        assertEquals(13, nextTarget(12, false, Feel.RIGHT))
        assertEquals(10, nextTarget(12, false, Feel.HARD))
        assertEquals(45, nextTarget(35, true, Feel.EASY))
        assertEquals(20, nextTarget(20, false, Feel.EASY))
    }
}
