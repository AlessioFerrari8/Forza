package com.alessio.forza.data.db

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
@Entity(tableName = "water_log", indices = [Index("data")])
data class WaterLog(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val data: String,
    val ml: Int,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

@Serializable
@Entity(tableName = "weight_log", indices = [Index("data")])
data class WeightLog(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val data: String,
    @SerialName("peso_kg") val pesoKg: Double,
    val note: String? = null,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

@Serializable
@Entity(tableName = "measurement", indices = [Index("data")])
data class Measurement(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val data: String,
    val tipo: String,
    val valore: Double,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

@Serializable
@Entity(tableName = "steps_day", indices = [Index("data")])
data class StepsDay(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val data: String,
    val origine: String,
    val passi: Int,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

@Serializable
@Entity(tableName = "profile")
data class Profile(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val sesso: String? = null,
    @SerialName("anno_nascita") val annoNascita: Int? = null,
    @SerialName("altezza_cm") val altezzaCm: Double? = null,
    @SerialName("livello_attivita") val livelloAttivita: String? = null,
    val obiettivo: String? = null,
    @SerialName("peso_obiettivo_kg") val pesoObiettivoKg: Double? = null,
    @SerialName("kcal_obiettivo") val kcalObiettivo: Int? = null,
    @SerialName("proteine_g") val proteineG: Int? = null,
    @SerialName("carbo_g") val carboG: Int? = null,
    @SerialName("grassi_g") val grassiG: Int? = null,
    @SerialName("acqua_ml_obiettivo") val acquaMlObiettivo: Int? = null,
    @SerialName("passi_obiettivo") val passiObiettivo: Int? = null,
    @SerialName("unita_peso") val unitaPeso: String = "kg",
    val tema: String = "scuro",
    val lingua: String = "it",
    @Transient override val dirty: Boolean = false
) : SyncEntity