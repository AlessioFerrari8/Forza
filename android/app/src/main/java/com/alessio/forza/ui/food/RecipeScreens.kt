package com.alessio.forza.ui.food

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.db.RecipeIngredient
import com.alessio.forza.data.repo.RecipeRepository
import com.alessio.forza.data.repo.RecipeSummary
import com.alessio.forza.data.repo.Totals
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaCard
import com.alessio.forza.ui.components.ForzaSheet
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.ListGroup
import com.alessio.forza.ui.components.ListRow
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.MetaText
import com.alessio.forza.ui.components.NumberField
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.components.SectionLabel
import com.alessio.forza.ui.components.SheetAction
import com.alessio.forza.ui.components.StatBlock
import com.alessio.forza.ui.components.Stepper
import com.alessio.forza.ui.fmtInt
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.parseDecimal
import com.alessio.forza.ui.theme.ControlShape
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.LocalForzaColors
import com.alessio.forza.ui.theme.NumberStyle
import com.alessio.forza.ui.workout.ConfirmDialog
import com.alessio.forza.ui.workout.NameDialog
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

class RecipesViewModel(private val c: AppContainer) : ViewModel() {
    val all = c.recipes.all.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    fun create(nome: String, then: (String) -> Unit) = viewModelScope.launch { then(c.recipes.create(nome)) }
}

@Composable
fun RecipesScreen(nav: NavHostController) {
    val vm = forzaViewModel() { RecipesViewModel(it) }
    val all by vm.all.collectAsStateWithLifecycle()
    var newDialog by rememberSaveable { mutableStateOf(false) }
    Column(Modifier.fillMaxSize()) {
        ForzaTopBar(stringResource(R.string.recipes_title), onBack = { nav.popBackStack() }) {
            IconButton(onClick = { newDialog = true }) { Icon(ForzaIcons.Plus, stringResource(R.string.recipe_new)) }
        }
        val list = all
        when {
            list == null -> LoadingBox()
            list.isEmpty() -> EmptyState(ForzaIcons.Recipe, stringResource(R.string.recipes_empty_title),
                stringResource(R.string.recipes_empty_body), action = stringResource(R.string.recipe_new), onAction = { newDialog = true })
            else -> Column(Modifier.verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
                ListGroup {
                    list.forEachIndexed { i, r ->
                        ListRow(r.recipe.nome, subtitle = recipeLine(r), divider = i > 0, onClick = { nav.navigate(Routes.recipe(r.recipe.id)) })
                    }
                }
                Spacer(Modifier.height(24.dp))
            }
        }
    }
    if (newDialog) {
        NameDialog(stringResource(R.string.recipe_new), "", onDismiss = { newDialog = false }) { name ->
            newDialog = false
            vm.create(name) { id -> nav.navigate(Routes.recipe(id)) }
        }
    }
}

// "4 portions  -  310 kcal each"
@Composable
private fun recipeLine(r: RecipeSummary): String = if (r.ingredients.isEmpty()) stringResource(R.string.recipe_no_ingredients)
    else pluralStringResource(R.plurals.recipe_line, r.recipe.porzioni, r.recipe.porzioni, fmtInt(r.perPortion.kcal))

class RecipeEditorViewModel(private val c: AppContainer, private val id: String) : ViewModel() {
    val recipe = c.recipes.observe(id).stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)

    // appScope: the screen closes right after, and viewModelScope would cancel the write
    fun update(nome: String, porzioni: Int, peso: Double?, note: String) = c.appScope.launch { c.recipes.update(id, nome, porzioni, peso, note) }

    fun setGrams(ingredientId: String, grams: Double) = viewModelScope.launch { c.recipes.updateIngredient(ingredientId, grams) }
    fun remove(ingredientId: String) = viewModelScope.launch { c.recipes.removeIngredient(ingredientId) }
    fun delete(then: () -> Unit) = viewModelScope.launch { c.recipes.delete(id); then() }
}

