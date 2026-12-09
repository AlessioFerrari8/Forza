package com.alessio.forza.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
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
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import com.alessio.forza.ui.components.ForzaSheet
import com.alessio.forza.ui.components.SheetAction
import com.alessio.forza.ui.components.SquareIconButton
import com.alessio.forza.ui.components.TouchMin
import com.alessio.forza.ui.theme.NumberStyle

class RoutineEditorViewModel(private val c: AppContainer, val routineId: String) : ViewModel() {
    val routine = c.workouts.observeRoutine(routineId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val items = c.workouts.observeRoutineExercises(routineId).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val exercises = c.exercises.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun update(item: RoutineExercise) = viewModelScope.launch { c.workouts.updateRoutineExercise(item) }
    fun remove(id: String) = viewModelScope.launch { c.workouts.removeRoutineExercise(id) }
    fun move(id: String, delta: Int) = viewModelScope.launch { c.workouts.moveRoutineExercise(routineId, id, delta) }
    fun rename(name: String) = viewModelScope.launch { c.workouts.renameRoutine(routineId, name, routine.value?.note) }
    fun start(then: () -> Unit) = viewModelScope.launch {
        c.workouts.startWorkout(routineId, routine.value?.nome.orEmpty())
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
    var menuFor by remember { mutableStateOf<RoutineExercise?>(null) }
    val addExercise = { nav.navigate(Routes.library("routine", routineId)) }

    Column(Modifier.fillMaxSize()) {
        ForzaTopBar(routine?.nome ?: stringResource(R.string.routine_title), onBack = { nav.popBackStack() }) {
            IconButton(onClick = { rename = true }) { Icon(ForzaIcons.Edit, stringResource(R.string.action_rename)) }
        }
        val list = items
        when {
            list == null -> LoadingBox()
            list.isEmpty() -> EmptyState(ForzaIcons.Train, stringResource(R.string.routine_empty_title),
                stringResource(R.string.routine_empty_body), Modifier.weight(1f),
                action = stringResource(R.string.routine_add_exercise), onAction = addExercise)
            else -> LazyColumn(Modifier.weight(1f).padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                itemsIndexed(list, key = { _, it -> it.id }) { _, item ->
                    RoutineItemCard(item, byId[item.exerciseId], onChange = vm::update, onMenu = { menuFor = item })
                    Spacer(Modifier.height(10.dp))
                }
                item {
                    SecondaryButton(stringResource(R.string.routine_add_exercise), addExercise, Modifier.fillMaxWidth(),
                        icon = ForzaIcons.Plus, large = true)
                    Spacer(Modifier.height(16.dp))
                }
            }
        }
        if (!list.isNullOrEmpty()) {
            PrimaryButton(stringResource(R.string.session_start), { vm.start { nav.navigate(Routes.SESSION) { popUpTo(Routes.TRAIN) } } },
                Modifier.fillMaxWidth().padding(16.dp).navigationBarsPadding(), icon = ForzaIcons.Play, large = true)
        }
    }
    menuFor?.let { item ->
        val index = items.orEmpty().indexOfFirst { it.id == item.id }
        ForzaSheet(exerciseName(byId[item.exerciseId]), onDismiss = { menuFor = null }) {
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(stringResource(R.string.action_move_up), { vm.move(item.id, -1) }, Modifier.weight(1f),
                    enabled = index > 0, icon = ForzaIcons.Up)
                SecondaryButton(stringResource(R.string.action_move_down), { vm.move(item.id, 1) }, Modifier.weight(1f),
                    enabled = index < items.orEmpty().lastIndex, icon = ForzaIcons.Down)
            }
            SheetAction(stringResource(R.string.action_remove), ForzaIcons.Trash, { menuFor = null; vm.remove(item.id) }, danger = true)
        }
    }

    if (rename) {
        NameDialog(stringResource(R.string.action_rename), routine?.nome.orEmpty(), { rename = false }) {
            vm.rename(it)
            rename = false
        }
    }
}

@Composable
private fun RoutineItemCard(item: RoutineExercise, ex: Exercise?, onChange: (RoutineExercise) -> Unit, onMenu: () -> Unit) {
    val name = exerciseName(ex)
    ForzaCard {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(name.uppercase(), style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
            IconButton(onClick = onMenu) { Icon(ForzaIcons.More, stringResource(R.string.action_more) + ": " + name) }
        }
        Spacer(Modifier.height(4.dp))
        TargetRow(stringResource(R.string.field_sets), item.serieTarget.toString(),
            { onChange(item.copy(serieTarget = (item.serieTarget - 1).coerceAtLeast(1))) },
            { onChange(item.copy(serieTarget = (item.serieTarget + 1).coerceAtLeast(20))) })
        if (ex?.tipo == "tempo") {
            val d = item.durataTargetS ?: 60
            TargetRow(stringResource(R.string.field_duration), "$d s",
                { onChange(item.copy(durataTargetS = (d - 15).coerceAtLeast(15))) },
                { onChange(item.copy(durataTargetS = d + 15)) })
        } else {
            val max = item.repsMax ?: item.repsMin ?: 10
            val min = item.repsMin
            TargetRow(stringResource(R.string.field_reps_target), if (min != null && min != max) "$min-$max" else "$max",
                { val n = (max - 1).coerceAtLeast(1); onChange(item.copy(repsMax = n, repsMin = min?.coerceAtMost(n))) },
                { onChange(item.copy(repsMax = (max + 1).coerceAtMost(100))) })
        }
        val rest = item.recuperoS ?: 90
        TargetRow(stringResource(R.string.field_rest), "$rest s",
            { onChange(item.copy(recuperoS = (rest - 15).coerceAtLeast(0))) },
            { onChange(item.copy(recuperoS = (rest + 15).coerceAtMost(3600))) })
    }
}

// One target x row: label on the left, minus, value and plus on the right
@Composable
private fun TargetRow(label: String, value: String, onMinus: () -> Unit, onPlus: () -> Unit) {
    Row(Modifier.fillMaxWidth().padding(vertical = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Text(label, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        SquareIconButton(ForzaIcons.Minus, stringResource(R.string.action_decrease) + " " + label, onMinus, size = TouchMin)
        Text(value, style = NumberStyle, textAlign = TextAlign.Center, modifier = Modifier.width(72.dp))
        SquareIconButton(ForzaIcons.Plus, stringResource(R.string.action_increase) + " " + label, onPlus, size = TouchMin)
    }
}
