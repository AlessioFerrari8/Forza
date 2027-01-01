package com.alessio.forza.ui.account

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.alessio.forza.AppContainer
import com.alessio.forza.R
import com.alessio.forza.data.repo.AppError
import com.alessio.forza.data.repo.toAppError
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

// The account actions. Each screen has its own copy: one action at a time, with its loading and errors
class AccountViewModel(private val c: AppContainer) : ViewModel() {
    val busy = MutableStateFlow(false)
    val error = MutableStateFlow<AppError?>(null)

    private fun run(then: () -> Unit = {}, action: suspend () -> Unit) {
        // a double tap must not create 2 equal accounts
        if (busy.value) return
        busy.value = true
        error.value = null
        viewModelScope.launch {
            try {
                action()
                then()
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                error.value = e.toAppError()
            } finally {
                busy.value = false
            }
        }
    }

    fun login(email: String, password: String, then: () -> Unit) = run(then) { c.accounts.login(email, password) }
    fun register(email: String, password: String, then: () -> Unit) = run(then) { c.accounts.register(email, password) }
}

fun AppError.message(): Int = when (this) {
    AppError.NETWORK -> R.string.err_network
    AppError.SERVER -> R.string.err_server
    AppError.WRONG_LOGIN -> R.string.err_wrong_login
    AppError.WRONG_PASSWORD -> R.string.err_wrong_password
    AppError.EMAIL_TAKEN -> R.string.err_email_taken
    AppError.INVALID -> R.string.err_invalid
    AppError.TOO_MANY -> R.string.err_too_many
    AppError.SIGNED_OUT -> R.string.err_signed_out
    AppError.UNSENT -> R.string.err_unsent
    AppError.OTHER_ACCOUNT -> R.string.err_other_account
}