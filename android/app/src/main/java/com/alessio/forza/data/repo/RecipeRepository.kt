package com.alessio.forza.data.repo

import androidx.room.withTransaction
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.data.db.Per100g
import com.alessio.forza.data.db.Recipe
import com.alessio.forza.data.db.RecipeIngredient
import com.alessio.forza.domain.Ids
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map

// A recipe with its ingredients and the values computed from them
data class RecipeSummary(val recipe: Recipe, val ingredients: List<RecipeIngredient>) {
    val rawWeightG: Double = ingredients.sumOf { it.quantitaG }

    // Pasta gains water, meats loses it: the cooked weight changes the values per100g, not the total
    val weightG: Double = recipe.pesoCottoG ?: rawWeightG
    val totals: Totals = ingredients.fold(Totals()) { acc, i -> acc + Totals.of(i.per100g, i.quantitaG) }
    val portionG: Double = weightG / recipe.porzioni.coerceAtLeast(1)
    val perPortion: Totals = totals.scaled(1.0 / recipe.porzioni.coerceAtLeast(1))

    // The diary always works in grams x 100g, so a recipe becomes a food like the others
    val per100g: Per100g = if (weightG > 0) totals.scaled(100.0 / weightG).toPer100g() else Per100g()

    fun toItem() = FoodItem(FoodRepository.FONTE_RECIPE, recipe.id, recipe.nome, null, per100g.sanitized(), portionG.takeIf { it > 0 })

    fun Totals.scaled(f: Double) = Totals(kcal * f, proteine * f, carbo * f, grassi * f, zuccheri * f, saturi * f, fibre * f, sale * f)

    fun Totals.toPer100g() = Per100g(kcal = kcal, proteine = proteine, carbo = carbo, grassi = grassi, zuccheri = zuccheri, saturi = saturi,
        fibre = fibre, sale = sale)

    class RecipeRepository(
        private val db: ForzaDatabase,
        private val onChange: () -> Unit,
    ) {
        private val recipes = db.recipes()
        private val ingredients = db.recipeIngredients()

        val all: Flow<List<RecipeSummary>> = combine(recipes.observeAll(), ingredients.observeAll()) { rs, items ->
            val byRecipe = items.groupBy { it.recipeId }
            rs.map { RecipeSummary(it, byRecipe[it.id].orEmpty()) }
        }

        fun observe(id: String): Flow<RecipeSummary?> = all.map { list -> list.firstOrNull { it.recipe.id == id } }

        suspend fun create(nome: String): String {
            val id = Ids.random()
            recipes.upsert(listOf(Recipe(id, now(), nome = nome.trim().take(120), dirty = true)))
            onChange()
            return id
        }

        suspend fun update(id: String, nome: String, porzioni: Int, pesoCottoG: Double?, note: String?) {
            val old = recipes.get(id) ?: return
            val new = old.copy(
                nome = nome.trim().take(120).ifEmpty { old.nome },
                porzioni = porzioni.coerceIn(1, MAX_PORTIONS),
                pesoCottoG = pesoCottoG?.takeIf { it > 0 && it <= MAX_WEIGHT_G },
                note = note?.trim()?.take(2000)?.takeIf { it.isNotEmpty() },
            )
            // the editor saves on every way out: nothing changed, nothing to write
            if (new == old) return
            recipes.upsert(listOf(new.copy(updatedAt = now(), dirty = true)))
            onChange()
        }

        // The meals already in the diary stay: they have their own copy of the values
        suspend fun delete(id: String) {
            val r = recipes.get(id) ?: return
            val t = now()
            db.withTransaction {
                recipes.upsert(listOf(r.copy(deletedAt = t, updatedAt = t, dirty = true)))
                ingredients.upsert(ingredients.listForRecipe(id).map { it.copy(deletedAt = t, updatedAt = t, dirty = true) })
                db.favorites().delete(id)
            }
            onChange()
        }

        suspend fun addIngredient(recipeId: String, food: FoodItem, grams: Double) {
            val pos = (ingredients.listForRecipe(recipeId).maxOfOrNull { it.posizione } ?: -1) + 1
            ingredients.upsert(listOf(RecipeIngredient(
                id = Ids.random(), updatedAt = now(), recipeId = recipeId, posizione = pos, fonte = food.fonte, foodRef = food.ref,
                nome = food.nome.take(120), marca = food.marca?.take(120)?.takeIf { it.isNotBlank() }, per100g = food.per100g.sanitized(),
                quantitaG = grams.coerceIn(0.1, MAX_WEIGHT_G), dirty = true
            )))
            onChange()
        }

        suspend fun updateIngredient(id: String, grams: Double) {
            val i = ingredients.get(id) ?: return
            ingredients.upsert(listOf(i.copy(quantitaG = grams.coerceIn(0.1, MAX_WEIGHT_G), updatedAt = now(), dirty = true)))
            onChange()
        }

        suspend fun removeIngredient(id: String) {
            val i = ingredients.get(id) ?: return
            val t = now()
            ingredients.upsert(listOf(i.copy(deletedAt = t, updatedAt = t, dirty = true)))
            onChange()
        }

        companion object {
            const val MAX_PORTIONS = 100
            const val MAX_WEIGHT_G = 5000.0
        }
    }
}