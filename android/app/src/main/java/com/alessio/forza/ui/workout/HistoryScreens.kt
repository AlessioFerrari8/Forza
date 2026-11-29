package com.alessio.forza.ui.workout

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.repo.HistoryRow
import com.alessio.forza.domain.Units
import com.alessio.forza.ui.LocalUseLb
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.StatBlock
import com.alessio.forza.ui.fmtDate
import com.alessio.forza.ui.fmtDuration
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.toLocalDate
import com.alessio.forza.ui.weightUnit
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn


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
                items(list, key = { it.workout.id }) { r ->
                    ForzaCard {
                        Text(fmtDate(r.workout.inizioMs.toLocalDate()).uppercase(), style = MaterialTheme.typography.labelSmall,
                            color = LocalForzaColors.current.muted)
                        Text(r.workout.nome, style = MaterialTheme.typography.titleLarge)
                        Spacer(Modifier.height(6.dp))
                        Row {
                            StatBlock(fmtDuration((r.workout.fineMs ?: r.workout.inizioMs) - r.workout.inizioMs),
                                stringResource(R.string.stat_duration), Modifier.weight(1f))
                            StatBlock(Units.format(Units.toDisplay(r.volumeKg, lb), 0), stringResource(R.string.stat_volume),
                                Modifier.weight(1f), unit = unit)
                            StatBlock(r.sets.toString(), stringResource(R.string.stat_sets), Modifier.weight(1f))
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                }
            }
        }
    }
}