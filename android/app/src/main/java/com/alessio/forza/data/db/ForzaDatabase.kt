package com.alessio.forza.data.db

import android.content.Context
import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import kotlinx.serialization.builtins.ListSerializer
import kotlinx.serialization.builtins.serializer
import kotlinx.serialization.json.Json

class Converters {
    private val listSer = ListSerializer(String.serializer())

    @TypeConverter
    fun fromList(v: List<String>): String = Json.encodeToString(listSer, v)

    @TypeConverter
    fun toList(v: String): List<String> = if (v.isBlank()) emptyList() else Json.decodeFromString(listSer, v)
}

@Database(
    entities = [ExerciseCustom::class, Routine::class, RoutineExercise::class, Workout::class, WorkoutSet::class, FoodCustom::class, FoodLog::class, FavoriteFood::class,
    WaterLog::class, WeightLog::class, Measurement::class, StepsDay::class, Profile::class, Recipe::class, RecipeIngredient::class, SyncMeta::class],
    version = 6, exportSchema = true,
    // new tables only: room writes the migration itself by just comparing schemas/1.json and 2.json
    autoMigrations = [AutoMigration(from = 1, to = 2), AutoMigration(from = 2, to = 3), AutoMigration(from = 3, to = 4), AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6)]
)
@TypeConverters(Converters::class)
abstract class ForzaDatabase : RoomDatabase() {
    abstract fun exerciseCustom(): ExerciseCustomDao
    abstract fun routines(): RoutineDao
    abstract fun routineExercises(): RoutineExerciseDao
    abstract fun workouts(): WorkoutDao
    abstract fun workoutSets(): WorkoutSetDao
    abstract fun foodCustom(): FoodCustomDao
    abstract fun foodLog(): FoodLogDao
    abstract fun favorites(): FavoriteFoodDao
    abstract fun waterLog(): WaterLogDao
    abstract fun weightLog(): WeightLogDao
    abstract fun measurements(): MeasurementDao
    abstract fun stepsDay(): StepsDayDao
    abstract fun profile(): ProfileDao
    abstract fun recipes(): RecipeDao
    abstract fun recipeIngredients(): RecipeIngredientDao
    abstract fun syncMeta(): SyncMetaDao

    companion object {
        fun create(context: Context): ForzaDatabase = Room.databaseBuilder(context, ForzaDatabase::class.java, "forza.db").build()
    }
}