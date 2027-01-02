package com.alessio.forza.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.ui.account.AuthScreen
import com.alessio.forza.ui.body.BodyScreen
import com.alessio.forza.ui.body.MeasurementScreen
import com.alessio.forza.ui.body.StepsScreen
import com.alessio.forza.ui.body.WeightScreen
import com.alessio.forza.ui.food.AddFoodScreen
import com.alessio.forza.ui.food.DiaryScreen
import com.alessio.forza.ui.food.GoalsScreen
import com.alessio.forza.ui.food.CustomFoodScreen
import com.alessio.forza.ui.food.PortionScreen
import com.alessio.forza.ui.food.QuickFoodScreen
import com.alessio.forza.ui.food.RecipeEditorScreen
import com.alessio.forza.ui.food.RecipesScreen
import com.alessio.forza.ui.food.QuickFoodViewModel
import com.alessio.forza.ui.food.ScannerScreen
import com.alessio.forza.ui.settings.SettingsScreen
import com.alessio.forza.ui.theme.ForzaIcons
import com.alessio.forza.ui.theme.ForzaTheme
import com.alessio.forza.ui.today.TodayScreen
import com.alessio.forza.ui.workout.ExerciseDetailScreen
import com.alessio.forza.ui.workout.ExerciseLibraryScreen
import com.alessio.forza.ui.workout.HistoryScreen
import com.alessio.forza.ui.workout.NewExerciseScreen
import com.alessio.forza.ui.workout.RoutineEditorScreen
import com.alessio.forza.ui.workout.SessionScreen
import com.alessio.forza.ui.workout.TrainScreen
import com.alessio.forza.ui.workout.WorkoutDetailScreen

object Routes {
    const val TODAY = "today"
    const val TRAIN = "train"
    const val SESSION = "session"
    const val HISTORY = "history"
    const val FOOD = "food"
    const val BODY = "body"
    const val WEIGHT = "weight"
    const val MEASURES = "measures"
    const val STEPS = "steps"
    const val GOALS = "goals"
    const val SETTINGS = "settings"
    const val AUTH = "auth"
    const val RECIPES = "recipes"

    // In place of the date in the food routes: the food goes to a recipe (its id is in the meal), not the diary
    const val RECIPE_MODE = "recipe"
    const val NEW_EXERCISE = "exercise/new"

    // mode: browse | routine | workout; target: routine or workoutId
    fun library(mode: String = "browse", target: String = "-") = "library/$mode/$target"
    fun exercise(id: String) = "exercise/$id"
    fun routine(id: String) = "routine/$id"
    fun workout(id: String) = "workout/$id"
    fun addFood(date: String, meal: String) = "food/add/$date/$meal"
    fun recipe(id: String) = "recipe/$id"
    fun addIngredient(recipeId: String) = addFood(RECIPE_MODE, recipeId)
    // ean: prefilled when the scanner didn't find the product
    fun customFood(date: String, meal: String, ean: String = "-") = "food/custom/$date/$meal/$ean"
    fun scan(date: String, meal: String) = "food/scan/$date/$meal"
    fun quickFood(date: String, meal: String, logId: String = "-") = "food/quick/$date/$meal/$logId"
    fun portion(date: String, meal: String, logId: String = "-") = "food/portion/$date/$meal/$logId"
}

private data class Tab(val route: String, val label: Int, val icon: ImageVector)

private val TABS = listOf(
    Tab(Routes.TODAY, R.string.tab_today, ForzaIcons.Today),
    Tab(Routes.TRAIN, R.string.tab_train, ForzaIcons.Train),
    Tab(Routes.FOOD, R.string.tab_food, ForzaIcons.Food),
    Tab(Routes.BODY, R.string.tab_body, ForzaIcons.Body),
)

@Composable
fun ForzaRoot(container: AppContainer) {
    ForzaTheme(dark = true) {
        val lb by container.prefs.useLb.collectAsStateWithLifecycle()
        CompositionLocalProvider(LocalContainer provides container, LocalUseLb provides lb) {
            // Another owner = other data: start again with new screens, or the open ones keep showing old data
            val account by container.prefs.account.collectAsStateWithLifecycle()
            key(account?.id) { MainNav() }
        }
    }
}

