package com.alessio.forza.ui.food

import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavHostController
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.repo.FoodItem
import com.alessio.forza.data.repo.FoodRepository
import com.alessio.forza.ui.Labels
import com.alessio.forza.ui.Routes
import com.alessio.forza.ui.components.EmptyState
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.LoadingBox
import com.alessio.forza.ui.components.Chip
import com.alessio.forza.ui.components.InfoBanner
import com.alessio.forza.ui.components.ListGroup
import com.alessio.forza.ui.components.ListRow
import com.alessio.forza.ui.components.MetaText
import com.alessio.forza.ui.components.SecondaryButton
import com.alessio.forza.ui.fmtInt
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.ControlShape
import com.alessio.forza.ui.theme.NumberStyle
import com.alessio.forza.ui.workout.ConfirmDialog
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class SearchUi(val query: String = "", val loading: Boolean = false, val results: List<FoodItem>? = null,
    val remoteFailed: Boolean = false,)

class AddFoodViewModel(private val c: AppContainer) : ViewModel() {
    val recent = c.foods.recent.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val favorites = c.foods.favorites.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val customs = c.foods.customFoods.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    // An empty recipe has no values to log
    val recipes = c.recipes.all.map { l -> l.filter { it.ingredients.isNotEmpty() }.map { it.toItem() } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), null)
    val search = MutableStateFlow(SearchUi())
    fun select(f: FoodItem) { c.selectedFood.value = f }
    fun deleteCustom(f: FoodItem) = viewModelScope.launch { c.foods.deleteCustomFood(f.ref) }
    private var job: Job? = null

    fun onQuery(q: String) {
        search.value = search.value.copy(query = q)
        job?.cancel()
        if (q.isBlank()) { search.value = SearchUi(query = q); return }
        job = viewModelScope.launch {
            delay(300) // debounce: no search on every key
            search.value = search.value.copy(loading = true)
            val r = c.foods.search(q)
            search.value = search.value.copy(loading = false, results = r.items, remoteFailed = r.remoteFailed)
        }
    }
}

