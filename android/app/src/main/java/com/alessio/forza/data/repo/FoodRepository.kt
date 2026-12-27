package com.alessio.forza.data.repo

import com.alessio.forza.data.db.FavoriteFood
import com.alessio.forza.data.db.FoodCustom
import com.alessio.forza.data.db.FoodLog
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Per100g
import com.alessio.forza.data.db.WaterLog
import com.alessio.forza.data.net.FoodOut
import com.alessio.forza.data.net.ForzaApi
import com.alessio.forza.domain.Formulas
import com.alessio.forza.domain.Ids
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import okio.IOException
import retrofit2.HttpException
import java.time.LocalDate

// A food you can pick: from OFF (ref = EAN) or your own (ref = UUID)
data class FoodItem(
    val fonte: String,
    val ref: String,
    val nome: String,
    val marca: String?,
    val per100g: Per100g,
    val porzioneG: Double?,
    val ean: String? = null,
    val immagine: String? = null,
)

sealed interface LookupResult {
    data class Found(val food: FoodItem) : LookupResult
    data object NotFound : LookupResult
    // No network or OFF down (502): the app still offers to create your own food
    data object Unavailable : LookupResult
}


// remoteFailed: the server didn't answer, the list has only your foods
data class SearchResult(val items: List<FoodItem>, val remoteFailed: Boolean)

data class Totals(
    val kcal: Double = 0.0, val proteine: Double = 0.0, val carbo: Double = 0.0, val grassi: Double = 0.0,
    val zuccheri: Double = 0.0, val saturi: Double = 0.0, val fibre: Double = 0.0, val sale: Double = 0.0
) {
    operator fun plus(o: Totals) = Totals(kcal + o.kcal, proteine + o.proteine, carbo + o.carbo, grassi + o.grassi, zuccheri + o.zuccheri,
        saturi + o.saturi, fibre + o.fibre, sale + o.sale)

    companion object {
        fun of(p: Per100g, grams: Double) = Totals(
            Formulas.forQuantity(p.kcal, grams), Formulas.forQuantity(p.proteine, grams),
            Formulas.forQuantity(p.carbo, grams), Formulas.forQuantity(p.grassi, grams),
            Formulas.forQuantity(p.zuccheri, grams), Formulas.forQuantity(p.saturi, grams),
            Formulas.forQuantity(p.fibre, grams), Formulas.forQuantity(p.sale, grams),
        )
    }
}

fun List<FoodLog>.totals(): Totals = fold(Totals()) { acc, l -> acc + Totals.of(l.per100g, l.quantitaG) }

val EAN_RE = Regex("^\\d{8,14}$")

