package com.alessio.forza.data

import android.app.Application
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Workout
import com.alessio.forza.data.db.WorkoutSet
import com.alessio.forza.data.repo.ExerciseRepository
import com.alessio.forza.data.repo.WorkoutRepository
import com.alessio.forza.domain.Formulas
import com.alessio.forza.domain.Ids
import com.alessio.forza.domain.PrType
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.time.LocalDate
import java.time.ZoneOffset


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
         workouts = WorkoutRepository(db, exercises, onChange, zone = { ZoneOffset.UTC })
     }

    @After
    fun tearDown() {
        db.close()
    }

    private suspend fun pastWorkout(id: String, startMs: Long, vararg sets: Pair<Double, Int>) {
        db.workouts().upsert(listOf(Workout(id, startMs, nome = "Passato", inizioMs = startMs, fineMs = startMs + 3_600_000)))
        db.workoutSets().upsert(sets.mapIndexed { i, (w, r) ->
            WorkoutSet(Ids.random(), startMs, workoutId = id, exerciseId = "barbell-bench-press", setIndex = i, pesoKg = w, reps = r)
        })
    }

    @Test
    fun freeSessionLogsSetsAndShowsInHistory() = runBlocking {
        val wid = workouts.startWorkout(null, "Sessione libera")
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

    @Test
    fun routineSessionPrefillsPreviousValuesAndFinishDetectsPrs() = runBlocking {
        pastWorkout("w-old", 1_000_000, 100.0 to 5, 100.0 to 5, 100.0 to 4)
        val rid = workouts.createRoutine("Petto")
        workouts.addExerciseToRoutine(rid, "barbell-bench-press")
        val wid = workouts.startWorkout(rid, "x")
        assertEquals(wid, workouts.startWorkout(null, "altra")) // only one active session

        val sets = db.workoutSets().listForWorkout(wid)
        assertEquals(3, sets.size)
        assertEquals(listOf(100.0, 100.0, 100.0), sets.map { it.pesoKg })
        assertEquals(listOf(5, 5, 4), sets.map { it.reps })
        assertTrue(sets.none { it.completato })
        assertTrue(sets.all { it.dirty })

        // First set: 100 * 6 -> more reps at 100kg and a new estimated 1RM. The third stays undone
        workouts.updateSet(sets[0].copy(reps = 6))
        workouts.setCompleted(sets[0].id, true)
        workouts.setCompleted(sets[1].id, true)
        val summary = workouts.finishWorkout(wid)!!

        assertEquals(listOf(PrType.REPS_MAX, PrType.E1RM), summary.prs.single().types)
        assertEquals(1100.0, summary.volumeKg, 1e-9)
        assertEquals(2, summary.effectiveSets)
        assertEquals(2, db.workoutSets().listForWorkout(wid).size) // the undone set is a tombstone
        assertNotNull(db.workouts().get(wid)!!.fineMs)
        assertEquals(null, workouts.activeWorkout.first())
        assertTrue(changes > 0)
    }

    @Test
    fun weeklySetsUseSeedGroupsAndStreak() = runBlocking {
        val monday = LocalDate.parse("2026-10-12")
        pastWorkout("w1", monday.atStartOfDay().toInstant(ZoneOffset.UTC).toEpochMilli() + 3_600_000, 80.0 to 8, 80.0 to 8)
        val map = workouts.weeklySets(monday).first()
        assertEquals(mapOf("petto" to 2), map)
        assertEquals(1, workouts.streakWeeks { LocalDate.parse("2026-10-15") }.first())
    }

    @Test
    fun routineReorderAndDuplicate() = runBlocking {
        val a = workouts.createRoutine("A")
        val b = workouts.createRoutine("B")
        workouts.moveRoutine(b, -1)
        assertEquals(listOf("B", "A"), db.routines().listAll().map { it.nome })
        workouts.addExerciseToRoutine(a, "pull-up")
        val copy = workouts.duplicateRoutine(a, "(copia)")!!
        assertEquals("pull-up", db.routineExercises().listForRoutine(copy).single().exerciseId)
        workouts.deleteRoutine(a)
        assertEquals(listOf("B", "A (copia)"), db.routines().listAll().map { it.nome })
        assertTrue(db.routineExercises().listForRoutine(a).isEmpty())
    }

    @Test
    fun progressPointsUseEffectiveSetsOnly() = runBlocking {
        pastWorkout("p1", 1_000_000, 100.0 to 5)
        pastWorkout("p2", 90_000_000, 110.0 to 3)
        val pts = workouts.progress("barbell-bench-press").first()
        assertEquals(2, pts.size)
        assertEquals(Formulas.empley1rm(100.0, 5), pts[0].bestE1rm, 1e-9)
        assertEquals(110.0, pts[1].maxWeight, 0.0)
    }
}