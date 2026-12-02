package com.alessio.forza.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.RoutineExercise
import com.alessio.forza.data.repo.Exercise
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.Stepper
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.navigateTab
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue

class RoutineEditorViewModel(private val c: AppContainer, val routineId: String) : ViewModel() {
    val routine = c.workouts.observeRoutine(routineId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val items = c.workouts.observeRoutineExercises(routineId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val exercises = c.exercises.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun update(item: RoutineExercise) = viewModelScope.launch { c.workouts.updateRoutineExercise(item) }
    fun remove(id: String) = viewModelScope.launch { c.workouts.removeRoutineExercise(id) }
    fun move(id: String, delta: Int) = viewModelScope.launch { c.workouts.moveRoutineExercise(routineId, id, delta) }
    fun rename(name: String) = viewModelScope.launch { c.workouts.renameRoutine(routineId, name, routine.value?.note) }
    fun start(then: () -> Unit) = viewModelScope.launch {
        c.workouts.startWorkout(routineId, routine.value?.nome ?: "")
        then()
    }
}


@Composable
fun RoutineEditorScreen(nav: NavHostController, routineId: String) {
    val vm = forzaViewModel(key = "routine-$routineId") { RoutineEditorViewModel(it, routineId) }
    val routine by vm.routine.collectAsStateWithLifecycle()
    val items by vm.items.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val byId = remember(exercises) { exercises.orEmpty().associateBy { it.id } }
    var rename by rememberSaveable { mutableStateOf(false) }

    Column(Modifier.fillMaxSize()) {
        ForzaTopBar(routine?.nome ?: stringResource(R.string.routine_title), onBack = { nav.popBackStack() }) {
            IconButton(onClick = { rename = true }) { Icon(ForzaIcons.Edit, stringResource(R.string.action_rename)) }
        }
        val list = items
        when {
            list == null -> LoadingBox()
            list.isEmpty() -> EmptyState(ForzaIcons.Train, stringResource(R.string.routine_empty_title),
                stringResource(R.string.routine_empty_body), modifier = Modifier.weight(1f),
                action = stringResource(R.string.routine_add_exercise), onAction = { nav.navigate(Routes.library("routine", routineId)) })
            else -> LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp)) {
                itemsIndexed(list, key = { _, it -> it.id }) { idx, item ->
                    RoutineItemCard(item, byId[item.exerciseId], idx > 0, idx < list.lastIndex, onChange = vm::update, onRemove = { vm.remove(item.id) },
                        onUp = { vm.move(item.id, -1) }, onDown = { vm.move(item.id, 1) })
                    Spacer(Modifier.height(10.dp))
                }
                item {
                    SecondaryButton(stringResource(R.string.routine_add_exercise), { nav.navigate(Routes.library("routine", routineId)) },
                        icon = ForzaIcons.Plus, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
        if (!list.isNullOrEmpty()) {
            PrimaryButton(stringResource(R.string.session_start), { vm.start { nav.navigate(Routes.SESSION) { popUpTo(Routes.TRAIN) }}},
                icon = ForzaIcons.Play, modifier = Modifier.fillMaxWidth().padding(16.dp))
        }
    }
    if (rename) {
        NameDialog(stringResource(R.string.action_rename), routine?.nome.orEmpty(), { rename = false }) {
            vm.rename(it); rename = false
        }
    }
}

@Composable
private fun RoutineItemCard(item: RoutineExercise, ex: Exercise?, canUp: Boolean, canDown: Boolean, onChange: (RoutineExercise) -> Unit,
                            onRemove: () -> Unit, onUp: () -> Unit, onDown: () -> Unit,) {
    val timed = ex?.tipo == "tempo"
    ForzaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(exerciseName(ex), style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
            IconButton(onClick = onUp, enabled = canUp) { Icon(ForzaIcons.Up, stringResource(R.string.action_move_up)) }
            IconButton(onClick = onDown, enabled = canDown) { Icon(ForzaIcons.Down, stringResource(R.string.action_move_down)) }
            IconButton(onClick = onRemove) { Icon(ForzaIcons.Trash, stringResource(R.string.action_remove)) }
        }
        Spacer(Modifier.height(8.dp))
        val minus = stringResource(R.string.action_decrease)
        val plus = stringResource(R.string.action_increase)
        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
            Stepper(item.serieTarget.toString(), stringResource(R.string.field_sets),
                { onChange(item.copy(serieTarget = (item.serieTarget - 1).coerceAtLeast(1))) },
                { onChange(item.copy(serieTarget = (item.serieTarget + 1).coerceAtLeast(20))) },
                minusDesc = minus, plusDesc = plus)
            if (timed) {
                val d = item.durataTargetS ?: 60
                Stepper("${d}s", stringResource(R.string.field_duration),
                { onChange(item.copy(durataTargetS = (d - 15).coerceAtLeast(5))) },
                { onChange(item.copy(durataTargetS = d + 15)) }, minusDesc = minus, plusDesc = plus)
            } else {
                val mx = item.repsMax ?: item.repsMin ?: 10
                Stepper(if (item.repsMin != null && item.repsMin != mx) "${item.repsMin}-$mx" else "$mx", stringResource(R.string.field_reps_target),
                    { val n = (mx - 1).coerceAtLeast(1); onChange(item.copy(repsMax = n, repsMin = item.repsMin?.coerceAtMost(n))) },
                    { onChange(item.copy(repsMax = (mx + 1).coerceAtMost(100))) }, minusDesc = minus, plusDesc = plus)
            }
        }
        Spacer(Modifier.height(8.dp))
        val rest = item.recuperoS ?: 90
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(stringResource(R.string.field_rest).uppercase(), style = MaterialTheme.typography.labelSmall, color = LocalForzaColors.current.muted, modifier = Modifier.weight(1f))
            Stepper("${rest}s", "", { onChange(item.copy(recuperoS = (rest - 15).coerceAtLeast(0))) },
                { onChange(item.copy(recuperoS = (rest + 15).coerceAtMost(3600))) }, minusDesc = minus, plusDesc = plus)
        }
    }
}
