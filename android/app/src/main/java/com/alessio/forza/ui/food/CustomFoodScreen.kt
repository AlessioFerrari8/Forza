package com.alessio.forza.ui.food

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.Per100g
import com.alessio.forza.data.repo.EAN_RE
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.NumberField
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.parseDecimal
import com.alessio.forza.ui.theme.ControlShape
import kotlinx.coroutines.launch

class CustomFoodViewModel(private val c: AppContainer) : ViewModel() {
    fun save(nome: String, marca: String?, ean: String?, p: Per100g, porzione: Double?, then: () -> Unit) = viewModelScope.launch {
        c.selectedFood.value = c.foods.createCustomFood(nome, marca, ean, p, porzione)
        then()
    }
}

@Composable
fun CustomFoodScreen(nav: NavHostController, date: String, meal: String, ean: String? = null) {
    val vm = forzaViewModel { CustomFoodViewModel(it) }
    var nome by rememberSaveable { mutableStateOf("") }
    var marca by rememberSaveable { mutableStateOf("") }
    var code by rememberSaveable { mutableStateOf(ean.orEmpty()) }
    val values = rememberSaveable(saver = listSaver(
        save = { it.toList() }, restore = { mutableStateListOf(*it.toTypedArray()) },
    )) { mutableStateListOf("", "", "", "", "", "", "", "") }
    var porzione by rememberSaveable { mutableStateOf("") }
    val labels = listOf(R.string.nut_kcal, R.string.nut_protein, R.string.nut_carbs, R.string.nut_sugars, R.string.nut_fat,
        R.string.nut_saturated, R.string.nut_fibre, R.string.nut_salt)
    val parsed = values.map { parseDecimal(it) }
    // kcal up to 1000 per 100g, every other value up to 100g
    val rangeOk = parsed.withIndex().all { (i, v) -> v == null || (v >= 0 && v <= if (i == 0) 1000.0 else 100.0) }
    val eanOk = code.isEmpty() || EAN_RE.matches(code)
    val ok = nome.isNotBlank() && parsed[0] != null && rangeOk && eanOk
    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(stringResource(R.string.food_custom_new), onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            OutlinedTextField(nome, { nome = it.take(120) }, label = { Text(stringResource(R.string.field_name)) },
                singleLine = true, shape = ControlShape, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(marca, { marca = it.take(120) }, label = { Text(stringResource(R.string.field_brand)) },
                singleLine = true, shape = ControlShape, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(8.dp))
            OutlinedTextField(code, { v -> if(v.all { it.isDigit() } && v.length <= 14) code = v},
                label = { Text(stringResource(R.string.field_ean)) }, singleLine = true, isError = !eanOk, shape = ControlShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number), modifier = Modifier.fillMaxWidth())
            SectionLabel(stringResource(R.string.per_100g))
            labels.indices.forEach { i ->
                NumberField(values[i], { values[i] = it }, stringResource(labels[i]) + if (i == 0) " *" else "",
                    Modifier.fillMaxWidth().padding(bottom = 6.dp), suffix = if (i == 0) "kcal" else "g",
                    isError = parsed[i]?.let { it > (if (i == 0) 1000.0 else 100.0) } == true)
            }
            NumberField(porzione, { porzione = it }, stringResource(R.string.field_portion), Modifier.fillMaxWidth(), suffix = "g")
            Spacer(Modifier.height(16.dp))
        }
        PrimaryButton(stringResource(R.string.action_save), {
            vm.save(nome, marca, code.ifEmpty { null },
                Per100g(parsed[0], parsed[1], parsed[2], parsed[3], parsed[4], parsed[5], parsed[6], parsed[7]),
                parseDecimal(porzione)) {
                nav.navigate(Routes.portion(date, meal)) { popUpTo(Routes.addFood(date, meal)) }
            }
        }, enabled = ok, modifier = Modifier.fillMaxWidth().padding(16.dp), large = true)
    }
}