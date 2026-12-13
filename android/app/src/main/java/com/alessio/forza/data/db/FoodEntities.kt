package com.alessio.forza.data.db

import androidx.room.Embedded
import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient

@Serializable
data class Per100g(
    val kcal: Double? = null,
    val proteine: Double? = null,
    val carbo: Double? = null,
    val zuccheri: Double? = null,
    val grassi: Double? = null,
    val saturi: Double? = null,
    val fibre: Double? = null,
    val sale: Double? = null,
)

@Serializable
@Entity(tableName = "food_custom")
data class FoodCustom(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val nome: String,
    val marca: String? = null,
    val ean: String? = null,
    @Embedded(prefix = "n_") val per100g: Per100g,
    @SerialName("porzione_g") val porzioneG: Double? = null,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

@Serializable
@Entity(tableName = "food_log", indices = [Index("data")])
data class FoodLog(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val data: String,
    val pasto: String,
    val fonte: String,
    @SerialName("food_ref") val foodRef: String,
    val nome: String,
    val marca: String? = null,
    @Embedded(prefix = "n_") val per100g: Per100g,
    @SerialName("quantita_g") val quantitaG: Double,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

// diary favorites: local only (not part of the sync contract)
@Entity(tableName = "favorite_food")
data class FavoriteFood(
    @PrimaryKey val ref: String,
    val fonte: String,
    val nome: String,
    val marca: String?,
    @Embedded(prefix = "n_") val per100g: Per100g,
    val porzioneG: Double?,
    val addedAt: Long,
)