package com.alessio.forza.data.net

import kotlinx.serialization.SerializationException
import okhttp3.Authenticator
import okhttp3.Interceptor
import okhttp3.Request
import okhttp3.Response
import okhttp3.Route
import okio.IOException


private const val HEADER = "Authorization"

private fun Request.withToken(s: Session) = newBuilder().header(HEADER, "Bearer ${s.accessToken}").build()

// Adds the access token to every request, if there is a session
class AuthInterceptor(private val tokens: TokenStore) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val session = tokens.session.value
        val request = chain.request()
        return chain.proceed(if (session == null) request else request.withToken(session))
    }
}

// The access token lasts 15 minutes. On a 401 OkHttp calls this: get a new pair, then the same request again
class TokenRefresher(private val tokens: TokenStore, private val api: ForzaApi) : Authenticator {
    // Synchronized: with two requests failing together, only the first asks for new tokens
    @Synchronized
    override fun authenticate(route: Route?, response: Response): Request? {
        // refused with a new token as well: stop here, or it never ends
        if (response.priorResponse != null) return null
        val session = tokens.session.value ?: return null
        val request = response.request
        // someone else has already renewed them while we were waiting
        if (request.header(HEADER) != "Bearer ${session.accessToken}") return request.withToken(session)
        val new = renew(session) ?: return null
        return request.withToken(new)
    }

    private fun renew(old: Session): Session? {
        val response = try {
            api.refresh(RefreshRequest(old.refreshToken)).execute()
        } catch (_: IOException) {
            return null // no network
        } catch (_: SerializationException) {
            return null
        }
        // signed out while the answer was coming: saving the tokens would open the session again
        if (tokens.session.value != old) return null
        val new = response.body()?.toSession()
        if (new != null) tokens.save(new)
        else if (response.code() == 401) tokens.clear() // expired or closed by the server: you have to sign in again
        return new
    }
}