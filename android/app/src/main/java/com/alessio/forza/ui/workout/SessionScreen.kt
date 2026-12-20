package com.alessio.forza.ui.workout

import android.Manifest
import android.content.pm.PackageManager
import android.graphics.drawable.Animatable
import android.os.Build
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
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
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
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
import com.alessio.forza.ui.components.Chip
import com.alessio.forza.ui.components.DoneButton
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaSheet
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.GhostButton
import com.alessio.forza.ui.components.MetaText
import com.alessio.forza.ui.components.NumberField
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.SheetAction
import com.alessio.forza.ui.components.SquareIconButton
import com.alessio.forza.ui.components.StatBlock
import com.alessio.forza.ui.components.Stepper
import com.alessio.forza.ui.components.TouchGym
import com.alessio.forza.ui.components.TouchMin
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
import kotlin.math.cos
import kotlin.math.sin
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class SessionViewModel(private val c: AppContainer) : ViewModel() {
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

    // Last time's sets, loaded once per exercise
    fun ensurePrevious(workoutId: String, exerciseIds: List<String>) = viewModelScope.launch {
        if (restLoadedFor != workoutId) {
            restByExercise = repo.restSecondsFor(workoutId)
            restLoadedFor = workoutId
        }
        val missing = exerciseIds.filter { it !in previous.value }
        if (missing.isNotEmpty()) previous.value += missing.associateWith { repo.previousSets(it, workoutId) }
    }

    fun select(id: String?) { selected.value = id }

    fun update(s: WorkoutSet) = viewModelScope.launch { repo.updateSet(s) }

    // An empty field counts as "same as last time": the value shown as placeholder gets saved
    fun toggle(s: WorkoutSet, prev: WorkoutSet?) = viewModelScope.launch {
        if (s.completato) {
            repo.setCompleted(s.id, false)
            return@launch
        }
        if (prev != null && (s.pesoKg == null || s.reps == null || s.durataS == null)) {
            repo.updateSet(s.copy(pesoKg = s.pesoKg ?: prev.pesoKg, reps = s.reps ?: prev.reps, durataS = s.durataS ?: prev.durataS))
        }
        repo.setCompleted(s.id, true)
        c.restTimer.start(restByExercise[s.exerciseId] ?: WorkoutRepository.DEFAULT_REST_S)
    }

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
    fun restAdd(seconds: Int) = c.restTimer.add(seconds)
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
    var setSheet by remember { mutableStateOf<String?>(null) }
    var exerciseSheet by remember { mutableStateOf<String?>(null) }
    var infoSheet by rememberSaveable { mutableStateOf(false) }
    var confirmFinish by rememberSaveable { mutableStateOf(false) }
    var confirmDiscard by rememberSaveable { mutableStateOf(false) }
    var editInfo by rememberSaveable { mutableStateOf(false) }
    var menu by remember { mutableStateOf(false) }

    NotificationPermissionOnce()

    summary?.let { s ->
        SummaryScreen(s, byId) { nav.popBackStack(Routes.TRAIN, inclusive = false) }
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
        while (true) {
            value = System.currentTimeMillis() - w.inizioMs;
            delay(1000)
        }
    }
    val addExercise = { nav.navigate(Routes.library("workout", w.id)) }

    BackHandler { nav.popBackStack() }
    Column(Modifier
        .fillMaxSize()
        .imePadding()) {
        SessionHeader(w.nome, elapsed, sets.count { it.completato }, onBack = { nav.popBackStack() },
            onMenu = { infoSheet = true }, onFinish = { confirmFinish = true })
        LazyColumn(Modifier
            .weight(1f)
            .padding(horizontal = 12.dp)) {
            if (groups.isEmpty()) {
                item {
                    EmptyState(ForzaIcons.Plus, stringResource(R.string.session_empty_title), stringResource(R.string.session_empty_body),
                        action = stringResource(R.string.session_add_exercise), onAction = addExercise)
                }
            }
            groups.forEach { (exId, exSets) ->
                item(key = "ex-$exId") {
                    Spacer(Modifier.height(12.dp))
                    ExerciseBlock(byId[exId], exSets, previous[exId].orEmpty(),
                        onMenu = { exerciseSheet = exId }, onSetOptions = { setSheet = it }, onUpdate = vm::update,
                        onToggle = vm::toggle, onAddSet = { vm.addSet(w.id, exId)}
                    )
                }
            }
            if (groups.isNotEmpty()) {
                item {
                    Spacer(Modifier.height(16.dp))
                    SecondaryButton(stringResource(R.string.session_add_exercise), addExercise, Modifier.fillMaxWidth(), icon = ForzaIcons.Plus,
                        large = true)
                    Spacer(Modifier.height(24.dp))
                }
            }
        }
        rest?.let { RestBar(it, onAdd = vm::restAdd, onSkip = vm::restStop) }
    }

    sets.firstOrNull { it.id == setSheet }?.let { s ->
        val n = groups[s.exerciseId].orEmpty().indexOfFirst { it.id == s.id } + 1
        SetSheet(n, s, byId[s.exerciseId], onUpdate = vm::update,
            onDelete = { setSheet = null; vm.deleteSet(s.id) }, onDismiss = { setSheet = null })
    }
    exerciseSheet?.let { exId ->
        ForzaSheet(exerciseName(byId[exId]), onDismiss = { exerciseSheet = null}) {
            SheetAction(stringResource(R.string.session_add_set), ForzaIcons.Plus, { exerciseSheet = null; vm.addSet(w.id, exId) })
            SheetAction(stringResource(R.string.progress_title), ForzaIcons.History, { exerciseSheet = null; nav.navigate(Routes.exercise(exId)) })
            SheetAction(stringResource(R.string.session_remove_exercise), ForzaIcons.Trash,
                { exerciseSheet = null; vm.removeExercise(w.id, exId) }, danger = true)
        }
    }
    if (infoSheet) {
        InfoSheet(w, onSave = { name, note -> vm.updateInfo(w.id, name, note); infoSheet = false },
            onDiscard = { infoSheet = false; confirmDiscard = true }, onDismiss = { infoSheet = false })
    }

    if (confirmFinish) {
        val pending = sets.count { !it.completato }
        AlertDialog(
            onDismissRequest = { confirmFinish = false },
            title = { Text(stringResource(R.string.session_finish_q)) },
            text = {
                Text(if (pending > 0) pluralStringResource(R.plurals.session_finish_pending, pending, pending)
                else stringResource(R.string.session_finish_body))
            },
            confirmButton = { GhostButton(stringResource(R.string.session_finish), { confirmFinish = false; vm.finish(w.id) }) },
            dismissButton = { GhostButton(stringResource(R.string.action_cancel), { confirmFinish = false }) },
            containerColor = MaterialTheme.colorScheme.surfaceContainer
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
private fun SessionHeader(name: String, elapsedMs: Long, done: Int, onBack: () -> Unit, onMenu: () -> Unit, onFinish: () -> Unit) {
    Column {
        Row(Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) { Icon(ForzaIcons.Down, stringResource(R.string.action_back)) }
            Column(Modifier.weight(1f)) {
                Text(name, style = MaterialTheme.typography.titleMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                Text(fmtDuration(elapsedMs) + " · " + pluralStringResource(R.plurals.session_sets_done, done, done),
                    style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
                    color = LocalForzaColors.current.muted)
            }
            IconButton(onClick = onMenu) { Icon(ForzaIcons.More, stringResource(R.string.action_more)) }
            // Green only after the first completed set: before that, finishing is not the next step
            if (done > 0) {
                DoneButton(stringResource(R.string.session_finish), onFinish, Modifier.padding(end = 8.dp))
            } else {
                SecondaryButton(stringResource(R.string.session_finish), onFinish, Modifier.padding(end = 8.dp))
            }
        }
        Box(Modifier
            .fillMaxWidth()
            .height(1.dp)
            .background(MaterialTheme.colorScheme.outlineVariant))
    }
}

// Columns of the set table: set | last time | kg  | reps | done
private val ColSet = 48.dp
private val ColWeight = 76.dp
private val ColReps = 64.dp
private val ColGap = 8.dp
private val ColTime = ColWeight + ColGap + ColReps

@Composable
private fun ExerciseBlock(
    ex: Exercise?, sets: List<WorkoutSet>, previous: List<WorkoutSet>, onMenu: () -> Unit, onSetOptions: (String) -> Unit,
    onUpdate: (WorkoutSet) -> Unit, onToggle: (WorkoutSet, WorkoutSet?) -> Unit, onAddSet: () -> Unit,
) {
    val timed = ex?.tipo == "tempo"
    val name = exerciseName(ex)
    Surface(shape = CardShape, color = MaterialTheme.colorScheme.surfaceContainer,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant)) {
        Column(Modifier.padding(start = 12.dp, end = 12.dp, top = 4.dp, bottom = 4.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    name.uppercase(),
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                IconButton(onClick = onMenu) {
                    Icon(
                        ForzaIcons.More,
                        stringResource(R.string.action_more) + ": " + name
                    )
                }
            }
            Row(Modifier.padding(bottom = 4.dp), horizontalArrangement = Arrangement.spacedBy(ColGap)) {
                MetaText(stringResource(R.string.session_col_set), Modifier.width(ColSet), TextAlign.Center)
                MetaText(stringResource(R.string.session_col_prev), Modifier.weight(1f))
                if (timed) {
                    MetaText(stringResource(R.string.session_col_seconds), Modifier.width(ColTime), TextAlign.Center)
                } else {
                    MetaText(weightUnit(), Modifier.width(ColWeight), TextAlign.Center)
                    MetaText(stringResource(R.string.session_col_reps), Modifier.width(ColReps), TextAlign.Center)
                }
                Spacer(Modifier.width(TouchMin))
            }
            var working = 0
            sets.forEachIndexed { i, s ->
                if (s.tipo != "riscaldamento") working++
                SetRow(i + 1, working, s, previous.getOrNull(i), timed, onOptions = { onSetOptions(s.id) },
                    onUpdate = onUpdate, onToggle = onToggle)
            }
                GhostButton(stringResource(R.string.session_add_set), onAddSet, Modifier.fillMaxWidth(), icon = ForzaIcons.Plus,
                    color = LocalForzaColors.current.muted)
            }
    }
}

@Composable
private fun SetRow(n: Int, working: Int, s: WorkoutSet, prev: WorkoutSet?, timed: Boolean, onOptions: () -> Unit, onUpdate: (WorkoutSet) -> Unit,
                   onToggle: (WorkoutSet, WorkoutSet?) -> Unit) {
    val lb = LocalUseLb.current
    val unit = weightUnit()
    val colors = LocalForzaColors.current
    val optionsDesc = stringResource(R.string.session_set_options, n)
    Row(Modifier
        .fillMaxWidth()
        .padding(vertical = 3.dp)
        .background(
            if (s.completato) colors.success.copy(alpha = 0.12f) else Color.Transparent,
            ControlShape
        ),
        horizontalArrangement = Arrangement.spacedBy(ColGap),
        verticalAlignment = Alignment.CenterVertically,) {
        Surface(onClick = onOptions, shape = ControlShape, color = Color.Transparent, modifier = Modifier
            .size(ColSet)
            .semantics { contentDescription = optionsDesc }) {
            Box(contentAlignment = Alignment.Center) {
                Text(setLabel(s.tipo, working), style = NumberStyle, color = setLabelColor(s.tipo))
            }
        }
        Text(prev?.let { setText(it, timed, unit, lb) } ?: "-", style = MaterialTheme.typography.bodySmall,
            color = colors.muted, maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f))
        if (timed) {
            SetField(s.durataS?.toString().orEmpty(), prev?.durataS?.toString().orEmpty(), stringResource(R.string.session_seconds_of, n),
                decimal = false, Modifier.width(ColTime)) {
                onUpdate(s.copy(durataS = it.toIntOrNull()))
            }
        } else {
            SetField(s.pesoKg?.let { Units.format(Units.toDisplay(it, lb), 2) }.orEmpty(),
                prev?.pesoKg?.let { Units.format(Units.toDisplay(it, lb)) }.orEmpty(),
                stringResource(R.string.session_weight_of, n, unit), decimal = true, Modifier.width(ColWeight)) {
                onUpdate(s.copy(pesoKg = parseDecimal(it)?.let { v -> Units.fromDisplay(v, lb) }))
            }
            SetField(s.reps?.toString().orEmpty(), prev?.reps?.toString().orEmpty(), stringResource(R.string.session_reps_of, n), decimal = false, Modifier.width(ColReps)) {
                onUpdate(s.copy(reps = it.toIntOrNull()))
            }
        }
        CheckButton(n, s.completato) { onToggle(s, prev) }
    }
}


// Working sets are numbered, the other types shows a letter (f.e R, D, C); warm-ups don't count
@Composable
fun setLabel(tipo: String, working: Int): String = if (tipo == "normale") working.toString() else stringResource(Labels.setTypeShort(tipo))

@Composable
fun setLabelColor(tipo: String): Color {
    val colors = LocalForzaColors.current
    return when (tipo) {
        "riscaldamento" -> colors.pr
        "drop" -> colors.fat
        "cedimento" -> colors.protein
        else -> MaterialTheme.colorScheme.onSurface
    }
}

// "100 kg × 8", "× 12" without weight, "45 s" for timed exercises
fun setText(s: WorkoutSet, timed: Boolean, unit: String, lb: Boolean): String = when {
    timed -> "${s.durataS ?: 0} s"
    s.pesoKg != null && s.pesoKg > 0 -> "${Units.format(Units.toDisplay(s.pesoKg, lb))} $unit × ${s.reps ?: 0}"
    else -> "× ${s.reps ?: 0}"
}

// Number cell. While it has focus the text is only local: saves coming back from the db which would otherwise reset it mid-typing and
// move the cursor
@Composable
private fun SetField(value: String, placeholder: String, description: String, decimal: Boolean, modifier: Modifier, onChange: (String) -> Unit) {
    var text by remember { mutableStateOf(value) }
    var focused by remember { mutableStateOf(false) }
    LaunchedEffect(value, focused) {
        if (!focused && parseDecimal(text) != parseDecimal(value)) text = value
    }
    val pattern = if (decimal) Regex("^\\d{0,4}(\\.\\d{0,2})?$") else Regex("^\\d{0,5}$")
    val style = NumberStyle.copy(fontSize = 22.sp, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.onSurface)
    BasicTextField(
        value = text,
        onValueChange = { v ->
            val norm = v.replace(',', '.')
            if (norm.matches(pattern)) {
                text = norm
                onChange(norm)
            }
        },
        singleLine = true,
        textStyle = style,
        cursorBrush = SolidColor(MaterialTheme.colorScheme.onSurface),
        keyboardOptions = KeyboardOptions(keyboardType = if (decimal) KeyboardType.Decimal else KeyboardType.Number),
        modifier = modifier.heightIn(min = TouchMin).onFocusChanged { focused = it.isFocused }
            .semantics { contentDescription = description },
        decorationBox = { inner ->
            Box(
                Modifier.fillMaxWidth().heightIn(min = TouchMin)
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh, ControlShape),
                contentAlignment = Alignment.Center
            ) {
                if (text.isEmpty()) Text(placeholder, style = style.copy(color = LocalForzaColors.current.muted))
                inner()
            }
        },
    )
}

