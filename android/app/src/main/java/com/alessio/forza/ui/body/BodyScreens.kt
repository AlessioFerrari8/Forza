package com.alessio.forza.ui.body

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.annotation.StringRes
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.health.connect.client.PermissionController
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.Measurement
import com.alessio.forza.data.db.WeightLog
import com.alessio.forza.data.health.HcAvailability
import com.alessio.forza.domain.Formulas
import com.alessio.forza.domain.Units
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.LocalUseLb
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.ChartPoint
import com.alessio.forza.ui.components.Chip
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ErrorBanner
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.InfoBanner
import com.alessio.forza.ui.components.LineChart
import com.alessio.forza.ui.components.ListGroup
import com.alessio.forza.ui.components.ListRow
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.MeterBar
import com.alessio.forza.ui.components.NumberField
import com.alessio.forza.ui.components.PageTitle
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.components.StatBlock
import com.alessio.forza.ui.fmtDate
import com.alessio.forza.ui.fmtShortDate
import com.alessio.forza.ui.fmtWeight
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.parseDecimal
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.theme.NumberStyle
import com.alessio.forza.ui.weightUnit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.WhileSubscribed
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.time.LocalDate


class StepsViewModel(private val c: AppContainer) : ViewModel() {
    private val from = LocalDate.now().minusDays(13).toString()
    private val to = LocalDate.now().toString()
    val daily: StateFlow<Map<String, Int>> = c.steps.observeRange(from, to)
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyMap())
    val goal: StateFlow<Int> = c.profiles.observe(c.ownerId()).map { it.passiObiettivo ?: DEFAULT_GOAL }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), DEFAULT_GOAL)

    fun setToday(passi: Int) = viewModelScope.launch { c.steps.setManual(LocalDate.now().toString(), passi) }

    val availability = MutableStateFlow(HcAvailability.UNAVAILABLE)
    val granted = MutableStateFlow(false)
    val importing = MutableStateFlow(false)
    val error = MutableStateFlow(false)
    val permissions = c.healthConnect.permissions

    // Called when the screen opens and after the permission dialog: with the permission it imports instantly
    fun refreshStatus() = viewModelScope.launch {
        availability.value = c.healthConnect.availability()
        granted.value = try { c.healthConnect.hasPermission() } catch (_: Exception) { false }
        if (granted.value) {
            c.prefs.healthConnectEnabled = true
            import()
        }
    }

    fun import() = viewModelScope.launch {
        if (importing.value) return@launch
        importing.value = true
        error.value = false
        try {
            c.steps.importDaily(c.healthConnect.readDaily(30))
        } catch (_: Exception) {
            // Health Connect can refuse (permission removed in the meantime, too many requests, ...)
            error.value = true
        } finally {
            importing.value = false
        }
    }

    fun installIntent() = c.healthConnect.installIntent()


    private companion object {
        const val DEFAULT_GOAL = 8000
    }
}

class BodyViewModel(private val c: AppContainer) : ViewModel() {
    val weights: StateFlow<List<WeightLog>?> = c.body.weights.stateIn(viewModelScope,SharingStarted.WhileSubscribed(5000), null)

    val measurements: StateFlow<List<Measurement>?> = c.body.measurements.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val height: StateFlow<Double?> = c.profiles.observe(c.ownerId()).map { it.altezzaCm }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val target: StateFlow<Double?> = c.profiles.observe(c.ownerId()).map { it.pesoObiettivoKg }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun addWeight(kg: Double, note: String?) = viewModelScope.launch { c.body.addWeight(LocalDate.now().toString(), kg, note) }
    fun deleteWeight(id: String) = viewModelScope.launch { c.body.deleteWeight(id) }
    fun addMeasurement(tipo: String, v: Double) = viewModelScope.launch { c.body.addMeasurement(LocalDate.now().toString(), tipo, v) }
    fun deleteMeasurement(id: String) = viewModelScope.launch { c.body.deleteMeasurement(id) }
}

// "+0.4", "-1.2" or a dash when the window is not covered yet
@Composable
private fun signed(delta: Double?): String = when {
    delta == null -> "-"
    delta > 0 -> "+" + fmtWeight(delta)
    else -> fmtWeight(delta)
}

