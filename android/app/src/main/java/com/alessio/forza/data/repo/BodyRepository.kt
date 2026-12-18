package com.alessio.forza.data.repo

import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Profile
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class ProfileRepository(
    private val db: ForzaDatabase,
    private val onChange: () -> Unit,
) {
    fun observe(userId: String): Flow<Profile> = db.profile().observe(userId).map { it ?: Profile(userId, 0) }

    // Creates the local profile if missing, with updated_at=0: any server version wins
    suspend fun ensure(userId: String) {
        if (db.profile().get(userId) == null) db.profile().upsert(listOf(Profile(userId, 0)))
    }

    suspend fun get(userId: String): Profile = db.profile().get(userId) ?: Profile(userId, 0)

    suspend fun update(userId: String, transform: (Profile) -> Profile) {
        val cur = get(userId)
        val next = transform(cur).copy(id = userId, updatedAt = maxOf(now(), cur.updatedAt + 1), dirty = true)
        db.profile().upsert(listOf(next))
        onChange()
    }
}