@Composable
fun RecipeEditorScreen(nav: NavHostController, id: String) {
    val vm = forzaViewModel(key = "recipe-$id") { RecipeEditorViewModel(it, id) }
    val summary by vm.recipe.collectAsStateWithLifecycle()
    var nome by rememberSaveable { mutableStateOf("") }
    var porzioni by rememberSaveable { mutableIntStateOf(1) }
    var peso by rememberSaveable { mutableStateOf("") }
    var note by rememberSaveable { mutableStateOf("") }
    var loaded by rememberSaveable { mutableStateOf(false) }
    var editing by rememberSaveable { mutableStateOf<String?>(null) }
    var confirmDelete by rememberSaveable { mutableStateOf(false) }
    // Only the first time: after that, the fields belong to whoever is typing
    LaunchedEffect(summary) {
        val r = summary?.recipe ?: return@LaunchedEffect
        if (loaded) return@LaunchedEffect
        nome = r.nome
        porzioni = r.porzioni
        peso = r.pesoCottoG?.let { fmtInt(it) }.orEmpty()
        note = r.note.orEmpty()
        loaded = true
    }
    val pesoV = parseDecimal(peso)
    val pesoOk = peso.isEmpty() || (pesoV != null && pesoV > 0 && pesoV <= RecipeRepository.MAX_WEIGHT_G)
    val ok = loaded && pesoOk && nome.isNotBlank()
    val save = { if(ok) vm.update(nome, porzioni, pesoV, note) }
    val close: () -> Unit = { save(); nav.popBackStack() }
    BackHandler(onBack = close)

    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(nome, onBack = close) {
            IconButton(onClick = { confirmDelete = true }) { Icon(ForzaIcons.Trash, stringResource(R.string.action_delete)) }
        }
        val s = summary
        if (s == null || !loaded) { LoadingBox(); return@Column }
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            OutlinedTextField(nome, { nome = it.take(120) }, label = { Text(stringResource(R.string.field_name)) },
                singleLine = true, isError = nome.isBlank(), shape = ControlShape, modifier = Modifier.fillMaxWidth()
            )

            SectionLabel(stringResource(R.string.recipe_ingredients))
            if (s.ingredients.isNotEmpty()) {
                ListGroup { s.ingredients.forEachIndexed { i, ing -> IngredientRow(ing, i > 0) { editing = ing.id } } }
                Spacer(Modifier.height(8.dp))
            }
            SecondaryButton(stringResource(R.string.recipe_add_ingredient), { save(); nav.navigate(Routes.addIngredient(id)) },
                icon = ForzaIcons.Plus, modifier = Modifier.fillMaxWidth())

            Spacer(Modifier.height(20.dp))
            Stepper(porzioni.toString(), stringResource(R.string.recipe_portions),
                onMinus = { porzioni = (porzioni - 1).coerceAtLeast(1) },
                onPlus = { porzioni = (porzioni + 1).coerceAtMost(RecipeRepository.MAX_PORTIONS) },
                minusDesc = stringResource(R.string.action_decrease), plusDesc = stringResource(R.string.action_increase))
            Spacer(Modifier.height(12.dp))
            NumberField(peso, { peso = it }, stringResource(R.string.recipe_cooked_weight), Modifier.fillMaxWidth(),
                suffix = "g", isError = !pesoOk)
            MetaText(stringResource(R.string.recipe_cooked_hint, fmtInt(s.rawWeightG)), Modifier.padding(top = 6.dp))

            // Computed from the fields as they are now, before saving
            val now = RecipeSummary(s.recipe.copy(porzioni = porzioni, pesoCottoG = pesoV.takeIf { pesoOk }), s.ingredients)
            SectionLabel(stringResource(R.string.recipe_per_portion, fmtInt(now.portionG)))
            PortionCard(now.perPortion)

            Spacer(Modifier.height(12.dp))
            OutlinedTextField(note, { note = it.take(2000) }, label = { Text(stringResource(R.string.field_notes)) },
                shape = ControlShape, modifier = Modifier.fillMaxWidth())
            Spacer(Modifier.height(16.dp))
            }

            PrimaryButton(stringResource(R.string.action_save), close, enabled = ok, large = true,
                modifier = Modifier.fillMaxWidth().padding(16.dp))
        }

        summary?.ingredients?.firstOrNull { it.id == editing }?.let { ing ->
            IngredientSheet(
                ing, onDismiss = { editing = null },
                onSave = { g -> vm.setGrams(ing.id, g); editing = null },
                onRemove = { vm.remove(ing.id); editing = null })
        }
        if (confirmDelete) {
            ConfirmDialog(stringResource(R.string.recipe_delete_q), stringResource(R.string.recipe_delete_body),
                onDismiss = { confirmDelete = false }, onConfirm = { confirmDelete = false; vm.delete { nav.popBackStack() } })
        }
}

@Composable
private fun PortionCard(t: Totals) {
    val colors = LocalForzaColors.current
    ForzaCard {
        StatBlock(fmtInt(t.kcal), stringResource(R.string.nut_kcal), unit = "kcal")
        Spacer(Modifier.height(12.dp))
        Row {
           StatBlock(fmtInt(t.proteine), stringResource(R.string.macro_protein), Modifier.weight(1f), unit = "g", accent = colors.protein)
           StatBlock(fmtInt(t.carbo), stringResource(R.string.macro_carbs), Modifier.weight(1f), unit = "g", accent = colors.carbs)
           StatBlock(fmtInt(t.grassi), stringResource(R.string.macro_fat), Modifier.weight(1f), unit = "g", accent = colors.fat)
        }
    }
}

@Composable
private fun IngredientRow(i: RecipeIngredient, divider: Boolean, onClick: () -> Unit) {
    ListRow(i.nome, subtitle = "${fmtInt(i.quantitaG)} g" + (i.marca?.let { " · $it"} ?: ""), divider = divider, onClick = onClick,
        trailing = {
            Text("${fmtInt(Totals.of(i.per100g, i.quantitaG).kcal)} kcal", style = NumberStyle.copy(fontSize = 15.sp),
                modifier = Modifier.padding(end = 8.dp))
        })
}

@Composable
private fun IngredientSheet(i: RecipeIngredient, onDismiss: () -> Unit, onSave: (Double) -> Unit, onRemove: () -> Unit) {
    var grams by rememberSaveable(i.id) { mutableStateOf(fmtInt(i.quantitaG)) }
    val g = parseDecimal(grams)
    val ok = g != null && g > 0 && g <= RecipeRepository.MAX_WEIGHT_G
    ForzaSheet(i.nome, onDismiss) {
        NumberField(grams, { grams = it }, stringResource(R.string.portion_grams), Modifier.fillMaxWidth(), suffix = "g", isError = !ok)
        Spacer(Modifier.height(12.dp))
        PrimaryButton(stringResource(R.string.action_save), { if (g != null) onSave(g) }, enabled = ok, large = true,
            modifier = Modifier.fillMaxWidth())
        Spacer(Modifier.height(8.dp))
        SheetAction(stringResource(R.string.action_remove), ForzaIcons.Trash, onRemove, danger = true)
    }
}
