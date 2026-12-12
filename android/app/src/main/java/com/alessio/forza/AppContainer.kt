package com.alessio.forza

import android.app.Application
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.repo.ExerciseRepository
import com.alessio.forza.data.repo.FoodRepository
import com.alessio.forza.data.repo.WorkoutRepository
import com.alessio.forza.platform.RestTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob

// App dependencies (manual, few classes and no framework)
class AppContainer(private val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: ForzaDatabase = ForzaDatabase.create(app)

    // No-op for now: with sync every change will request a sync
    private val onChange: () -> Unit = {}

    val exercises = ExerciseRepository(db, { app.assets.open("exercises-seed.json").bufferedReader().use { it.readText() } }, onChange)
    val workouts = WorkoutRepository(db, exercises, onChange)
    val foods = FoodRepository(db, onChange)
    val restTimer = RestTimer(app, appScope)
}