package com.alessio.forza.ui.food

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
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
import com.alessio.forza.data.db.FoodLog
import com.alessio.forza.data.repo.FoodRepository
import com.alessio.forza.data.repo.Totals
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.components.Chip
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.InfoBanner
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.NumberField
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.fmtInt
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.parseDecimal
import com.alessio.forza.ui.theme.ControlShape
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class QuickFoodViewModel(private val c: AppContainer, logId: String?) : ViewModel() {
    val log = MutableStateFlow<FoodLog?>(null)
    val ready = MutableStateFlow(logId == null)

    init {
        if (logId != null) viewModelScope.launch {
            log.value = c.foods.getLog(logId)
            ready.value = true
        }
    }

    fun save(
        date: String,
        meal: String,
        nome: String,
        kcal: Double,
        p: Double?,
        cb: Double?,
        f: Double?,
        then: () -> Unit
    ) = viewModelScope.launch {
        val l = log.value
        if (l != null) c.foods.updateQuick(l.id, meal, nome, kcal, p, cb, f)
        else c.foods.addQuick(date, meal, nome, kcal, p, cb, f)
        then()
    }

    fun delete(then: () -> Unit) = viewModelScope.launch { log.value?.let { c.foods.deleteLog(it.id) }; then() }
}

    // Quick entry: kcal (required) and optional macros, for when you don't want to weight everything
    @Composable
    fun QuickFoodScreen(nav: NavHostController, date: String, meal: String, logId: String?) {
        val vm = forzaViewModel(key = "quick-${logId ?: "new"}") { QuickFoodViewModel(it, logId) }
        val log by vm.log.collectAsStateWithLifecycle()
        val ready by vm.ready.collectAsStateWithLifecycle()
        var nome by rememberSaveable { mutableStateOf("") }
        var kcal by rememberSaveable { mutableStateOf("") }
        var prot by rememberSaveable { mutableStateOf("") }
        var carb by rememberSaveable { mutableStateOf("") }
        var fat by rememberSaveable { mutableStateOf("") }
        var mealSel by rememberSaveable { mutableStateOf(meal) }
        // When editing, the fields start from the saved totals (the fake quantity of 100*k grams is never shown)
        LaunchedEffect(log) {
            val l = log ?: return@LaunchedEffect
            val t = Totals.of(l.per100g, l.quantitaG)
            if (kcal.isEmpty()) {
                nome = if (l.nome == FoodRepository.QUICK_DEFAULT_NAME) "" else l.nome
                kcal = fmtInt(t.kcal)
                prot = l.per100g.proteine?.let { fmtInt(t.proteine) }.orEmpty()
                carb = l.per100g.carbo?.let { fmtInt(t.carbo) }.orEmpty()
                fat = l.per100g.grassi?.let { fmtInt(t.grassi) }.orEmpty()
                mealSel = l.pasto
            }
        }
        val k = parseDecimal(kcal)
        val p = parseDecimal(prot)
        val c = parseDecimal(carb)
        val f = parseDecimal(fat)
        val macroOk = listOf(p, c, f).all { it == null || it in 0.0..1000.0 }
        val valid = k != null && k > 0 && k <= FoodRepository.QUICK_MAX_KCAL && macroOk
        // Warning, not a block: estimates can be off, but the value stays the user's
        val fromMacros = 4 * (p ?: 0.0) + 4 * (c ?: 0.0) + 9 * (f ?: 0.0)
        val mismatch = k != null && fromMacros > 0 && kotlin.math.abs(fromMacros - k) > maxOf(50.0, k * 0.2)

        Column(Modifier.fillMaxSize().imePadding()) {
            ForzaTopBar(stringResource(R.string.quick_title), onBack = { nav.popBackStack() }) {
                if (log != null) {
                    IconButton(onClick = { vm.delete {  nav.popBackStack() } }) {
                        Icon(ForzaIcons.Trash, stringResource(R.string.action_delete))
                    }
                }
            }
            if (!ready) { LoadingBox(); return@Column }
            Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                Text(stringResource(R.string.quick_hint), style = MaterialTheme.typography.bodyMedium,
                    color = LocalForzaColors.current.muted)
                Spacer(Modifier.height(12.dp))
                OutlinedTextField(nome, { nome = it.take(120) }, label = { Text(stringResource(R.string.quick_name)) },
                    singleLine = true, shape = ControlShape, modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                NumberField(kcal, { kcal = it }, stringResource(R.string.nut_kcal) + " *", Modifier.fillMaxWidth(),
                    suffix = "kcal", isError = kcal.isNotEmpty() && (k == null || k <= 0 || k > FoodRepository.QUICK_MAX_KCAL))
                SectionLabel(stringResource(R.string.quick_macros))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    NumberField(prot, { prot = it }, stringResource(R.string.macro_protein), Modifier.weight(1f), suffix = "g")
                    NumberField(carb, { carb = it }, stringResource(R.string.macro_carbs), Modifier.weight(1f), suffix = "g")
                    NumberField(fat, { fat = it }, stringResource(R.string.macro_fat), Modifier.weight(1f), suffix = "g")
                }
                if (mismatch) {
                    Spacer(Modifier.height(10.dp))
                    InfoBanner(stringResource(R.string.quick_mismatch, fmtInt(fromMacros)))
                }
                SectionLabel(stringResource(R.string.meal_label))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Labels.MEALS.forEach { m -> Chip(stringResource(Labels.meal(m)), mealSel == m, { mealSel = m }) }
                }
                Spacer(Modifier.height(16.dp))
            }
            PrimaryButton(stringResource(if (log != null) R.string.action_save else R.string.food_add_cta),
                { vm.save(date, mealSel, nome, k!!, p, c, f) { nav.popBackStack() } },
                enabled = valid, modifier = Modifier.fillMaxWidth().padding(16.dp), large = true)
        }
    }