@Composable
private fun CheckButton(n: Int, done: Boolean, onClick: () -> Unit) {
    val colors = LocalForzaColors.current
    val state = stringResource(if (done) R.string.set_done else R.string.set_todo)
    val desc = stringResource(R.string.set_complete_n, n)
    val focus = LocalFocusManager.current
    Surface(
        onClick = {
            // Hide the keyboard once the set is done
            focus.clearFocus()
            onClick()
        },
        shape = ControlShape,
        color = if (done) colors.success else MaterialTheme.colorScheme.surfaceContainerHigh,
        contentColor = if (done) MaterialTheme.colorScheme.background else MaterialTheme.colorScheme.onSurface,
        modifier = Modifier.size(TouchMin).semantics {
            contentDescription = desc
            stateDescription = state
        },
    ) {
        Box(contentAlignment = Alignment.Center) { Icon(ForzaIcons.Check, null) }
    }
}


@Composable
private fun SetSheet(n: Int, s: WorkoutSet, ex: Exercise?, onUpdate: (WorkoutSet) -> Unit, onDelete: () -> Unit, onDismiss: () -> Unit) {
    val lb = LocalUseLb.current
    val unit = weightUnit()
    val step = Units.step(lb)
    var editWeight by remember { mutableStateOf(false) }
    val minus = stringResource(R.string.action_decrease)
    val plus = stringResource(R.string.action_increase)
    ForzaSheet(stringResource(R.string.session_set_n, n), onDismiss) {
        MetaText(stringResource(R.string.field_set_type))
        Labels.SET_TYPES.chunked(2).forEach { pair ->
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                pair.forEach { t ->
                    Chip(stringResource(Labels.setType(t)), s.tipo == t, { onUpdate(s.copy(tipo = t)) }, Modifier.weight(1f))
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        if (ex?.tipo == "tempo") {
            val d = s.durataS ?: 30
            Stepper("$d s", stringResource(R.string.field_duration), { onUpdate(s.copy(durataS = (d - 5).coerceAtLeast(0))) },
                { onUpdate(s.copy(durataS = d + 5)) }, minusDesc = minus, plusDesc = plus)
        } else {
            val shown = s.pesoKg?.let { Units.toDisplay(it, lb) } ?: 0.0
            val weightLabel = stringResource(if (ex?.tipo == "corpo_libero") R.string.field_extra_load else R.string.field_weight)
            Stepper(Units.format(shown), "$weightLabel ($unit)",
                { onUpdate(s.copy(pesoKg = Units.fromDisplay((shown - step).coerceAtLeast(0.0), lb))) },
                { onUpdate(s.copy(pesoKg = Units.fromDisplay(shown + step, lb))) },
                minusDesc = minus, plusDesc = plus, onValueClick = { editWeight = true })
            val r = s.reps ?: 0
            Stepper(r.toString(), stringResource(R.string.field_reps),
                { onUpdate(s.copy(reps = (r - 1).coerceAtLeast(0))) },
                { onUpdate(s.copy(reps = r + 1)) }, minusDesc = minus, plusDesc = plus)
            Spacer(Modifier.height(8.dp))
            MetaText(stringResource(R.string.field_rpe))
            Row(Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.rpe_none), s.rpe == null, { onUpdate(s.copy(rpe = null)) })
                listOf(6.0, 7.0, 7.5, 8.0, 8.5, 9.0, 9.5, 10.0).forEach { v ->
                    Chip(Units.format(v), s.rpe == v, { onUpdate(s.copy(rpe = v)) })
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        SheetAction(stringResource(R.string.set_delete), ForzaIcons.Trash, onDelete, danger = true)
    }
    if (editWeight) {
        WeightDialog(s.pesoKg, unit, lb, onDismiss = { editWeight = false }) {
            onUpdate(s.copy(pesoKg = it))
            editWeight = false
        }
    }
}

@Composable
private fun WeightDialog(kg: Double?, unit: String, lb: Boolean, onDismiss: () -> Unit, onSave: (Double?) -> Unit) {
    var txt by remember { mutableStateOf(kg?.let { Units.format(Units.toDisplay(it, lb), 2) }.orEmpty()) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.field_weight)) },
        text = { NumberField(txt, { txt = it }, unit, suffix = unit) },
        confirmButton = {
            PrimaryButton(stringResource(R.string.action_save), {
                onSave(parseDecimal(txt)?.let { Units.fromDisplay(it, lb).coerceIn(0.0, 1000.0) })
            })
        },
        dismissButton = { GhostButton(stringResource(R.string.action_cancel), onDismiss) },
        containerColor = MaterialTheme.colorScheme.surfaceContainer,
    )
}

