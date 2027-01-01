package com.alessio.forza.data.sync

import androidx.room.withTransaction
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.SyncMeta
import com.alessio.forza.data.net.ForzaApi
import com.alessio.forza.data.net.SyncRequest
import com.alessio.forza.data.net.SyncResponse
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.serialization.json.JsonArray

// Sends the local changes, receives the ones from the other phones. For each record the newest version wins
class SyncEngine(private val db: ForzaDatabase, private val api: ForzaApi) {
    private val tables = syncTables(db)
    private val mutex = Mutex()

    // Runs [block] while no sync is going: for who changes and moves or deletes the data
    suspend fun <R> paused(block: suspend () -> R): R = mutex.withLock { block() }

    suspend fun hasUnsent(): Boolean = tables.any { it.outgoing().isNotEmpty() }

    // 1 request at a time, till there is nothing left to send or receive. It can stop at any point, f.e no network, app closed:
    // everything already saved stays, and the next sync goes on from there
    suspend fun sync() = mutex.withLock {
        // Records the server doesn't accept. They stay dirty, but sending them again now would never end
        val refused = mutableSetOf<String>()
        do {
            val cursor = db.syncMeta().get(SyncMeta.CURSOR) ?: 0
            val batch = nextBatch(refused)
            val response = api.sync(SyncRequest(cursor, batch.mapValues { (_, records) -> JsonArray(records.map { it.json }) }))
            db.withTransaction { save(cursor, batch, response, refused) }
        } while (response.hasMore || nextBatch(refused).isNotEmpty())
        db.syncMeta().put(SyncMeta(SyncMeta.LAST_SYNC, System.currentTimeMillis()))
    }

    private suspend fun nextBatch(refused: Set<String>): Map<String, List<Outgoing>> {
        var room = MAX_RECORDS
        return tables.associate { t ->
            val records = t.outgoing().filter { it.id !in refused }.take(room)
            room -= records.size
            t.name to records
        }.filterValues { it.isNotEmpty() }
    }

    private suspend fun save(cursor: Long, batch: Map<String, List<Outgoing>>, r: SyncResponse, refused: MutableSet<String>) {
        // The server is behind what we already know: it was restored from an old backup. Send it everything again
        if (r.cursor < cursor) for (t in tables) sql("UPDATE ${t.name} SET dirty = 1")

        for (c in r.conflicts) {
            val table = tables.find { it.name == c.table } ?: continue
            when (c.reason) {
                "stale" -> c.serverRecord?.let { table.apply(listOf(it)) }
                // The clock of this phone is ahead: take the time of the server. Still dirty, so it goes out again
                "clock_skew" -> sql("UPDATE ${table.name} SET updatedAt = ?, deletedAt = MIN(deletedAt, ?) WHERE id = ?",
                    r.serverTime, r.serverTime, c.id)
                else -> refused += c.id
            }
        }
        // Received, unless it was changed again while the request was travelling: updatedAt is different
        if (r.cursor >= cursor) for ((name, records) in batch) for (o in records) {
            if (o.id !in refused) sql("UPDATE $name SET dirty = 0 WHERE id = ? AND updatedAt = ?", o.id, o.updatedAt)
        }
        for (t in tables) r.changes[t.name]?.let { t.apply(it) }
        db.syncMeta().put(SyncMeta(SyncMeta.CURSOR, r.cursor))
    }

    // Only with names from syncTables, never with text from outside
    private fun sql(query: String, vararg args: Any) = db.openHelper.writableDatabase.execSQL(query, args)

    private companion object {
        // Less than sync_max_push on the server
        const val MAX_RECORDS = 500
    }
}