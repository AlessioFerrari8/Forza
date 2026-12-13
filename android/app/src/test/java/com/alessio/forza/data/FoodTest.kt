package com.alessio.forza.data

import android.app.Application
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Per100g
import com.alessio.forza.data.repo.FoodRepository
import com.alessio.forza.data.repo.totals
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.annotation.Config
import org.robolectric.RobolectricTestRunner
import org.junit.Assert.assertEquals

// Food diary: custom foods, day totals, favorites
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class FoodTest {
    private lateinit var db: ForzaDatabase
    private lateinit var foods: FoodRepository

    @Before
    fun setUp() {
        db = memoryDb()
        foods = FoodRepository(db) {}
    }

    @After
    fun tearDown() {
        db.close()
    }

    @Test
    fun customFoodsGiveDayTotalsAndAreSearchable() = runBlocking {
        val avena = foods.createCustomFood("Avena", null, null, Per100g(kcal = 380.0, proteine = 13.0, carbo = 60.0, grassi = 7.0), 40.0)
        val latte = foods.createCustomFood("Latte", "Alpe", null, Per100g(kcal = 64.0, proteine = 3.3, carbo = 4.9, grassi = 3.6), null)
        foods.addLog("2026-12-01", "colazione", avena, 50.0)
        foods.addLog("2026-12-01", "colazione", latte, 50.0)
        val t = db.foodLog().observeDay("2026-12-01").first().totals()
        assertEquals(380 * 0.5 + 64 * 0.5, t.kcal, 1e-9)
        assertEquals(13 * 0.5 + 3.3 * 0.5, t.proteine, 1e-9)
        assertEquals(listOf("Latte"), foods.search("alp").map { it.nome }) // also searches the brand
        assertEquals(2, foods.recent.first().size)
    }

    @Test
    fun valuesOutOfRangeAreClamped() = runBlocking {
        val f = foods.createCustomFood("Strano", null, null, Per100g(kcal = 5000.0, proteine = 150.0), null)
        assertEquals(1000.0, f.per100g.kcal!!, 0.0)
        assertEquals(100.0, f.per100g.proteine!!, 0.0)
    }

    @Test
    fun favoritesToggle() = runBlocking {
        val f = foods.createCustomFood("Riso", null, null, Per100g(kcal = 350.0), 80.0)
        foods.setFavorite(f, true)
        Assert.assertTrue(foods.isFavorite(f.ref).first())
        foods.setFavorite(f, false)
        Assert.assertTrue(foods.favorites.first().isEmpty())
    }




}
