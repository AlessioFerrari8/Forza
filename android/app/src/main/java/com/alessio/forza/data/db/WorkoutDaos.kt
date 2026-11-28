package com.alessio.forza.data.db

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface ExerciseCustomDao {
    @Query("SELECT * FROM exercise_custom WHERE deletedAt IS NULL")
    suspend fun allLive(): List<ExerciseCustom>

    @Query("SELECT * FROM exercise_custom WHERE deletedAt IS NULL ORDER BY nome COLLATE NOCASE")
    fun observeAll(): Flow<List<ExerciseCustom>>

    @Query("SELECT * FROM exercise_custom WHERE id = :id")
    suspend fun get(id: String): ExerciseCustom?

    @Query("SELECT * FROM exercise_custom WHERE dirty = 1")
    suspend fun dirty(): List<ExerciseCustom>

    @Upsert
    suspend fun upsert(items: List<ExerciseCustom>)
}

@Dao
interface RoutineDao {
    @Query("SELECT * FROM routine WHERE deletedAt IS NULL ORDER BY posizione, nome COLLATE NOCASE")
    fun observeAll(): Flow<List<Routine>>

    @Query("SELECT * FROM routine WHERE deletedAt IS NULL ORDER BY posizione, nome COLLATE NOCASE")
    suspend fun listAll(): List<Routine>

    @Query("SELECT * FROM routine WHERE id = :id")
    suspend fun get(id: String): Routine?

    @Query("SELECT * FROM routine WHERE id = :id")
    fun observe(id: String): Flow<Routine?>

    @Query("SELECT * FROM routine WHERE dirty = 1")
    suspend fun dirty(): List<Routine>

    @Upsert
    suspend fun upsert(items: List<Routine>)
}

@Dao
interface RoutineExerciseDao {
    @Query("SELECT * FROM routine_exercise WHERE deletedAt IS NULL")
    suspend fun allLive(): List<RoutineExercise>

    @Query("SELECT * FROM routine_exercise WHERE routineId = :routineId AND deletedAt IS NULL ORDER BY posizione")
    fun observeForRoutine(routineId: String): Flow<List<RoutineExercise>>

    @Query("SELECT * FROM routine_exercise WHERE routineId = :routineId AND deletedAt IS NULL ORDER BY posizione")
    suspend fun listForRoutine(routineId: String): List<RoutineExercise>

    @Query("SELECT * FROM routine_exercise WHERE deletedAt IS NULL")
    fun observeAll(): Flow<List<RoutineExercise>>

    @Query("SELECT * FROM routine_exercise WHERE id = :id")
    suspend fun get(id: String): RoutineExercise?

    @Query("SELECT * FROM routine_exercise WHERE dirty = 1")
    suspend fun dirty(): List<RoutineExercise>

    @Upsert
    suspend fun upsert(items: List<RoutineExercise>)
}

// A set row with the workout start time, for stats and charts
data class SetWithTime(
    val workoutId: String,
    val exerciseId: String,
    val tipo: String,
    val completato: Boolean,
    val pesoKg: Double?,
    val reps: Int?,
    val inizioMs: Long,
)

@Dao
interface WorkoutDao {
    @Query("SELECT * FROM workout WHERE deletedAt IS NULL")
    suspend fun allLive(): List<Workout>

    @Query("SELECT * FROM workout WHERE fineMs IS NULL AND deletedAt IS NULL ORDER BY inizioMs DESC LIMIT 1")
    fun observeActive(): Flow<Workout?>

    @Query("SELECT * FROM workout WHERE fineMs IS NULL AND deletedAt IS NULL ORDER BY inizioMs DESC LIMIT 1")
    suspend fun active(): Workout?

    @Query("SELECT * FROM workout WHERE fineMs IS NOT NULL AND deletedAt IS NULL ORDER BY inizioMs DESC")
    fun observeFinished(): Flow<List<Workout>>

    @Query("SELECT * FROM workout WHERE fineMs IS NOT NULL AND deletedAt IS NULL AND routineId IS NOT NULL ORDER BY inizioMs DESC LIMIT 1")
    suspend fun lastWithRoutine(): Workout?

