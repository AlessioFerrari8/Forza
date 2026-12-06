package com.alessio.forza.ui

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.alessio.forza.AppContainer
import com.alessio.forza.ui.theme.ForzaTheme
import com.alessio.forza.ui.workout.ExerciseDetailScreen
import com.alessio.forza.ui.workout.ExerciseLibraryScreen
import com.alessio.forza.ui.workout.HistoryScreen
import com.alessio.forza.ui.workout.NewExerciseScreen
import com.alessio.forza.ui.workout.RoutineEditorScreen
import com.alessio.forza.ui.workout.SessionScreen
import com.alessio.forza.ui.workout.TrainScreen
import com.alessio.forza.ui.workout.WorkoutDetailScreen

object Routes {
    const val TRAIN = "train"
    const val SESSION = "session"
    const val HISTORY = "history"
    const val NEW_EXERCISE = "exercise/new"

    // mode: browse | routine | workout; target: routine or workoutId
    fun library(mode: String = "browse", target: String = "-") = "library/$mode/$target"
    fun exercise(id: String) = "exercise/$id"
    fun routine(id: String) = "routine/$id"
    fun workout(id: String) = "workout/$id"
}

@Composable
fun ForzaRoot(container: AppContainer) {
    ForzaTheme(dark = true, dynamic = false) {
        CompositionLocalProvider(LocalContainer provides container) {
            MainNav()
        }
    }
}

@Composable
private fun MainNav() {
    val nav = rememberNavController()
    Scaffold { pad ->
        NavHost(nav, startDestination = Routes.TRAIN, modifier = Modifier.padding(pad)) {
            composable(Routes.TRAIN) { TrainScreen(nav) }
            composable(Routes.SESSION) { SessionScreen(nav) }
            composable(Routes.HISTORY) { HistoryScreen(nav) }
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