@Composable
private fun MainNav() {
    val nav = rememberNavController()
    val entry by nav.currentBackStackEntryAsState()
    val route = entry?.destination?.route
    // The bar only on the main tabs: inside a session or a form it takes space
    val showBar = TABS.any { it.route == route }
    Scaffold(
        bottomBar = {
            if (showBar) {
                NavigationBar(containerColor = MaterialTheme.colorScheme.surfaceContainer) {
                    TABS.forEach { tab ->
                        NavigationBarItem(
                            selected = route == tab.route,
                            onClick = { nav.navigateTab(tab.route) },
                            icon = { Icon(tab.icon, null, Modifier.size(24.dp)) },
                            label = { Text(stringResource(tab.label).uppercase(), style = MaterialTheme.typography.labelSmall) },
                            colors = NavigationBarItemDefaults.colors(
                                selectedIconColor = MaterialTheme.colorScheme.onPrimary,
                                indicatorColor = MaterialTheme.colorScheme.primary,
                            ),
                        )
                    }
                }
            }
        },
        ) { pad ->
        NavHost(nav, startDestination = Routes.TRAIN, modifier = Modifier.padding(pad)) {
            composable(Routes.TODAY) { TodayScreen(nav) }
            composable(Routes.TRAIN) { TrainScreen(nav) }
            composable(Routes.SESSION) { SessionScreen(nav) }
            composable(Routes.HISTORY) { HistoryScreen(nav) }
            composable(Routes.FOOD) { DiaryScreen(nav) }
            composable("food/add/{date}/{meal}") { e ->
                AddFoodScreen(nav, e.arguments?.getString("date").orEmpty(), e.arguments?.getString("meal").orEmpty())
            }
            composable("food/portion/{date}/{meal}/{log}") { e ->
                PortionScreen(nav, e.arguments?.getString("date").orEmpty(), e.arguments?.getString("meal").orEmpty(),
                    e.arguments?.getString("log")?.takeIf { it != "-" })
            }
            composable("food/custom/{date}/{meal}/{ean}") { e ->
                CustomFoodScreen(nav, e.arguments?.getString("date").orEmpty(), e.arguments?.getString("meal").orEmpty(),
                    e.arguments?.getString("ean")?.takeIf { it != "-" })
            }
            composable("food/scan/{date}/{meal}") { e ->
                ScannerScreen(nav, e.arguments?.getString("date").orEmpty(), e.arguments?.getString("meal").orEmpty())
            }
            composable("food/quick/{date}/{meal}/{log}") { e ->
                QuickFoodScreen(nav, e.arguments?.getString("date").orEmpty(), e.arguments?.getString("meal").orEmpty(),
                    e.arguments?.getString("log")?.takeIf { it != "-" })
            }
            composable(Routes.RECIPES) { RecipesScreen(nav) }
            composable("recipe/{id}") { e -> RecipeEditorScreen(nav, e.arguments?.getString("id").orEmpty()) }
            composable(Routes.BODY) { BodyScreen(nav) }
            composable(Routes.WEIGHT) { WeightScreen(nav) }
            composable(Routes.MEASURES) { MeasurementScreen(nav) }
            composable(Routes.STEPS) { StepsScreen(nav) }
            composable(Routes.GOALS) { GoalsScreen(nav) }
            composable(Routes.SETTINGS) { SettingsScreen(nav) }
            composable(Routes.AUTH) { AuthScreen(nav) }
            composable(Routes.NEW_EXERCISE) { NewExerciseScreen(nav) }
            composable("library/{mode}/{target}", listOf(navArgument("mode") { type = NavType.StringType },
                navArgument("target") { type = NavType.StringType })) { e ->
                ExerciseLibraryScreen(nav, e.arguments?.getString("mode") ?: "browse", e.arguments?.getString("target") ?: "-")
            }
            composable("exercise/{id}") { e -> ExerciseDetailScreen(nav, e.arguments?.getString("id").orEmpty()) }
            composable("routine/{id}") { e -> RoutineEditorScreen(nav, e.arguments?.getString("id").orEmpty()) }
            composable("workout/{id}") { e -> WorkoutDetailScreen(nav, e.arguments?.getString("id").orEmpty()) }
        }
    }
}

fun NavHostController.navigateTab(route: String) {
    navigate(route) {
        popUpTo(graph.findStartDestination().id) { saveState = true }
        launchSingleTop = true
        restoreState = true
    }
}