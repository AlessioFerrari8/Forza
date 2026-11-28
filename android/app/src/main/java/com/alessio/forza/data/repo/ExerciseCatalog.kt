package com.alessio.forza.data.repo

import com.alessio.forza.data.db.ExerciseCustom
import com.alessio.forza.data.db.ForzaDatabase
import com.alessio.forza.domain.Ids
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class SeedName(val it: String, val en: String)

@Serializable
data class SeedExercise(
    val id: String,
    val nome: SeedName,
    @SerialName("gruppo_primario") val gruppoPrimario: String,
    @SerialName("gruppi_secondari") val gruppiSecondari: List<String> = emptyList(),
    val attrezzo: String,
    val tipo: String,
)

@Serializable
data class SeedFile(val version: Int, val exercises: List<SeedExercise>)

// Unified exercise (seed or custom) for the UI
data class Exercise(
    val id: String,
    val nomeIt: String,
    val nomeEn: String,
    val gruppoPrimario: String,
    val gruppiSecondari: List<String>,
    val attrezzo: String,
    val tipo: String,
    val custom: Boolean,
) {
    fun name(lang: String) = if (lang == "en") nomeEn else nomeIt
}

object Seed {
    private val json = Json { ignoreUnknownKeys = true }
    fun parse(text: String): List<Exercise> = json.decodeFromString(SeedFile.serializer(), text).exercises.map {
        Exercise(it.id, it.nome.it, it.nome.en, it.gruppoPrimario, it.gruppiSecondari, it.attrezzo, it.tipo, false)
    }
}

class ExerciseRepository(
    private val db: ForzaDatabase,
    seedText: () -> String,
    private val onChange: () -> Unit,
) {
    val seed: List<Exercise> by lazy { Seed.parse(seedText()) }
    private val seedById by lazy { seed.associateBy { it.id } }

    val all: Flow<List<Exercise>> = db.exerciseCustom().observeAll().map { customs ->
        seed + customs.map { it.toExercise() }
    }

    fun seedById(id: String): Exercise? = seedById[id]

    suspend fun byId(id: String): Exercise? = seedById[id] ?: db.exerciseCustom().get(id)?.takeIf { it.deletedAt == null }?.toExercise()

    suspend fun createCustom(
        nome: String, gruppo: String, secondari: List<String>, attrezzo: String, tipo: String,
    ): String {
        val id = Ids.random()
        val clean = nome.trim().take(120)
        db.exerciseCustom().upsert(listOf(ExerciseCustom(
            id = id, updatedAt = now(), nome = clean, nomeEn = clean, gruppoPrimario = gruppo, gruppiSecondari = secondari.filter { it != gruppo }.distinct().take(10),
            attrezzo = attrezzo, tipo = tipo, dirty = true
        )))
        onChange()
        return id
    }

    suspend fun deleteCustom(id: String) {
        val e = db.exerciseCustom().get(id) ?: return
        val t = now()
        db.exerciseCustom().upsert(listOf(e.copy(deletedAt = t, updatedAt = t, dirty = true)))
        onChange()
    }

    private fun ExerciseCustom.toExercise() = Exercise(
        id, nome, nomeEn ?: nome, gruppoPrimario, gruppiSecondari, attrezzo, tipo, true,
    )
 }

internal fun now() = System.currentTimeMillis()