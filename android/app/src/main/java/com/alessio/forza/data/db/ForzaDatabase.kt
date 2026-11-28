package com.alessio.forza.data.db

import android.content.Context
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
    entities = [ExerciseCustom::class, Routine::class, RoutineExercise::class, Workout::class, WorkoutSet::class,],
    version = 1, exportSchema = true,
)
@TypeConverters(Converters::class)
abstract class ForzaDatabase : RoomDatabase() {
    abstract fun exerciseCustom(): ExerciseCustomDao
    abstract fun routines(): RoutineDao
    abstract fun routineExercises(): RoutineExerciseDao
    abstract fun workouts(): WorkoutDao
    abstract fun workoutSets(): WorkoutSetDao

    companion object {
        fun create(context: Context): ForzaDatabase = Room.databaseBuilder(context, ForzaDatabase::class.java, "forza.db").build()
    }
}