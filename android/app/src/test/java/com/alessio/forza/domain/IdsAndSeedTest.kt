package com.alessio.forza.domain

import com.alessio.forza.data.repo.Seed
import com.alessio.forza.ui.Labels
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class IdsAndSeedTest {
    @Test
    fun unitsRoundTrip() {
        assertEquals(100.0, Units.fromDisplay(Units.toDisplay(100.0, true), true), 1e-9)
        assertEquals("220.5", Units.format(Units.toDisplay(100.0, true)))
        assertEquals("100", Units.format(100.0))
        assertEquals("102.5", Units.format(102.5))
    }

    @Test
    fun assetSeedIsIdenticalToDocs() {
        val docs = File(System.getProperty("forza.docsDir") ?: "../../docs", "exercises-seed.json")
        val asset = File(System.getProperty("forza.assetsDir") ?: "src/main/assets", "exercises-seed.json")
        assertArrayEquals("copia l'asset da docs/exercises-seed.json", docs.readBytes(), asset.readBytes())
    }

    @Test
    fun seedParsesWithValidVocabularies() {
        val text = File(System.getProperty("forza.assetsDir") ?: "src/main/assets", "exercises-seed.json").readText()
        val list = Seed.parse(text)
        assertTrue(list.size >= 150)
        assertEquals(list.size, list.map { it.id }.toSet().size)
        list.forEach { e ->
            assertTrue(e.id, e.gruppoPrimario in Labels.GROUPS)
            assertTrue(e.id, e.gruppiSecondari.all { it in Labels.GROUPS })
            assertTrue(e.id, e.attrezzo in Labels.EQUIPMENT)
            assertTrue(e.id, e.tipo in Labels.EXERCISE_TYPES)
            assertTrue(e.id, Regex("^[a-z0-9][a-z0-9_-]{0,63}$").matches(e.id))
        }
    }

    @Test
    fun stepsDayIdIsStableAndDependsOnTheSource() {
        val u = "6ba7b810-9dad-11d1-80b4-00c04fd430c8"
        assertEquals(Ids.stepsDayId(u, "2026-12-01", "manuale"), Ids.stepsDayId(u, "2026-12-01", "manuale"))
        assertTrue(Ids.stepsDayId(u, "2026-12-01", "manuale") != Ids.stepsDayId(u, "2026-12-02", "manuale"))
        // RFC 4122 test
        assertEquals("886313e1-3b8a-5372-9b90-0c9aee199e5d", Ids.v5(u, "python.org"))
    }

}