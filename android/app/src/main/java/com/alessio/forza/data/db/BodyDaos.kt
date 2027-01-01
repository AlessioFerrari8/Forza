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
interface WeightLogDao {
    @Query("SELECT * FROM weight_log WHERE deletedAt IS NULL")
    suspend fun allLive(): List<WeightLog>

    @Query("SELECT * FROM weight_log WHERE deletedAt IS NULL ORDER BY data, updatedAt")
    fun observeAll(): Flow<List<WeightLog>>

    @Query("SELECT * FROM weight_log WHERE deletedAt IS NULL ORDER BY data DESC, updatedAt DESC LIMIT 1")
    suspend fun latest(): WeightLog?

    @Query("SELECT * FROM weight_log WHERE id = :id")
    suspend fun get(id: String): WeightLog?

    @Query("SELECT * FROM weight_log WHERE dirty = 1")
    suspend fun dirty(): List<WeightLog>

    @Upsert
    suspend fun upsert(items: List<WeightLog>)
}

@Dao
interface MeasurementDao {
    @Query("SELECT * FROM measurement WHERE deletedAt IS NULL")
    suspend fun allLive(): List<Measurement>

    @Query("SELECT * FROM measurement WHERE deletedAt IS NULL ORDER BY data, updatedAt")
    fun observeAll(): Flow<List<Measurement>>

    @Query("SELECT * FROM measurement WHERE id = :id")
    suspend fun get(id: String): Measurement?

    @Query("SELECT * FROM measurement WHERE dirty = 1")
    suspend fun dirty(): List<Measurement>

    @Upsert
    suspend fun upsert(items: List<Measurement>)
}

@Dao
interface StepsDayDao {
    @Query("SELECT * FROM steps_day WHERE deletedAt IS NULL")
    suspend fun allLive(): List<StepsDay>

    @Query("SELECT * FROM steps_day WHERE deletedAt IS NULL AND data >= :from AND data <= :to ORDER BY data")
    fun observeRange(from: String, to: String): Flow<List<StepsDay>>

    @Query("SELECT * FROM steps_day WHERE id = :id")
    suspend fun get(id: String): StepsDay?

    @Query("SELECT * FROM steps_day WHERE dirty = 1")
    suspend fun dirty(): List<StepsDay>

    @Query("DELETE FROM steps_day WHERE id = :id")
    suspend fun delete(id: String)

    @Upsert
    suspend fun upsert(items: List<StepsDay>)
}

@Dao
interface ProfileDao {
    @Query("SELECT * FROM profile WHERE id = :id")
    fun observe(id: String): Flow<Profile?>

    @Query("SELECT * FROM profile WHERE id = :id")
    suspend fun get(id: String): Profile?

    @Query("SELECT * FROM profile WHERE dirty = 1")
    suspend fun dirty(): List<Profile>

    @Query("DELETE FROM profile WHERE id = :id")
    suspend fun delete(id: String)

    @Upsert
    suspend fun upsert(items: List<Profile>)
}