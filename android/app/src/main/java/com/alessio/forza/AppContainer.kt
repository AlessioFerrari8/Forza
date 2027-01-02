package com.alessio.forza

import android.app.Application
import android.content.Context
import android.content.SharedPreferences
import com.alessio.forza.data.net.ForzaApi
import com.alessio.forza.data.net.Network
import androidx.core.content.edit
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.health.HealthConnectSteps
import com.alessio.forza.data.net.EncryptedTokenStore
import com.alessio.forza.data.net.TokenStore
import com.alessio.forza.data.repo.AccountRepository
import com.alessio.forza.data.repo.BodyRepository
import com.alessio.forza.data.repo.ExerciseRepository
import com.alessio.forza.data.repo.FoodItem
import com.alessio.forza.data.repo.FoodRepository
import com.alessio.forza.data.repo.RecipeRepository
import com.alessio.forza.data.repo.ProfileRepository
import com.alessio.forza.data.repo.StepsRepository
import com.alessio.forza.data.repo.WorkoutRepository
import com.alessio.forza.data.sync.SyncEngine
import com.alessio.forza.data.sync.SyncWorker
import com.alessio.forza.domain.Ids
import com.alessio.forza.platform.RestTimer
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

data class LocalAccount(val id: String, val email: String)

// Local-only preferences (not synced)
class LocalPrefs(context: Context) {
    private val p: SharedPreferences = context.getSharedPreferences("forza_prefs", Context.MODE_PRIVATE)

    // Id of the local data until an account signs in. Created once
    val localId: String = p.getString(K_LOCAL_ID, null) ?: Ids.random().also { id -> p.edit { putString(K_LOCAL_ID, id) } }

    // The account the data on this phone belongs to. It stays when the session expires
    private val _account = MutableStateFlow(p.getString(K_ACCOUNT_ID, null)?.let {
        LocalAccount(it, p.getString(K_ACCOUNT_EMAIL, null).orEmpty())
    })
    val account: StateFlow<LocalAccount?> = _account

    fun setAccount(a: LocalAccount?) {
        // commit: after this line the data in the db has changed owner
        p.edit(commit = true) {
            putString(K_ACCOUNT_ID, a?.id)
            putString(K_ACCOUNT_EMAIL, a?.email)
        }
        _account.value = a
    }

    // Weights are stored in kg; this only decides what the screens show and what the fields accept
    private val _useLb = MutableStateFlow(p.getBoolean(K_USE_LB, false))
    val useLb: StateFlow<Boolean> = _useLb

    fun setUseLb(v: Boolean) {
        p.edit { putBoolean(K_USE_LB, v) }
        _useLb.value = v
    }

    // true after the first permission given: from then on Today reads the steps silently
    var healthConnectEnabled: Boolean
        get() = p.getBoolean(K_HC, false)
        set(v) = p.edit { putBoolean(K_HC, v) }

    private companion object {
        const val K_ACCOUNT_ID = "account_id"
        const val K_ACCOUNT_EMAIL = "account_email"
        const val K_HC = "health_connect"
        const val K_LOCAL_ID = "local_id"
        const val K_USE_LB = "use_lb"
    }
}

// App dependencies (manual, few classes and no framework)
class AppContainer(private val app: Application) {
    val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val db: ForzaDatabase = ForzaDatabase.create(app)
    val prefs = LocalPrefs(app)
    val tokens: TokenStore = EncryptedTokenStore(app)
    val api: ForzaApi = Network.create(BuildConfig.API_BASE_URL, tokens)

    val sync = SyncEngine(db, api)

    // Called by the repositories at every change
    private val onChange: () -> Unit = { requestSync(delayS = 5) }

    val exercises = ExerciseRepository(db, { app.assets.open("exercises-seed.json").bufferedReader().use { it.readText() } }, onChange)
    val workouts = WorkoutRepository(db, exercises, onChange)
    val foods = FoodRepository(db, api, onChange)
    val recipes = RecipeRepository(db, onChange)
    val body = BodyRepository(db, onChange)
    val steps = StepsRepository(db, ::ownerId, onChange)
    val healthConnect = HealthConnectSteps(app)
    // Food picked in the search, waiting for a portion: passed between screens without serializing it in the route
    val selectedFood = MutableStateFlow<FoodItem?>(null)

    fun requestSync(delayS: Long = 0) {
        if (tokens.session.value != null) SyncWorker.enqueue(app, delayS)
    }

    // Owner of the data: the account, or the local id if there isn't one
    fun ownerId(): String = prefs.account.value?.id ?: prefs.localId

    val profiles = ProfileRepository(db, onChange)
    val accounts = AccountRepository(db, api, tokens, prefs, sync, ::requestSync)
    val restTimer = RestTimer(app, appScope)
}