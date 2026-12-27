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

// A recipe holds no values: they are computed from its ingredients
@Serializable
@Entity(tableName = "recipe")
data class Recipe(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    val nome: String,
    val porzioni: Int = 1,
    // Weight of the finished dish; null = sum of the raw ingredients
    @SerialName("peso_cotto_g") val pesoCottoG: Double? = null,
    val note: String? = null,
    @Transient override val dirty: Boolean = false,
) : SyncEntity

// Keeps a copy of the food values: the recipe works offline, even if the food is deleted
@Serializable
@Entity(tableName = "recipe_ingredient", indices = [Index("recipeId")])
data class RecipeIngredient(
    @PrimaryKey override val id: String,
    @SerialName("updated_at") override val updatedAt: Long,
    @SerialName("deleted_at") override val deletedAt: Long? = null,
    @SerialName("recipe_id") val recipeId: String,
    val posizione: Int,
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