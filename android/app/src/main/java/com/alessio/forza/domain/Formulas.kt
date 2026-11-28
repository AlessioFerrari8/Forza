package com.alessio.forza.domain

// Formulas shared with backend and web.
object Formulas {
    fun isEffective(s: SetData): Boolean = s.completato && s.tipo != "riscaldamento"

    fun setVolume(s: SetData): Double {
        val p = s.pesoKg ?: return 0.0
        val r = s.reps ?: return 0.0
        return p * r
    }

    fun workoutVolume(sets: Iterable<SetData>): Double = sets.filter(::isEffective).sumOf(::setVolume)
}

data class SetData(
    val tipo: String = "normale",
    val pesoKg: Double?,
    val reps: Int?,
    val completato: Boolean = true,
    val workoutId: String = "",
)
