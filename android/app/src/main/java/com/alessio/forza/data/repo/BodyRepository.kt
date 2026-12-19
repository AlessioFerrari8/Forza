package com.alessio.forza.data.repo

import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Measurement
import com.alessio.forza.data.db.Profile
import com.alessio.forza.data.db.WeightLog
import com.alessio.forza.domain.Ids
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

class BodyRepository(
    private val db: ForzaDatabase,
    private val onChange: () -> Unit,
) {
    val weights: Flow<List<WeightLog>> = db.weightLog().observeAll()
    val measurements: Flow<List<Measurement>> = db.measurements().observeAll()

    suspend fun latestWeight(): WeightLog? = db.weightLog().latest()

    suspend fun addWeight(date: String, kg: Double, note: String?) {
        db.weightLog().upsert(listOf(WeightLog(Ids.random(), now(), data = date, pesoKg = kg.coerceIn(20.0, 500.0),
            note = note?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }, dirty = true)))
        onChange()
    }

    suspend fun deleteWeight(id: String) {
        val w = db.weightLog().get(id) ?: return
        val t = now()
        db.weightLog().upsert(listOf(w.copy(deletedAt = t, updatedAt = t, dirty = true)))
        onChange()
    }

    suspend fun addMeasurement(date: String, tipo: String, valore: Double) {
        val max = if (tipo == "massa_grassa_pct") 100.0 else 300.0
        db.measurements().upsert(listOf(Measurement(Ids.random(), now(), data = date, tipo = tipo, valore = valore.coerceIn(0.1, max),
            dirty = true)))
        onChange()
    }

    suspend fun deleteMeasurement(id: String) {
        val m = db.measurements().get(id) ?: return
        val t = now()
        db.measurements().upsert(listOf(m.copy(deletedAt = t, updatedAt = t, dirty = true)))
        onChange()
    }
}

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