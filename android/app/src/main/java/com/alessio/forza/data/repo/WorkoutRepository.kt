package com.alessio.forza.data.repo

import androidx.room.withTransaction
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Workout
import com.alessio.forza.data.db.WorkoutSet
import com.alessio.forza.domain.Ids
import com.alessio.forza.domain.SetData
import kotlinx.coroutines.flow.Flow

class WorkoutRepository(
    private val db: ForzaDatabase,
    private val exercises: ExerciseRepository,
    private val onChange: () -> Unit,
) {
    private val workouts = db.workouts()
    private val sets = db.workoutSets()

    // Live session
    val activeWorkout: Flow<Workout?> = workouts.observeActive()
    fun observeWorkout(id: String): Flow<Workout?> = workouts.observe(id)
    fun observeSets(workoutId: String): Flow<List<WorkoutSet>> = sets.observeForWorkout(workoutId)

    suspend fun previousSets(exerciseId: String, excludeWorkout: String): List<WorkoutSet> = sets.previousSets(exerciseId, excludeWorkout)

    // Starts an empty session. If one is already in progress, returns it
    suspend fun startWorkout(defaultName: String): String {
        workouts.active()?.let { return it.id }
        val id = Ids.random()
        val t = now()
        workouts.upsert(listOf(Workout(id, t, nome = defaultName, inizioMs = t, dirty = true)))
        onChange()
        return id
    }

    suspend fun addExerciseToWorkout(workoutId: String, exerciseId: String) {
        val current = sets.listForWorkout(workoutId)
        val prev = sets.previousSets(exerciseId, workoutId)
        val t = now()
        var idx = (current.maxOfOrNull { it.setIndex } ?: -1) + 1
        val count = prev.size.coerceIn(1, 5)
        sets.upsert((0 until count).map { k ->
            val p = prev.getOrNull(k)
            WorkoutSet(Ids.random(), t, workoutId = workoutId, exerciseId = exerciseId, setIndex = idx++, tipo = p?.tipo?.takeIf { it != "riscaldamento" }
                ?: "normale", pesoKg = p?.pesoKg, reps = p?.reps, durataS = p?.durataS, completato = false, dirty = true)
        })
        onChange()
    }

    suspend fun addSet(workoutId: String, exerciseId: String) {
        val current = sets.listForWorkout(workoutId)
        val last = current.filter { it.exerciseId == exerciseId }.maxByOrNull { it.setIndex }
        // Renumber after the exercise's last set to keep the visual order
        val insertAt = (last?.setIndex ?: current.maxOfOrNull { it.setIndex } ?: -1) + 1
        val t = now()
        db.withTransaction {
            sets.upsert(current.filter { it.setIndex >= insertAt }
                .map { it.copy(setIndex = it.setIndex + 1, updatedAt = t, dirty = true) })
            sets.upsert(listOf(WorkoutSet(Ids.random(), t, workoutId = workoutId, exerciseId = exerciseId, setIndex = insertAt, tipo = last?.tipo?.takeIf {
                it != "riscaldamento" } ?: "normale", pesoKg = last?.pesoKg, reps = last?.reps, durataS = last?.durataS, completato = false, dirty = true)))
        }
        onChange()
    }

    suspend fun updateSet(s: WorkoutSet) {
        sets.upsert(listOf(s.copy(
            pesoKg = s.pesoKg?.coerceIn(0.0, 1000.0),
            reps = s.reps?.coerceIn(0, 1000),
            rpe = s.rpe?.let { (Math.round(it * 2) / 2.0).coerceIn(1.0, 10.0) },
            durataS = s.durataS?.coerceIn(0, 86_400),
            note = s.note?.take(2000),
            updatedAt = now(), dirty = true,
        )))
        onChange()
    }

    suspend fun setCompleted(setId: String, completed: Boolean): WorkoutSet? {
        val s = sets.get(setId) ?: return null
        val upd = s.copy(completato = completed, updatedAt = now(), dirty = true)
        sets.upsert(listOf(upd))
        onChange()
        return upd
    }

    suspend fun deleteSet(setId: String) {
        val s = sets.get(setId) ?: return
        val t = now()
        sets.upsert(listOf(s.copy(deletedAt = t, updatedAt = t, dirty = true)))
        onChange()
    }

    suspend fun removeExerciseFromWorkout(workoutId: String, exerciseId: String) {
        val t = now()
        sets.upsert(sets.listForWorkout(workoutId).filter { it.exerciseId == exerciseId }
            .map { it.copy(deletedAt = t, updatedAt = t, dirty = true) })
        onChange()
    }

    suspend fun updateWorkoutInfo(workoutId: String, nome: String, note: String?) {
        val w = workouts.get(workoutId) ?: return
        workouts.upsert(listOf(w.copy(nome = nome.trim().ifEmpty { w.nome }.take(120),
            note = note?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }, updatedAt = now(), dirty = true)))
        onChange()
    }

    suspend fun deleteWorkout(workoutId: String) {
        val t = now()
        db.withTransaction {
            val w = workouts.get(workoutId) ?: return@withTransaction
            workouts.upsert(listOf(w.copy(deletedAt = t, updatedAt = t, dirty = true)))
            sets.upsert(sets.listForWorkout(workoutId).map { it.copy(deletedAt = t, updatedAt = t, dirty = true) })
        }
        onChange()
    }
}

fun WorkoutSet.toSetData() = SetData(tipo, pesoKg, reps, completato, workoutId)