package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.core.data.SeedCatalog
import com.example.core.identification.LiteRtClassifier
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ModelAssetsRobolectricTest {

    @Test
    fun bundledModelsAndLabelsExistAndAlignWithSeedCatalog() {
        val context = ApplicationProvider.getApplicationContext<Context>()

        val plantLabels = context.assets.open(LiteRtClassifier.PLANT_LABELS_PATH)
            .bufferedReader().useLines { it.map(String::trim).filter(String::isNotEmpty).toList() }
        val insectLabels = context.assets.open(LiteRtClassifier.INSECT_LABELS_PATH)
            .bufferedReader().useLines { it.map(String::trim).filter(String::isNotEmpty).toList() }

        assertTrue("Expected 2102 plant labels, got ${plantLabels.size}", plantLabels.size == 2102)
        assertTrue("Expected 1022 insect labels, got ${insectLabels.size}", insectLabels.size == 1022)

        val plantSet = plantLabels.map { it.lowercase() }.toSet()
        val insectSet = insectLabels.map { it.lowercase() }.toSet()

        // Verify EVERY single curated SeedCatalog species is actually present in the trained LiteRT models
        for (species in SeedCatalog.allSpecies) {
            val key = species.scientificName.lowercase()
            if (species.kingdom == com.example.core.model.Kingdom.PLANT) {
                assertTrue("Missing plant in model labels: ${species.scientificName}", key in plantSet)
            } else {
                assertTrue("Missing insect in model labels: ${species.scientificName}", key in insectSet)
            }
        }
    }
}
