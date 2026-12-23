package dev.dhev.nines.ui.habits

import dev.dhev.nines.scoring.StreakUnit
import org.junit.Assert.assertEquals
import org.junit.Test

class HabitLabelsTest {
    @Test
    fun `the score is rounded down and never reaches a hundred`() {
        assertEquals("0%", scoreLabel(0.0))
        assertEquals("87%", scoreLabel(0.879))
        assertEquals("98%", scoreLabel(0.9899))
        assertEquals("99.0%", scoreLabel(0.99))
        assertEquals("99.6%", scoreLabel(0.9969))
        assertEquals("99.9%", scoreLabel(0.99999))
        assertEquals("99.9%", scoreLabel(1.0))
    }

    @Test
    fun `streak lengths read as words`() {
        assertEquals("1 week", streakLength(1, StreakUnit.WEEKS))
        assertEquals("12 weeks", streakLength(12, StreakUnit.WEEKS))
        assertEquals("1 day", streakLength(1, StreakUnit.DAYS))
    }
}
