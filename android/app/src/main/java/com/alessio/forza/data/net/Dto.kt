package com.alessio.forza.data.net

import com.alessio.forza.data.db.Per100g
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject

// 1 JSON setup for the whole network: unknown keys are ignored, so a newer server doesn't break an old app
val ForzaJson = Json {
    ignoreUnknownKeys = true
    explicitNulls = false
    // The server must receive the default values too ("normale", "kg"): they are part of the record
    encodeDefaults = true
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

// Same names as backend/app/schemas/auth.py
@Serializable
data class Credentials(val email: String, val password: String)

@Serializable
data class RefreshRequest(@SerialName("refresh_token") val refreshToken: String)

@Serializable
data class PasswordConfirm(val password: String)

@Serializable
data class PasswordChange(
    @SerialName("current_password") val currentPassword: String,
    @SerialName("new_password") val newPassword: String,
)

@Serializable
data class UserOut(val id: String, val email: String)

@Serializable
data class TokenPair(
    @SerialName("access_token") val accessToken: String,
    @SerialName("refresh_token") val refreshToken: String,
    val user: UserOut,
) {
    fun toSession() = Session(accessToken, refreshToken, user.id, user.email)
}

// Same names as backend/app/schemas/sync.py
@Serializable
data class SyncRequest(val cursor: Long, val changes: Map<String, JsonArray>)

@Serializable
data class SyncConflict(
    val table: String,
    val id: String,
    val reason: String,
    @SerialName("server_record") val serverRecord: JsonObject? = null,
)

@Serializable
data class SyncResponse(
    val cursor: Long,
    @SerialName("has_more") val hasMore: Boolean,
    @SerialName("server_time") val serverTime: Long,
    val changes: Map<String, JsonArray> = emptyMap(),
    val conflicts: List<SyncConflict> = emptyList(),
)