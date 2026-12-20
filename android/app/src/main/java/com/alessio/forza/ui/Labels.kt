package com.alessio.forza.ui

import androidx.annotation.StringRes
import com.alessio.forza.R
import com.alessio.forza.domain.PrType

// Backend vocabularies (app/schemas/enum.py) -> localized labels
object Labels {
    val GROUPS = listOf("petto", "dorso", "lombari", "trapezi", "spalle", "bicipiti", "tricipiti", "avambracci", "addominali", "obliqui", "glutei", "quadricipiti",
        "femorali", "adduttori", "abduttori", "polpacci", "collo", "cardio")
    val EQUIPMENT = listOf("bilanciere", "bilanciere_ez", "trap_bar", "manubri", "kettlebell", "macchina", "smith", "cavi", "corpo_libero", "sbarra", "parallele",
        "elastici", "palla_medica", "cardio_macchina", "altro")
    val EXERCISE_TYPES = listOf("carico_reps", "corpo_libero", "tempo")
    val MEASURES = listOf("vita", "petto", "fianchi", "spalle", "collo", "braccio_sx", "braccio_dx", "avambraccio_sx", "avambraccio_dx",
        "coscia_sx", "coscia_dx", "polpaccio_sx", "polpaccio_dx", "massa_grassa_pct")
    val ACTIVITY = listOf("sedentario", "leggero", "moderato", "attivo", "molto_attivo")
    val GOALS = listOf("massa", "definizione", "mantenimento")
    val MEALS = listOf("colazione", "pranzo", "cena", "snack")
    val SET_TYPES = listOf("normale", "riscaldamento", "drop", "cedimento")

    @StringRes fun group(g: String): Int = when (g) {
        "petto" -> R.string.grp_petto; "dorso" -> R.string.grp_dorso; "lombari" -> R.string.grp_lombari
        "trapezi" -> R.string.grp_trapezi; "spalle" -> R.string.grp_spalle; "bicipiti" -> R.string.grp_bicipiti
        "tricipiti" -> R.string.grp_tricipiti; "avambracci" -> R.string.grp_avambracci;
        "addominali" -> R.string.grp_addominali; "obliqui" -> R.string.grp_obliqui; "glutei" -> R.string.grp_glutei
        "quadricipiti" -> R.string.grp_quadricipiti; "femorali" -> R.string.grp_femorali;
        "adduttori" -> R.string.grp_adduttori; "abduttori" -> R.string.grp_abduttori; "polpacci" -> R.string.grp_polpacci
        "collo" -> R.string.grp_collo; "cardio" -> R.string.grp_cardio;
        else -> R.string.unknown
    }

    @StringRes fun equipment(a: String): Int = when (a) {
        "bilanciere" -> R.string.eq_bilanciere; "bilanciere_ez" -> R.string.eq_bilanciere_ez
        "trap_bar" -> R.string.eq_trap_bar; "manubri" -> R.string.eq_manubri; "kettlebell" -> R.string.eq_kettlebell
        "macchina" -> R.string.eq_macchina; "smith" -> R.string.eq_smith; "cavi" -> R.string.eq_cavi
        "corpo_libero" -> R.string.eq_corpo_libero; "sbarra" -> R.string.eq_sbarra; "parallele" -> R.string.eq_parallele
        "cardio_macchina" -> R.string.eq_cardio_macchina
        else -> R.string.eq_altro
    }

    @StringRes fun exerciseType(t: String): Int = when (t) {
        "corpo_libero" -> R.string.ext_corpo_libero; "tempo" -> R.string.ext_tempo
        else -> R.string.ext_carico_reps
    }

    @StringRes fun setType(t: String): Int = when (t) {
        "riscaldamento" -> R.string.set_riscaldamento; "drop" -> R.string.set_drop
        "cedimento" -> R.string.set_cedimento
        else -> R.string.set_normale
    }

    @StringRes fun bmiBand(band: String): Int = when (band) {
        "under" -> R.string.bmi_under; "normal" -> R.string.bmi_normal; "over" -> R.string.bmi_over; else -> R.string.bmi_obese
    }

    // One letter abbreviation in the set badge
    @StringRes fun measure(m: String): Int = when (m) {
        "collo" -> R.string.ms_collo; "spalle" -> R.string.ms_spalle; "petto" -> R.string.ms_petto; "vita" -> R.string.ms_vita; "fianchi" -> R.string.ms_fianchi;
        "braccio_sx" -> R.string.ms_braccio_sx; "braccio_dx" -> R.string.ms_braccio_dx; "avambraccio_sx" -> R.string.ms_avambraccio_sx; "avambraccio_dx" -> R.string.ms_avambraccio_dx;
        "coscia_sx" -> R.string.ms_coscia_sx; "coscia_dx" -> R.string.ms_coscia_dx; "polpaccio_sx" -> R.string.ms_polpaccio_sx; "polpaccio_dx" -> R.string.ms_polpaccio_dx;
        "massa_grassa_pct" -> R.string.ms_massa_grassa_pct
        else -> R.string.unknown
    }


    @StringRes fun activity(a: String): Int = when (a) {
        "sedentario" -> R.string.act_sedentario; "leggero" -> R.string.act_leggero; "moderato" -> R.string.act_moderato;
        "attivo" -> R.string.act_attivo
        else -> R.string.act_molto_attivo
    }

    @StringRes fun goal(g: String): Int = when (g) {
        "massa" -> R.string.goal_massa; "definizione" -> R.string.goal_definizione;
        else -> R.string.goal_mantenimento
    }

    @StringRes fun meal(m: String): Int = when (m) {
        "colazione" -> R.string.meal_colazione; "pranzo" -> R.string.meal_pranzo; "cena" -> R.string.meal_cena;
        else -> R.string.meal_snack
    }

    @StringRes fun setTypeShort(t: String): Int = when (t) {
        "riscaldamento" -> R.string.set_riscaldamento_short; "drop" -> R.string.set_drop_short
        "cedimento" -> R.string.set_cedimento_short
        else -> R.string.set_normale_short
    }

    @StringRes fun pr(p: PrType): Int = when (p) {
        PrType.PESO_MAX -> R.string.pr_peso_max; PrType.REPS_MAX -> R.string.pr_reps_max
        PrType.E1RM -> R.string.pr_e1rm; PrType.VOLUME -> R.string.pr_volume
    }

    // Meal suggested by the time of day
    fun mealForHour(h: Int) = when (h) {
        in 5..10 -> "colazione"
        in 11..14 -> "pranzo"
        in 18..22 -> "cena"
        else -> "snack"
    }

}