    @Query("SELECT * FROM workout WHERE id = :id")
    suspend fun get(id: String): Workout?

    @Query("SELECT * FROM workout WHERE id = :id")
    fun observe(id: String): Flow<Workout?>

    @Query("SELECT * FROM workout WHERE dirty = 1")
    suspend fun dirty(): List<Workout>

    @Upsert
    suspend fun upsert(items: List<Workout>)
}

@Dao
interface WorkoutSetDao {
    @Query("SELECT * FROM workout_set WHERE deletedAt IS NULL")
    suspend fun allLive(): List<WorkoutSet>

    @Query("SELECT * FROM workout_set WHERE workoutId = :workoutId AND deletedAt IS NULL ORDER BY setIndex")
    fun observeForWorkout(workoutId: String): Flow<List<WorkoutSet>>

    @Query("SELECT * FROM workout_set WHERE workoutId = :workoutId AND deletedAt IS NULL ORDER BY setIndex")
    suspend fun listForWorkout(workoutId: String): List<WorkoutSet>

    @Query("SELECT * FROM workout_set WHERE id = :id")
    suspend fun get(id: String): WorkoutSet?

    @Query("SELECT * FROM workout_set WHERE dirty = 1")
    suspend fun dirty(): List<WorkoutSet>

    @Upsert
    suspend fun upsert(items: List<WorkoutSet>)

    // Sets of an exercise in finished workouts (excluding [excludeWorkout])
    @Query(
        """SELECT s.* FROM workout_set s JOIN workout w ON w.id = s.workoutId
           WHERE s.exerciseId = :exerciseId AND s.deletedAt IS NULL AND w.deletedAt IS NULL
             AND w.fineMs IS NOT NULL AND w.id != :excludeWorkout
           ORDER BY w.inizioMs DESC, s.setIndex""",
    )
    suspend fun historyForExercise(exerciseId: String, excludeWorkout: String): List<WorkoutSet>

    // Completed sets from the last finished workout that contains the exercise
    @Query(
        """SELECT * FROM workout_set WHERE deletedAt IS NULL AND completato = 1 AND exerciseId = :exerciseId
           AND workoutId = (
             SELECT w.id FROM workout w JOIN workout_set s2 ON s2.workoutId = w.id
             WHERE s2.exerciseId = :exerciseId AND s2.deletedAt IS NULL AND s2.completato = 1
               AND w.deletedAt IS NULL AND w.fineMs IS NOT NULL AND w.id != :excludeWorkout
             ORDER BY w.inizioMs DESC LIMIT 1)
           ORDER BY setIndex""",
    )
    suspend fun previousSets(exerciseId: String, excludeWorkout: String): List<WorkoutSet>

    @Query(
        """SELECT s.workoutId, s.exerciseId, s.tipo, s.completato, s.pesoKg, s.reps, w.inizioMs
           FROM workout_set s JOIN workout w ON w.id = s.workoutId
           WHERE s.deletedAt IS NULL AND w.deletedAt IS NULL AND w.fineMs IS NOT NULL AND w.inizioMs >= :fromMs
           ORDER BY w.inizioMs""",
    )
    fun observeFinishedSince(fromMs: Long): Flow<List<SetWithTime>>

    @Query(
        """SELECT s.workoutId, s.exerciseId, s.tipo, s.completato, s.pesoKg, s.reps, w.inizioMs
           FROM workout_set s JOIN workout w ON w.id = s.workoutId
           WHERE s.exerciseId = :exerciseId AND s.deletedAt IS NULL AND w.deletedAt IS NULL AND w.fineMs IS NOT NULL
           ORDER BY w.inizioMs""",
    )
    fun observeExerciseHistory(exerciseId: String): Flow<List<SetWithTime>>

    @Query(
        """SELECT DISTINCT s.exerciseId FROM workout_set s JOIN workout w ON w.id = s.workoutId
           WHERE s.deletedAt IS NULL AND w.deletedAt IS NULL AND w.fineMs IS NOT NULL AND s.completato = 1""",
    )
    fun observeTrainedExerciseIds(): Flow<List<String>>
}