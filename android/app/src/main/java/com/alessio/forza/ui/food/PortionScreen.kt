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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.FoodLog
import com.alessio.forza.data.db.Per100g
import com.alessio.forza.data.repo.FoodItem
import com.alessio.forza.data.repo.Totals
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.Chip
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.NumberField
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.fmtInt
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.parseDecimal
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.theme.NumberStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class PortionViewModel(private val c: AppContainer, private val logId: String?, private val recipeId: String?) : ViewModel() {
    val food = MutableStateFlow(c.selectedFood.value)
    val log = MutableStateFlow<FoodLog?>(null)
    val ready = MutableStateFlow(logId == null)

    init {
        if (logId != null) viewModelScope.launch {
            val l = c.foods.getLog(logId)
            log.value = l
            if (l != null) food.value = FoodItem(l.fonte, l.foodRef, l.nome, l.marca, l.per100g, null,
                l.foodRef.takeIf { l.fonte == "off" })
            ready.value = true
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    val isFavorite = food.flatMapLatest { f -> if (f == null) flowOf(false) else c.foods.isFavorite(f.ref) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), false)

    fun toggleFavorite(f: FoodItem, fav: Boolean) = viewModelScope.launch { c.foods.setFavorite(f, fav) }

    fun save(date: String, meal: String, grams: Double, then: () -> Unit) = viewModelScope.launch {
        val l = log.value
        val f = food.value ?: return@launch
        when {
            recipeId != null -> c.recipes.addIngredient(recipeId, f, grams)
            l != null -> c.foods.updateLog(l.id, grams, meal)
            else -> c.foods.addLog(date, meal, f, grams)
        }

        then()
    }

    fun delete(then: () -> Unit) = viewModelScope.launch { log.value?.let { c.foods.deleteLog(it.id) }; then() }
}

@Composable
fun PortionScreen(nav: NavHostController, date: String, meal: String, logId: String?) {
    val recipeId = meal.takeIf { date == Routes.RECIPE_MODE }
    val vm = forzaViewModel(key = "portion-${logId ?: "new"}") { PortionViewModel(it, logId, recipeId) }
    val food by vm.food.collectAsStateWithLifecycle()
    val log by vm.log.collectAsStateWithLifecycle()
    val ready by vm.ready.collectAsStateWithLifecycle()
    val fav by vm.isFavorite.collectAsStateWithLifecycle()
    var grams by rememberSaveable { mutableStateOf("") }
    var mealSel by rememberSaveable { mutableStateOf(meal) }
    LaunchedEffect(food, log) {
        if (grams.isEmpty()) {
            grams = log?.quantitaG?.let { fmtInt(it) } ?: food?.porzioneG?.let { fmtInt(it) } ?: "100"
        }
        log?.let { mealSel = it.pasto }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        val f = food
        ForzaTopBar(f?.nome ?: "", onBack = { nav.popBackStack() }) {
            if (f != null) {
                IconButton(onClick = { vm.toggleFavorite(f, !fav) }) {
                    Icon(
                        if (fav) ForzaIcons.StarFilled else ForzaIcons.Star,
                        stringResource(if (fav) R.string.fav_remove else R.string.fav_add),
                        tint = if (fav) LocalForzaColors.current.pr else MaterialTheme.colorScheme.onSurface)
                }
            }
            if (log != null) {
                IconButton(onClick = { vm.delete { nav.popBackStack() } }) {
                    Icon(ForzaIcons.Trash, stringResource(R.string.action_delete))
                }
            }
        }
        if (!ready) { LoadingBox(); return@Column }
        if (f == null) {
            EmptyState(ForzaIcons.Food, stringResource(R.string.food_missing_title), stringResource(R.string.food_missing_body),
                action = stringResource(R.string.action_back), onAction = { nav.popBackStack() })
            return@Column
        }
        val g = parseDecimal(grams)
        val valid = g != null && g > 0 && g <= 5000
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            f.marca?.let { Text(it, style = MaterialTheme.typography.bodyMedium, color = LocalForzaColors.current.muted) }
            SectionLabel(stringResource(R.string.portion_title))
            NumberField(grams, { grams = it }, stringResource(R.string.portion_grams), Modifier.fillMaxWidth(), suffix = "g",
                isError = grams.isNotEmpty() && !valid)
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                f.porzioneG?.let { p ->
                    Chip(stringResource(R.string.portion_one, fmtInt(p)), g == p, { grams = fmtInt(p) })
                }
                listOf(50.0, 100.0, 150.0).forEach { v -> Chip("${fmtInt(v)} g", g == v, { grams = fmtInt(v) }) }
            }
            if (recipeId == null) {
                SectionLabel(stringResource(R.string.meal_label))
                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    Labels.MEALS.forEach { m -> Chip(stringResource(Labels.meal(m)), mealSel == m, { mealSel = m }) }
                }
            }
            SectionLabel(stringResource(R.string.nutrition_title))
            NutritionTable(f.per100g, if (valid) g else null)
            Spacer(Modifier.height(16.dp))
            PrimaryButton(stringResource(when {
                log != null -> R.string.action_save
                recipeId != null -> R.string.recipe_add_ingredient
                else -> R.string.food_add_cta
            }), {
                vm.save(date, mealSel, g!!) {
                    // New log: back to before the search (diary or recipe); edit: back one
                    if (logId != null || !nav.popBackStack("food/add/{date}/{meal}", inclusive = true)) nav.popBackStack()
                }
            },
                enabled = valid, modifier = Modifier.fillMaxWidth().padding(16.dp), large = true)

        }
    }
}

