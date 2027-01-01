package com.alessio.forza.data.repo

import androidx.room.withTransaction
import com.alessio.forza.LocalAccount
import com.alessio.forza.LocalPrefs
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.net.Credentials
import com.alessio.forza.data.net.ForzaApi
import com.alessio.forza.data.net.PasswordChange
import com.alessio.forza.data.net.PasswordConfirm
import com.alessio.forza.data.net.RefreshRequest
import com.alessio.forza.data.net.TokenPair
import com.alessio.forza.data.net.TokenStore
import com.alessio.forza.data.sync.SyncEngine
import com.alessio.forza.domain.Ids
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext
import retrofit2.HttpException
import java.io.IOException

class AccountRepository(
    private val db: ForzaDatabase,
    private val api: ForzaApi,
    private val tokens: TokenStore,
    private val prefs: LocalPrefs,
    private val sync: SyncEngine,
    private val requestSync: () -> Unit,
) {
    suspend fun register(email: String, password: String) = enter { api.register(Credentials(email.trim(), password)) }

    suspend fun login(email: String, password: String) = enter { api.login(Credentials(email.trim(), password)) }

    private suspend fun enter(request: suspend () -> TokenPair) {
        sync.paused {
            val session = request().toSession()
            val current = prefs.account.value
            if (current != null && current.id != session.userId) {
                // The data here belongs to someone else: mixing two accounts can't be undone
                closeOnServer(session.refreshToken)
                throw AppException(AppError.OTHER_ACCOUNT)
            }
            // From here on it must get to the end, even if the user closes the screen
            withContext(NonCancellable) {
                if (current == null) adoptLocalData(session.userId)
                tokens.save(session)
                prefs.setAccount(LocalAccount(session.userId, session.email))
            }
        }
        requestSync()
    }

    // What was saved without an account goes to the user. Two kinds of record have the owner in their id: they get a new one
    private suspend fun adoptLocalData(userId: String) = db.withTransaction {
        db.profile().get(prefs.localId)?.let { p ->
            db.profile().delete(p.id)
            // never touched (0): nothing to send, the one on the server is better. Otherwise the newest wins, as always
            db.profile().upsert(listOf(p.copy(id = userId, dirty = p.updatedAt > 0)))
        }
        for (s in db.stepsDay().allLive()) {
            db.stepsDay().delete(s.id)
            db.stepsDay().upsert(listOf(s.copy(id = Ids.stepsDayId(userId, s.data, s.origine), dirty = true)))
        }
    }

    // Signs out and empties the phone. Without [force] it stops (UNSENT) if some changes are only here
    suspend fun logout(force: Boolean = false) {
        if (!force) {
            try {
                if (tokens.session.value != null) sync.sync()
            } catch (_: IOException) {
            } catch (_: HttpException) {
            }
            if (sync.hasUnsent()) throw AppException(AppError.UNSENT)
        }
        val session = tokens.session.value
        sync.paused { leave() }
        session?.let { closeOnServer(it.refreshToken) }
    }

    suspend fun changePassword(current: String, new: String) = sync.paused {
        // the server closes every session and gives this phone a new one
        tokens.save(api.changePassword(PasswordChange(current, new)).toSession())
    }

    suspend fun deleteAccount(password: String) = sync.paused {
        api.deleteAccount(PasswordConfirm(password))
        leave()
    }

    private suspend fun leave() = withContext(NonCancellable) {
        tokens.clear()
        withContext(Dispatchers.IO) { db.clearAllTables() }
        prefs.setAccount(null)
    }

    // Without network the session stays open on the server until it expires, but nobody has its token any more
    private suspend fun closeOnServer(refreshToken: String) {
        try {
            api.logout(RefreshRequest(refreshToken))
        } catch (_: IOException) {
        } catch (_: HttpException) {
        }
    }
}