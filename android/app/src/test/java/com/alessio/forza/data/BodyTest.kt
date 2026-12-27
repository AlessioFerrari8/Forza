package com.alessio.forza.data

import android.app.Application
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.repo.BodyRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Body log: weigh-ins and measurements, soft-deleted so a later sync can propagate the delete
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class BodyTest {
    private lateinit var db: ForzaDatabase
    private lateinit var body: BodyRepository

    @Before
    fun setUp() {
        db = memoryDb()
        body = BodyRepository(db) {}
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun weightsComeBackInDateOrderAndLatestIsTheNewest() = runBlocking {
        body.addWeight("2026-12-03", 80.4, null)
        body.addWeight("2026-12-01", 81.0, "morning")
        Assert.assertEquals(listOf("2026-12-01", "2026-12-03"), body.weights.first().map { it.data })
        Assert.assertEquals(80.4, body.latestWeight()!!.pesoKg, 1e-9)
    }

    @Test
    fun noteIsTrimmedAndCutAt2000Characters() = runBlocking {
        body.addWeight("2026-11-01", 80.0, " after training ")
        body.addWeight("2026-11-02", 80.0, "x".repeat(2500))
        val notes = body.weights.first().map { it.note }
        Assert.assertEquals("after training", notes[0])
        Assert.assertEquals(2000, notes[1]!!.length)
    }

    @Test
    fun weightIsClampedAndBlankNoteBecomesNull() = runBlocking {
        body.addWeight("2026-10-01", 5.0, "   ")
        val w = body.weights.first().single()
        Assert.assertEquals(20.0, w.pesoKg, 1e-9)
        assertNull(w.note)
        assertTrue(w.dirty)
    }

    @Test
    fun deleteWeightDisappearsButStaysInTheTableForSync() = runBlocking {
        body.addWeight("2026-09-01", 80.0, null)
        val id = body.weights.first().single().id
        body.deleteWeight(id)
        assertTrue(body.weights.first().isEmpty())
        val row = db.weightLog().get(id)!!
        assertTrue(row.deletedAt != null && row.dirty)
        assertNull(body.latestWeight())
    }

    @Test
    fun bodyFatIsCappedAtOneHundredAndOtherMeasuresAtThreeHundred() = runBlocking {
        body.addMeasurement("2026-08-01", "massa_grassa_pct", 250.0)
        body.addMeasurement("2026-08-01", "vita", 999.0)
        val byType = body.measurements.first().associate { it.tipo to it.valore }
        assertEquals(100.0, byType.getValue("massa_grassa_pct"), 1e-9)
        assertEquals(300.0, byType.getValue("vita"), 1e-9)
    }
}
