package com.alessio.forza.ui.workout

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.repo.Exercise
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.components.TagChip
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


class LibraryViewModel(private val c: AppContainer) : ViewModel() {
    val all: StateFlow<List<Exercise>?> = c.exercises.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun pick(mode: String, target: String, exerciseId: String, then: () -> Unit) = viewModelScope.launch {
        when (mode) {
            "routine" -> c.workouts.addExerciseToRoutine(target, exerciseId)
            "workout" -> c.workouts.addExerciseToWorkout(target, exerciseId)
        }
        then()
    }
}

// Exercise library: browsing or picking (for a routine / session)
@Composable
fun ExerciseLibraryScreen(nav: NavHostController, mode: String, target: String) {
    val vm = forzaViewModel { LibraryViewModel(it) }
    val all by vm.all.collectAsStateWithLifecycle()
    var query by rememberSaveable { mutableStateOf("") }
    var group by rememberSaveable { mutableStateOf<String?>(null) }
    val lang = LocalConfiguration.current.locales[0].language
    val picking = mode != "browse"
    val filtered = remember(all, query, group, lang) {
        val q = query.trim().lowercase()
        all.orEmpty().filter { e ->
            (group == null || e.gruppoPrimario == group) && (q.isEmpty() || e.nomeIt.lowercase().contains(q) || e.nomeEn.lowercase().contains(q))
        }.sortedBy { it.name(lang).lowercase() }
    }
    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(stringResource(if (picking) R.string.exercise_pick else R.string.exercises_title), onBack = { nav.popBackStack() }) {
            IconButton(onClick = { nav.navigate(Routes.NEW_EXERCISE)}) {
                Icon(ForzaIcons.Plus, stringResource(R.string.exercise_new))
            }
        }
        OutlinedTextField(
            query, { query = it.take(60) }, singleLine = true,
            leadingIcon = { Icon(ForzaIcons.Search, null) },
            placeholder = { Text(stringResource(R.string.exercise_search) )},
            modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp)
        )
        LazyRow(
            Modifier.padding(vertical = 10.dp), horizontalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp),
        ) {
            item { TagChip(stringResource(R.string.filter_all), group == null, { group = null }) }
            items(Labels.GROUPS) { g -> TagChip(stringResource(Labels.group(g)), group == g, { group = if (group == g) null else g })}
        }
        when {
            all == null -> LoadingBox()
            filtered.isEmpty() -> EmptyState(ForzaIcons.Search, stringResource(R.string.exercise_none_title),
                stringResource(R.string.exercise_none_body), action = stringResource(R.string.exercise_new),
                onAction = { nav.navigate(Routes.NEW_EXERCISE)} )
            else -> LazyColumn(Modifier.fillMaxSize()) {
                items(filtered, key = { it.id }) { e ->
                    ExerciseRow(e, lang) {
                        if (picking) vm.pick(mode, target, e.id) { nav.popBackStack() }
                    }
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                }
            }
        }
    }
}

@Composable
private fun ExerciseRow(e: Exercise, lang: String, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().heightIn(min = 64.dp).clickable(role = Role.Button, onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text(e.name(lang), style = MaterialTheme.typography.titleMedium)
            Text(
                stringResource(Labels.group(e.gruppoPrimario)) + " · " + stringResource(Labels.equipment(e.attrezzo)) +
                    if (e.custom) " · " + stringResource(R.string.exercise_custom_badge) else "",
                style = MaterialTheme.typography.bodySmall, color = LocalForzaColors.current.muted,
            )
        }
    }
}

class NewExerciseViewModel(private val c: AppContainer) : ViewModel() {
    fun save(nome: String, gruppo: String, attrezzo: String, tipo: String, then: () -> Unit) = viewModelScope.launch {
        c.exercises.createCustom(nome, gruppo, emptyList(), attrezzo, tipo)
        then()
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun NewExerciseScreen(nav: NavHostController) {
    val vm = forzaViewModel { NewExerciseViewModel(it) }
    var nome by rememberSaveable { mutableStateOf("") }
    var gruppo by rememberSaveable { mutableStateOf("petto") }
    var attrezzo by rememberSaveable { mutableStateOf("carico_reps") }
    var tipo by rememberSaveable { mutableStateOf("carico_reps") }
    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(stringResource(R.string.exercise_new), onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            OutlinedTextField(nome, { nome = it.take(120) }, label = { Text(stringResource(R.string.field_name)) },
                singleLine = true, modifier = Modifier.fillMaxWidth())
            SectionLabel(stringResource(R.string.exercise_group))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Labels.GROUPS.forEach { g -> TagChip(stringResource(Labels.group(g)), gruppo == g, { gruppo = g }) }
            }
            SectionLabel(stringResource(R.string.exercise_equipment))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Labels.EQUIPMENT.forEach { a -> TagChip(stringResource(Labels.equipment(a)), attrezzo == a, { attrezzo = a }) }
            }
            SectionLabel(stringResource(R.string.exercise_type))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Labels.EXERCISE_TYPES.forEach { t -> TagChip(stringResource(Labels.exerciseType(t)), tipo == t, { tipo = t }) }
            }
            Spacer(Modifier.height(24.dp))
        }
        PrimaryButton(stringResource(R.string.action_save), { vm.save(nome, gruppo, attrezzo, tipo) { nav.popBackStack() } },
            enabled = nome.isNotBlank(), modifier = Modifier.fillMaxWidth().padding(16.dp))
    }
}