package com.alessio.forza.data.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface FoodCustomDao {
    @Query("SELECT * FROM food_custom WHERE deletedAt IS NULL")
    suspend fun allLive(): List<FoodCustom>

    @Query("SELECT * FROM food_custom WHERE deletedAt IS NULL ORDER BY nome COLLATE NOCASE")
    fun observeAll(): Flow<List<FoodCustom>>

    @Query("SELECT * FROM food_custom WHERE deletedAt IS NULL AND (nome LIKE '%' || :q || '%' OR marca LIKE '%' || :q || '%') ORDER BY nome COLLATE NOCASE LIMIT 50")
    suspend fun search(q: String): List<FoodCustom>

    @Query("SELECT * FROM food_custom WHERE deletedAt IS NULL AND ean = :ean LIMIT 1")
    suspend fun byEan(ean: String): FoodCustom?

    @Query("SELECT * FROM food_custom WHERE id = :id")
    suspend fun get(id: String): FoodCustom?

    @Query("SELECT * FROM food_custom WHERE dirty = 1")
    suspend fun dirty(): List<FoodCustom>

    @Upsert
    suspend fun upsert(items: List<FoodCustom>)
}

@Dao
interface FoodLogDao {
    @Query("SELECT * FROM food_log WHERE deletedAt IS NULL")
    suspend fun allLive(): List<FoodLog>

    @Query("SELECT * FROM food_log WHERE data = :data AND deletedAt IS NULL ORDER BY updatedAt")
    fun observeDay(data: String): Flow<List<FoodLog>>

    // ISO dates sort as text, so a text range is a date range
    @Query("SELECT * FROM food_log WHERE data >= :from AND data <= :to AND deletedAt IS NULL")
    fun observeRange(from: String, to: String): Flow<List<FoodLog>>

    // One log x food (the newest), for the "recent" list. Quick entries are not foods
    @Query(
        """SELECT * FROM food_log f WHERE deletedAt IS NULL AND fonte != 'veloce' AND updatedAt = (
            SELECT MAX(updatedAt) FROM food_log g WHERE g.foodRef = f.foodRef AND g.deletedAt IS NULL)
            GROUP BY foodRef ORDER BY updatedAt DESC LIMIT :limit      
        """,
    )
    fun observeRecent(limit: Int = 30): Flow<List<FoodLog>>

    @Query("SELECT * FROM food_log WHERE id = :id")
    suspend fun get(id: String): FoodLog?

    @Query("SELECT * FROM food_log WHERE dirty = 1")
    suspend fun dirty(): List<FoodLog>

    @Upsert
    suspend fun upsert(items: List<FoodLog>)
}

@Dao
interface FavoriteFoodDao {
    @Query("SELECT * FROM favorite_food ORDER BY addedAt DESC")
    fun observeAll(): Flow<List<FavoriteFood>>

    @Query("SELECT COUNT(*) > 0 FROM favorite_food WHERE ref = :ref")
    fun observeIsFavorite(ref: String): Flow<Boolean>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(f: FavoriteFood)

    @Query("DELETE FROM favorite_food WHERE ref = :ref")
    suspend fun delete(ref: String)
}

@Dao
interface RecipeDao {
    @Query("SELECT * FROM recipe WHERE deletedAt IS NULL ORDER BY nome COLLATE NOCASE")
    fun observeAll(): Flow<List<Recipe>>

    @Query("SELECT * FROM recipe WHERE id = :id")
    suspend fun get(id: String): Recipe?

    @Query("SELECT * FROM recipe WHERE dirty = 1")
    suspend fun dirty(): List<Recipe>

    @Upsert
    suspend fun upsert(items: List<Recipe>)
}

@Dao
interface RecipeIngredientDao {
    @Query("SELECT * FROM recipe_ingredient WHERE deletedAt IS NULL ORDER BY posizione")
    fun observeAll(): Flow<List<RecipeIngredient>>

    @Query("SELECT * FROM recipe_ingredient WHERE recipeId = :recipeId AND deletedAt IS NULL ORDER BY posizione")
    suspend fun listForRecipe(recipeId: String): List<RecipeIngredient>

    @Query("SELECT * FROM recipe_ingredient WHERE id = :id")
    suspend fun get(id: String): RecipeIngredient?

    @Query("SELECT * FROM recipe_ingredient WHERE dirty = 1")
    suspend fun dirty(): List<RecipeIngredient>

    @Upsert
    suspend fun upsert(items: List<RecipeIngredient>)
}