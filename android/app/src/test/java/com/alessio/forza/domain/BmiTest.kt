package com.alessio.forza.domain

import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.Assert.assertEquals

// BMI on the weight screen
class BmiTest {
    @Test
    fun weightOverHeightSquared() {
        assertEquals(22.86, Formulas.bmi(70.0, 175.0)!!, 0.01)
    }


    @Test
    fun valuesOutsideWhenAPersonCanBeGiveNoAnswer() {
        assertNull(Formulas.bmi(10.0, 175.0))
        assertNull(Formulas.bmi(70.0, 20.0))
        assertNull(Formulas.bmi(600.0, 175.0))
    }

    @Test
    fun bandsChangeAtTheWhoLimits() {
        assertEquals("under", Formulas.bmiBand(18.49))
        assertEquals("normal", Formulas.bmiBand(18.5))
        assertEquals("normal", Formulas.bmiBand(24.9))
        assertEquals("over", Formulas.bmiBand(25.0))
        assertEquals("obese", Formulas.bmiBand(30.0))
    }

}