@Composable
fun BodyScreen(nav: NavHostController) {
    val vm = forzaViewModel { BodyViewModel(it) }
    val weights by vm.weights.collectAsStateWithLifecycle()
    val measures by vm.measurements.collectAsStateWithLifecycle()
    val steps = forzaViewModel { StepsViewModel(it) }
    val daily by steps.daily.collectAsStateWithLifecycle()
    val goal by steps.goal.collectAsStateWithLifecycle()
    val unit = weightUnit()
    Column(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        PageTitle(stringResource(R.string.tab_body))
        LazyColumn {
            item {
                SectionLabel(stringResource(R.string.weight_title), Modifier.padding(top = 4.dp))
                ForzaCard(onClick = { nav.navigate(Routes.WEIGHT) }) {
                    val w = weights
                    when {
                        w == null -> LoadingBox()
                        w.isEmpty() -> Text(
                            stringResource(R.string.weight_empty_title),
                            style = MaterialTheme.typography.bodyMedium
                        )

                        else -> {
                            val last = w.last()
                            val delta = if (w.size > 1) last.pesoKg - w[w.size - 2].pesoKg else null
                            Row {
                                StatBlock(
                                    fmtWeight(last.pesoKg),
                                    fmtDate(LocalDate.parse(last.data)),
                                    Modifier.weight(1f),
                                    unit = unit
                                )
                                if (delta != null) {
                                   StatBlock(signed(delta), stringResource(R.string.weight_delta), Modifier.weight(1f), unit = unit)
                                }
                            }
                        }
                    }
                    SecondaryButton(
                        stringResource(R.string.weight_open),
                        { nav.navigate(Routes.WEIGHT) },
                        modifier = Modifier.padding(top = 12.dp)
                    )
                }
            }
            item {
                SectionLabel(stringResource(R.string.steps_title))
                ForzaCard(onClick = { nav.navigate(Routes.STEPS) }) {
                    val today = daily[LocalDate.now().toString()] ?: 0
                    StatBlock(today.toString(), stringResource(R.string.steps_today_of, goal))
                    Spacer(Modifier.height(10.dp))
                    MeterBar(if (goal > 0) today / goal.toFloat() else 0f, MaterialTheme.colorScheme.primary)
                }
            }

            item {
                SectionLabel(stringResource(R.string.measures_title))
                ForzaCard(onClick = { nav.navigate(Routes.MEASURES)} ) {
                    val m = measures
                    if (m.isNullOrEmpty()) {
                        Text(stringResource(R.string.measures_empty_short), style = MaterialTheme.typography.bodyMedium)
                    } else {
                        // Latest value of the first four types logged
                        m.groupBy { it.tipo }.entries.take(4).forEach { (tipo, list) ->
                            Row(Modifier.padding(vertical = 3.dp)) {
                                Text(stringResource(Labels.measure(tipo)), Modifier.weight(1f))
                                Text(Units.format(list.last().valore) + if (tipo == "massa_grassa_pct") " %" else " cm", style = NumberStyle)
                            }
                        }
                    }
                    SecondaryButton(stringResource(R.string.measures_open), { nav.navigate(Routes.MEASURES) }, modifier = Modifier.padding(top = 12.dp))
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
}

@Composable
fun WeightScreen(nav: NavHostController) {
    val vm = forzaViewModel { BodyViewModel(it) }
    val weights by vm.weights.collectAsStateWithLifecycle()
    val target by vm.target.collectAsStateWithLifecycle()
    val height by vm.height.collectAsStateWithLifecycle()
    val lb = LocalUseLb.current
    val unit = weightUnit()
    var input by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(stringResource(R.string.weight_title), onBack = { nav.popBackStack() })
        // The field works in the shown unit; the db always holds kg
        val kg = parseDecimal(input)?.let { Units.fromDisplay(it, lb) }
        val ok = kg != null && kg in 20.0..500.0
        Row(Modifier.padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
            NumberField(input, { input = it }, stringResource(R.string.weight_today), Modifier.weight(1f), suffix = unit,
                isError = input.isNotEmpty() && !ok)
            Spacer(Modifier.width(8.dp))
            PrimaryButton(stringResource(R.string.action_add), { vm.addWeight(kg!!, note); input = ""; note = "" }, enabled = ok)
        }
        OutlinedTextField(note, { note = it.take(200) }, label = { Text(stringResource(R.string.weight_note)) }, singleLine = true,
            shape = MaterialTheme.shapes.small, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp))
        val w = weights
        when {
            w == null -> LoadingBox()
            w.isEmpty() -> EmptyState(ForzaIcons.Scale, stringResource(R.string.weight_empty_title), stringResource(R.string.weight_empty_body))
            else -> LazyColumn(Modifier.padding(horizontal = 16.dp)) {
                if (w.size >= 2) item {
                    SectionLabel(stringResource(R.string.chart_trend))
                    val pts = w.map {
                        val d = LocalDate.parse(it.data)
                        ChartPoint(d.toEpochDay().toFloat(), Units.toDisplay(it.pesoKg, lb).toFloat(), fmtShortDate(d))
                    }
                    ForzaCard {
                        LineChart(pts, stringResource(R.string.chart_desc_progress, pts.size, Units.format(pts.first().y.toDouble()),
                            Units.format(pts.last().y.toDouble()), unit), formatY = { Units.format(it.toDouble()) })
                    }
                }
                item {
                    val pts = w.map { LocalDate.parse(it.data) to it.pesoKg }
                    val d7 = Formulas.weightChange(pts, 7)
                    val d30 = Formulas.weightChange(pts, 30)
                    if (d7 != null || d30 != null) {
                        SectionLabel(stringResource(R.string.weight_delta))
                        ForzaCard {
                            Row {
                                StatBlock(signed(d7), stringResource(R.string.weight_last_7), Modifier.weight(1f), unit = unit)
                                StatBlock(signed(d30), stringResource(R.string.weight_last_30), Modifier.weight(1f), unit = unit)
                            }
                        }
                    }
                }
                height?.let { h ->
                    val bmi = Formulas.bmi(w.last().pesoKg, h)
                    if (bmi != null) item {
                        SectionLabel(stringResource(R.string.bmi_title))
                        ForzaCard {
                            StatBlock(Units.format(bmi), stringResource(Labels.bmiBand(Formulas.bmiBand(bmi))))
                        }
                    }
                }
                target?.let { t ->
                    item {
                        SectionLabel(stringResource(R.string.weight_target))
                        ForzaCard {
                            Row {
                                StatBlock(fmtWeight(t), stringResource(R.string.weight_target), Modifier.weight(1f), unit = unit)
                                StatBlock(signed(t - w.last().pesoKg), stringResource(R.string.weight_to_target), Modifier.weight(1f), unit = unit)
                            }
                        }
                    }
                }

                item { SectionLabel(stringResource(R.string.history_title)) }
                item {
                    ListGroup {
                        w.asReversed().forEachIndexed { i, e ->
                            ListRow(fmtDate(LocalDate.parse(e.data)), subtitle = e.note, divider = i > 0, trailing = {
                                Text("${fmtWeight(e.pesoKg)} $unit", style = NumberStyle)
                                IconButton(onClick = { vm.deleteWeight(e.id) }) { Icon(ForzaIcons.Trash, stringResource(R.string.action_delete)) }
                            })
                        }
                    }
                }
                item { Spacer(Modifier.height(24.dp)) }
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MeasurementScreen(nav: NavHostController) {
    val vm = forzaViewModel { BodyViewModel(it) }
    val all by vm.measurements.collectAsStateWithLifecycle()
    var tipo by rememberSaveable { mutableStateOf("vita") }
    var input by rememberSaveable { mutableStateOf("") }
    val suffix = if (tipo == "massa_grassa_pct") "%" else "cm"
    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(stringResource(R.string.measures_title), onBack = { nav.popBackStack() })
        LazyColumn(Modifier.padding(horizontal = 16.dp)) {
            item {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Labels.MEASURES.forEach { m ->
                        Chip(
                            stringResource(Labels.measure(m)),
                            tipo == m,
                            { tipo = m })
                    }
                }
                Spacer(Modifier.height(12.dp))
                val v = parseDecimal(input)
                val ok =
                    v != null && v > 0 && v <= (if (tipo == "massa_grassa_pct") 100.0 else 300.0)
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NumberField(
                        input,
                        { input = it },
                        stringResource(Labels.measure(tipo)),
                        Modifier.weight(1f),
                        suffix = suffix,
                        isError = input.isNotEmpty() && !ok
                    )
                    Spacer(Modifier.width(8.dp))
                    PrimaryButton(
                        stringResource(R.string.action_add),
                        { vm.addMeasurement(tipo, v!!); input = "" },
                        enabled = ok
                    )
                }
            }
            val list = all?.filter { it.tipo == tipo }
            when {
                list == null -> item { LoadingBox() }
                list.isEmpty() -> item {
                    EmptyState(
                        ForzaIcons.Ruler,
                        stringResource(R.string.measures_empty_title),
                        stringResource(R.string.measures_empty_body)
                    )
                }

                else -> {
                    if (list.size >= 2) item {
                        SectionLabel(stringResource(R.string.chart_trend))
                        val pts = list.map {
                            val d = LocalDate.parse(it.data)
                            ChartPoint(
                                d.toEpochDay().toFloat(),
                                it.valore.toFloat(),
                                fmtShortDate(d)
                            )
                        }
                        ForzaCard {
                            LineChart(
                                pts, stringResource(
                                    R.string.chart_desc_progress,
                                    pts.size,
                                    Units.format(pts.first().y.toDouble()),
                                    Units.format(pts.last().y.toDouble()),
                                    suffix
                                ), formatY = { Units.format(it.toDouble()) })
                        }
                    }
                    item { SectionLabel(stringResource(R.string.history_title)) }
                    item {
                        val deltas = Formulas.deltas(list.map { it.valore }).asReversed()
                        ListGroup {
                            list.asReversed().forEachIndexed { i, e ->
                                val delta = deltas[i]
                                ListRow(fmtDate(LocalDate.parse(e.data)), divider = i > 0,
                                    subtitle = delta?.let { (if (it > 0) "+" else "") + Units.format(it) + " " + suffix }, trailing = {
                                        Text("${Units.format(e.valore)} $suffix", style = NumberStyle)
                                        IconButton(onClick = { vm.deleteMeasurement(e.id) }) {
                                            Icon(ForzaIcons.Trash, stringResource(R.string.action_delete))
                                        }
                                    })
                            }
                        }
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}

@Composable
fun StepsScreen(nav: NavHostController) {
    val vm = forzaViewModel { StepsViewModel(it) }
    val daily by vm.daily.collectAsStateWithLifecycle()
    val goal by vm.goal.collectAsStateWithLifecycle()
    val availability by vm.availability.collectAsStateWithLifecycle()
    val granted by vm.granted.collectAsStateWithLifecycle()
    val importing by vm.importing.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    val ctx = LocalContext.current
    // Health Connect has its own permission dialog, no the usual Android one
    val launcher = rememberLauncherForActivityResult(PermissionController.createRequestPermissionResultContract()) {
        vm.refreshStatus()
    }
    LaunchedEffect(Unit) { vm.refreshStatus() }
    var input by rememberSaveable { mutableStateOf("") }
    val value = input.toIntOrNull()
    val ok = value != null && value in 0..200_000
    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(stringResource(R.string.steps_title), onBack = { nav.popBackStack() })
        LazyColumn(Modifier.padding(horizontal = 16.dp)) {
            item {
                SectionLabel(stringResource(R.string.hc_title), Modifier.padding(top = 4.dp))
                when {
                    availability == HcAvailability.UNAVAILABLE -> InfoBanner(stringResource(R.string.hc_unavailable))
                    availability == HcAvailability.NEEDS_UPDATE -> InfoBanner(stringResource(R.string.hc_needs_update),
                        action = stringResource(R.string.hc_install), onAction = { runCatching { ctx.startActivity(vm.installIntent()) } })
                    !granted -> ForzaCard {
                        Text(stringResource(R.string.hc_rationale), style = MaterialTheme.typography.bodyMedium)
                        Spacer(Modifier.height(12.dp))
                        PrimaryButton(stringResource(R.string.hc_connect), { launcher.launch(vm.permissions) },
                            icon = ForzaIcons.Steps, modifier = Modifier.fillMaxWidth())
                    }
                    else -> Row(verticalAlignment = Alignment.CenterVertically) {
                        Text(stringResource(R.string.hc_connected), Modifier.weight(1f), style = MaterialTheme.typography.bodyMedium)
                        SecondaryButton(stringResource(if (importing) R.string.hc_syncing else R.string.hc_sync_now), { vm.import() },
                            enabled = !importing, icon = ForzaIcons.Sync)
                    }
                }
                if (error) ErrorBanner(stringResource(R.string.hc_error), Modifier.padding(top = 8.dp))
                SectionLabel(stringResource(R.string.steps_manual))
                Row(verticalAlignment = Alignment.CenterVertically) {
                    NumberField(input, { input = it }, stringResource(R.string.steps_today_manual), Modifier.weight(1f), decimal = false,
                        isError = input.isNotEmpty() && !ok)
                    Spacer(Modifier.width(8.dp))
                    PrimaryButton(stringResource(R.string.action_save), { vm.setToday(value!!); input = "" }, enabled = ok)
                }
                val week = (0 until 7).map { daily[LocalDate.now().minusDays(it.toLong()).toString()] ?: 0 }
                Row(Modifier.fillMaxWidth().padding(top = 16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    StatBlock(Formulas.stepsAverage(week).toString(), stringResource(R.string.steps_avg_7), Modifier.weight(1f))
                    StatBlock("${Formulas.daysAtGoal(week, goal)}/7", stringResource(R.string.steps_days_at_goal), Modifier.weight(1f))
                }
                SectionLabel(stringResource(R.string.steps_last_days))
            }
            item {
                ListGroup {
                    (0 until 14).map { LocalDate.now().minusDays(it.toLong()) }.forEachIndexed { i, d ->
                        val n = daily[d.toString()] ?: 0
                        val done = goal in 1..n
                        ListRow(fmtDate(d), divider = i > 0, trailing = {
                            Text(n.toString(), style = NumberStyle, color = if (done) LocalForzaColors.current.success else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(end = 8.dp))
                        })
                        MeterBar(if (goal > 0) n / goal.toFloat() else 0f, if (done) LocalForzaColors.current.success else MaterialTheme.colorScheme.primary,
                            Modifier.padding(start = 16.dp, end = 16.dp, bottom = 10.dp), height = 6.dp)
                    }
                }
            }
            item { Spacer(Modifier.height(24.dp)) }
        }
    }
}