package com.alessio.forza.ui.workout

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.drawable.Animatable
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.Workout
import com.alessio.forza.data.db.WorkoutSet
import com.alessio.forza.data.repo.Exercise
import com.alessio.forza.data.repo.WorkoutRepository
import com.alessio.forza.data.repo.WorkoutSummary
import com.alessio.forza.domain.Units
import com.alessio.forza.platform.RestState
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.LocalUseLb
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.GhostButton
import com.alessio.forza.ui.components.NumberField
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.SquareIconButton
import com.alessio.forza.ui.components.Stepper
import com.alessio.forza.ui.components.TagChip
import com.alessio.forza.ui.components.TouchGym
import com.alessio.forza.ui.fmtDuration
import com.alessio.forza.ui.fmtWeight
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.navigateTab
import com.alessio.forza.ui.parseDecimal
import com.alessio.forza.ui.theme.CardShape
import com.alessio.forza.ui.theme.ControlShape
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.theme.LocalReducedMotion
import com.alessio.forza.ui.theme.NumberStyle
import com.alessio.forza.ui.theme.TagShape
import com.alessio.forza.ui.weightUnit
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel(private val c: AppContainer):  ViewModel() {
    private val repo = c.workouts
    val workout: StateFlow<Workout?> = repo.activeWorkout.stateIn(viewModelScope, SharingStarted.Eagerly, null)
    val loaded = MutableStateFlow(false)
    val sets: StateFlow<List<WorkoutSet>> = repo.activeWorkout.flatMapLatest { w ->
        loaded.value = true
        if (w == null) flowOf(emptyList()) else repo.observeSets(w.id)
    }.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val exercises = c.exercises.all.stateIn(viewModelScope, SharingStarted.Eagerly, emptyList())
    val rest: StateFlow<RestState?> = c.restTimer.state
    val previous = MutableStateFlow<Map<String, List<WorkoutSet>>>(emptyMap())
    val selected = MutableStateFlow<String?>(null)
    val summary = MutableStateFlow<WorkoutSummary?>(null)
    private var restByExercise: Map<String, Int> = emptyMap()
    private var restLoadedFor: String? = null

    // Loads last time's values for the current exercises (once per exercise)
    fun ensurePrevious(workoutId: String, exerciseIds: List<String>) = viewModelScope.launch {
        if (restLoadedFor != workoutId) {
            restByExercise = repo.restSecondsFor(workoutId)
            restLoadedFor = workoutId
        }
        val missing = exerciseIds.filter { it !in previous.value }
        if (missing.isEmpty()) return@launch
        val add = missing.associateWith { repo.previousSets(it, workoutId) }
        previous.value += add
    }

    fun select(id: String?) { selected.value = id }

    fun update(s: WorkoutSet) = viewModelScope.launch { repo.updateSet(s) }

    fun complete(s: WorkoutSet) = viewModelScope.launch {
        val done = !s.completato
        repo.setCompleted(s.id, done)
        if (done) {
            c.restTimer.start(restByExercise[s.exerciseId] ?: WorkoutRepository.DEFAULT_REST_S)
            // Move on to the next set to do
            val next = sets.value.sortedBy { it.setIndex }.firstOrNull() { !it.completato && it.id != s.id }
            selected.value = next?.id
        }
    }

    fun addSet(workoutId: String, exerciseId: String) = viewModelScope.launch { repo.addSet(workoutId, exerciseId) }
    fun deleteSet(id: String) = viewModelScope.launch { repo.deleteSet(id) }
    fun removeExercise(workoutId: String, exerciseId: String) = viewModelScope.launch {
        repo.removeExerciseFromWorkout(workoutId, exerciseId)
    }
    fun updateInfo(id: String, name: String, note: String?) = viewModelScope.launch { repo.updateWorkoutInfo(id, name, note) }
    fun restAdd(d: Int) = c.restTimer.add(d)
    fun restStop() = c.restTimer.stop()
    fun finish(id: String) = viewModelScope.launch {
        c.restTimer.stop()
        summary.value = repo.finishWorkout(id)
    }
    fun discard(id: String, then: () -> Unit) = viewModelScope.launch {
        c.restTimer.stop()
        repo.deleteWorkout(id)
        then()
    }
}

