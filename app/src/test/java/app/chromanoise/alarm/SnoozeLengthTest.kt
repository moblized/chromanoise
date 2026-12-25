package app.chromanoise.alarm

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SnoozeLengthTest {
    @Test fun plusGoesByOneThenByFive() {
        val steps = generateSequence(1) { m -> SnoozeLength.longer(m).takeIf { it != m } }.toList()
        assertEquals(listOf(1, 2, 3, 4, 5, 10, 15, 20, 25, 30, 35, 40, 45, 50, 55, 60), steps)
    }

    @Test fun minusRetracesTheSameSteps() {
        val up = generateSequence(1) { m -> SnoozeLength.longer(m).takeIf { it != m } }.toList()
        val down = generateSequence(60) { m -> SnoozeLength.shorter(m).takeIf { it != m } }.toList()
        assertEquals(up.reversed(), down)
    }

    @Test fun oddLengthsSnapToTheNextFive() {
        assertEquals(10, SnoozeLength.longer(7))
        assertEquals(5, SnoozeLength.shorter(7))
    }

    @Test fun staysInRange() {
        assertEquals(1, SnoozeLength.shorter(1))
        assertEquals(60, SnoozeLength.longer(60))
        for (m in 1..60) assertTrue(SnoozeLength.longer(m) in 1..60 && SnoozeLength.shorter(m) in 1..60)
    }
}
