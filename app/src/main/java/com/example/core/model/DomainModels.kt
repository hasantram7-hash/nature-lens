package com.example.core.model

enum class ThemeMode(val storageKey: String, val label: String) {
    SYSTEM("system", "System"),
    LIGHT("light", "Light"),
    DARK("dark", "Dark");

    companion object {
        fun fromKey(key: String?): ThemeMode =
            entries.firstOrNull { it.storageKey == key } ?: SYSTEM
    }
}

enum class Kingdom(val label: String) {
    PLANT("Plant"),
    INSECT("Insect");

    companion object {
        fun fromKey(key: String?): Kingdom =
            entries.firstOrNull { it.name.equals(key, ignoreCase = true) } ?: PLANT
    }
}

enum class SpeciesCategory(val label: String, val kingdom: Kingdom) {
    FLOWERS("Flowers", Kingdom.PLANT),
    TREES("Trees", Kingdom.PLANT),
    INDOOR_PLANTS("Indoor Plants", Kingdom.PLANT),
    OUTDOOR_PLANTS("Outdoor Plants", Kingdom.PLANT),
    HERBS("Herbs", Kingdom.PLANT),
    FRUITS("Fruits", Kingdom.PLANT),
    BUTTERFLIES("Butterflies", Kingdom.INSECT),
    BEETLES("Beetles", Kingdom.INSECT),
    COMMON_INSECTS("Common Insects", Kingdom.INSECT),
    POLLINATORS("Pollinators", Kingdom.INSECT);
}

enum class ConfidenceTier(val label: String) {
    HIGH("Likely match"),
    MEDIUM("Possible match"),
    LOW("Uncertain");

    companion object {
        fun fromScore(topScore: Float, runnerUpScore: Float, backgroundScore: Float): ConfidenceTier {
            if (backgroundScore > 0.45f || topScore < 0.25f) return LOW
            val margin = topScore - runnerUpScore
            return when {
                topScore >= 0.55f && margin >= 0.12f -> HIGH
                topScore >= 0.25f -> MEDIUM
                else -> LOW
            }
        }
    }
}

enum class SafetyLevel {
    NONE,
    CAUTION,
    WARNING,
    UNKNOWN
}

data class ImageQualityReport(
    val widthPx: Int,
    val heightPx: Int,
    val averageLuminance: Float, // 0..255
    val blurVariance: Double,    // Laplacian variance proxy
    val warnings: List<String>,
    val isAcceptable: Boolean
)

data class IdentificationCandidate(
    val scientificName: String,
    val commonName: String?,
    val score: Float, // 0f..1f dequantized probability from LiteRT
    val modelIndex: Int
)

data class IdentificationOutcome(
    val kingdom: Kingdom,
    val modelName: String,
    val modelVersion: String,
    val inferenceTimeMs: Long,
    val confidenceTier: ConfidenceTier,
    val backgroundProbability: Float,
    val candidates: List<IdentificationCandidate>,
    val qualityReport: ImageQualityReport
)

data class SpeciesInfo(
    val scientificName: String,
    val commonName: String,
    val otherNames: List<String> = emptyList(),
    val kingdom: Kingdom,
    val family: String? = null,
    val category: SpeciesCategory,
    val summary: String? = null,
    val nativeRegion: String? = null,
    val habitat: String? = null,
    // Plant-specific verified guidance
    val plantType: String? = null,
    val sunlight: String? = null,
    val watering: String? = null,
    val soil: String? = null,
    val growthInfo: String? = null,
    val seasonality: String? = null,
    val toxicityNote: String? = null,
    val safetyLevel: SafetyLevel = SafetyLevel.UNKNOWN,
    // Insect-specific verified guidance
    val classification: String? = null,
    val diet: String? = null,
    val ecologicalRole: String? = null,
    val lifeCycle: String? = null,
    val plantImpact: String? = null,
    val safetyGuidance: String? = null,
    // Media & attribution
    val drawableKey: String? = null,
    val imageUrl: String? = null,
    val imageAttribution: String? = null,
    val imageLicense: String? = null,
    val sourceLabel: String = "Bundled reference",
    val isBundledVerified: Boolean = false
)

data class IdentificationRecord(
    val id: String,
    val localPhotoPath: String?,
    val kingdom: Kingdom,
    val scientificName: String,
    val commonName: String,
    val confidenceScore: Float,
    val confidenceTier: ConfidenceTier,
    val modelName: String,
    val alternatives: List<IdentificationCandidate>,
    val isSavedToCollection: Boolean,
    val isFavorite: Boolean,
    val userNote: String,
    val createdAtEpochMs: Long,
    val qualityWarnings: List<String> = emptyList()
)

data class UserCollection(
    val id: String,
    val name: String,
    val description: String,
    val itemCount: Int,
    val createdAtEpochMs: Long
)

data class CareReminder(
    val id: String,
    val speciesName: String,
    val identificationId: String?,
    val taskLabel: String,
    val intervalDays: Int,
    val nextDueEpochMs: Long,
    val notes: String,
    val isCompleted: Boolean
)

enum class CollectionSort(val label: String) {
    DATE_NEWEST("Newest"),
    NAME_ASC("Name A–Z")
}

enum class HistorySort(val label: String) {
    NEWEST("Newest"),
    OLDEST("Oldest")
}

data class PublicSpeciesLookupResult(
    val scientificName: String,
    val commonName: String?,
    val family: String?,
    val order: String?,
    val kingdom: String?,
    val summary: String?,
    val imageUrl: String?,
    val imageAttribution: String?,
    val imageLicense: String?,
    val sourceName: String
)
