package com.alessio.forza.data.net

import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.kotlinx.serialization.asConverterFactory
import retrofit2.http.GET
import retrofit2.http.Path
import retrofit2.http.Query
import java.util.concurrent.TimeUnit

// The backend routes. The base URL already ends with /v1/
interface ForzaApi {
    @GET("foods/barcode/{ean}")
    suspend fun barcode(@Path("ean") ean: String): FoodOut

    @GET("foods/search")
    suspend fun searchFoods(@Query("q") q: String, @Query("page") page: Int = 1): FoodSearchOut
}

object Network {
    fun create(baseUrl: String): ForzaApi {
        // Short timeouts: in a supermarket with bad signal is better to say "not available" than to wait
        val client = OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(20, TimeUnit.SECONDS)
            .callTimeout(30, TimeUnit.SECONDS)
            .build()

        return Retrofit.Builder()
            .baseUrl(baseUrl)
            .client(client)
            .addConverterFactory(ForzaJson.asConverterFactory("application/json".toMediaType()))
            .build()
            .create(ForzaApi::class.java)
    }
}