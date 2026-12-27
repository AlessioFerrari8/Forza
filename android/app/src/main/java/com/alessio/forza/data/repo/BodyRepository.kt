package com.alessio.forza.data.repo

import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Measurement
import com.alessio.forza.data.db.Profile
import com.alessio.forza.data.db.StepsDay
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

class StepsRepository(
    private val db: ForzaDatabase,
    private val userId: () -> String,
    private val onChange: () -> Unit,
) {
    // Steps per day. With more than one source for the same day the highest wins, so nothing is counted twice
    fun observeRange(from: String, to: String): Flow<Map<String, Int>> =
        db.stepsDay().observeRange(from, to).map { rows ->
            rows.groupBy { it.data }.mapValues { (_, v) -> v.maxOf { it.passi } }
        }

    // The id depends only on user, day and source: writing the same day again updates the row, instead of adding a new one
    suspend fun setManual(date: String, passi: Int) {
        val id = Ids.stepsDayId(userId(), date, ORIGIN_MANUAL)
        val value = passi.coerceIn(0, 200_000)
        val existing = db.stepsDay().get(id)
        if (existing != null && existing.deletedAt == null && existing.passi == value) return
        db.stepsDay().upsert(listOf(StepsDay(id, now(), data = date, origine = ORIGIN_MANUAL, passi = value, dirty = true)))
        onChange()
    }

    // Days read from the Health Connect. Same id for day and source: importing again updates, never doubles
    suspend fun importDaily(values: Map<String, Long>) {
        var changed = false
        for ((date, v) in values) {
            val id = Ids.stepsDayId(userId(), date, ORIGIN_HEALTH_CONNECT)
            val value = v.coerceIn(0, 200_000).toInt()
            val existing = db.stepsDay().get(id)
            if (existing != null && existing.deletedAt == null && existing.passi == value) continue
            changed = true
            db.stepsDay().upsert(listOf(StepsDay(id, now(), data = date, origine = ORIGIN_HEALTH_CONNECT, passi = value,
                dirty = true)))
        }
        // nothing new: no sync to request
        if (changed) onChange()
    }

    companion object {
        const val ORIGIN_MANUAL = "manuale"
        const val ORIGIN_HEALTH_CONNECT = "health_connect"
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