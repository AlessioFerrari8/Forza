package com.alessio.forza.domain

import androidx.compose.runtime.mutableStateOf
import java.time.LocalDate
import kotlin.math.floor
import kotlin.math.max
import kotlin.math.round

// Formulas shared with backend and web.
object Formulas {
    // based on activity levels
    val ACTIVITY_FACTORS = mapOf(
        "sedentario" to 1.2, "leggero" to 1.375, "moderato" to 1.55, "attivo" to 1.725, "molto_attivo" to 1.9,
    )
    val GOAL_FACTORS = mapOf("massa" to 1.10, "definizione" to 0.80, "mantenimento" to 1.00)
    val PROTEIN_G_PER_KG = mapOf("massa" to 1.8, "definizione" to 2.2, "mantenimento" to 2.0)
    private const val FAT_MIN_G_PER_KG = 0.8
    private const val FAT_MIN_KCAL_SHARE = 0.25

    // Weight change over the last x days: the newest weigh-in minus the newest older than it. No weigh-in that old, no answer
    fun weightChange(points: List<Pair<LocalDate, Double>>, days: Int): Double? {
        val last = points.lastOrNull() ?: return null
        val ref = points.lastOrNull { !it.first.isAfter(last.first.minusDays(days.toLong())) } ?: return null
        return last.second - ref.second
    }

    // Body mass index: kg / m2. In the "human possible" limits
    fun bmi(pesoKg: Double, altezzaCm: Double): Double? {
        if (pesoKg !in 20.0..500.0 || altezzaCm !in 50.0..272.0) return null
        val m = altezzaCm / 100.0
        return pesoKg / (m * m)
    }

    // Who bands, as a key the UI turns into text: under, normal, over, obese
    fun bmiBand(bmi: Double): String = when {
        bmi < 18.5 -> "under"
        bmi < 25.0 -> "normal"
        bmi < 30.0 -> "over"
        else -> "obese"
    }

    // Change of each value from the one before it. values oldest first; the first has nothing before it, so null
    fun deltas(values: List<Double>): List<Double?> = values.mapIndexed { i, v -> if (i == 0) null else v - values[i - 1] }

    // Average steps over the days given, counting a missing day as zero. Empty list gives 0
    fun stepsAverage(days: List<Int>): Int = if (days.isEmpty()) 0 else roundHalfUp(days.sum().toDouble() / days.size)

    // How many of the days reached the goal. A goal of 0 or less means "no goal", so nothing  counts
    fun daysAtGoal(days: List<Int>, goal: Int): Int = if (goal <= 0) 0 else days.count { it >= goal }

    // floor(x + 0.5): not banker's rounding, the same on each platform
    fun roundHalfUp(x: Double): Int = floor(x + 0.5).toInt()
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

    fun bmrMifflin(sesso: String, pesoKg: Double, altezzaCm: Double, eta: Int): Double {
        val base = 10 * pesoKg + 6.25 * altezzaCm - 5 * eta
        return base + if(sesso == "m") 5 else -161
    }

    fun nutritionTargets(
        sesso: String, pesoKg: Double, altezzaCm: Double, eta: Int, attivita: String, obiettivo: String,
    ): NutritionTargets {
        val bmr = bmrMifflin(sesso, pesoKg, altezzaCm, eta)
        val tdee = bmr * ACTIVITY_FACTORS.getValue(attivita)
        val kcal = roundHalfUp(tdee * GOAL_FACTORS.getValue(obiettivo))
        val proteine = roundHalfUp(pesoKg * PROTEIN_G_PER_KG.getValue(obiettivo))
        val grassi = roundHalfUp(max(FAT_MIN_G_PER_KG * pesoKg, FAT_MIN_KCAL_SHARE * kcal / 9))
        val carbo = max(0, roundHalfUp((kcal - 4.0 * proteine - 9.0 * grassi) / 4))
        return NutritionTargets(roundHalfUp(bmr), roundHalfUp(tdee), kcal, proteine, grassi, carbo)
    }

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

data class NutritionTargets(
    val bmr: Int, val tdee: Int, val kcal: Int, val proteineG: Int, val grassiG: Int, val carboG: Int
)



data class SetData(
    val tipo: String = "normale",
    val pesoKg: Double?,
    val reps: Int?,
    val completato: Boolean = true,
    val workoutId: String = "",
)

data class DatedSet(val exerciseId: String, val data: LocalDate, val tipo: String, val completato: Boolean)

enum class PrType(val wire: String) { PESO_MAX("peso_max"), REPS_MAX("reps_max"), E1RM("e1rm"), VOLUME("volume") }