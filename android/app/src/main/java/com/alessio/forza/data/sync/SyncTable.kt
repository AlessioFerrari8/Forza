package com.alessio.forza.data.sync

import com.alessio.forza.data.db.ExerciseCustom
import com.alessio.forza.data.db.FoodCustom
import com.alessio.forza.data.db.FoodLog
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Measurement
import com.alessio.forza.data.db.Profile
import com.alessio.forza.data.db.Recipe
import com.alessio.forza.data.db.RecipeIngredient
import com.alessio.forza.data.db.Routine
import com.alessio.forza.data.db.RoutineExercise
import com.alessio.forza.data.db.StepsDay
import com.alessio.forza.data.db.SyncEntity
import com.alessio.forza.data.db.WaterLog
import com.alessio.forza.data.db.WeightLog
import com.alessio.forza.data.db.Workout
import com.alessio.forza.data.db.WorkoutSet
import com.alessio.forza.data.net.ForzaJson
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.encodeToJsonElement

// A record ready to be sent. updatedAt says which version it is
class Outgoing(val id: String, val updatedAt: Long, val json: JsonElement)

// What the sync needs to know about a table, so the engine is written once and not fourteen times.
// [name] is the same in Room and in the messages to the server
class SyncTable<T: SyncEntity>(
    val name: String,
    private val serializer: KSerializer<T>,
    private val dirty: suspend () -> List<T>,
    private val get: suspend (String) -> T?,
    private val upsert: suspend (List<T>) -> Unit,
) {
    suspend fun outgoing(): List<Outgoing> =
        dirty().map { Outgoing(it.id, it.updatedAt, ForzaJson.encodeToJsonElement(serializer, it)) }

    // Writes the server's versions, except where this phone has a newer change waiting to be sent.
    // They come out of the JSON already clean: `dirty` is not in it and is false by default
    suspend fun apply(records: List<JsonElement>) {
        val fromServer = records.map { ForzaJson.decodeFromJsonElement(serializer, it) }
        upsert(fromServer.filter { new ->
            val old = get(new.id)
            old == null || !old.dirty || new.updatedAt >= old.updatedAt
        })
    }
}

// Same tables as TABLES in backend/app/schemas/sync.py
fun syncTables(db: ForzaDatabase): List<SyncTable<*>> = listOf(
    db.profile().run { SyncTable("profile", Profile.serializer(), ::dirty, ::get, ::upsert) },
    db.exerciseCustom().run { SyncTable("exercise_custom", ExerciseCustom.serializer(), ::dirty, ::get, ::upsert) },
    db.routines().run { SyncTable("routine", Routine.serializer(), ::dirty, ::get, ::upsert) },
    db.routineExercises().run { SyncTable("routine_exercise", RoutineExercise.serializer(), ::dirty, ::get, ::upsert) },
    db.workouts().run { SyncTable("workout", Workout.serializer(), ::dirty, ::get, ::upsert) },
    db.workoutSets().run { SyncTable("workout_set", WorkoutSet.serializer(), ::dirty, ::get, ::upsert) },
    db.foodCustom().run { SyncTable("food_custom", FoodCustom.serializer(), ::dirty, ::get, ::upsert) },
    db.foodLog().run { SyncTable("food_log", FoodLog.serializer(), ::dirty, ::get, ::upsert) },
    db.recipes().run { SyncTable("recipe", Recipe.serializer(), ::dirty, ::get, ::upsert) },
    db.recipeIngredients().run { SyncTable("recipe_ingredient", RecipeIngredient.serializer(), ::dirty, ::get, ::upsert) },
    db.waterLog().run { SyncTable("water_log", WaterLog.serializer(), ::dirty, ::get, ::upsert) },
    db.weightLog().run { SyncTable("weight_log", WeightLog.serializer(), ::dirty, ::get, ::upsert) },
    db.measurements().run { SyncTable("measurement", Measurement.serializer(), ::dirty, ::get, ::upsert) },
    db.stepsDay().run { SyncTable("steps_day", StepsDay.serializer(), ::dirty, ::get, ::upsert) },
)