package com.alessio.forza.domain

import org.junit.Assert.assertEquals
import org.junit.Test

// Weekly summary on the steps screen
class StepsStatsTest {
    @Test
    fun averageRoundsHalfUpAndCountsZeroDays() {
        assertEquals(5000, Formulas.stepsAverage(listOf(10000, 0, 5000, 5000)))
        assertEquals(3, Formulas.stepsAverage(listOf(2, 3, 4, 3, 3, 3, 4)))
        assertEquals(2, Formulas.stepsAverage(listOf(1, 2)))
    }

    @Test
    fun emptyListGivesZero() {
        assertEquals(0, Formulas.stepsAverage(emptyList()))
    }

    @Test
    fun goalReachedCountsEqualAndAbove() {
        assertEquals(2, Formulas.daysAtGoal(listOf(8000, 7999, 12000), 8000))
    }

    @Test
    fun noGoalCountsNothing() {
        assertEquals(0, Formulas.daysAtGoal(listOf(8000, 12000), 0))
    }
}