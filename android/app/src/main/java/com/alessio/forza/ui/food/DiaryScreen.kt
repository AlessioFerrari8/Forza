package com.alessio.forza.ui.food

import android.app.AlertDialog
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.paddingFrom
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.FoodLog
import com.alessio.forza.data.db.Profile
import com.alessio.forza.data.db.WaterLog
import com.alessio.forza.data.repo.FoodRepository
import com.alessio.forza.data.repo.Totals
import com.alessio.forza.data.repo.totals
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.GhostButton
import com.alessio.forza.ui.components.InfoBanner
import com.alessio.forza.ui.components.ListGroup
import com.alessio.forza.ui.components.ListRow
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.MeterBar
import com.alessio.forza.ui.components.NumberField
import com.alessio.forza.ui.components.PageTitle
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.Ring
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.components.TouchMin
import com.alessio.forza.ui.fmtDate
import com.alessio.forza.ui.fmtInt
import com.alessio.forza.ui.fmtShortDate
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.theme.NumberStyle
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

@OptIn(ExperimentalCoroutinesApi::class)
class DiaryViewModel(private val c: AppContainer) : ViewModel() {
    val date = MutableStateFlow(LocalDate.now())
    val logs: StateFlow<List<FoodLog>?> = date.flatMapLatest { c.foods.observeDay(it.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val water: StateFlow<List<WaterLog>> = date.flatMapLatest { c.foods.observeWater(it.toString()) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val week: StateFlow<List<Pair<LocalDate, Double>>> = date.flatMapLatest { c.foods.kcalPerDay(it, 7) }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val profile: StateFlow<Profile?> = c.profiles.observe(c.ownerId())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun shift (days: Long) { date.value = date.value.plusDays(days) }
    fun addWater(ml: Int) = viewModelScope.launch { c.foods.addWater(date.value.toString(), ml) }
    // Same meal as the day before: the usual breakfast in one tap
    fun copyYesterday(meal: String) = viewModelScope.launch {
        c.foods.copyMeal(date.value.minusDays(1).toString(), date.value.toString(), meal)
    }
    fun undoWater() = viewModelScope.launch { water.value.lastOrNull()?.let { c.foods.deleteWater(it.id) } }
}

@Composable
fun DiaryScreen(nav: NavHostController) {
    val vm = forzaViewModel { DiaryViewModel(it) }
    val date by vm.date.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val water by vm.water.collectAsStateWithLifecycle()
    val profile by vm.profile.collectAsStateWithLifecycle()
    val week by vm.week.collectAsStateWithLifecycle()
    val list = logs
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        PageTitle(stringResource(R.string.tab_food)) {
            IconButton(onClick = { nav.navigate(Routes.RECIPES) }) { Icon(ForzaIcons.Recipe, stringResource(R.string.recipes_title)) }
            IconButton(onClick = { nav.navigate(Routes.GOALS) }) { Icon(ForzaIcons.Flame, stringResource(R.string.goals_title)) }
        }
        DateSwitcher(date, vm::shift)
        if (list == null) { LoadingBox(); return@Column }
        LazyColumn(Modifier.fillMaxSize()) {
            item {
                Spacer(Modifier.height(12.dp))
                if (profile?.kcalObiettivo == null) {
                    InfoBanner(stringResource(R.string.goals_missing), action = stringResource(R.string.goals_set),
                        onAction = { nav.navigate(Routes.GOALS) })
                    Spacer(Modifier.height(12.dp))
                }
                TotalsCard(list.totals(), profile)
            }
            // water section
            item {
                SectionLabel(stringResource(R.string.water_title))
                WaterCard(water.sumOf { it.ml }, profile?.acquaMlObiettivo ?: 2000, onAdd = vm::addWater, onUndo = vm::undoWater, canUndo = water.isNotEmpty())
            }
            Labels.MEALS.forEach { meal ->
                item(key = meal) {
                        val entries = list.filter { it.pasto == meal }
                        SectionLabel(stringResource(Labels.meal(meal))) {
                            Text("${fmtInt(entries.totals().kcal)} kcal", style = NumberStyle, color = LocalForzaColors.current.muted)
                            GhostButton(stringResource(R.string.food_add_short), { nav.navigate(Routes.addFood(date.toString(), meal)) })
                        }
                        ListGroup {
                            if (entries.isEmpty()) {
                                ListRow(stringResource(R.string.meal_empty), divider = false, trailing = {
                                    GhostButton(stringResource(R.string.meal_copy_yesterday), { vm.copyYesterday (meal) })
                                })
                            }
                            entries.forEachIndexed { i, e -> LogRow(e, divider = i > 0) {
                                nav.navigate(if (e.fonte == FoodRepository.FONTE_QUICK) Routes.quickFood(date.toString(), meal, e.id)
                                else Routes.portion(date.toString(), meal, e.id))
                            } }
                        }
                    }
                }
                item {
                    SectionLabel(stringResource(R.string.diary_week))
                    WeekCard(week, profile?.kcalObiettivo)
                    Spacer(Modifier.height(24.dp))
                }
        }
    }
}

// One bar per day, against the goal when there is one, otherwise against the highest day of the week
@Composable
private fun WeekCard(days: List<Pair<LocalDate, Double>>, goal: Int?) {
    val scale = (goal?.toDouble() ?: days.maxOfOrNull { it.second } ?: 0.0).coerceAtLeast(1.0)
    ForzaCard {
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            days.asReversed().forEach { (d, kcal) ->
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(fmtShortDate(d), style = MaterialTheme.typography.bodyMedium, modifier = Modifier.width(64.dp))
                    MeterBar((kcal / scale).toFloat(), MaterialTheme.colorScheme.primary, Modifier.weight(1f), height = 8.dp)
                    Text(fmtInt(kcal), style = NumberStyle.copy(fontSize = 15.sp), textAlign = TextAlign.End, modifier = Modifier.width(56.dp))
                }
            }
        }
    }
}

