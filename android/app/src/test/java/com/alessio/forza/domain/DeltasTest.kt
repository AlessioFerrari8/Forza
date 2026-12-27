package com.alessio.forza.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

// Change from the previous entry, shown in the measurements history
class DeltasTest {
    @Test
    fun firstEntryHasNoDelta() {
        assertNull(Formulas.deltas(listOf(90.0, 91.5)).first())
    }

    @Test
    fun eachDeltaIsAgainstTheEntryBefore() {
        val d = Formulas.deltas(listOf(90.0, 91.5, 91.0))
        assertEquals(1.5, d[1]!!, 1e-9)
        assertEquals(-0.5, d[2]!!, 1e-9)
    }

    @Test
    fun emptyAndSingleLists() {
        assertEquals(emptyList<Double?>(), Formulas.deltas(emptyList()))
        assertEquals(listOf<Double?>(null), Formulas.deltas(listOf(88.0)))
    }
}