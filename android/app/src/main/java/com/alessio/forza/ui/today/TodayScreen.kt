package com.alessio.forza.ui.today

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.Routine
import com.alessio.forza.data.db.WeightLog
import com.alessio.forza.data.repo.totals
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.GhostButton
import com.alessio.forza.ui.components.MeterBar
import com.alessio.forza.ui.components.PageTitle
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.components.StatBlock
import com.alessio.forza.ui.fmtDate
import com.alessio.forza.ui.fmtWeight
import com.alessio.forza.ui.food.TotalsCard
import com.alessio.forza.ui.food.WaterCard
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.navigateTab
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.weightUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate
import java.time.LocalTime

class TodayViewModel(private val c: AppContainer) : ViewModel() {
    private val day = LocalDate.now().toString()
    val profile = c.profiles.observe(c.ownerId())
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val logs = c.foods.observeDay(day)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    val water = c.foods.observeWater(day).map { l -> l.sumOf { it.ml } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val active =
        c.workouts.activeWorkout.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val streak =
        c.workouts.streakWeeks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val steps = c.steps.observeRange(day, day).map { it[day] ?: 0 }.stateIn(viewModelScope,
        SharingStarted.WhileSubscribed(5000), 0)
    val weights = c.body.weights.stateIn(
        viewModelScope,
        SharingStarted.WhileSubscribed(5000),
        emptyList<WeightLog>()
    )
    val next = MutableStateFlow<Routine?>(null)

    // The next routine is a one-shot query, not a Flow: read it again every time the screen opens
    fun refresh() = viewModelScope.launch {
        next.value = c.workouts.nextRoutine()
        // Steps: quiet update from Health Connect if it was connected once. No error on screen here: the steps screen shows them
        if (c.prefs.healthConnectEnabled) runCatching {
            if (c.healthConnect.hasPermission()) c.steps.importDaily(c.healthConnect.readDaily(3))
        }
    }

    fun addWater(ml: Int) = viewModelScope.launch { c.foods.addWater(day, ml) }
    fun undoWater() = viewModelScope.launch {
        c.foods.observeWater(day).first().lastOrNull()?.let { c.foods.deleteWater(it.id) }
    }

    fun start(routineId: String?, name: String, then: () -> Unit) = viewModelScope.launch {
        c.workouts.startWorkout(routineId, name)
        then()
    }
}

@Composable
fun TodayScreen(nav: NavHostController) {
    val vm = forzaViewModel { TodayViewModel(it) }
    val profile by vm.profile.collectAsStateWithLifecycle()
    val logs by vm.logs.collectAsStateWithLifecycle()
    val water by vm.water.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val steps by vm.steps.collectAsStateWithLifecycle()
    val weights by vm.weights.collectAsStateWithLifecycle()
    val next by vm.next.collectAsStateWithLifecycle()
    LaunchedEffect(Unit) { vm.refresh() }
    val muted = LocalForzaColors.current.muted
    val freeName = stringResource(R.string.session_free_name)
    val today = LocalDate.now()

    Column(
        Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
        PageTitle(stringResource(R.string.today_title)) {
            IconButton(onClick = { nav.navigate(Routes.SETTINGS) }) { Icon(ForzaIcons.Settings, stringResource(R.string.settings_title)) }
        }
        Text(fmtDate(today), style = MaterialTheme.typography.bodyMedium, color = muted)

        SectionLabel(stringResource(R.string.today_training))
        val a = active
        if (a != null) {
            ForzaCard(onClick = { nav.navigate(Routes.SESSION) }) {
                Text(
                    stringResource(R.string.session_in_progress).uppercase(),
                    style = MaterialTheme.typography.labelMedium,
                    color = muted
                )
                Text(a.nome, style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(12.dp))
                PrimaryButton(
                    stringResource(R.string.session_resume),
                    { nav.navigate(Routes.SESSION) },
                    icon = ForzaIcons.Play,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        } else {
            ForzaCard {
                val n = next
                Text(
                    stringResource(if (n != null) R.string.today_next_routine else R.string.today_no_routine).uppercase(),
                    style = MaterialTheme.typography.labelMedium, color = muted
                )
                Text(
                    n?.nome ?: stringResource(R.string.today_free_session),
                    style = MaterialTheme.typography.titleLarge
                )
                Spacer(Modifier.height(12.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    PrimaryButton(stringResource(R.string.session_start), {
                        vm.start(n?.id, n?.nome ?: freeName) { nav.navigate(Routes.SESSION) }
                    }, icon = ForzaIcons.Play, modifier = Modifier.weight(1f))
                    SecondaryButton(
                        stringResource(R.string.routines_title),
                        { nav.navigateTab(Routes.TRAIN) })
                }
                Spacer(Modifier.height(10.dp))
                Text(
                    stringResource(R.string.today_streak, streak),
                    style = MaterialTheme.typography.bodyMedium,
                    color = muted
                )
            }
        }

        SectionLabel(stringResource(R.string.today_nutrition)) {
            GhostButton(stringResource(R.string.food_add_short), {
                nav.navigate(
                    Routes.addFood(
                        today.toString(),
                        Labels.mealForHour(LocalTime.now().hour)
                    )
                )
            })
        }
        TotalsCard(logs.totals(), profile)

        SectionLabel(stringResource(R.string.water_title))
        WaterCard(water, profile?.acquaMlObiettivo ?: 2000, vm::addWater, vm::undoWater, water > 0)

        SectionLabel(stringResource(R.string.steps_title))
        val stepGoal = profile?.passiObiettivo ?: 8000
        ForzaCard(onClick = { nav.navigate(Routes.STEPS) }) {
            StatBlock(steps.toString(), stringResource(R.string.steps_today_of, stepGoal))
            Spacer(Modifier.height(10.dp))
            MeterBar(if (stepGoal > 0) steps / stepGoal.toFloat() else 0f, MaterialTheme.colorScheme.primary)
        }

        SectionLabel(stringResource(R.string.weight_title))
        ForzaCard(onClick = { nav.navigate(Routes.WEIGHT) }) {
            val last = weights.lastOrNull()
            StatBlock(last?.let { fmtWeight(it.pesoKg) } ?: "-",
                last?.let { fmtDate(LocalDate.parse(it.data)) }
                    ?: stringResource(R.string.weight_log_cta),
                unit = weightUnit())
        }
        Spacer(Modifier.height(32.dp))
    }

}