@Composable
fun DateSwitcher(date: LocalDate, shift: (Long) -> Unit) {
    val today = LocalDate.now()
    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        IconButton(onClick = { shift(-1) }, modifier = Modifier.size(TouchMin)) {
            Icon(ForzaIcons.Back, stringResource(R.string.day_previous))
        }
        Text(
            when (date) {
                today -> stringResource(R.string.day_today)
                today.minusDays(1) -> stringResource(R.string.day_yesterday)
                else -> fmtDate(date)
            }.uppercase(),
            style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), textAlign = TextAlign.Center,
        )
        IconButton(onClick = { shift(1) }, enabled = date < today, modifier = Modifier.size(TouchMin)) {
            Icon(ForzaIcons.Forward, stringResource(R.string.day_next),
                tint = if (date < today) MaterialTheme.colorScheme.onSurface else Color.Transparent)
        }
    }
}

@Composable
fun TotalsCard(t: Totals, p: Profile?) {
    val colors = LocalForzaColors.current
    val goalKcal = p?.kcalObiettivo
    ForzaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            val remaining = goalKcal?.let { it - t.kcal }
            val desc = if(goalKcal != null) stringResource(R.string.kcal_desc_goal, fmtInt(t.kcal), goalKcal)
            else stringResource(R.string.kcal_desc, fmtInt(t.kcal))
            Ring((goalKcal?.let { t.kcal / it } ?: 0.0).toFloat(), MaterialTheme.colorScheme.primary,
                Modifier.size(132.dp).semantics { contentDescription = desc }, stroke = 12.dp) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Text(fmtInt(remaining?.coerceAtLeast(0.0) ?: t.kcal), style = NumberStyle.copy(fontSize = 30.sp))
                    Text(stringResource(if (remaining != null) R.string.kcal_left else R.string.kcal_eaten).uppercase(),
                        style = MaterialTheme.typography.labelSmall, color = colors.muted)
                }
            }
            Spacer(Modifier.width(16.dp))
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MacroLine(stringResource(R.string.macro_protein), t.proteine, p?.proteineG, colors.protein)
                MacroLine(stringResource(R.string.macro_carbs), t.carbo, p?.carboG, colors.carbs)
                MacroLine(stringResource(R.string.macro_fat), t.grassi, p?.grassiG, colors.fat)
            }
        }
        Spacer(Modifier.height(12.dp))
        Text(stringResource(R.string.totals_detail, fmtInt(t.kcal), goalKcal?.toString() ?: "-", "%.1f".format(t.zuccheri),
            "%.1f".format(t.saturi), "%.1f".format(t.fibre), "%.2f".format(t.sale)),
            style = MaterialTheme.typography.bodySmall, color = colors.muted,)
    }
}

