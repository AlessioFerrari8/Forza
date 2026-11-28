package com.alessio.forza.data

import android.content.Context
import androidx.room.Room
import androidx.test.core.app.ApplicationProvider
import com.alessio.forza.data.db.ForzaDatabase

fun memoryDb(): ForzaDatabase = Room.inMemoryDatabaseBuilder(
    ApplicationProvider.getApplicationContext<Context>(), ForzaDatabase::class.java,
).allowMainThreadQueries().build()