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
import org.junit.Assert.assertTrue

// Food diary: custom foods, day totals, favorites
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class FoodTest {
    private lateinit var db: ForzaDatabase
    private lateinit var foods: FoodRepository

    @Before
    fun setUp() {
        db = memoryDb()
        foods = FoodRepository(db, offlineApi()) {}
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
        assertEquals(listOf("Latte"), foods.search("alp").items.map { it.nome }) // also searches the brand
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

    @Test
    fun copyMealBringsOnlyThatMealToTheOtherDay() = runBlocking {
        val avena = foods.createCustomFood("Avena", null, null, Per100g(kcal = 380.0, proteine = 13.0, carbo = 60.0, grassi = 7.0), null)
        foods.addLog("2026-12-01", "colazione", avena, 50.0)
        foods.addLog("2026-12-01", "pranzo", avena, 80.0)
        assertEquals(1, foods.copyMeal("2026-12-01", "2026-12-02", "colazione"))
        val copied = foods.observeDay("2026-12-02").first()
        assertEquals(listOf("colazione"), copied.map { it.pasto })
        assertEquals(50.0, copied.single().quantitaG, 1e-9)
        // the original stays, and the copy has its own id
        assertEquals(2, foods.observeDay("2026-12-01").first().size)
        assertEquals(0, foods.copyMeal("2026-12-01", "2026-12-02", "cena"))
    }

    @Test
    fun deletingACustomFoodKeepsWhatWasAlreadyLogged() = runBlocking {
        val avena = foods.createCustomFood("Avena", null, null, Per100g(kcal = 380.0, proteine = 13.0, carbo = 60.0, grassi = 7.0), null)
        foods.addLog("2026-12-01", "colazione", avena, 50.0)
        foods.deleteCustomFood(avena.ref)
        assertTrue(foods.customFoods.first().isEmpty())
        assertTrue(foods.search("avena").items.isEmpty())
        // the log holds its own copy of the nutrition values
        assertEquals(190.0, foods.observeDay("2026-12-01").first().totals().kcal, 1e-9)
    }

    @Test
    fun kcalPerDayFillsTheEmptyDaysWithZero() = runBlocking {
        val avena = foods.createCustomFood(
            "Avena",
            null,
            null,
            Per100g(kcal = 380.0, proteine = 13.0, carbo = 60.0, grassi = 7.0),
            null
        )
        foods.addLog("2026-12-07", "colazione", avena, 50.0)
        foods.addLog("2026-12-07", "pranzo", avena, 100.0)
        foods.addLog("2026-12-09", "cena", avena, 25.0)
        foods.addLog("2026-11-30", "cena", avena, 100.0) // outside the window
        val week = foods.kcalPerDay(java.time.LocalDate.of(2026, 12, 9), 7).first()
        assertEquals(7, week.size)
        val byDay = week.associate { it.first.toString() to it.second }
        assertEquals(570.0, byDay.getValue("2026-12-07"), 1e-9)
        assertEquals(0.0, byDay.getValue("2026-12-08"), 1e-9)
        assertEquals(95.0, byDay.getValue("2026-12-09"), 1e-9)
    }
}