@Composable
fun SessionScreen(nav: NavHostController) {
    val vm = forzaViewModel { SessionViewModel(it) }
    val workout by vm.workout.collectAsStateWithLifecycle()
    val sets by vm.sets.collectAsStateWithLifecycle()
    val loaded by vm.loaded.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val previous by vm.previous.collectAsStateWithLifecycle()
    val selected by vm.selected.collectAsStateWithLifecycle()
    val rest by vm.rest.collectAsStateWithLifecycle()
    val summary by vm.summary.collectAsStateWithLifecycle()
    val byId = remember (exercises) { exercises.associateBy { it.id } }
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var editInfo by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    NotificationPermissionOnce()

    summary?.let { s ->
        SummaryDialog(s, byId) { nav.popBackStack(Routes.TRAIN, inclusive = false) }
        return
    }

    val w = workout
    if (w == null) {
        Column (Modifier.fillMaxSize()) {
            ForzaTopBar(stringResource(R.string.session_title), onBack = { nav.popBackStack() })
            if (loaded) {
                EmptyState(ForzaIcons.Train, stringResource(R.string.session_none_title), stringResource(R.string.session_none_body),
                    action = stringResource(R.string.action_back), onAction = { nav.popBackStack() })
            }
        }
        return
    }
    val groups = remember(sets) { sets.sortedBy { it.setIndex }.groupBy { it.exerciseId } }
    LaunchedEffect(w.id, groups.keys) { vm.ensurePrevious(w.id, groups.keys.toList()) }
    val activeId = selected?.takeIf { id -> sets.any { it.id == id } } ?: sets.sortedBy { it.setIndex }.firstOrNull { !it.completato }?.id
    val elapsed by produceState(System.currentTimeMillis() - w.inizioMs, w.inizioMs) {
        while (true) { value = System.currentTimeMillis() - w.inizioMs; delay(1000) }
    }

    BackHandler { nav.popBackStack() }
    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(w.nome, onBack = { nav.popBackStack() }) {
            Text(fmtDuration(elapsed), style = NumberStyle, modifier = Modifier.padding(end = 4.dp))
            Box {
                IconButton(onClick = { menu = true }) { Icon(ForzaIcons.More, stringResource(R.string.action_more)) }
                DropdownMenu(menu, { menu = false}) {
                    DropdownMenuItem({ Text(stringResource(R.string.session_edit_info)) }, { menu = false; editInfo = true })
                    DropdownMenuItem({ Text(stringResource(R.string.session_discard)) }, { menu = false; confirmDiscard = true })
                }
            }
        }
        LazyColumn(Modifier.weight(1f).padding(horizontal = 12.dp)) {
            if (groups.isEmpty()) {
                item {
                    EmptyState(ForzaIcons.Plus, stringResource(R.string.session_empty_title), stringResource(R.string.session_empty_body),
                        action = stringResource(R.string.session_add_exercise), onAction = { nav.navigate(Routes.library("workout", w.id)) })
                }
            }
            groups.forEach { (exId, exSets) ->
                item(key = "ex-$exId") {
                    ExerciseBlock(
                        ex = byId[exId], sets = exSets, previous = previous[exId].orEmpty(), activeId = activeId,
                        onSelect = vm::select, onUpdate = vm::update, onComplete = vm::complete,
                        onAddSet = { vm.addSet(w.id, exId ) }, onDeleteSet = vm::deleteSet,
                        onRemove = { vm.removeExercise(w.id, exId) }, onProgress = { nav.navigate(Routes.exercise(exId)) },
                    )
                    Spacer(Modifier.height(12.dp))
                }
            }
            if (groups.isNotEmpty()) {
                item {
                    SecondaryButton(stringResource(R.string.session_add_exercise), { nav.navigate(Routes.library("workout", w.id)) },
                        icon = ForzaIcons.Plus, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(12.dp))
                    PrimaryButton(stringResource(R.string.session_finish), { confirmFinish = true}, icon = ForzaIcons.Check,
                        modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        rest?.let { RestBar(it, onAdd = vm::restAdd, onSkip = vm::restStop) }
    }

    if (confirmFinish) {
        val pending = sets.count { !it.completato }
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(stringResource(R.string.session_finish_q)) },
            text = {
                Text(if (pending > 0) stringResource(R.string.session_finish_pending, pending)
                else stringResource(R.string.session_finish_body))
            },
            confirmButton = { GhostButton(stringResource(R.string.session_finish), { confirmFinish = false; vm.finish(w.id) }) },
            dismissButton = { GhostButton(stringResource(R.string.action_cancel), { confirmFinish = false }) },
        )
    }
    if (confirmDiscard) {
        ConfirmDialog(stringResource(R.string.session_discard_q), stringResource(R.string.session_discard_body),
            onDismiss = { confirmDiscard = false }) {
            confirmDiscard = false
            vm.discard(w.id) { nav.navigateTab(Routes.TRAIN) }
        }
    }
    if (editInfo) {
        var name by rememberSaveable { mutableStateOf(w.nome) }
        var note by rememberSaveable { mutableStateOf(w.note.orEmpty()) }
        AlertDialog(
            onDismissRequest = { editInfo = false },
            title = { Text(stringResource(R.string.session_edit_info)) },
            text = {
                Column {
                    OutlinedTextField(name, { name = it.take(120) }, label = { Text(stringResource(R.string.field_name)) },
                        singleLine = true, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    OutlinedTextField(note, { note = it.take(2000) }, label = { Text(stringResource(R.string.field_notes)) },
                        minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = { GhostButton(stringResource(R.string.action_save), { vm.updateInfo(w.id, name, note); editInfo = false}) },
            dismissButton = { GhostButton(stringResource(R.string.action_cancel), { editInfo = false }) },
        )
    }
}

@Composable
private fun NotificationPermissionOnce() {
    if (Build.VERSION.SDK_INT < 33) return
    val ctx = LocalContext.current
    val launcher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { }
    LaunchedEffect(Unit) {
        if (ContextCompat.checkSelfPermission(ctx, Manifest.permission.POST_NOTIFICATIONS) != PackageManager.PERMISSION_GRANTED) {
            launcher.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }
}

@Composable
private fun ExerciseBlock(
    ex: Exercise?, sets: List<WorkoutSet>, previous: List<WorkoutSet>, activeId: String?,
    onSelect: (String?) -> Unit, onUpdate: (WorkoutSet) -> Unit, onComplete: (WorkoutSet) -> Unit,
    onAddSet: () -> Unit, onDeleteSet: (String) -> Unit, onRemove: () -> Unit, onProgress: () -> Unit
) {
    var menu by remember { mutableStateOf(false) }
    val unit = weightUnit()
    val lb = LocalUseLb.current
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) {
                    Text(exerciseName(ex), style = MaterialTheme.typography.titleLarge)
                    if (previous.isNotEmpty()) {
                        Text(
                            stringResource(R.string.session_previous) + ": " + previous.joinToString("  ") {
                                p -> prevText(p, ex, unit, lb)
                            },
                            style = MaterialTheme.typography.bodySmall, color = LocalForzaColors.current.muted, maxLines = 2
                        )
                    }
                }
                Box {
                    IconButton(onClick = { menu = true }) { Icon(ForzaIcons.More, stringResource(R.string.action_more)) }
                    DropdownMenu(menu, { menu = false }) {
                        DropdownMenuItem({ Text(stringResource(R.string.progress_title)) }, { menu = false; onProgress() })
                        DropdownMenuItem({ Text(stringResource(R.string.session_remove_exercise)) }, { menu = false; onRemove() })
                    }
                }
            }
            Spacer(Modifier.height(6.dp))
            sets.forEachIndexed { i, s ->
                if (s.id == activeId) {
                    ActiveSet(i + 1, s, ex, previous.getOrNull(i), onUpdate, onComplete, onDelete = { onDeleteSet(s.id) })
                } else {
                    CompactSet(i+1, s, ex, onClick = { onSelect(s.id) }, onComplete = { onComplete(s) })
                }
                Spacer(Modifier.height(6.dp))
            }
            GhostButton(stringResource(R.string.session_add_set), onAddSet)
        }
    }
}

private fun prevText(p: WorkoutSet, ex: Exercise?, unit: String, lb: Boolean): String = when {
    ex?.tipo == "tempo" -> "${p.durataS ?: 0}s"
    p.pesoKg != null && p.pesoKg > 0 -> "${Units.format(Units.toDisplay(p.pesoKg, lb))}$unit×${p.reps ?: 0}"
    else -> "×${p.reps ?: 0}"
}

@Composable
private fun SetBadge(n: Int, tipo: String, done: Boolean) {
    val bg = if (done) LocalForzaColors.current.success else MaterialTheme.colorScheme.surfaceContainerHighest
    Box(Modifier.size(36.dp).background(bg, ControlShape), contentAlignment = Alignment.Center) {
        Text(if (tipo == "normale") n.toString() else stringResource(Labels.setTypeShort(tipo)),
            style = NumberStyle, color = if (done) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface)
    }
}

@Composable
private fun CompactSet(n: Int, s: WorkoutSet, ex: Exercise?, onClick: () -> Unit, onComplete: () -> Unit) {
    val unit = weightUnit()
    val doneDesc = stringResource(if (s.completato) R.string.set_done else R.string.set_todo)
    Row(
        Modifier.fillMaxWidth().heightIn(min = TouchGym).clickable(role = Role.Button, onClick = onClick)
            .semantics(mergeDescendants = true) { stateDescription = doneDesc },
        verticalAlignment = Alignment.CenterVertically,
    ) {
        SetBadge(n, s.tipo, s.completato)
        Spacer(Modifier.width(12.dp))
        val txt = when {
            ex?.tipo == "tempo" -> "${s.durataS ?: 0} s"
            else -> buildString {
                if (s.pesoKg != null && s.pesoKg > 0) append("${fmtWeight(s.pesoKg)} $unit × ") else append("× ")
                append(s.reps ?: 0)
                s.rpe?.let { append("  @${Units.format(it)}")}
            }
        }
        Text(txt, style = NumberStyle.copy(fontSize = 18.sp), modifier = Modifier.weight(1f),
            color = if (s.completato) LocalForzaColors.current.muted else MaterialTheme.colorScheme.onSurface)
            CompleteButton(s.completato, onComplete)
    }
}

@Composable
private fun CompleteButton(done: Boolean, onClick: () -> Unit) {
    val desc = stringResource(if (done) R.string.set_undo else R.string.set_complete)
    Surface(
        onClick = onClick, shape = ControlShape,
        color = if (done) LocalForzaColors.current.success else Color.Transparent,
        border = BorderStroke(2.dp, if (done) LocalForzaColors.current.success else MaterialTheme.colorScheme.outline),
        modifier = Modifier.size(TouchGym).semantics { contentDescription = desc },
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(ForzaIcons.Check, null, tint = if (done) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun ActiveSet(
    n: Int, s: WorkoutSet, ex: Exercise?, prev: WorkoutSet?, onUpdate: (WorkoutSet) -> Unit,
    onComplete: (WorkoutSet) -> Unit, onDelete: () -> Unit,
) {
    val lb = LocalUseLb.current
    val unit = weightUnit()
    val step = Units.step(lb)
    var editWeight by remember { mutableStateOf(false) }
    val minus = stringResource(R.string.action_decrease)
    val plus = stringResource(R.string.action_increase)
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainerHigh,
        border = BorderStroke(2.dp, MaterialTheme.colorScheme.primary)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                SetBadge(n, s.tipo, s.completato)
                Spacer(Modifier.width(10.dp))
                Text(stringResource(R.string.session_set_n, n).uppercase(), style = MaterialTheme.typography.labelLarge,
                    modifier = Modifier.weight(1f))
                IconButton(onClick = onDelete) { Icon(ForzaIcons.Trash, stringResource(R.string.set_delete)) }
            }
            Spacer(Modifier.height(8.dp))
            if (ex?.tipo == "tempo") {
                val d = s.durataS ?: prev?.durataS ?: 30
                Stepper("${d}s", stringResource(R.string.field_duration),
                    { onUpdate(s.copy(durataS = (d - 5).coerceAtLeast(0))) }, { onUpdate(s.copy(durataS = d + 5))},
                    minusDesc = minus, plusDesc = plus, modifier = Modifier.fillMaxWidth())
            } else {
                val shownW = s.pesoKg?.let { Units.toDisplay(it, lb) } ?: 0.0
                Stepper(Units.format(shownW), stringResource(if (ex?.tipo == "corpo_libero") R.string.field_extra_load else R.string.field_weight) + " ($unit)",
                    { onUpdate(s.copy(pesoKg = Units.fromDisplay((shownW - step).coerceAtLeast(0.0), lb))) },
                    { onUpdate(s.copy(pesoKg = Units.fromDisplay(shownW + step, lb))) },
                    minusDesc = minus, plusDesc = plus, onValueClick = { editWeight = true },
                    modifier = Modifier.fillMaxWidth())
                Spacer(Modifier.height(8.dp))
                val r = s.reps ?: 0
                Stepper(r.toString(), stringResource(R.string.field_reps),
                    { onUpdate(s.copy(reps = (r - 1).coerceAtLeast(0)))}, { onUpdate(s.copy(reps = r+ 1)) },
                    minusDesc = minus, plusDesc = plus, modifier = Modifier.fillMaxWidth())
            }
            Spacer(Modifier.height(10.dp))
            Text(stringResource(R.string.field_set_type).uppercase(), style = MaterialTheme.typography.labelSmall, color = LocalForzaColors.current.muted)
            Spacer(Modifier.height(4.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Labels.SET_TYPES.forEach { t -> TagChip(stringResource(Labels.setType(t)), s.tipo == t, { onUpdate(s.copy(tipo = t)) }) }
            }
            if (ex?.tipo != "tempo") {
                Spacer(Modifier.height(10.dp))
                Text(stringResource(R.string.field_rpe).uppercase(), style = MaterialTheme.typography.labelSmall, color = LocalForzaColors.current.muted)
                Spacer(Modifier.height(4.dp))
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    TagChip("-", s.rpe == null, { onUpdate(s.copy(rpe = null)) })
                    listOf(6.0, 7.0, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0).forEach { v ->
                        TagChip(Units.format(v), s.rpe == v, { onUpdate(s.copy(rpe = v)) })
                    }
                }
            }
            Spacer(Modifier.height(12.dp))
            PrimaryButton(
                stringResource(if (s.completato) R.string.set_undo else R.string.set_complete_cta),
                { onComplete(s) }, icon = ForzaIcons.Check, modifier = Modifier.fillMaxWidth(),
            )
        }
    }
    if (editWeight) {
        var txt by remember { mutableStateOf(s.pesoKg?.let { Units.format(Units.toDisplay(it, lb), 2) } ?: "") }
        AlertDialog(
            onDismissRequest = { editWeight = false },
            title = { Text(stringResource(R.string.field_weight)) },
            text = { NumberField(txt, { txt = it }, unit, suffix = unit) },
            confirmButton = {
                GhostButton(stringResource(R.string.action_save), {
                    val v = parseDecimal(txt)
                    onUpdate(s.copy(pesoKg = v?.let { Units.fromDisplay(it, lb).coerceIn(0.0, 1000.0) }))
                    editWeight = false
                })
            },
            dismissButton = { GhostButton(stringResource(R.string.action_cancel), { editWeight = false }) },
        )
    }
}


@Composable
private fun RestBar(state: RestState, onAdd: (Int) -> Unit, onSkip: () -> Unit) {
    val remaining by produceState((state.endAtMs - System.currentTimeMillis()).coerceAtLeast(0), state) {
        while (true) {
            value = (state.endAtMs - System.currentTimeMillis()).coerceAtLeast(0)
            if (value == 0L) break
            delay(250)
        }
    }
    val frac = (remaining / (state.totalSeconds * 1000f)).coerceIn(0f, 1f)
    val primary = MaterialTheme.colorScheme.primary
    val track = LocalForzaColors.current.track
    Surface(color = MaterialTheme.colorScheme.surfaceContainerHighest, tonalElevation = 0.dp) {
        Column {
            Canvas(Modifier.fillMaxWidth().height(4.dp)) {
                drawRect(track)
                drawRect(primary, size = Size(size.width * frac, size.height))
            }
            Row(Modifier.padding(horizontal = 12.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite }) {
                    Text(stringResource(R.string.rest_label).uppercase(), style = MaterialTheme.typography.labelSmall,
                        color = LocalForzaColors.current.muted)
                    Text(if (remaining == 0L) stringResource(R.string.rest_go) else fmtDuration(remaining + 999),
                        style = NumberStyle.copy(fontSize = 32.sp), color = primary)
                }
                SquareIconButton(ForzaIcons.Minus, stringResource(R.string.rest_minus), { onAdd(-15) })
                Spacer(Modifier.width(6.dp))
                SquareIconButton(ForzaIcons.Plus, stringResource(R.string.rest_plus), { onAdd(15) })
                Spacer(Modifier.width(6.dp))
                SquareIconButton(ForzaIcons.Close, stringResource(R.string.rest_skip), onSkip)
            }
        }
    }
}

@Composable
private fun SummaryDialog(s: WorkoutSummary, byId: Map<String, Exercise>, onDone: () -> Unit) {
    val unit = weightUnit()
    val pr = LocalForzaColors.current.pr
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (s.prs.isNotEmpty()) Celebration()
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
            Text(stringResource(if (s.prs.isEmpty()) R.string.summary_title else R.string.summary_title_pr).uppercase(), style = MaterialTheme.typography.displaySmall, textAlign = TextAlign.Center,
                color = if (s.prs.isEmpty()) MaterialTheme.colorScheme.onBackground else pr,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Spacer(Modifier.height(24.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                com.alessio.forza.ui.components.StatBlock(fmtDuration(s.durationMs), stringResource(R.string.stat_duration))
                com.alessio.forza.ui.components.StatBlock(Units.format(Units.toDisplay(s.volumeKg, LocalUseLb.current), 0),
                    stringResource(R.string.stat_volume), unit = unit)
                com.alessio.forza.ui.components.StatBlock(s.effectiveSets.toString(), stringResource(R.string.stat_sets))
            }
            if (s.prs.isNotEmpty()) {
                Spacer(Modifier.height(24.dp))
                s.prs.forEach { e ->
                    Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.padding(vertical = 4.dp)) {
                        Icon(ForzaIcons.Trophy, null, tint = pr, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(exerciseName(byId[e.exerciseId]) + ": " + e.types.map { stringResource(Labels.pr(it)) }.joinToString(", "),
                            style = MaterialTheme.typography.titleMedium)
                    }
                }
            }
            Spacer(Modifier.height(32.dp))
            PrimaryButton(stringResource(R.string.action_done), onDone, modifier = Modifier.fillMaxWidth())
        }
    }
}

// Rain of colored "plates"; disabled when system animations are reduced
@Composable
private fun Celebration() {
    if (LocalReducedMotion.current) return
    val c = LocalForzaColors.current
    val colors = listOf(c.protein, c.carbs, c.fat, c.fibre, c.pr)
    val pieces = remember { List(48) { Triple(Random.nextFloat(), Random.nextFloat() * 0.6f + 0.4f, Random.nextFloat() * 360f) } }
    val t = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(2200, easing = LinearEasing)) }
    Canvas(Modifier.fillMaxSize()) {
        pieces.forEachIndexed { i, (x, speed, rot) ->
            val y = (t.value * speed * 1.3f) * size.height - 40f
            val px = x * size.width
            rotate(rot + t.value * 360f * speed, Offset(px, y)) {
                drawRect(colors[i % colors.size].copy(alpha = 1f - t.value * 0.6f), Offset(px - 10f, y - 4f), Size(20f, 8f))
            }
        }
    }
}