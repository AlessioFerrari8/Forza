package com.alessio.forza.data.db

import androidx.room.Dao
import androidx.room.Entity
import androidx.room.PrimaryKey
import androidx.room.Query
import androidx.room.Upsert
import kotlinx.coroutines.flow.Flow

// Where the sync has got to. Here and not in the prefs: it is saved in the same transaction as the data
@Entity(tableName = "sync_meta")
data class SyncMeta(@PrimaryKey val key: String, val value: Long) {
    companion object {
        const val CURSOR = "cursor"
        const val LAST_SYNC = "lsat_sync"
    }
}

@Dao
interface SyncMetaDao {
    @Query("SELECT value FROM sync_meta WHERE `key` = :key")
    suspend fun get(key: String): Long?

    @Query("SELECT value FROM sync_meta WHERE `key` = :key")
    fun observe(key: String): Flow<Long?>

    @Upsert
    suspend fun put(meta: SyncMeta)
}