@Composable
fun AddFoodScreen(nav: NavHostController, date: String, meal: String) {
    val vm = forzaViewModel { AddFoodViewModel(it) }
    val recent by vm.recent.collectAsStateWithLifecycle()
    val favorites by vm.favorites.collectAsStateWithLifecycle()
    val customs by vm.customs.collectAsStateWithLifecycle()
    val recipes by vm.recipes.collectAsStateWithLifecycle()
    val search by vm.search.collectAsStateWithLifecycle()
    val recipeMode = date == Routes.RECIPE_MODE
    var tab by rememberSaveable { mutableIntStateOf(0) }
    var toDelete by remember { mutableStateOf<FoodItem?>(null) }
    val pick: (FoodItem) -> Unit = { vm.select(it); nav.navigate(Routes.portion(date, meal, )) }

    Column(Modifier.fillMaxSize().imePadding()) {
        val title = if (recipeMode) stringResource(R.string.recipe_add_ingredient)
            else stringResource(R.string.food_add_to, stringResource(Labels.meal(meal)))
        ForzaTopBar(title, onBack = { nav.popBackStack() })
        OutlinedTextField(
            search.query, { vm.onQuery(it.take(100)) }, singleLine = true,
            leadingIcon = { Icon(ForzaIcons.Search, null) },
            trailingIcon = { IconButton(onClick = { nav.navigate(Routes.scan(date, meal)) }) {
                Icon(ForzaIcons.Barcode, stringResource(R.string.scan_title))
                }
            },
            placeholder = { Text(stringResource(R.string.food_search_hint)) },
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            shape = ControlShape, modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp),
        )
        Row(Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
            SecondaryButton(stringResource(R.string.food_custom_new), { nav.navigate(Routes.customFood(date, meal)) },
                icon = ForzaIcons.Plus, modifier = Modifier.weight(1f))
            // a quick entry has only kcal: it makes no sense as an ingredient
            if (!recipeMode) {
                Spacer(Modifier.width(8.dp))
                SecondaryButton(stringResource(R.string.quick_title), { nav.navigate(Routes.quickFood(date, meal)) },
                    icon = ForzaIcons.Bolt, modifier = Modifier.weight(1f))
            }
        }
        if (search.query.isNotBlank()) {
            if (search.remoteFailed && !search.loading) {
                InfoBanner(stringResource(R.string.food_search_offline), Modifier.padding(horizontal = 16.dp).padding(bottom = 8.dp))
            }
            when {
                search.loading && search.results == null -> LoadingBox()
                search.results.isNullOrEmpty() && !search.loading -> EmptyState(ForzaIcons.Search,
                    stringResource(R.string.food_search_none_title), stringResource(R.string.food_search_none_body),
                    action = stringResource(R.string.food_custom_new), onAction = { nav.navigate(Routes.customFood(date, meal)) })
                else -> FoodList(search.results.orEmpty(), pick, footer = stringResource(R.string.off_attribution))
            }
        } else {
            Row(Modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Chip(stringResource(R.string.food_recent), tab == 0, { tab = 0 })
                Chip(stringResource(R.string.food_favorites), tab == 1, { tab = 1 })
                Chip(stringResource(R.string.food_mine), tab == 2, { tab = 2 })
                if (!recipeMode) Chip(stringResource(R.string.recipes_title), tab == 3, { tab = 3 })
            }
            Spacer(Modifier.height(8.dp))
            val all = when (tab) { 0 -> recent; 1 -> favorites; 2 -> customs; else -> recipes }
            // no recipes inside recipes
            val list = if (recipeMode) all?.filter { it.fonte != FoodRepository.FONTE_RECIPE } else all
            when {
                list == null -> LoadingBox()
                list.isEmpty() -> EmptyState(
                    if (tab == 3) ForzaIcons.Recipe else ForzaIcons.Food,
                    stringResource(when (tab) {
                        0 -> R.string.food_recent_empty; 1 -> R.string.food_fav_empty; 2 -> R.string.food_mine_empty;
                        else -> R.string.recipes_empty_title
                    }),
                    stringResource(if (tab == 3) R.string.recipes_empty_body else R.string.food_empty_body),
                    action = if (tab == 3) stringResource(R.string.recipes_title) else null,
                    onAction = { nav.navigate(Routes.RECIPES) },
                )
                else -> FoodList(list, pick, onDelete = if (tab == 2) ({ toDelete = it }) else null)
            }
        }
    }
    toDelete?.let { f ->
        ConfirmDialog(stringResource(R.string.food_delete_title, f.nome), stringResource(R.string.food_delete_body),
            onDismiss = { toDelete = null }, onConfirm = { vm.deleteCustom(f); toDelete = null })
    }
}

@Composable
private fun FoodList(items: List<FoodItem>, onPick: (FoodItem) -> Unit, onDelete: ((FoodItem) -> Unit)? = null,
                     footer: String? = null) {
    LazyColumn(Modifier.fillMaxSize().padding(horizontal = 16.dp)) {
        item {
            Spacer(Modifier.height(4.dp))
            ListGroup {
                items.forEachIndexed { i, f ->
                    ListRow(
                        title = f.nome,
                        divider = i > 0,
                        subtitle = (if (f.fonte == FoodRepository.FONTE_RECIPE) stringResource(R.string.recipe_badge) + " · " else "") +
                                (f.marca?.let { "$it · " } ?: "") + stringResource(R.string.per_100g),
                        onClick = { onPick(f) },
                        trailing = {
                            Text(f.per100g.kcal?.let { "${fmtInt(it)} kcal" } ?: "- kcal",
                                style = NumberStyle.copy(fontSize = 15.sp), modifier = Modifier.padding(end = if (onDelete == null) 8.dp else 0.dp))
                            if (onDelete != null) {
                                IconButton(onClick = { onDelete(f) }) { Icon(ForzaIcons.Trash, stringResource(R.string.action_delete)) }
                            }
                        },
                    )
                }
            }
            // OFF data is OBdL: whoever shows it must say where it comes from
            footer?.let { MetaText(it, Modifier.padding(top = 12.dp)) }
            Spacer(Modifier.height(24.dp))
        }
    }
}