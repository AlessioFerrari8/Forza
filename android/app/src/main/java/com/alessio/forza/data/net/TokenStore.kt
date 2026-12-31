package com.alessio.forza.data.net

import android.content.Context
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import androidx.core.content.edit
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.serialization.Serializable
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec


@Serializable
data class Session(val accessToken: String, val refreshToken: String, val userId: String, val email: String)

// null = not signed in. An interface, because the tests don't have a Keystore
interface TokenStore {
    val session: StateFlow<Session?>
    fun save(s: Session)
    fun clear()
}

// The session encrypted AES-GCM in the prefs. The key is in the Android Keystore: the phone uses it for us but
// never gives it out, so a copy of the file is useless
class EncryptedTokenStore(context: Context) : TokenStore {
    private val prefs = context.getSharedPreferences("forza_session", Context.MODE_PRIVATE)
    private val state = MutableStateFlow(read())
    override val session: StateFlow<Session?> = state

    override fun save(s: Session) {
        val cipher = Cipher.getInstance(TRANSFORMATION).apply { init(Cipher.ENCRYPT_MODE, key()) }
        val data = cipher.iv + cipher.doFinal(ForzaJson.encodeToString(Session.serializer(), s).toByteArray())
        // commit, not apply: the server has already thrown away the old token, losing the new one means signing in again
        prefs.edit(commit = true) { putString(KEY, Base64.encodeToString(data, Base64.NO_WRAP)) }
        state.value = s
    }

    override fun clear() {
        prefs.edit(commit = true) { clear() }
        state.value = null
    }

    // Unreadable (for example the key was lost): sign in again instead of crashing at every start
    private fun read(): Session? = runCatching {
        val data = Base64.decode(prefs.getString(KEY, null) ?: return null, Base64.NO_WRAP)
        val cipher = Cipher.getInstance(TRANSFORMATION)
            .apply { init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, data, 0, IV_BYTES)) }
        val json = cipher.doFinal(data, IV_BYTES, data.size - IV_BYTES).decodeToString()
        ForzaJson.decodeFromString(Session.serializer(), json)
    }.getOrNull()

    private fun key(): SecretKey {
        val store = KeyStore.getInstance(PROVIDER).apply { load(null) }
        (store.getKey(ALIAS, null) as SecretKey?)?.let { return it }
        val spec = KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
            .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
            .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
            .setKeySize(256)
            .build()
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, PROVIDER).apply { init(spec) }.generateKey()
    }

    private companion object {
        const val PROVIDER = "AndroidKeyStore"
        const val ALIAS = "forza_session"
        const val KEY = "session"
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val IV_BYTES = 12
    }
}