@Composable
fun NutritionTable(p: Per100g, grams: Double?) {
    val colors = LocalForzaColors.current
    val rows = listOf(
        Triple(R.string.nut_kcal, p.kcal, "kcal"), Triple(R.string.nut_protein, p.proteine, "g"),
        Triple(R.string.nut_carbs, p.carbo, "g"), Triple(R.string.nut_sugars, p.zuccheri, "g"),
        Triple(R.string.nut_fat, p.grassi, "g"), Triple(R.string.nut_saturated, p.saturi, "g"),
        Triple(R.string.nut_fibre, p.fibre, "g"), Triple(R.string.nut_salt, p.sale, "g"),
    )
    ForzaCard {
        Row {
            Spacer(Modifier.weight(1f))
            Text(stringResource(R.string.per_100g).uppercase(), style = MaterialTheme.typography.labelSmall, color = colors.muted,
                modifier = Modifier.width(88.dp))
            if (grams != null) {
                Text(stringResource(R.string.per_portion, fmtInt(grams)).uppercase(), style = MaterialTheme.typography.labelSmall,
                    color = colors.muted, modifier = Modifier.width(96.dp))
            }
        }
        rows.forEach { (label, v, unit) ->
            val sub = label == R.string.nut_sugars || label == R.string.nut_saturated
            Row(Modifier.padding(vertical = 5.dp)) {
                Text(stringResource(label), style = MaterialTheme.typography.bodyMedium,
                    color = if (sub) colors.muted else MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f).padding(start = if (sub) 12.dp else 0.dp))
                Text(v?.let { "%.1f %s".format(it, unit) } ?: "-", style = NumberStyle.copy(fontSize = 14.sp), modifier = Modifier.width(88.dp))
                if (grams != null) {
                    Text(v?.let { "%.1f %s".format(it * grams / 100, unit) } ?: "-", style = NumberStyle.copy(fontSize = 14.sp),
                        modifier = Modifier.width(96.dp))
                }
            }
        }
        if (grams != null) {
            val t = Totals.of(p, grams)
            Spacer(Modifier.height(6.dp))
            Text(stringResource(R.string.portion_summary, fmtInt(t.kcal), fmtInt(t.proteine), fmtInt(t.carbo), fmtInt(t.grassi)),
                style = MaterialTheme.typography.titleMedium)
        }
    }
}