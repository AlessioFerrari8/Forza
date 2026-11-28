package com.alessio.forza.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

// Room entities are also the sync protocol DTOs (same field names as backend/app/schemas/sync.py, via @SerialName). `dirty` is local only:
// it marks a change not yet confirmed by the server and is not serialized
interface SyncEntity {
    val id: String
    val updatedAt: Long
    val deletedAt: Long?
    val dirty: Boolean
}

@Serializable
@Entity(tableName = "exercise_custom")
data class ExerciseCustom(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val nome: String,
    @SerialName("nome_en") val nomeEn: String? = null,
    @SerialName("gruppo_primario") val gruppoPrimario: String,
    @SerialName("gruppo_secondario") val gruppoSecondario: List<String> = emptyList(),
    val attrezzo: String,
    val tipo: String,
    val note: String? = null,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

@Serializable
@Entity(tableName = "routine")
data class Routine(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val nome: String,
    val note: String? = null,
    val posizione: Int = 0,
    @Transient override val dirty: Boolean = false,
    ) : SyncEntity

@Serializable
@Entity(tableName = "routine_exercise", indices = [Index("routineId")])
data class RoutineExercise(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    @SerialName("routine_id") val routineId: String,
    @SerialName("exercise_id") val exerciseId: String,
    val posizione: Int,
    @SerialName("serie_target") val serieTarget: Int = 3,
    @SerialName("reps_min") val repsMin: Int? = null,
    @SerialName("reps_max") val repsMax: Int? = null,
    @SerialName("durata_target_s") val durataTargetS: Int? = null,
    @SerialName("recupero_s") val recuperoS: Int? = null,
    val note: String? = null,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

@Serializable
@Entity(tableName = "workout", indices = [Index("inizioMs")])
data class Workout(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    @SerialName("routine_id") val routineId: String? = null,
    val nome: String,
    @SerialName("inizio_ms") val inizioMs: Long,
    @SerialName("fine_ms") val fineMs: Long? = null,
    val note: String? = null,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

@Serializable
@Entity(tableName = "workout_set", indices = [Index("workoutId"), Index("exerciseId")])
data class WorkoutSet(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    @SerialName("workout_id") val workoutId: String,
    @SerialName("exercise_id") val exerciseId: String,
    @SerialName("set_index") val setIndex: Int,
    val tipo: String = "normale",
    @SerialName("peso_kg") val pesoKg: Double? = null,
    val reps: Int? = null,
    val rpe: Double? = null,
    @SerialName("durata_s") val durataS: Int? = null,
    val completato: Boolean = true,
    val note: String? = null,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

