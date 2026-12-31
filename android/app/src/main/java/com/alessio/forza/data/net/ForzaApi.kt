package com.alessio.forza.data.net

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Call
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.Body
import retrofit2.http.GET
import retrofit2.http.HTTP
import retrofit2.http.POST
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit


// The backend routes. The base URL already ends with /v1/
interface ForzaApi {
    @POST("auth/register")
    suspend fun register(@Body body: Credentials): TokenPair

    @POST("auth/login")
    suspend fun login(@Body body: Credentials): TokenPair

    // Not suspend: OkHttp asks for the new token from its own thread
    @POST("auth/refresh")
    fun refresh(@Body body: RefreshRequest): Call<TokenPair>

    @POST("auth/logout")
    suspend fun logout(@Body body: RefreshRequest)

    @GET("account")
    suspend fun account(): UserOut

    @POST("account/password")
    suspend fun changePassword(@Body body: PasswordChange): TokenPair

    @HTTP(method = "DELETE", path = "account", hasBody = true)
    suspend fun deleteAccount(@Body body: PasswordConfirm)

    @POST("sync")
    suspend fun sync(@Body body: SyncRequest): SyncResponse

    @GET("foods/barcode/{ean}")
    suspend fun barcode(@Path("ean") ean: String): FoodOut

    @GET("foods/search")
    suspend fun searchFoods(@Query("q") q: String, @Query("page") page: Int = 1): FoodSearchOut
}

object Network {
    fun create(baseUrl: String, tokens: TokenStore): ForzaApi {
        // Short timeouts: in a supermarket with bad signal is better to say "not available" than to wait
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()

        // The refresh goes through the client without tokens: with the other one a refused refresh would ask for a refresh
        val plain = api(baseUrl, client)
        return api(baseUrl, client.newBuilder()
            .addInterceptor(AuthInterceptor(tokens))
            .authenticator(TokenRefresher(tokens, plain))
            .build())
    }

    private fun api(baseUrl: String, client: OkHttpClient): ForzaApi = Retrofit.Builder()
        .baseUrl(baseUrl)
        .client(client)
        .addConverterFactory(ForzaJson.asConverterFactory("application/json".toMediaType()))
        .build()
        .create(ForzaApi::class.java)
}