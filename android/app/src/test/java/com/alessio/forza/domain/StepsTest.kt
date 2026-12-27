package com.alessio.forza.domain

import android.app.Application
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.StepsDay
import com.alessio.forza.data.memoryDb
import com.alessio.forza.data.repo.StepsRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

// Steps by hand: one row per user, day and source
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class StepsTest {
    private val user = "6ba7b810-9dad-11d1-80b4-00c04fd430c8"
    private lateinit var db: ForzaDatabase
    private lateinit var steps: StepsRepository

    @Before
    fun setUp() {
        db = memoryDb()
        steps = StepsRepository(db, { user }) {}
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun writingTheSameDayTwiceUpdatesTheRow() = runBlocking {
        steps.setManual("2026-12-01", 4000)
        steps.setManual("2026-12-01", 6500)
        assertEquals(6500, steps.observeRange("2026-12-01", "2026-12-01").first().getValue("2026-12-01"))
        assertEquals(1, db.stepsDay().allLive().size)
    }

    @Test
    fun valueIsClampedAndTheRangeIsInclusive() = runBlocking {
        steps.setManual("2026-12-01", -50)
        steps.setManual("2026-12-02", 999_999)
        steps.setManual("2026-12-03", 100)
        val range = steps.observeRange("2026-12-01", "2026-12-02").first()
        assertEquals(mapOf("2026-12-01" to 0, "2026-12-02" to 200_000), range)
    }

    @Test
    fun withTwoSourcesForTheSameDayTheHighestWins() = runBlocking {
        steps.setManual("2026-12-01", 3000)
        db.stepsDay().upsert(listOf(StepsDay("other", 1L, data = "2026-12-01", origine = "altro", passi = 5200, dirty = true)))
        assertEquals(5200, steps.observeRange("2026-12-01", "2026-12-01").first().getValue("2026-12-01"))
    }
}