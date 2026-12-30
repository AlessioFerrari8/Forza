package com.alessio.forza.data.repo

import androidx.room.withTransaction
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Routine
import com.alessio.forza.data.db.RoutineExercise
import com.alessio.forza.data.db.SetWithTime
import com.alessio.forza.data.db.Workout
import com.alessio.forza.data.db.WorkoutSet
import com.alessio.forza.domain.DatedSet
import com.alessio.forza.domain.Formulas
import com.alessio.forza.domain.Ids
import com.alessio.forza.domain.PrType
import com.alessio.forza.domain.SetData
import com.alessio.forza.ui.today
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.time.Instant
import java.time.LocalDate
import java.time.ZoneId


data class RoutineSummary(val routine: Routine, val exercises: List<RoutineExercise>)

data class ExercisePr(val exerciseId: String, val types: List<PrType>)

data class WorkoutSummary(
    val workoutId: String,
    val durationMs: Long,
    val volumeKg: Double,
    val effectiveSets: Int,
    val prs: List<ExercisePr>
)

data class HistoryRow(val workout: Workout, val volumeKg: Double, val sets: Int, val exercises: Int)

data class ProgressPoint(val date: LocalDate, val bestE1rm: Double, val maxWeight: Double, val volume: Double)

class WorkoutRepository(
    private val db: ForzaDatabase,
    private val exercises: ExerciseRepository,
    private val onChange: () -> Unit,
    private val zone: () -> ZoneId = { ZoneId.systemDefault() }
) {
    private val routines = db.routines()
    private val routineEx = db.routineExercises()
    private val workouts = db.workouts()
    private val sets = db.workoutSets()

    // Routines
    val routineSummaries: Flow<List<RoutineSummary>> =
        combine(routines.observeAll(), routineEx.observeAll()) { rs, items ->
            val byRoutine = items.groupBy { it.routineId }
            rs.map { r -> RoutineSummary(r, byRoutine[r.id].orEmpty().sortedBy { it.posizione }) }
        }

    fun observeRoutine(id: String): Flow<Routine?> = routines.observe(id)
    fun observeRoutineExercises(id: String): Flow<List<RoutineExercise>> = routineEx.observeForRoutine(id)

    suspend fun createRoutine(nome: String): String {
        val id = Ids.random()
        val pos = (routines.listAll().maxOfOrNull { it.posizione } ?: -1) + 1
        routines.upsert(listOf(Routine(id, now(), nome = nome.trim().take(120), posizione = pos, dirty = true)))
        onChange()
        return id
    }

    suspend fun renameRoutine(id: String, nome: String, note: String?) {
        val r = routines.get(id) ?: return
        routines.upsert(listOf(r.copy(nome = nome.trim().take(120), note = note?.trim()?.take(2000)?.takeIf { it.isNotEmpty() },
            updatedAt = now(), dirty = true)))
        onChange()
    }

    suspend fun deleteRoutine(id: String) {
        val t = now()
        db.withTransaction {
            val r = routines.get(id) ?: return@withTransaction
            routines.upsert(listOf(r.copy(deletedAt = t, updatedAt = t, dirty = true)))
            routineEx.upsert(routineEx.listForRoutine(id).map { it.copy(deletedAt = t, updatedAt = t, dirty = true )})
        }
        onChange()
    }

    suspend fun duplicateRoutine(id: String, suffix: String): String? {
        val t = now()
        var newId: String? = null
        db.withTransaction {
            val r = routines.get(id) ?: return@withTransaction
            val nid = Ids.random()
            val pos = (routines.listAll().maxOfOrNull { it.posizione } ?: -1) + 1
            routines.upsert(listOf(r.copy(id = nid, nome = "${r.nome} $suffix".take(120), posizione = pos, updatedAt = t,
                deletedAt = null, dirty = true)))
            routineEx.upsert(routineEx.listForRoutine(id).map {
                it.copy(id = Ids.random(), routineId = nid, updatedAt = t, deletedAt = null, dirty = true)
            })
            newId = nid
        }
        onChange()
        return newId
    }

    // Moves a routine by [delta] positions and renumbers all positions
    suspend fun moveRoutine(id: String, delta: Int) {
        val t = now()
        db.withTransaction {
            val list = routines.listAll().toMutableList()
            val i = list.indexOfFirst { it.id == id }
            if (i < 0) return@withTransaction
            val j = (i + delta).coerceIn(0, list.lastIndex)
            if (i == j) return@withTransaction
            list.add(j, list.removeAt(i))
            routines.upsert(list.mapIndexedNotNull { idx, r ->
                if (r.posizione == idx) null else r.copy(posizione = idx, updatedAt = t, dirty = true)
            })
        }
        onChange()
    }

    suspend fun addExerciseToRoutine(routineId: String, exerciseId: String) {
        val list = routineEx.listForRoutine(routineId)
        val ex = exercises.byId(exerciseId)
        val timed = ex?.tipo == "tempo"
        routineEx.upsert(listOf(RoutineExercise(
            id = Ids.random(), updatedAt = now(), routineId = routineId, exerciseId = exerciseId,
            posizione = (list.maxOfOrNull { it.posizione } ?: -1) + 1, serieTarget = 3,
            repsMin = if (timed) null else 8, repsMax = if (timed) null else 12,
            durataTargetS = if (timed) 60 else null, recuperoS = DEFAULT_REST_S, dirty = true,
        )))
        onChange()
    }

    suspend fun updateRoutineExercise(item: RoutineExercise) {
        val fixed = item.copy(
            serieTarget = item.serieTarget.coerceIn(1, 20),
            repsMin = item.repsMin?.coerceIn(1, 100),
            repsMax = item.repsMax?.coerceIn(1, 100)?.let { mx -> item.repsMin?.let { maxOf(mx, it) } ?: mx},
            recuperoS = item.recuperoS?.coerceIn(0, 3600),
            durataTargetS = item.durataTargetS?.coerceIn(1, 86_400),
            updatedAt = now(), dirty = true,
        )
        routineEx.upsert(listOf(fixed))
        onChange()
    }

    suspend fun removeRoutineExercise(id: String) {
        val e = routineEx.get(id) ?: return
        val t = now()
        routineEx.upsert(listOf(e.copy(deletedAt = t, updatedAt = t, dirty = true)))
        onChange()
    }

    suspend fun moveRoutineExercise(routineId: String, id: String, delta: Int) {
        val t = now()
        db.withTransaction {
            val list = routineEx.listForRoutine(routineId).toMutableList()
            val i = list.indexOfFirst { it.id == id }
            if (i < 0) return@withTransaction
            val j = (i + delta).coerceIn(0, list.lastIndex)
            if (i == j) return@withTransaction
            list.add(j, list.removeAt(i))
            routineEx.upsert(list.mapIndexedNotNull { idx, r ->
                if (r.posizione == idx) null else r.copy(posizione = idx, updatedAt = t, dirty = true)
            })
        }
        onChange()
    }

    // Next suggested routine: the one after the last's
    suspend fun nextRoutine(): Routine? {
        val all = routines.listAll()
        if (all.isEmpty()) return null
        val last = workouts.lastWithRoutine()?.routineId ?: return all.first()
        val i = all.indexOfFirst { it.id == last }
        return if (i < 0) all.first() else all[(i + 1) % all.size]
    }

    // Live session
    val activeWorkout: Flow<Workout?> = workouts.observeActive()
    fun observeWorkout(id: String): Flow<Workout?> = workouts.observe(id)
    fun observeSets(workoutId: String): Flow<List<WorkoutSet>> = sets.observeForWorkout(workoutId)

    suspend fun previousSets(exerciseId: String, excludeWorkout: String): List<WorkoutSet> = sets.previousSets(exerciseId, excludeWorkout)

    // Starts a session (from a routine or empty). If one is already in progress, returns it
    suspend fun startWorkout(routineId: String?, defaultName: String): String {
        workouts.active()?.let { return it.id }
        val id = Ids.random()
        val t = now()
        db.withTransaction {
            val routine = routineId?.let { routines.get(it) }
            workouts.upsert(listOf(Workout(id, t, routineId = routine?.id, nome = routine?.nome ?: defaultName, inizioMs = t, dirty = true)))
            if (routine != null) {
                val newSets = mutableListOf<WorkoutSet>()
                var idx = 0
                for (re in routineEx.listForRoutine(routine.id)) {
                    val prev = sets.previousSets(re.exerciseId, id)
                    repeat(re.serieTarget) { k ->
                        val p = prev.getOrNull(k) ?: prev.lastOrNull()
                        newSets += WorkoutSet(
                            id = Ids.random(), updatedAt = t, workoutId = id, exerciseId = re.exerciseId,
                            setIndex = idx++, tipo = p?.tipo?.takeIf { it != "riscaldamento" } ?: "normale",
                            pesoKg = p?.pesoKg, reps = p?.reps ?: re.repsMax ?: re.repsMin,
                            durataS = p?.durataS ?: re.durataTargetS, completato = false, dirty = true,
                        )
                    }
                }
                sets.upsert(newSets)
            }
        }
        onChange()
        return id
    }

    // Rest (seconds) per exercise from the soruce routine; default [DEFAULT_REST_S]
    suspend fun restSecondsFor(workoutId: String): Map<String, Int> {
        val w = workouts.get(workoutId) ?: return emptyMap()
        val rid = w.routineId ?: return emptyMap()
        return routineEx.listForRoutine(rid).associate { it.exerciseId to (it.recuperoS ?: DEFAULT_REST_S) }
    }


    suspend fun addExerciseToWorkout(workoutId: String, exerciseId: String) {
        val current = sets.listForWorkout(workoutId)
        val prev = sets.previousSets(exerciseId, workoutId)
        val t = now()
        var idx = (current.maxOfOrNull { it.setIndex } ?: -1) + 1
        val count = prev.size.coerceIn(1, 5)
        sets.upsert((0 until count).map { k ->
            val p = prev.getOrNull(k)
            WorkoutSet(Ids.random(), t, workoutId = workoutId, exerciseId = exerciseId, setIndex = idx++, tipo = p?.tipo?.takeIf { it != "riscaldamento" }
                ?: "normale", pesoKg = p?.pesoKg, reps = p?.reps, durataS = p?.durataS, completato = false, dirty = true)
        })
        onChange()
    }

    suspend fun addSet(workoutId: String, exerciseId: String) {
        val current = sets.listForWorkout(workoutId)
        val last = current.filter { it.exerciseId == exerciseId }.maxByOrNull { it.setIndex }
        // Renumber after the exercise's last set to keep the visual order
        val insertAt = (last?.setIndex ?: current.maxOfOrNull { it.setIndex } ?: -1) + 1
        val t = now()
        db.withTransaction {
            sets.upsert(current.filter { it.setIndex >= insertAt }
                .map { it.copy(setIndex = it.setIndex + 1, updatedAt = t, dirty = true) })
            sets.upsert(listOf(WorkoutSet(Ids.random(), t, workoutId = workoutId, exerciseId = exerciseId, setIndex = insertAt, tipo = last?.tipo?.takeIf {
                it != "riscaldamento" } ?: "normale", pesoKg = last?.pesoKg, reps = last?.reps, durataS = last?.durataS, completato = false, dirty = true)))
        }
        onChange()
    }

    suspend fun updateSet(s: WorkoutSet) {
        sets.upsert(listOf(s.copy(
            pesoKg = s.pesoKg?.coerceIn(0.0, 1000.0),
            reps = s.reps?.coerceIn(0, 1000),
            rpe = s.rpe?.let { (Math.round(it * 2) / 2.0).coerceIn(1.0, 10.0) },
            durataS = s.durataS?.coerceIn(0, 86_400),
            note = s.note?.take(2000),
            updatedAt = now(), dirty = true,
        )))
        onChange()
    }

    suspend fun setCompleted(setId: String, completed: Boolean): WorkoutSet? {
        val s = sets.get(setId) ?: return null
        val upd = s.copy(completato = completed, updatedAt = now(), dirty = true)
        sets.upsert(listOf(upd))
        onChange()
        return upd
    }

    suspend fun deleteSet(setId: String) {
        val s = sets.get(setId) ?: return
        val t = now()
        sets.upsert(listOf(s.copy(deletedAt = t, updatedAt = t, dirty = true)))
        onChange()
    }

    suspend fun removeExerciseFromWorkout(workoutId: String, exerciseId: String) {
        val t = now()
        sets.upsert(sets.listForWorkout(workoutId).filter { it.exerciseId == exerciseId }
            .map { it.copy(deletedAt = t, updatedAt = t, dirty = true) })
        onChange()
    }

    suspend fun updateWorkoutInfo(workoutId: String, nome: String, note: String?) {
        val w = workouts.get(workoutId) ?: return
        workouts.upsert(listOf(w.copy(nome = nome.trim().ifEmpty { w.nome }.take(120),
            note = note?.trim()?.take(2000)?.takeIf { it.isNotEmpty() }, updatedAt = now(), dirty = true)))
        onChange()
    }

    // Finishes the session: deletes incomplete sets, computes the volume and PRs
    suspend fun finishWorkout(workoutId: String): WorkoutSummary? {
        val t = now()
        var summary: WorkoutSummary? = null
        db.withTransaction {
            val w = workouts.get(workoutId) ?: return@withTransaction
            val all = sets.listForWorkout(workoutId)
            sets.upsert(all.filter { !it.completato }.map { it.copy(deletedAt = t, updatedAt = t, dirty = true) })
            val done = all.filter { it.completato }
            val end = maxOf(t, w.inizioMs)
            workouts.upsert(listOf(w.copy(fineMs = end, updatedAt = t, dirty = true)))
            val prs = done.map { it.exerciseId }.distinct().mapNotNull { ex ->
                val hist = sets.historyForExercise(ex, workoutId).map { it.toSetData() }
                val types = Formulas.detectPrs(hist, done.filter { it.exerciseId == ex }.map { it.toSetData() })
                if (types.isEmpty()) null else ExercisePr(ex, types)
            }
            val sd = done.map { it.toSetData() }
            summary = WorkoutSummary(workoutId, end - w.inizioMs, Formulas.workoutVolume(sd),
                sd.count(Formulas::isEffective), prs)
        }
        onChange()
        return summary
    }

    suspend fun deleteWorkout(workoutId: String) {
        val t = now()
        db.withTransaction {
            val w = workouts.get(workoutId) ?: return@withTransaction
            workouts.upsert(listOf(w.copy(deletedAt = t, updatedAt = t, dirty = true)))
            sets.upsert(sets.listForWorkout(workoutId).map { it.copy(deletedAt = t, updatedAt = t, dirty = true) })
        }
        onChange()
    }

    // history and stats
    val history: Flow<List<HistoryRow>> = combine(workouts.observeFinished(), sets.observeFinishedSince(0)) { ws, ss, ->
        val byW = ss.groupBy { it.workoutId }
        ws.map { w ->
            val list = byW[w.id].orEmpty().map { it.toSetData() }
            HistoryRow(w, Formulas.workoutVolume(list), list.count(Formulas::isEffective),
                byW[w.id].orEmpty().map { it.exerciseId }.distinct().size)
        }
    }

    fun streakWeeks(today: () -> LocalDate = { LocalDate.now(zone()) }): Flow<Int> =
        workouts.observeFinished().map { ws -> Formulas.weekStreak(ws.map { it.inizioMs.toDate() }, today()) }

    fun workoutsThisWeek(today: () -> LocalDate = { LocalDate.now(zone()) }): Flow<Int> =
        workouts.observeFinished().map { ws ->
            val start = Formulas.isoWeekStart(today())
            ws.count { val d = it.inizioMs.toDate(); d >= start && d < start.plusDays(7) }
        }

    // Effective sets per primary muscle group in the ISO week of [weekStart]
    fun weeklySets(weekStart: LocalDate): Flow<Map<String, Int>> {
        val fromMs = weekStart.atStartOfDay(zone()).toInstant().toEpochMilli()
        return combine(sets.observeFinishedSince(fromMs), exercises.all) { ss, ex ->
            val groups = ex.associate { it.id to it.gruppoPrimario }
            Formulas.weeklySetsPerGroup(
                ss.map { DatedSet(it.exerciseId, it.inizioMs.toDate(), it.tipo, it.completato) },
                weekStart,
            ) { groups[it] }
        }
    }


    fun progress(exerciseId: String): Flow<List<ProgressPoint>> =
        sets.observeExerciseHistory(exerciseId).map { rows ->
            rows.groupBy { it.workoutId }.values.mapNotNull { ws ->
                val eff = ws.map { it.toSetData() }.filter(Formulas::isEffective)
                val loaded = eff.filter { (it.pesoKg ?: 0.0) > 0 && (it.reps ?: 0) >= 1 }
                if (eff.isEmpty()) return@mapNotNull null
                ProgressPoint(
                    ws.first().inizioMs.toDate(),
                    loaded.maxOfOrNull { Formulas.empley1rm(it.pesoKg!!, it.reps!!) } ?: 0.0,
                    loaded.maxOfOrNull { it.pesoKg!! } ?: 0.0,
                    Formulas.workoutVolume(eff),
                )
            }.sortedBy { it.date }
        }

    private fun Long.toDate(): LocalDate = Instant.ofEpochMilli(this).atZone(zone()).toLocalDate()

    companion object {
        const val DEFAULT_REST_S = 90
    }
}

fun WorkoutSet.toSetData() = SetData(tipo, pesoKg, reps, completato, workoutId)
fun SetWithTime.toSetData() = SetData(tipo, pesoKg, reps, completato, workoutId)