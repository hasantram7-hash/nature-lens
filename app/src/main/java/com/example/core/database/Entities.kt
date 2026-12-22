package com.example.core.database

import androidx.room.Entity
import androidx.room.ForeignKey
import androidx.room.Index
import androidx.room.PrimaryKey

@Entity(
    tableName = "species_cache",
    indices = [
        Index(value = ["commonName"]),
        Index(value = ["kingdom"]),
        Index(value = ["category"])
    ]
)
data class SpeciesCacheEntity(
    @PrimaryKey val scientificName: String,
    val commonName: String,
    val otherNamesCsv: String,
    val kingdom: String,
    val family: String?,
    val category: String,
    val summary: String?,
    val nativeRegion: String?,
    val habitat: String?,
    val plantType: String?,
    val sunlight: String?,
    val watering: String?,
    val soil: String?,
    val growthInfo: String?,
    val seasonality: String?,
    val toxicityNote: String?,
    val safetyLevel: String,
    val classification: String?,
    val diet: String?,
    val ecologicalRole: String?,
    val lifeCycle: String?,
    val plantImpact: String?,
    val safetyGuidance: String?,
    val drawableKey: String?,
    val imageUrl: String?,
    val imageAttribution: String?,
    val imageLicense: String?,
    val sourceLabel: String,
    val isBundledVerified: Boolean,
    val cachedAtEpochMs: Long
)

@Entity(
    tableName = "identifications",
    indices = [
        Index(value = ["createdAtEpochMs"]),
        Index(value = ["kingdom"]),
        Index(value = ["isSavedToCollection"]),
        Index(value = ["isFavorite"])
    ]
)
data class IdentificationEntity(
    @PrimaryKey val id: String,
    val localPhotoPath: String?,
    val kingdom: String,
    val scientificName: String,
    val commonName: String,
    val confidenceScore: Float,
    val confidenceTier: String,
    val modelName: String,
    val alternativesJson: String,
    val qualityWarningsJson: String,
    val isSavedToCollection: Boolean,
    val isFavorite: Boolean,
    val userNote: String,
    val createdAtEpochMs: Long
)

@Entity(
    tableName = "user_collections",
    indices = [Index(value = ["name"], unique = true)]
)
data class CollectionEntity(
    @PrimaryKey val id: String,
    val name: String,
    val description: String,
    val createdAtEpochMs: Long
)

@Entity(
    tableName = "collection_items",
    primaryKeys = ["collectionId", "identificationId"],
    foreignKeys = [
        ForeignKey(
            entity = CollectionEntity::class,
            parentColumns = ["id"],
            childColumns = ["collectionId"],
            onDelete = ForeignKey.CASCADE
        ),
        ForeignKey(
            entity = IdentificationEntity::class,
            parentColumns = ["id"],
            childColumns = ["identificationId"],
            onDelete = ForeignKey.CASCADE
        )
    ],
    indices = [Index(value = ["identificationId"])]
)
data class CollectionItemCrossRef(
    val collectionId: String,
    val identificationId: String,
    val addedAtEpochMs: Long
)

@Entity(
    tableName = "care_reminders",
    indices = [
        Index(value = ["nextDueEpochMs"]),
        Index(value = ["isCompleted"])
    ]
)
data class CareReminderEntity(
    @PrimaryKey val id: String,
    val speciesName: String,
    val identificationId: String?,
    val taskLabel: String,
    val intervalDays: Int,
    val nextDueEpochMs: Long,
    val notes: String,
    val isCompleted: Boolean
)
