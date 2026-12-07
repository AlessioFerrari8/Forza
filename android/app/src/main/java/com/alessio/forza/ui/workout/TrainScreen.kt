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
import com.alessio.forza.ui.components.DoneButton
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaSheet
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.GhostButton
import com.alessio.forza.ui.components.HBarChart
import com.alessio.forza.ui.components.ListGroup
import com.alessio.forza.ui.components.ListRow
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.MetaText
import com.alessio.forza.ui.components.PageTitle
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.components.SheetAction
import com.alessio.forza.ui.components.SquareIconButton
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
    var menuFor by remember { mutableStateOf<RoutineSummary?>(null) }
    var deleteId by rememberSaveable { mutableStateOf<String?>(null) }
    val freeName = stringResource(R.string.session_free_name)
    val copySuffix = stringResource(R.string.routine_copy_suffix)

    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            PageTitle(stringResource(R.string.tab_train))
            val a = active
            if (a != null) {
                DoneButton(stringResource(R.string.session_resume_named, a.nome), { nav.navigate(Routes.SESSION) },
                    Modifier.fillMaxWidth(), icon = ForzaIcons.Play, large = true)
            } else {
                PrimaryButton(stringResource(R.string.session_start_empty), { vm.start(null, freeName) { nav.navigate(Routes.SESSION) } },
                    Modifier.fillMaxWidth(), icon = ForzaIcons.Plus, large = true)
            }
            Spacer(Modifier.height(12.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                SecondaryButton(stringResource(R.string.history_title), { nav.navigate(Routes.HISTORY) },
                    Modifier.weight(1f), icon = ForzaIcons.History)
                SecondaryButton(stringResource(R.string.exercises_title), { nav.navigate(Routes.library()) },
                    Modifier.weight(1f), icon = ForzaIcons.Train)
            }
        }
        item {
            SectionLabel(stringResource(R.string.routines_title)) {
                GhostButton(stringResource(R.string.routine_new), { newDialog = true }, icon = ForzaIcons.Plus)
            }
        }
        item {
            val list = routines
            when {
                list == null -> LoadingBox()
                list.isEmpty() -> EmptyState(ForzaIcons.Train, stringResource(R.string.routines_empty_title),
                    stringResource(R.string.routines_empty_body), action = stringResource(R.string.routine_new),
                    onAction = { newDialog = true })
                else -> ListGroup {
                    list.forEachIndexed { i, rs ->
                        RoutineRow(rs, byId, divider = i > 0, canStart = active == null,
                            onOpen = { nav.navigate(Routes.routine(rs.routine.id)) },
                            onMenu = { menuFor = rs},
                            onStart = { vm.start(rs.routine.id, rs.routine.nome) { nav.navigate(Routes.SESSION) } })
                    }
                }
            }
        }
        item {
            SectionLabel(stringResource(R.string.train_this_week))
            WeekCard(thisWeek, streak, weekly)
            Spacer(Modifier.height(32.dp))
        }
    }

    menuFor?.let { rs ->
        val id = rs.routine.id
        ForzaSheet(rs.routine.nome, onDismiss = { menuFor = null }) {
            SheetAction(stringResource(R.string.action_edit), ForzaIcons.Edit, { menuFor = null; nav.navigate(Routes.routine(id)) })
            SheetAction(stringResource(R.string.action_duplicate), ForzaIcons.Copy, { menuFor = null; vm.duplicate(id, copySuffix) })
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SecondaryButton(stringResource(R.string.action_move_up), { vm.move(id, -1) }, Modifier.weight(1f), icon = ForzaIcons.Up)
                SecondaryButton(stringResource(R.string.action_move_down), { vm.move(id, 1) }, Modifier.weight(1f), icon = ForzaIcons.Down)
            }
            SheetAction(stringResource(R.string.action_delete), ForzaIcons.Trash, { menuFor = null; deleteId = id }, danger = true)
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
private fun RoutineRow(rs: RoutineSummary, byId: Map<String, Exercise>, divider: Boolean, canStart: Boolean, onOpen: () -> Unit, onMenu: () -> Unit, onStart: () -> Unit) {
    val names = rs.exercises.map { exerciseName(byId[it.exerciseId]) }
    ListRow(
        title = rs.routine.nome,
        subtitle = if (names.isEmpty()) stringResource(R.string.routine_no_exercises) else names.joinToString(" · "),
        divider = divider,
        onClick = onOpen,
    ) {
        IconButton(onClick = onMenu) { Icon(ForzaIcons.More, stringResource(R.string.action_more) + ": " + rs.routine.nome) }
        if (canStart && names.isNotEmpty()) {
            SquareIconButton(ForzaIcons.Play, stringResource(R.string.session_start) + ": " + rs.routine.nome, onStart, size = 48.dp)
        }
    }
}

@Composable
private fun WeekCard(workouts: Int, streak: Int, weekly: Map<String, Int>) {
    ForzaCard {
        Row {
            StatBlock(workouts.toString(), stringResource(R.string.stat_workouts), Modifier.weight(1f))
            StatBlock(streak.toString(), stringResource(R.string.stat_streak), Modifier.weight(1f), unit = stringResource(R.string.unit_weeks))
            StatBlock(weekly.values.sum().toString(), stringResource(R.string.stat_sets), Modifier.weight(1f))
        }
        Spacer(Modifier.height(20.dp))
        MetaText(stringResource(R.string.weekly_sets_by_group))
        Spacer(Modifier.height(10.dp))
        if (weekly.isEmpty()) {
            Text(stringResource(R.string.weekly_sets_empty), style = MaterialTheme.typography.bodyMedium, color = LocalForzaColors.current.muted)
        } else {
            HBarChart(weekly.entries.sortedByDescending { it.value }.map { stringResource(Labels.group(it.key)) to it.value })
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
                singleLine = true, shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth())
        },
        confirmButton = {
            PrimaryButton(stringResource(R.string.action_save), { onConfirm(name.trim()) }, enabled = name.isNotBlank())
        },
        dismissButton = { com.alessio.forza.ui.components.GhostButton(stringResource(R.string.action_cancel), onDismiss) },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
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
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
}