@Composable
private fun MacroLine(label: String, value: Double, goal: Int?, color: Color) {
    Column(Modifier.semantics(mergeDescendants = true) { }) {
        Row {
            Text(label.uppercase(), style = MaterialTheme.typography.labelSmall, modifier = Modifier.weight(1f))
            Text(if (goal != null) "${fmtInt(value)}/$goal g" else "${fmtInt(value)} g", style = NumberStyle.copy(fontSize = 13.sp))
        }
        Spacer(Modifier.height(4.dp))
        MeterBar(if (goal != null && goal > 0) (value / goal).toFloat() else 0f, color, height = 8.dp)
    }
}

@Composable
private fun LogRow(e: FoodLog, divider: Boolean, onClick: () -> Unit) {
    val t = Totals.of(e.per100g, e.quantitaG)
    ListRow(
        title = e.nome,
        divider = divider,
        onClick = onClick,
        subtitle = (if (e.fonte == FoodRepository.FONTE_QUICK) stringResource(R.string.quick_label) else "${fmtInt(e.quantitaG)} g") + (e.marca?.let { " · $it " } ?: "") + " · P ${fmtInt(t.proteine)} · C ${fmtInt(t.carbo)} " +
                "· ${fmtInt(t.grassi)}",
        trailing = { Text("${fmtInt(t.kcal)} kcal", style = NumberStyle.copy(fontSize = 15.sp), modifier = Modifier.padding(end = 8.dp)) },
        )
}

@Composable
fun WaterCard(ml: Int, goal: Int, onAdd: (Int) -> Unit, onUndo: () -> Unit, canUndo: Boolean) {
    val colors = LocalForzaColors.current
    var custom by rememberSaveable { mutableStateOf(false) }
    ForzaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Icon(ForzaIcons.Water, null, tint = colors.water)
            Spacer(Modifier.width(8.dp))
            Text("$ml / $goal ml", style = NumberStyle.copy(fontSize = 20.sp), modifier = Modifier.weight(1f))
            if (canUndo) GhostButton(stringResource(R.string.action_undo), onUndo)
        }
        Spacer(Modifier.height(8.dp))
        MeterBar(if (goal > 0) ml / goal.toFloat() else 0f, colors.water)
        Spacer(Modifier.height(10.dp))
        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            SecondaryButton("+250 ml", { onAdd (250) }, modifier = Modifier.weight(1f))
            SecondaryButton("+500 ml", { onAdd (500) }, modifier = Modifier.weight(1f))
            SecondaryButton(stringResource(R.string.water_other), { custom = true }, modifier = Modifier.weight(1f))
        }
    }
    if (custom) WaterDialog(onDismiss = { custom = false }, onConfirm = { onAdd(it); custom = false })
}

// Any amount between 1 and 5000 ml, for the glass or bottle that is not 250 or 500
@Composable
private fun WaterDialog(onDismiss: () -> Unit, onConfirm: (Int) -> Unit) {
    var text by rememberSaveable { mutableStateOf("") }
    val ml = text.toIntOrNull()
    val ok = ml != null && ml in 1..5000
    androidx.compose.material3.AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.water_custom_title)) },
        text = { NumberField(text, { text = it }, stringResource(R.string.water_title), decimal = false,
            suffix = "ml", isError = text.isNotEmpty() && !ok) },
        confirmButton = { PrimaryButton(stringResource(R.string.action_add), { onConfirm(ml!!) }, enabled = ok) },
        dismissButton = { GhostButton(stringResource(R.string.action_cancel), onDismiss) },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
}