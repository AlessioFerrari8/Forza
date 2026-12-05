package com.alessio.forza.domain

import androidx.compose.runtime.mutableStateOf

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
            if (cur.maxOf { empley1rm(it.pesoKg!!, it.reps!!) } > hist.maxOf { empley1rm(it.pesoKg!!, it.reps!!) } + EPS) {
                found += PrType.E1RM
            }
            val perWorkout = hist.groupBy { it.workoutId }.mapValues { (_, v) -> v.sumOf(::setVolume) }
            if (workoutVolume(cur) > perWorkout.values.max() + EPS) found += PrType.VOLUME
            return PrType.entries.filter { it in found }
        }
    }
}

data class SetData(
    val tipo: String = "normale",
    val pesoKg: Double?,
    val reps: Int?,
    val completato: Boolean = true,
    val workoutId: String = "",
)

enum class PrType(val wire: String) { PESO_MAX("peso_max"), REPS_MAX("reps_max"), E1RM("e1rm"), VOLUME("volume") }