class FoodRepository(
    private val db: ForzaDatabase,
    private val api: ForzaApi,
    private val onChange: () -> Unit,
) {
    private val logs = db.foodLog()
    private val customs = db.foodCustom()
    private val water = db.waterLog()

    fun observeDay(date: String): Flow<List<FoodLog>> = logs.observeDay(date)
    // Calories for each of the x days ending on [end], oldest first. Days with nothing logged count 0
    fun kcalPerDay(end: LocalDate, days: Int): Flow<List<Pair<LocalDate, Double>>> {
        val start = end.minusDays(days - 1L)
        return logs.observeRange(start.toString(), end.toString()).map { all ->
            val byDay = all.groupBy { it.data }
            (0 until days).map { i ->
                val d = start.plusDays(i.toLong())
                d to (byDay[d.toString()]?.totals()?.kcal ?: 0.0)
            }
        }
    }
    fun observeWater(date: String): Flow<List<WaterLog>> = water.observeDay(date)
    val customFoods: Flow<List<FoodItem>> = customs.observeAll().map { l -> l.map { it.toItem() } }
    val recent: Flow<List<FoodItem>> = logs.observeRecent().map { l ->
        l.map { FoodItem(it.fonte, it.foodRef, it.nome, it.marca, it.per100g, null, it.foodRef.takeIf { _ -> it.fonte == "off" }) }
    }

    val favorites: Flow<List<FoodItem>> = db.favorites().observeAll().map { l ->
        l.map { FoodItem(it.fonte, it.ref, it.nome, it.marca, it.per100g, it.porzioneG, it.ref.takeIf { _ -> it.fonte == "off" }) }
    }

    fun isFavorite(ref: String): Flow<Boolean> = db.favorites().observeIsFavorite(ref)

    // Your own foods win: a product you created after a failed scan is found also without network
    suspend fun lookupBarcode(ean: String): LookupResult {
        require(EAN_RE.matches(ean))
        customs.byEan(ean)?.let { return LookupResult.Found(it.toItem()) }
        return try {
            LookupResult.Found(api.barcode(ean).toItem())
        } catch (e: HttpException) {
            if (e.code() == 404) LookupResult.NotFound else LookupResult.Unavailable
        } catch (e: IOException) {
            LookupResult.Unavailable
        } catch (e: SerializationException) {
            LookupResult.Unavailable
        }
    }

    // Your foods first, the OFF. Without network the local ones are still there
    suspend fun search(query: String): SearchResult {
        val q = query.trim()
        val local = if (q.isEmpty()) emptyList() else customs.search(q).map { it.toItem() }
        // the server refuses less than 2 letters: no point in calling it
        if (q.length < 2) return SearchResult(local, false)
        return try {
            SearchResult(local + api.searchFoods(q).risultati.map { it.toItem() }, false)
        } catch (e: HttpException) {
            SearchResult(local, true)
        } catch (e: IOException) {
            SearchResult(local, true)
        } catch (e: SerializationException) {
            SearchResult(local, true)
        }
    }

    suspend fun addLog(date: String, pasto: String, food: FoodItem, grams: Double): String {
        val id = Ids.random()
        logs.upsert(listOf(FoodLog(
            id = id, updatedAt = now(), data = date, pasto = pasto, fonte = food.fonte, foodRef = food.ref, nome = food.nome.take(120),
            marca = food.marca?.take(120)?.takeIf { it.isNotBlank() }, per100g = food.per100g.sanitized(), quantitaG = grams.coerceIn(0.1, 5000.0),
            dirty = true
        )))
        onChange()
        return id
    }

    // quick entry, only kcal, no food.
    suspend fun addQuick(date: String, pasto: String, nome: String, kcal: Double, proteine: Double?, carbo: Double?,
                         grassi: Double?): String {
        val id = Ids.random()
        logs.upsert(listOf(quickLog(id, date, pasto, nome, kcal, proteine, carbo, grassi)))
        onChange()
        return id
    }

    suspend fun updateQuick(id: String, pasto: String, nome: String, kcal: Double, proteine: Double?, carbo: Double?,
                            grassi: Double?) {
        val old = logs.get(id) ?: return
        logs.upsert(listOf(quickLog(id, old.data, pasto, nome, kcal, proteine, carbo, grassi)))
        onChange()
    }

    // per100g has upper limits, so big entries are split into k fake portions of 100g
    private fun quickLog(id: String, date: String, pasto: String, nome: String, kcal: Double, proteine: Double?, carbo: Double?, grassi: Double?): FoodLog {
        val k = quickFactor(kcal, proteine, carbo, grassi)
        return FoodLog(id = id, updatedAt = now(), data = date, pasto = pasto, fonte = FONTE_QUICK, foodRef = id, nome = nome.trim().take(120).ifEmpty { QUICK_DEFAULT_NAME },
            per100g = Per100g(kcal = kcal / k, proteine = proteine?.div(k), carbo = carbo?.div(k), grassi = grassi?.div(k)),
            quantitaG = 100.0 * k, dirty = true)
    }

    suspend fun updateLog(id: String, grams: Double, pasto: String) {
        val l = logs.get(id) ?: return
        logs.upsert(listOf(l.copy(quantitaG = grams.coerceIn(0.1, 5000.0), pasto = pasto, updatedAt = now(), dirty = true)))
        onChange()
    }

    suspend fun deleteLog(id: String) {
        val l = logs.get(id) ?: return
        val t = now()
        logs.upsert(listOf(l.copy(deletedAt = t, updatedAt = t, dirty = true)))
        onChange()
    }

    suspend fun getLog(id: String): FoodLog? = logs.get(id)

    // Copies one meal of [from] to [to] (same meal). New ids, so the copies can be edited on their own. Returns how many
    suspend fun copyMeal(from: String, to: String, pasto: String): Int {
        val src = logs.observeDay(from).first().filter { it.pasto == pasto }
        if (src.isEmpty()) return 0
        val t = now()
        logs.upsert(src.map { it.copy(id = Ids.random(), data = to, updatedAt = t, deletedAt = null, dirty = true) })
        onChange()
        return src.size
    }

    suspend fun createCustomFood(nome: String, marca: String?, ean: String?, per100g: Per100g, porzioneG: Double?): FoodItem {
        val f = FoodCustom(
            id = Ids.random(), updatedAt = now(), nome = nome.trim().take(120), marca = marca?.trim()?.take(120)?.takeIf { it.isNotEmpty() },
            ean = ean?.trim()?.takeIf { EAN_RE.matches(it) }, per100g = per100g.sanitized(), porzioneG = porzioneG?.takeIf { it > 0 && it <= 5000 }, dirty = true,
        )
        customs.upsert(listOf(f))
        onChange()
        return f.toItem()
    }

    suspend fun deleteCustomFood(id: String) {
        val f = customs.get(id) ?: return
        val t = now()
        customs.upsert(listOf(f.copy(deletedAt = t, updatedAt = t, dirty = true)))
        db.favorites().delete(id)
        onChange()
    }

    suspend fun setFavorite(food: FoodItem, favorite: Boolean) {
        if (favorite) {
            db.favorites().insert(FavoriteFood(food.ref, food.fonte, food.nome, food.marca, food.per100g, food.porzioneG, now()))
        } else {
            db.favorites().delete(food.ref)
        }
    }

    suspend fun addWater(date: String, ml: Int) {
        water.upsert(listOf(WaterLog(Ids.random(), now(), data = date, ml = ml.coerceIn(1, 10_000), dirty = true)))
        onChange()
    }

    suspend fun deleteWater(id: String) {
        val w = water.get(id) ?: return
        val t = now()
        water.upsert(listOf(w.copy(deletedAt = t, updatedAt = t, dirty = true)))
        onChange()
    }

    companion object {
        const val FONTE_OFF = "off"
        const val FONTE_QUICK = "veloce"
        const val FONTE_RECIPE = "ricetta"
        // Name saved when the user writes none (the UI shows the translated label anyway)
        const val QUICK_DEFAULT_NAME = "Veloce"
        const val QUICK_MAX_KCAL = 10_000.0

        // The smallest k >= 1 for which kcal/k <= 1000 and every macro/k <= 100
        fun quickFactor(kcal: Double, vararg macros: Double?): Int {
            val need = maxOf(kcal / 1000.0, macros.maxOfOrNull { (it ?: 0.0) / 100.0 } ?: 0.0)
            return kotlin.math.ceil(need).toInt().coerceAtLeast(1)
        }
    }

    private fun FoodCustom.toItem() = FoodItem("custom", id, nome, marca, per100g, porzioneG, ean)
    private fun FoodOut.toItem() = FoodItem(FONTE_OFF, ean, nome.ifBlank { ean }, marca, per100g, porzioneG, ean, immagine)
}

// Backend limits: kcal 0..1000, grams 0..100 per 100g
fun Per100g.sanitized() = Per100g(
    kcal?.takeIf { it.isFinite() }?.coerceIn(0.0, 1000.0), proteine?.g(), carbo?.g(), zuccheri?.g(), grassi?.g(),
    saturi?.g(), fibre?.g(), sale?.g()
)

private fun Double.g() = takeIf { it.isFinite() }?.coerceIn(0.0, 100.0)