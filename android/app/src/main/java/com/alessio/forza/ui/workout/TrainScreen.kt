package com.alessio.forza.ui.workout

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.repo.Exercise
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.theme.ForzaIcons
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class TrainViewModel(private val c: AppContainer) : ViewModel() {
    val active = c.workouts.activeWorkout.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    fun start(name: String, then: () -> Unit) = viewModelScope.launch {
        c.workouts.startWorkout(null, name)
        then()
    }
}

@Composable
fun exerciseName(ex: Exercise?): String {
    if (ex == null) return stringResource(R .string.unknown_exercise)
    return ex.name(LocalConfiguration.current.locales[0].language)
}

@Composable
fun TrainScreen(nav: NavHostController) {
    val vm = forzaViewModel { TrainViewModel(it) }
    val active by vm.active.collectAsStateWithLifecycle()
    val emptyName = stringResource(R.string.session_free_name)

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
                            { vm.start(emptyName) { nav.navigate(Routes.SESSION) } },
                            icon = ForzaIcons.Play, modifier = Modifier.weight(1f))
                        SecondaryButton(stringResource(R.string.exercises_title), { nav.navigate(Routes.library()) })
                    }
                }
            }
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