package com.alessio.forza.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.net.FoodOut
import com.alessio.forza.data.net.FoodSearchOut
import com.alessio.forza.data.net.ForzaApi
import java.io.IOException

fun memoryDb(): ForzaDatabase = Room.inMemoryDatabaseBuilder(
    ApplicationProvider.getApplicationContext<Context>(), ForzaDatabase::class.java,
).allowMainThreadQueries().build()

fun offlineApi(): ForzaApi = object : ForzaApi {
    override suspend fun barcode(ean: String): FoodOut = throw IOException("offline")
    override suspend fun searchFoods(q: String, page: Int): FoodSearchOut = throw IOException("offline")
}