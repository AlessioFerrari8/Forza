package com.alessio.forza.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.repo.Exercise
import com.alessio.forza.data.repo.RoutineSummary
import com.alessio.forza.domain.Formulas
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.HBarChart
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.components.StatBlock
import com.alessio.forza.ui.components.TouchMin
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate

class TrainViewModel(private val c: AppContainer) : ViewModel() {
    private val weekStart = Formulas.isoWeekStart(LocalDate.now())
    val routines: StateFlow<List<RoutineSummary>?> = c.workouts.routineSummaries.stateIn(viewModelScope,
        SharingStarted.WhileSubscribed(5000), null)
    val active = c.workouts.activeWorkout.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val weekly = c.workouts.weeklySets(weekStart).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val streak = c.workouts.streakWeeks().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val thisWeek = c.workouts.workoutsThisWeek().stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0)
    val exercises = c.exercises.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    fun start(routineId: String?, name: String, then: () -> Unit) = viewModelScope.launch {
        c.workouts.startWorkout(routineId, name)
        then()
    }

    fun create(name: String, then: (String) -> Unit) = viewModelScope.launch { then(c.workouts.createRoutine(name)) }
    fun duplicate(id: String, suffix: String) = viewModelScope.launch { c.workouts.duplicateRoutine(id, suffix) }
    fun move(id: String, delta: Int) = viewModelScope.launch { c.workouts.moveRoutine(id, delta) }
    fun delete(id: String) = viewModelScope.launch { c.workouts.deleteRoutine(id) }
}

@Composable
fun exerciseName(ex: Exercise?): String {
    if (ex == null) return stringResource(R .string.unknown_exercise)
    return ex.name(LocalConfiguration.current.locales[0].language)
}