@Composable
private fun InfoSheet(w: Workout, onSave: (String, String?) -> Unit, onDiscard: () -> Unit, onDismiss: () -> Unit) {
    var name by rememberSaveable { mutableStateOf(w.nome) }
    var note by rememberSaveable { mutableStateOf(w.note.orEmpty()) }
    ForzaSheet(w.nome, onDismiss) {
        OutlinedTextField(name, { name = it.take(120) }, label = { Text(stringResource(R.string.field_name)) },
            singleLine = true, shape = ControlShape, modifier = Modifier.fillMaxWidth())
        OutlinedTextField(note, { note = it.take(2000) }, label = { Text(stringResource(R.string.field_notes)) },
            minLines = 3, shape = ControlShape, modifier = Modifier.fillMaxWidth())
        PrimaryButton(stringResource(R.string.action_save), { onSave(name.trim(), note.trim().ifEmpty { null }) },
            Modifier.fillMaxWidth(), enabled = name.isNotBlank())
        Spacer(Modifier.height(8.dp))
        SheetAction(stringResource(R.string.session_discard), ForzaIcons.Trash, onDiscard, danger = true)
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
    val green = LocalForzaColors.current.success
    val track = MaterialTheme.colorScheme.surfaceContainerHigh
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(Modifier.navigationBarsPadding()) {
            Canvas(Modifier.fillMaxWidth().height(6.dp)) {
                drawRect(track)
                drawRect(green, size = Size(size.width * frac, size.height))
            }
            Row(Modifier.padding(12.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                val minusDesc = stringResource(R.string.rest_minus)
                val plusDesc = stringResource(R.string.rest_plus)
                SecondaryButton("-15", { onAdd(-15) }, Modifier.semantics { contentDescription = minusDesc }, large = true)
                Column(Modifier.weight(1f), horizontalAlignment = Alignment.CenterHorizontally) {
                    MetaText(stringResource(R.string.rest_label))
                    val done = remaining == 0L
                    Text(if (done) stringResource(R.string.rest_go) else fmtDuration(remaining + 999),
                        style = NumberStyle.copy(fontSize = 44.sp, lineHeight = 44.sp),
                        modifier = if (done) Modifier.semantics { liveRegion = LiveRegionMode.Polite } else Modifier)
                }
                SecondaryButton("+15", { onAdd(15) }, Modifier.semantics { contentDescription = plusDesc }, large = true)
                PrimaryButton(stringResource(R.string.rest_skip), onSkip, large = true)
            }
        }
    }
}

@Composable
private fun SummaryScreen(s: WorkoutSummary, byId: Map<String, Exercise>, onDone: () -> Unit) {
    val unit = weightUnit()
    val pr = LocalForzaColors.current.pr
    val record = s.prs.isNotEmpty()
    Box(Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background)) {
        if (record) PlateBurst()
        Column(Modifier.fillMaxSize().padding(24.dp), verticalArrangement = Arrangement.Center) {
            Text(stringResource(if (record) R.string.summary_title_pr else R.string.summary_title).uppercase(), style = MaterialTheme.typography.displayLarge,
                color = if (record) pr else MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite })
            Spacer(Modifier.height(32.dp))
            Row {
                StatBlock(fmtDuration(s.durationMs), stringResource(R.string.stat_duration), Modifier.weight(1f))
                StatBlock(Units.format(Units.toDisplay(s.volumeKg, LocalUseLb.current), 0),
                    stringResource(R.string.stat_volume), Modifier.weight(1f), unit = unit)
                StatBlock(s.effectiveSets.toString(), stringResource(R.string.stat_sets), Modifier.weight(1f))
            }
            if (record) {
                Spacer(Modifier.height(32.dp))
                s.prs.forEach { e ->
                    Row(Modifier.padding(vertical = 6.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icon(ForzaIcons.Trophy, null, tint = pr, modifier = Modifier.size(22.dp))
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text(exerciseName(byId[e.exerciseId]), style = MaterialTheme.typography.titleMedium)
                            Text(e.types.map { stringResource(Labels.pr(it)) }.joinToString(", "),
                                style = MaterialTheme.typography.bodySmall, color = LocalForzaColors.current.muted)
                        }
                    }
                }
            }
            Spacer(Modifier.height(40.dp))
            PrimaryButton(stringResource(R.string.action_done), onDone, Modifier.fillMaxWidth(), large = true)
        }
    }
}

// Plates in the four colors burst out from the centre. Nothing is drawn when animations are off
@Composable
private fun PlateBurst() {
    if (LocalReducedMotion.current) return
    val c = LocalForzaColors.current
    val colors = listOf(c.protein, c.fat, c.carbs, c.success)
    val plates = remember { List(28) { Triple(Random.nextFloat() * 6.283f, 0.5f + Random.nextFloat() * 0.6f, 10f + Random.nextFloat() * 14f) } }
    val t = remember { androidx.compose.animation.core.Animatable(0f) }
    LaunchedEffect(Unit) { t.animateTo(1f, tween(1400, easing = FastOutSlowInEasing)) }
    Canvas(Modifier.fillMaxSize()) {
        val centre = Offset(size.width / 2, size.height * 0.4f)
        val reach = size.maxDimension * 0.6f
        plates.forEachIndexed { i, (angle, speed, radius) ->
            val d = reach * speed * t.value
            val p = Offset(centre.x + cos(angle) * d, centre.y + sin(angle) * d)
            drawCircle(colors[i % colors.size].copy(alpha = 1f - t.value), radius.dp.toPx() / 2, p)
        }
    }
}