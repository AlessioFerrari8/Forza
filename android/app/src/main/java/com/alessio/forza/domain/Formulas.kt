package com.alessio.forza.domain

import androidx.compose.runtime.mutableStateOf
import java.time.LocalDate

// Formulas shared with backend and web.
object Formulas {
    private const val EPS = 1e-9

    fun empley1rm(pesoKg: Double, reps: Int): Double = when {
        pesoKg <= 0 || reps <= 0 -> 0.0
        reps == 1 -> pesoKg
        else -> pesoKg * (1 + reps / 30.0)
    }
    fun isEffective(s: SetData): Boolean = s.completato && s.tipo != "riscaldamento"

    fun setVolume(s: SetData): Double {
        val p = s.pesoKg ?: return 0.0
        val r = s.reps ?: return 0.0
        return p * r
    }

    fun workoutVolume(sets: Iterable<SetData>): Double = sets.filter(::isEffective).sumOf(::setVolume)

    private fun loaded(sets: Iterable<SetData>) = sets.filter { isEffective(it) && (it.pesoKg ?: 0.0) > 0 && (it.reps ?: 0) >= 1 }

    // PRs of an exercise, in order peso_max, reps_max, e1rm, volume. No history, no PR
    fun detectPrs(history: List<SetData>, session: List<SetData>): List<PrType> {
        val hist = loaded(history)
        val cur = loaded(session)
        if (hist.isEmpty() || cur.isEmpty()) return emptyList()
        val found = mutableSetOf<PrType>()
        if (cur.maxOf { it.pesoKg!! } > hist.maxOf { it.pesoKg!! } + EPS) found += PrType.PESO_MAX
        for (s in cur) {
            val heavier = hist.filter { it.pesoKg!! >= s.pesoKg !! - EPS }.map { it.reps!! }
            if (heavier.isNotEmpty() && s.reps!! > heavier.max()) {
                found += PrType.REPS_MAX
                break
            }
        }
        if (cur.maxOf { empley1rm(it.pesoKg!!, it.reps!!) } > hist.maxOf { empley1rm(it.pesoKg!!, it.reps!!) } + EPS) {
            found += PrType.E1RM
        }
        val perWorkout = hist.groupBy { it.workoutId }.mapValues { (_, v) -> v.sumOf(::setVolume) }
        if (workoutVolume(cur) > perWorkout.values.max() + EPS) found += PrType.VOLUME
        return PrType.entries.filter { it in found }
    }

    // Effective sets per primary group in the week (weekStart, weekStart + 2)
    fun weeklySetsPerGroup(sets: Iterable<DatedSet>, weekStart: LocalDate, gruppi: (String) -> String?): Map<String, Int> {
        val end = weekStart.plusDays(7)
        val out = sortedMapOf<String, Int>()
        for (s in sets) {
            if (!s.completato || s.tipo == "riscaldamento") continue
            if (s.data < weekStart || s.data >= end) continue
            val g = gruppi(s.exerciseId) ?: continue
            out[g] = (out[g] ?: 0) + 1
        }
        return out
    }

    // Nutritional value for a quantity in grams, given the value per 100g
    fun forQuantity(per100g: Double?, grams: Double): Double = (per100g ?: 0.0) * grams / 100.0

    // Streak of consecutive ISO weeks with at least one finished workout, counting back from the current week (which does nto break the streak while still empty)
    fun weekStreak(workoutDays: Collection<LocalDate>, today: LocalDate): Int {
        val weeks = workoutDays.map { isoWeekStart(it) }.toSet()
        var cursor = isoWeekStart(today)
        if (cursor !in weeks) cursor = cursor.minusWeeks(1)
        var n = 0
        while (cursor in weeks) {
            n++
            cursor = cursor.minusWeeks(1)
        }
        return n
    }

    fun isoWeekStart(d: LocalDate): LocalDate = d.minusDays((d.dayOfWeek.value - 1).toLong())
}



data class SetData(
    val tipo: String = "normale",
    val pesoKg: Double?,
    val reps: Int?,
    val completato: Boolean = true,
    val workoutId: String = "",
)

data class DatedSet(val exerciseId: String, val data: LocalDate, val tipo: String, val completato: Boolean)

enum class PrType(val wire: String) { PESO_MAX("peso_max"), REPS_MAX("reps_max"), E1RM("e1rm"), VOLUME("volume") }