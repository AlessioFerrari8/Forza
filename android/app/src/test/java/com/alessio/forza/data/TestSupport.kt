package com.alessio.forza.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.net.ForzaApi
import com.alessio.forza.data.net.Network
import com.alessio.forza.data.net.Session
import com.alessio.forza.data.net.TokenStore
import kotlinx.coroutines.flow.MutableStateFlow
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer

const val USER_ID = "5b0c7f6e-0000-4000-8000-000000000001"

fun memoryDb(): ForzaDatabase = Room.inMemoryDatabaseBuilder(
    ApplicationProvider.getApplicationContext<Context>(), ForzaDatabase::class.java,
).allowMainThreadQueries().build()

// The Keystore doesn't exist on the computer: the tests keep the session in memory
class FakeTokenStore(initial: Session? = null) : TokenStore {
    override val session = MutableStateFlow(initial)
    override fun save(s: Session) { session.value = s }
    override fun clear() { session.value = null }
}

fun testSession() = Session("access-1", "refresh-1", USER_ID, "ale@example.com")

fun apiFor(server: MockWebServer, tokens: TokenStore = FakeTokenStore()): ForzaApi =
    Network.create(server.url("/v1/").toString(), tokens)

// Nobody listens on port 1: every request fails at once, like on a phone without a network
fun offlineApi(): ForzaApi = Network.create("http://127.0.0.1:1/v1/", FakeTokenStore())

fun json(body: String, code: Int = 200): MockResponse = MockResponse().setResponseCode(code).setBody(body)

fun tokensJson(n: Int, userId: String = USER_ID, email: String = "ale@example.com") =
    """{"access_token":"access-$n","refresh_token":"refresh-$n","token_type":"bearer","expires_in":900,
        "user":{"id":"$userId","email":"$email","created_at":1}}"""

