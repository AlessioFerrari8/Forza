package com.alessio.forza.data.net

import com.alessio.forza.data.db.Per100g
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

// 1 JSON setup for the whole network: unknown keys are ignored, so a newer server doesn't break an old app
val ForzaJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    coerceInputValues = true
}

// same names as backend/app/schemas/foods.py
@Serializable
data class FoodOut(
    val ean: String,
    val nome: String,
    val marca: String? = null,
    val per100g: Per100g = Per100g(),
    @SerialName("porzione_g") val porzioneG: Double? = null,
    val immagine: String? = null,
)

@Serializable
data class FoodSearchOut(val query: String, val page: Int, val risultati: List<FoodOut> = emptyList())