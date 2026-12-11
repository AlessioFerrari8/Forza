package com.alessio.forza.data.db

import android.provider.ContactsContract
import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

@Dao
interface WaterLogDao {
    @Query("SELECT * FROM water_log WHERE deletedAt IS NULL")
    suspend fun allLive(): List<WaterLog>

    @Query("SELECT * FROM water_log WHERE data = :data AND deletedAt IS NULL ORDER BY updatedAt")
    fun observeDay(data: String): Flow<List<WaterLog>>

    @Query("SELECT * FROM water_log WHERE id = :id")
    suspend fun get(id: String): WaterLog?

    @Query("SELECT * FROM water_log WHERE dirty = 1")
    suspend fun dirty(): List<WaterLog>

    @Upsert
    suspend fun upsert(items: List<WaterLog>)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = :id")
    fun observe(id: String): Flow<Profile?>

    @Query("SELECT * FROM profile WHERE id = :id")
    suspend fun get(id: String): Profile?

    @Query("SELECT * FROM profile WHERE dirty = 1")
    suspend fun dirty(): List<Profile>

    @Upsert
    suspend fun upsert(items: List<Profile>)
}