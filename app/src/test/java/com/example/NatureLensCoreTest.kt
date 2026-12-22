package com.example

import com.example.core.data.SeedCatalog
import com.example.core.identification.ImageProcessor
import com.example.core.model.ConfidenceTier
import com.example.core.model.Kingdom
import com.example.core.model.SafetyLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class NatureLensCoreTest {

    @Test
    fun confidenceTier_suppressesBackgroundDominantOutput() {
        val tier = ConfidenceTier.fromScore(topScore = 0.72f, runnerUpScore = 0.10f, backgroundScore = 0.55f)
        assertEquals(ConfidenceTier.LOW, tier)
    }

    @Test
    fun confidenceTier_highWhenClearMarginAndScore() {
        val tier = ConfidenceTier.fromScore(topScore = 0.78f, runnerUpScore = 0.12f, backgroundScore = 0.04f)
        assertEquals(ConfidenceTier.HIGH, tier)
    }

    @Test
    fun confidenceTier_mediumWhenCloseRunnerUp() {
        val tier = ConfidenceTier.fromScore(topScore = 0.58f, runnerUpScore = 0.50f, backgroundScore = 0.05f)
        assertEquals(ConfidenceTier.MEDIUM, tier)
    }

    @Test
    fun confidenceTier_lowWhenBelowThreshold() {
        val tier = ConfidenceTier.fromScore(topScore = 0.19f, runnerUpScore = 0.15f, backgroundScore = 0.10f)
        assertEquals(ConfidenceTier.LOW, tier)
    }

    @Test
    fun seedCatalog_containsBothPlantsAndInsectsWithSafetyMetadata() {
        val plants = SeedCatalog.allSpecies.filter { it.kingdom == Kingdom.PLANT }
        val insects = SeedCatalog.allSpecies.filter { it.kingdom == Kingdom.INSECT }
        assertTrue(plants.size >= 10)
        assertTrue(insects.size >= 8)

        val poisonIvy = SeedCatalog.findByScientificName("Toxicodendron radicans")
        assertNotNull(poisonIvy)
        assertEquals(SafetyLevel.WARNING, poisonIvy?.safetyLevel)

        val wasp = SeedCatalog.findByScientificName("Vespula germanica")
        assertNotNull(wasp)
        assertEquals(SafetyLevel.WARNING, wasp?.safetyLevel)
        assertFalse(wasp?.safetyGuidance.isNullOrBlank())
    }

    @Test
    fun imageProcessor_sampleSizeScalesDownLargeImages() {
        assertEquals(1, ImageProcessor.calculateInSampleSize(1200, 900, 1440))
        assertTrue(ImageProcessor.calculateInSampleSize(6000, 4000, 1440) >= 2)
        assertTrue(ImageProcessor.calculateInSampleSize(12000, 9000, 1440) >= 4)
    }

    @Test
    fun dailyDiscovery_handlesNegativeAndLargeEpochDays() {
        val a = SeedCatalog.dailyDiscovery(0)
        val b = SeedCatalog.dailyDiscovery(20_500)
        val c = SeedCatalog.dailyDiscovery(-5)
        assertNotNull(a)
        assertNotNull(b)
        assertNotNull(c)
    }
}
