package com.alessio.forza.ui.account

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import com.alessio.forza.R
import com.alessio.forza.ui.LocalContainer
import com.alessio.forza.ui.components.Chip
import com.alessio.forza.ui.components.ErrorBanner
import com.alessio.forza.ui.components.ForzaTopBar
import com.alessio.forza.ui.components.PrimaryButton
import com.alessio.forza.ui.forzaViewModel
import com.alessio.forza.ui.theme.ControlShape
import com.alessio.forza.ui.theme.LocalForzaColors

const val MIN_PASSWORD = 8 // like NewPassword on the server
private val EMAIL = Regex("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")

// new = a password being chosen: the phone can propose one and remembers it
@Composable
fun PasswordField(value: String, onValueChange: (String) -> Unit, label: String, new: Boolean = false) {
    OutlinedTextField(value, { onValueChange(it.take(256)) }, label = { Text(label) }, singleLine = true,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = ImeAction.Done),
        supportingText = if (new) { { Text(stringResource(R.string.password_hint, MIN_PASSWORD)) } } else null,
        isError = new && value.isNotEmpty() && value.length < MIN_PASSWORD,
        shape = ControlShape,
        modifier = Modifier.fillMaxWidth()
            .semantics { contentType = if (new) ContentType.NewPassword else ContentType.Password })
}

@Composable
fun AuthScreen(nav: NavHostController) {
    val vm = forzaViewModel { AccountViewModel(it) }
    val busy by vm.busy.collectAsStateWithLifecycle()
    val error by vm.error.collectAsStateWithLifecycle()
    // Session expired: the data on the phone belongs to this account, so only this one can come back
    val known = LocalContainer.current.prefs.account.collectAsStateWithLifecycle().value
    var register by rememberSaveable { mutableStateOf(false) }
    var email by rememberSaveable { mutableStateOf(known?.email.orEmpty()) }
    // not saveable: the password must not end up in the saved state of the screen
    var password by remember { mutableStateOf("") }
    val valid = EMAIL.matches(email.trim()) && password.length >= if (register) MIN_PASSWORD else 1

    Column(Modifier.fillMaxSize().imePadding()) {
        ForzaTopBar(stringResource(R.string.account_title), onBack = { nav.popBackStack() })
        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp)) {
            Text(stringResource(if (known == null) R.string.auth_intro else R.string.auth_expired_intro),
                style = MaterialTheme.typography.bodyMedium, color = LocalForzaColors.current.muted)
            Spacer(Modifier.height(16.dp))
            if (known == null) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Chip(stringResource(R.string.auth_login), !register, { register = false; vm.error.value = null })
                    Chip(stringResource(R.string.auth_register), register, { register = true; vm.error.value = null })
                }
                Spacer(Modifier.height(12.dp))
            }
            OutlinedTextField(email, { email = it.take(254) }, label = { Text(stringResource(R.string.auth_email)) },
                singleLine = true, readOnly = known != null, shape = ControlShape,
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Next),
                modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress })
            Spacer(Modifier.height(8.dp))
            PasswordField(password, { password = it }, stringResource(R.string.auth_password), new = register)
            error?.let {
                Spacer(Modifier.height(12.dp))
                ErrorBanner(stringResource(it.message()))
            }
            Spacer(Modifier.height(16.dp))
        }
        PrimaryButton(stringResource(if (register) R.string.auth_register else R.string.auth_login), {
            val done: () -> Unit = { nav.popBackStack() }
            if (register) vm.register(email, password, done) else vm.login(email, password, done)
        }, enabled = valid, loading = busy, modifier = Modifier.fillMaxWidth().padding(16.dp), large = true)
    }
}