@Composable
fun TrainScreen(nav: NavHostController) {
    val vm = forzaViewModel { TrainViewModel(it) }
    val routines by vm.routines.collectAsStateWithLifecycle()
    val active by vm.active.collectAsStateWithLifecycle()
    val weekly by vm.weekly.collectAsStateWithLifecycle()
    val streak by vm.streak.collectAsStateWithLifecycle()
    val thisWeek by vm.thisWeek.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    var newDialog by rememberSaveable { mutableStateOf(false) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val emptyName = stringResource(R.string.session_free_name)
    val copySuffix = stringResource(R.string.routine_copy_suffix)

    Column(Modifier.fillMaxSize()) {
        ForzaTopBar(stringResource(R.string.tab_train)) {
            IconButton(onClick = { nav.navigate(Routes.HISTORY) }, modifier = Modifier.padding(end = 4.dp)) {
                Icon(ForzaIcons.History, stringResource(R.string.history_title))
            }
        }
        LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
            item {
                val a = active
                if (a != null) {
                    ForzaCard(onClick = { nav.navigate(Routes.SESSION) }) {
                        Text(stringResource(R.string.session_in_progress).uppercase(), style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.primary)
                        Text(a.nome, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(8.dp))
                        PrimaryButton(stringResource(R.string.session_resume), { nav.navigate(Routes.SESSION) },
                            icon = ForzaIcons.Play, modifier = Modifier.fillMaxWidth())
                    }
                } else {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PrimaryButton(stringResource(R.string.session_start_empty),
                            { vm.start(null, emptyName) { nav.navigate(Routes.SESSION) } },
                            icon = ForzaIcons.Play, modifier = Modifier.weight(1f))
                        SecondaryButton(stringResource(R.string.exercises_title), { nav.navigate(Routes.library()) })
                    }
                }
            }
            item {
                SectionLabel(stringResource(R.string.train_this_week))
                ForzaCard {
                    Row {
                        StatBlock(thisWeek.toString(), stringResource(R.string.stat_workouts), Modifier.weight(1f))
                        StatBlock(streak.toString(), stringResource(R.string.stat_streak_weeks), Modifier.weight(1f),
                            accent = if (streak > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface)
                        StatBlock(weekly.values.sum().toString(), stringResource(R.string.stat_sets), Modifier.weight(1f))
                    }
                    if (weekly.isNotEmpty()) {
                        Spacer(Modifier.height(16.dp))
                        Text(stringResource(R.string.weekly_sets_by_group).uppercase(), style = MaterialTheme.typography.labelSmall, color = LocalForzaColors.current.muted)
                        Spacer(Modifier.height(8.dp))
                        HBarChart(weekly.entries.sortedByDescending { it.value }.map { stringResource(Labels.group(it.key)) to it.value })
                    }
                }
            }

            item {
                SectionLabel(stringResource(R.string.routines_title)) {
                    IconButton(onClick = { newDialog = true}) { Icon(ForzaIcons.Plus, stringResource(R.string.routine_new)) }
                }
            }
            val list = routines
            when {
                list == null -> item { LoadingBox() }
                list.isEmpty() -> item {
                    EmptyState(ForzaIcons.Train, stringResource(R.string.routines_empty_title),
                        stringResource(R.string.routines_empty_body), action = stringResource(R.string.routine_new),
                        onAction = { newDialog = true })
                }
                else -> items(list, key = { it.routine.id }) { rs ->
                    RoutineCard(rs, byId, active == null,
                        onStart = { vm.start(rs.routine.id, rs.routine.nome) { nav.navigate(Routes.SESSION) } },
                        onEdit = { nav.navigate(Routes.routine(rs.routine.id)) },
                        onDuplicate = { vm.duplicate(rs.routine.id, copySuffix) },
                        onUp = { vm.move(rs.routine.id, -1) }, onDown = { vm.move(rs.routine.id, 1) },
                        onDelete = { deleteId = rs.routine.id })
                    Spacer(Modifier.height(10.dp))
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }

    if (newDialog) {
        NameDialog(stringResource(R.string.routine_new), "", onDismiss = { newDialog = false }) { name ->
            newDialog = false
            vm.create(name) { id -> nav.navigate(Routes.routine(id)) }
        }
    }
    deleteId?.let { id ->
        ConfirmDialog(stringResource(R.string.routine_delete_q), stringResource(R.string.routine_delete_body),
            onDismiss = { deleteId = null }) { vm.delete(id); deleteId = null }
    }
}

@Composable
private fun RoutineCard(rs: RoutineSummary, byId: Map<String, Exercise>, canStart: Boolean, onStart: () -> Unit, onEdit: () -> Unit, onDuplicate: () -> Unit, onUp: () -> Unit, onDown: () -> Unit, onDelete: () -> Unit) {
    var menu by remember { mutableStateOf(false) }
    ForzaCard(onClick = onEdit) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) {
                Text(rs.routine.nome, style = MaterialTheme.typography.titleLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                val names = rs.exercises.map { byId[it.exerciseId] }.map { exerciseName(it) }
                Text(
                    if (names.isEmpty()) stringResource(R.string.routine_no_exercises) else names.joinToString(
                        " · "
                    ),
                    style = MaterialTheme.typography.bodyMedium,
                    color = LocalForzaColors.current.muted,
                    maxLines = 2,
                )
            }
            Box {
                IconButton(onClick = { menu = true }, modifier = Modifier.width(TouchMin)) {
                    Icon(ForzaIcons.More, stringResource(R.string.action_more))
                }
                DropdownMenu(menu, { menu = false}) {
                    DropdownMenuItem({ Text(stringResource(R.string.action_edit)) }, { menu = false; onEdit() })
                    DropdownMenuItem({ Text(stringResource(R.string.action_duplicate)) }, { menu = false; onDuplicate() })
                    DropdownMenuItem({ Text(stringResource(R.string.action_move_up)) }, { menu = false; onUp() })
                    DropdownMenuItem({ Text(stringResource(R.string.action_move_down)) }, { menu = false; onDown() })
                    DropdownMenuItem({ Text(stringResource(R.string.action_delete)) }, { menu = false; onDelete() })

                }
            }
        }
        if (canStart && rs.exercises.isNotEmpty()) {
            Spacer(Modifier.height(10.dp))
            PrimaryButton(stringResource(R.string.session_start), onStart, icon = ForzaIcons.Play, modifier = Modifier.fillMaxWidth())
        }
    }
}
@Composable
fun NameDialog(title: String, initial: String, onDismiss: () -> Unit, onConfirm: (String) -> Unit) {
    var name by rememberSaveable { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(name, { name = it.take(120) }, label = { Text(stringResource(R.string.field_name)) },
                singleLine = true, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            com.alessio.forza.ui.components.GhostButton(stringResource(R.string.action_save),
                { if (name.isNotBlank()) onConfirm(name.trim()) })
        },
        dismissButton = { com.alessio.forza.ui.components.GhostButton(stringResource(R.string.action_cancel), onDismiss) },
    )
}

@Composable
fun ConfirmDialog(title: String, body: String, confirm: String = stringResource(R.string.action_delete),
                  onDismiss: () -> Unit, onConfirm: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = { Text(body) },
        confirmButton = { com.alessio.forza.ui.components.GhostButton(confirm, onConfirm, color = MaterialTheme.colorScheme.error) },
        dismissButton = { com.alessio.forza.ui.components.GhostButton(stringResource(R.string.action_cancel), onDismiss) },
    )
}