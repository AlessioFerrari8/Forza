package com.alessio.forza.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.Profile
import com.alessio.forza.domain.Formulas
import com.alessio.forza.domain.NutritionTargets
import com.alessio.forza.domain.Units
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.LocalUseLb
import com.alessio.forza.ui.components.Chip
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.NumberField
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.components.StatBlock
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.parseDecimal
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.weightUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.time.LocalDate

class GoalsViewModel(private val c: AppContainer) : ViewModel() {
    private val uid = c.ownerId()
    val profile = MutableStateFlow<Profile?>(null)

    init {
        viewModelScope.launch {
            profile.value = c.profiles.get(uid)
        }
    }

    fun save(transform: (Profile) -> Profile, then: () -> Unit) = viewModelScope.launch {
        c.profiles.update(uid, transform)
        then()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun GoalsScreen(nav: NavHostController) {
    val vm = forzaViewModel { GoalsViewModel(it) }
    val p by vm.profile.collectAsStateWithLifecycle()
    val lb = LocalUseLb.current
    val unit = weightUnit()
    var init by rememberSaveable { mutableStateOf(false) }
    var sesso by rememberSaveable { mutableStateOf("m") }
    var anno by rememberSaveable { mutableStateOf("") }
    var altezza by rememberSaveable { mutableStateOf("") }
    var peso by rememberSaveable { mutableStateOf("") }
    var pesoTarget by rememberSaveable { mutableStateOf("") }
    var attivita by rememberSaveable { mutableStateOf("moderato") }
    var obiettivo by rememberSaveable { mutableStateOf("mantenimento") }
    var kcal by rememberSaveable { mutableStateOf("") }
    var prot by rememberSaveable { mutableStateOf("") }
    var carbo by rememberSaveable { mutableStateOf("") }
    var grassi by rememberSaveable { mutableStateOf("") }
    var acqua by rememberSaveable { mutableStateOf("") }
    var passi by rememberSaveable { mutableStateOf("") }
    var computed by rememberSaveable { mutableStateOf<String?>(null) }


    LaunchedEffect(p) {
        val pr = p ?: return@LaunchedEffect
        if (init) return@LaunchedEffect
        init = true
        sesso = pr.sesso ?: "m"
        anno = pr.annoNascita?.toString().orEmpty()
        altezza = pr.altezzaCm?.let { Units.format(it) }.orEmpty()
        attivita = pr.livelloAttivita ?: "moderato"
        obiettivo = pr.obiettivo ?: "mantenimento"
        pesoTarget = pr.pesoObiettivoKg?.let { Units.format(Units.toDisplay(it, lb)) }.orEmpty()
        kcal = pr.kcalObiettivo?.toString().orEmpty()
        prot = pr.proteineG?.toString().orEmpty()
        carbo = pr.carboG?.toString().orEmpty()
        grassi = pr.grassiG?.toString().orEmpty()
        acqua = (pr.acquaMlObiettivo ?: 2000).toString()
        passi = (pr.passiObiettivo ?: 8000).toString()
    }

    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(stringResource(R.string.goals_title), onBack = { nav.popBackStack() })
        if (p == null) { LoadingBox(); return@Column }
        val year = LocalDate.now().year
        val age = anno.toIntOrNull()?.let { year - it }
        val h = parseDecimal(altezza)
        val wKg = parseDecimal(peso)?.let { Units.fromDisplay(it, lb) }
        val calcOk = age != null && age in 14..100 && h != null && h in 50.0..272.0 && wKg != null && wKg in 20.0..500.0
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            SectionLabel(stringResource(R.string.goals_calc))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.sex_m), sesso == "m", { sesso = "m" })
                Chip(stringResource(R.string.sex_f), sesso == "f", { sesso = "f" })
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(anno, { anno = it }, stringResource(R.string.field_birth_year), Modifier.weight(1f), decimal = false)
                NumberField(altezza, { altezza = it }, stringResource(R.string.field_height), Modifier.weight(1f), suffix = "cm")
                NumberField(peso, { peso = it }, stringResource(R.string.field_weight), Modifier.weight(1f), suffix = unit)
            }
            // attivita
            SectionLabel(stringResource(R.string.field_activity))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Labels.ACTIVITY.forEach { a -> Chip(stringResource(Labels.activity(a)), attivita == a, { attivita = a }) }
            }

            // goals
            SectionLabel(stringResource(R.string.field_goal))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Labels.GOALS.forEach { g -> Chip(stringResource(Labels.goal(g)), obiettivo == g, { obiettivo = g }) }
            }
            Spacer(Modifier.height(12.dp))
            SecondaryButton(stringResource(R.string.goals_compute), {
                val t: NutritionTargets = Formulas.nutritionTargets(sesso, wKg!!, h!!, age!!, attivita, obiettivo)
                kcal = t.kcal.toString(); prot = t.proteineG.toString(); carbo = t.carboG.toString();
                grassi = t.grassiG.toString()
                computed = "${t.bmr}|${t.tdee}"
            }, enabled = calcOk, modifier = Modifier.fillMaxWidth())
            computed?.split("|")?.let { (bmr, tdee) ->
                Spacer(Modifier.height(10.dp))
                ForzaCard {
                    Row {
                        StatBlock(bmr, stringResource(R.string.stat_bmr), Modifier.weight(1f), unit = "kcal")
                        StatBlock(tdee, stringResource(R.string.stat_tdee), Modifier.weight(1f), unit = "kcal")
                    }
                    Text(stringResource(R.string.goals_formula_note), style = MaterialTheme.typography.bodySmall, color = LocalForzaColors.current.muted)
                }
            }
            SectionLabel(stringResource(R.string.goals_daily))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(kcal, { kcal = it }, stringResource(R.string.nut_kcal), Modifier.weight(1f), decimal = false)
                NumberField(prot, { prot = it }, stringResource(R.string.macro_protein), Modifier.weight(1f), decimal = false, suffix = "g")
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(carbo, { carbo = it }, stringResource(R.string.macro_carbs), Modifier.weight(1f), decimal = false, suffix = "g")
                NumberField(grassi, { grassi = it }, stringResource(R.string.macro_fat), Modifier.weight(1f), decimal = false, suffix = "g")
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                NumberField(acqua, { acqua = it }, stringResource(R.string.water_goal), Modifier.weight(1f), decimal = false, suffix = "ml")
                NumberField(passi, { passi = it }, stringResource(R.string.steps_goal), Modifier.weight(1f), decimal = false)
            }
            Spacer(Modifier.height(8.dp))
            NumberField(pesoTarget, { pesoTarget = it }, stringResource(R.string.weight_target), Modifier.fillMaxWidth(), suffix = unit)
            Spacer(Modifier.height(16.dp))
        }
        PrimaryButton(stringResource(R.string.action_save), {
            vm.save({ pr ->
                pr.copy(
                    sesso = sesso,
                    annoNascita = anno.toIntOrNull()?.takeIf { it in 1900..2100 },
                    altezzaCm = h?.takeIf { it in 50.0..272.0 },
                    livelloAttivita = attivita, obiettivo = obiettivo,
                    kcalObiettivo = kcal.toIntOrNull()?.takeIf { it in 500..10_000 },
                    proteineG = prot.toIntOrNull()?.coerceIn(0, 1000),
                    carboG = carbo.toIntOrNull()?.coerceIn(0, 2000),
                    grassiG = grassi.toIntOrNull()?.coerceIn(0, 1000),
                    acquaMlObiettivo = acqua.toIntOrNull()?.coerceIn(0, 10_000),
                    passiObiettivo = passi.toIntOrNull()?.coerceIn(0, 100_000),
                    pesoObiettivoKg = parseDecimal(pesoTarget)?.let { Units.fromDisplay(it, lb) }?.takeIf { it in 20.0..500.0 },
                )
            }) { nav.popBackStack() }
        }, modifier = Modifier.fillMaxWidth().padding(16.dp), large = true)
    }
}