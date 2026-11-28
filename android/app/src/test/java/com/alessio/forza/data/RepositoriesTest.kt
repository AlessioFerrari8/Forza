package com.alessio.forza.data

import android.app.Application
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.repo.ExerciseRepository
import com.alessio.forza.data.repo.WorkoutRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File


@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RepositoriesTest {
    private lateinit var db: ForzaDatabase
    private var changes = 0
    private val onChange: () -> Unit = { changes++ }
    private lateinit var exercises: ExerciseRepository
    private lateinit var workouts: WorkoutRepository

     @Before
     fun setUp() {
         db = memoryDb()
         val seed = File(System.getProperty("forza.assetsDir") ?: "src/main/assets", "exercises-seed.json").readText()
         exercises = ExerciseRepository(db, { seed }, onChange)
         workouts = WorkoutRepository(db, exercises, onChange)
     }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun freeSessionLogsSetsAndShowsInHistory() = runBlocking {
        val wid = workouts.startWorkout("Sessione libera")
        workouts.addExerciseToWorkout(wid, "barbell-back-squat")
        val first = db.workoutSets().listForWorkout(wid).single()
        workouts.updateSet(first.copy(pesoKg = 100.0, reps = 5))
        workouts.setCompleted(first.id, true)
        workouts.addSet(wid, "barbell-back-squat")
        val second = db.workoutSets().listForWorkout(wid).last()
        assertEquals(100.0, second.pesoKg!!, 0.0) // the new set copies the last one
        workouts.deleteSet(second.id)
        val summary = workouts.finishWorkout(wid)!!
        assertEquals(500.0, summary.volumeKg, 1e-9)
        assertEquals(1, summary.effectiveSets)
        val row = workouts.history.first().single()
        assertEquals("Sessione libera", row.workout.nome)
        assertEquals(1, row.sets)
        assertEquals(1, row.exercises)
    }
}