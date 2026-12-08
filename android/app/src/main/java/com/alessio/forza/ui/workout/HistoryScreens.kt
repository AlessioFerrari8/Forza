package com.alessio.forza.ui.workout

import android.webkit.WebHistoryItem
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.WorkoutSet
import com.alessio.forza.data.repo.Exercise
import com.alessio.forza.data.repo.HistoryRow
import com.alessio.forza.data.repo.toSetData
import com.alessio.forza.domain.Formulas
import com.alessio.forza.domain.Units
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.LocalUseLb
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.ListGroup
import com.alessio.forza.ui.components.ListRow
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.components.StatBlock
import com.alessio.forza.ui.fmtDate
import com.alessio.forza.ui.fmtDuration
import com.alessio.forza.ui.fmtShortDate
import com.alessio.forza.ui.fmtWeight
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.theme.NumberStyle
import com.alessio.forza.ui.toLocalDate
import com.alessio.forza.ui.weightUnit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch


class HistoryViewModel(c: AppContainer) : ViewModel() {
    val rows: StateFlow<List<HistoryRow>?> = c.workouts.history.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
}

@Composable
fun HistoryScreen(nav: NavHostController) {
    val vm = forzaViewModel { HistoryViewModel(it) }
    val rows by vm.rows.collectAsStateWithLifecycle()
    val unit = weightUnit()
    val lb = LocalUseLb.current
    Column(Modifier.fillMaxSize()) {
        ForzaTopBar(stringResource(R.string.history_title), onBack = { nav.popBackStack() })
        val list = rows
        when {
            list == null -> LoadingBox()
            list.isEmpty() -> EmptyState(ForzaIcons.History, stringResource(R.string.history_empty_title),
                stringResource(R.string.history_empty_body))
            else -> LazyColumn(Modifier.padding(horizontal = 16.dp)) {
                item {
                    ListGroup {
                        list.forEachIndexed { i, r -> HistoryItem(r, divider = i > 0) { nav.navigate(Routes.workout(r.workout.id)) } }
                    }
                    Spacer(Modifier.height(32.dp))
                }
            }
        }
    }
}

@Composable
private fun HistoryItem(r: HistoryRow, divider: Boolean, onClick: () -> Unit) {
    val w = r.workout
    val date = fmtShortDate(w.inizioMs.toLocalDate())
    val count = pluralStringResource(R.plurals.history_exercises, r.exercises, r.exercises)
    ListRow(w.nome, subtitle = "$date · $count", divider = divider, onClick = onClick) {
        Row(verticalAlignment = Alignment.Bottom) {
            Text(Units.format(Units.toDisplay(r.volumeKg, LocalUseLb.current), 0), style = NumberStyle)
            Spacer(Modifier.width(3.dp))
            Text(weightUnit(), style = MaterialTheme.typography.bodySmall, color = LocalForzaColors.current.muted,
                modifier = Modifier.padding(bottom = 2.dp))
        }
        Text(fmtDuration((w.fineMs ?: w.inizioMs) - w.inizioMs),
            style = MaterialTheme.typography.bodySmall.copy(fontFeatureSettings = "tnum"),
            color = LocalForzaColors.current.muted)
    }
}

class WorkoutDetailViewModel(private val c: AppContainer, id: String) : ViewModel() {
    val workout = c.workouts.observeWorkout(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val sets = c.workouts.observeSets(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val exercises = c.exercises.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())
    fun delete(id: String, then: () -> Unit) = viewModelScope.launch { c.workouts.deleteWorkout(id); then() }
}

@Composable
fun WorkoutDetailScreen(nav: NavHostController, id: String) {
    val vm = forzaViewModel(key = "w-$id") { WorkoutDetailViewModel(it, id) }
    val w by vm.workout.collectAsStateWithLifecycle()
    val sets by vm.sets.collectAsStateWithLifecycle()
    val exercises by vm.exercises.collectAsStateWithLifecycle()
    val byId = remember(exercises) { exercises.associateBy { it.id } }
    val unit = weightUnit()
    val lb = LocalUseLb.current
    var confirm by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ForzaTopBar(w?.nome.orEmpty(), onBack = { nav.popBackStack() }) {
            IconButton(onClick = { confirm = true }) { Icon(ForzaIcons.Trash, stringResource(R.string.action_delete)) }
        }
        val wk = w
        val ss = sets
        if (wk == null || ss == null) { LoadingBox(); return@Column }
        LazyColumn(Modifier.padding(horizontal = 16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            item {
                val data = ss.map { it.toSetData() }
                Text(fmtDate(wk.inizioMs.toLocalDate()), style = MaterialTheme.typography.bodyMedium, color = LocalForzaColors.current.muted)
                Spacer(Modifier.height(12.dp))
                Row {
                    StatBlock(fmtDuration((wk.fineMs ?: wk.inizioMs) - wk.inizioMs), stringResource(R.string.stat_duration), Modifier.weight(1f))
                    StatBlock(Units.format(Units.toDisplay(Formulas.workoutVolume(data), LocalUseLb.current), 0),
                        stringResource(R.string.stat_volume), Modifier.weight(1f), unit = weightUnit())
                    StatBlock(data.count(Formulas::isEffective).toString(), stringResource(R.string.stat_sets), Modifier.weight(1f))
                }
                wk.note?.let {
                    Spacer(Modifier.height(16.dp))
                    Text(it, style = MaterialTheme.typography.bodyMedium)
                }
            }
            ss.groupBy { it.exerciseId }.forEach { (exId, list) ->
                item(key = exId) { DoneExercise(byId[exId], list) }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
        if (confirm) {
            ConfirmDialog(stringResource(R.string.workout_delete_q), stringResource(R.string.workout_delete_body),
                onDismiss = { confirm = false}) { confirm = false; vm.delete(id) { nav.popBackStack() } }
        }
    }
}

@Composable
private fun DoneExercise(ex: Exercise?, sets: List<WorkoutSet>) {
    val unit = weightUnit()
    val lb = LocalUseLb.current
    val colors = LocalForzaColors.current
    ForzaCard {
        Text(exerciseName(ex).uppercase(), style = MaterialTheme.typography.titleLarge)
        Spacer(Modifier.height(8.dp))
        var working = 0
        sets.forEach { s ->
            if (s.tipo != "riscaldamento") working++
            Row(Modifier.fillMaxWidth().heightIn(min = 36.dp), verticalAlignment = Alignment.CenterVertically) {
                Text(setLabel(s.tipo, working), style = NumberStyle, textAlign = TextAlign.Center, modifier = Modifier.width(36.dp),
                    color = setLabelColor(s.tipo))
                Text(setText(s, ex?.tipo == "tempo", unit, lb), style = NumberStyle.copy(fontSize = 18.sp), modifier = Modifier.weight(1f))
                s.rpe?.let {
                    Text("RPE ${Units.format(it)}", style = MaterialTheme.typography.bodySmall, color = colors.muted)
                }
            }
        }
    }
}
