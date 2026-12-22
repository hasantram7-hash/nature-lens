package com.example.core.data

import android.content.Context
import android.net.Uri
import com.example.core.database.CareReminderEntity
import com.example.core.database.CollectionEntity
import com.example.core.database.CollectionItemCrossRef
import com.example.core.database.IdentificationEntity
import com.example.core.database.NatureLensDatabase
import com.example.core.database.SpeciesCacheEntity
import com.example.core.identification.ImageProcessor
import com.example.core.identification.LiteRtClassifier
import com.example.core.model.CareReminder
import com.example.core.model.ConfidenceTier
import com.example.core.model.IdentificationCandidate
import com.example.core.model.IdentificationOutcome
import com.example.core.model.IdentificationRecord
import com.example.core.model.Kingdom
import com.example.core.model.PublicSpeciesLookupResult
import com.example.core.model.SafetyLevel
import com.example.core.model.SpeciesCategory
import com.example.core.model.SpeciesInfo
import com.example.core.model.UserCollection
import com.example.core.network.PublicNatureClient
import com.example.core.notifications.ReminderScheduler
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import com.squareup.moshi.kotlin.reflect.KotlinJsonAdapterFactory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.util.UUID

class NatureLensRepository(
    private val context: Context,
    private val db: NatureLensDatabase,
    val preferences: PreferencesRepository,
    val imageProcessor: ImageProcessor,
    val classifier: LiteRtClassifier,
    val publicApi: PublicNatureClient
) {
    private val moshi = Moshi.Builder().addLast(KotlinJsonAdapterFactory()).build()
    private val candidateListType = Types.newParameterizedType(List::class.java, CandidateDto::class.java)
    private val candidateAdapter = moshi.adapter<List<CandidateDto>>(candidateListType)
    private val stringListType = Types.newParameterizedType(List::class.java, String::class.java)
    private val stringListAdapter = moshi.adapter<List<String>>(stringListType)

    data class CandidateDto(
        val scientificName: String,
        val commonName: String?,
        val score: Float,
        val modelIndex: Int
    )

    // --- Seed initial verified local catalog ---
    suspend fun ensureSeeded() = withContext(Dispatchers.IO) {
        val existing = db.speciesDao().getBundledSpecies()
        if (existing.size < SeedCatalog.allSpecies.size) {
            db.speciesDao().upsertAll(SeedCatalog.allSpecies.map { it.toEntity() })
        }
    }

    // --- Species queries ---
    fun observeSpecies(): Flow<List<SpeciesInfo>> =
        db.speciesDao().observeAllSpecies().map { rows -> rows.map { it.toDomain() } }

    suspend fun getSpecies(scientificName: String): SpeciesInfo? = withContext(Dispatchers.IO) {
        SeedCatalog.findByScientificName(scientificName)
            ?: db.speciesDao().getByScientificName(scientificName)?.toDomain()
    }

    suspend fun searchGbifLive(query: String): Result<List<PublicSpeciesLookupResult>> =
        publicApi.searchGbif(query)

    suspend fun enrichSpeciesFromPublicSources(scientificName: String): Result<SpeciesInfo> =
        publicApi.fetchPublicSummary(scientificName).map { res ->
            val existing = getSpecies(scientificName)
            val isInsect = (res.kingdom?.equals("Animalia", true) == true) ||
                existing?.kingdom == Kingdom.INSECT
            val merged = (existing ?: SpeciesInfo(
                scientificName = scientificName,
                commonName = res.commonName ?: scientificName,
                kingdom = if (isInsect) Kingdom.INSECT else Kingdom.PLANT,
                category = if (isInsect) SpeciesCategory.COMMON_INSECTS else SpeciesCategory.OUTDOOR_PLANTS,
                sourceLabel = res.sourceName,
                isBundledVerified = false
            )).copy(
                family = existing?.family ?: res.family,
                summary = existing?.summary ?: res.summary,
                imageUrl = res.imageUrl ?: existing?.imageUrl,
                imageAttribution = res.imageAttribution ?: existing?.imageAttribution,
                imageLicense = res.imageLicense ?: existing?.imageLicense,
                sourceLabel = if (existing?.isBundledVerified == true) {
                    "${existing.sourceLabel} + ${res.sourceName}"
                } else {
                    res.sourceName
                }
            )
            db.speciesDao().upsert(merged.toEntity())
            merged
        }

    // --- Identification pipeline (100% on-device) ---
    suspend fun identifyFromUri(uri: Uri, kingdom: Kingdom): Pair<IdentificationRecord, IdentificationOutcome> {
        val processed = imageProcessor.processUri(uri, persistPhoto = true, inputSize = LiteRtClassifier.INPUT_SIZE)
        val outcome = classifier.classify(kingdom, processed.modelInputBuffer, processed.qualityReport)
        val record = persistOutcome(processed.savedFile.absolutePath, outcome)
        return record to outcome
    }

    suspend fun reclassifyFile(filePath: String, kingdom: Kingdom): Pair<IdentificationRecord, IdentificationOutcome> {
        val (buffer, quality) = imageProcessor.prepareFileForInference(File(filePath), LiteRtClassifier.INPUT_SIZE)
        val outcome = classifier.classify(kingdom, buffer, quality)
        val record = persistOutcome(filePath, outcome)
        return record to outcome
    }

    private suspend fun persistOutcome(photoPath: String, outcome: IdentificationOutcome): IdentificationRecord {
        val top = outcome.candidates.firstOrNull()
        val isUncertain = outcome.confidenceTier == ConfidenceTier.LOW || top == null
        val sciName = if (isUncertain) "Unconfirmed ${outcome.kingdom.label.lowercase()}" else top.scientificName
        val commonName = if (isUncertain) {
            "Uncertain ${outcome.kingdom.label}"
        } else {
            top.commonName ?: SeedCatalog.commonNameFor(top.scientificName) ?: top.scientificName
        }

        val entity = IdentificationEntity(
            id = UUID.randomUUID().toString(),
            localPhotoPath = photoPath,
            kingdom = outcome.kingdom.name,
            scientificName = sciName,
            commonName = commonName,
            confidenceScore = top?.score ?: 0f,
            confidenceTier = outcome.confidenceTier.name,
            modelName = "${outcome.modelName} (${outcome.modelVersion})",
            alternativesJson = encodeCandidates(outcome.candidates),
            qualityWarningsJson = encodeStrings(outcome.qualityReport.warnings),
            isSavedToCollection = false,
            isFavorite = false,
            userNote = "",
            createdAtEpochMs = System.currentTimeMillis()
        )
        db.identificationDao().insert(entity)
        return entity.toDomain()
    }

    suspend fun bookmarkSpeciesToCollection(species: SpeciesInfo): IdentificationRecord {
        val existingList = db.identificationDao().getAllSnapshot()
        val match = existingList.firstOrNull {
            it.isSavedToCollection && it.scientificName.equals(species.scientificName, ignoreCase = true)
        }
        if (match != null) return match.toDomain()

        val entity = IdentificationEntity(
            id = UUID.randomUUID().toString(),
            localPhotoPath = null,
            kingdom = species.kingdom.name,
            scientificName = species.scientificName,
            commonName = species.commonName,
            confidenceScore = 1f,
            confidenceTier = ConfidenceTier.HIGH.name,
            modelName = "Saved from Field Guide",
            alternativesJson = "[]",
            qualityWarningsJson = "[]",
            isSavedToCollection = true,
            isFavorite = false,
            userNote = "",
            createdAtEpochMs = System.currentTimeMillis()
        )
        db.identificationDao().insert(entity)
        return entity.toDomain()
    }

    // --- History & Collection ---
    fun observeHistory(): Flow<List<IdentificationRecord>> =
        db.identificationDao().observeAllHistory().map { list -> list.map { it.toDomain() } }

    fun observeSavedCollection(): Flow<List<IdentificationRecord>> =
        db.identificationDao().observeSavedCollection().map { list -> list.map { it.toDomain() } }

    fun observeRecord(id: String): Flow<IdentificationRecord?> =
        db.identificationDao().observeById(id).map { it?.toDomain() }

    suspend fun setSaved(id: String, saved: Boolean) = db.identificationDao().setSaved(id, saved)
    suspend fun setFavorite(id: String, favorite: Boolean) = db.identificationDao().setFavorite(id, favorite)
    suspend fun updateNote(id: String, note: String) = db.identificationDao().updateNote(id, note)

    suspend fun deleteRecord(id: String) = withContext(Dispatchers.IO) {
        val existing = db.identificationDao().getById(id)
        db.identificationDao().deleteById(id)
        val path = existing?.localPhotoPath
        if (path != null) {
            val stillUsed = db.identificationDao().getAllPhotoPaths().count { it == path } > 0
            if (!stillUsed) imageProcessor.deleteLocalPhoto(path)
        }
    }

    suspend fun clearUnsavedHistory() = withContext(Dispatchers.IO) {
        val beforePaths = db.identificationDao().getAllPhotoPaths().toSet()
        db.identificationDao().clearUnsavedHistory()
        val afterPaths = db.identificationDao().getAllPhotoPaths().toSet()
        (beforePaths - afterPaths).forEach { imageProcessor.deleteLocalPhoto(it) }
    }

    // --- Custom collections ---
    fun observeCollections(): Flow<List<UserCollection>> =
        db.collectionDao().observeCollectionsWithCounts().map { rows ->
            rows.map {
                UserCollection(
                    id = it.id,
                    name = it.name,
                    description = it.description,
                    itemCount = it.itemCount,
                    createdAtEpochMs = it.createdAtEpochMs
                )
            }
        }

    fun observeCollectionIdsForItem(identificationId: String): Flow<Set<String>> =
        db.collectionDao().observeCollectionIdsForItem(identificationId).map { it.toSet() }

    fun observeItemIdsForCollection(collectionId: String): Flow<Set<String>> =
        db.collectionDao().observeItemIdsForCollection(collectionId).map { it.toSet() }

    suspend fun createCollection(name: String, description: String = ""): Result<Unit> = runCatching {
        val trimmed = name.trim()
        require(trimmed.isNotEmpty()) { "Collection name cannot be empty." }
        db.collectionDao().insertCollection(
            CollectionEntity(
                id = UUID.randomUUID().toString(),
                name = trimmed,
                description = description.trim(),
                createdAtEpochMs = System.currentTimeMillis()
            )
        )
    }

    suspend fun renameCollection(id: String, name: String, description: String = ""): Result<Unit> =
        runCatching {
            val trimmed = name.trim()
            require(trimmed.isNotEmpty()) { "Collection name cannot be empty." }
            db.collectionDao().renameCollection(id, trimmed, description.trim())
        }

    suspend fun deleteCollection(id: String) = db.collectionDao().deleteCollection(id)

    suspend fun toggleItemInCollection(collectionId: String, identificationId: String, add: Boolean) {
        if (add) {
            db.identificationDao().setSaved(identificationId, true)
            db.collectionDao().addItemToCollection(
                CollectionItemCrossRef(collectionId, identificationId, System.currentTimeMillis())
            )
        } else {
            db.collectionDao().removeItemFromCollection(collectionId, identificationId)
        }
    }

    // --- Local plant care reminders ---
    fun observeReminders(): Flow<List<CareReminder>> =
        db.reminderDao().observeAllReminders().map { rows -> rows.map { it.toDomain() } }

    suspend fun addReminder(
        speciesName: String,
        identificationId: String?,
        taskLabel: String,
        intervalDays: Int,
        notes: String
    ): CareReminder {
        val due = System.currentTimeMillis() + intervalDays.coerceAtLeast(1) * 86_400_000L
        val entity = CareReminderEntity(
            id = UUID.randomUUID().toString(),
            speciesName = speciesName.trim(),
            identificationId = identificationId,
            taskLabel = taskLabel.trim().ifEmpty { "Water plant" },
            intervalDays = intervalDays.coerceAtLeast(1),
            nextDueEpochMs = due,
            notes = notes.trim(),
            isCompleted = false
        )
        db.reminderDao().upsert(entity)
        ReminderScheduler.schedule(context, entity.id, entity.speciesName, entity.taskLabel, due)
        return entity.toDomain()
    }

    suspend fun toggleReminderCompleted(reminder: CareReminder) {
        val nowCompleted = !reminder.isCompleted
        val nextDue = if (!nowCompleted) {
            System.currentTimeMillis() + reminder.intervalDays * 86_400_000L
        } else {
            reminder.nextDueEpochMs
        }
        db.reminderDao().updateCompletion(reminder.id, nowCompleted, nextDue)
        if (nowCompleted) {
            ReminderScheduler.cancel(context, reminder.id)
        } else {
            ReminderScheduler.schedule(context, reminder.id, reminder.speciesName, reminder.taskLabel, nextDue)
        }
    }

    suspend fun deleteReminder(id: String) {
        db.reminderDao().deleteById(id)
        ReminderScheduler.cancel(context, id)
    }

    // --- Export & Storage Hygiene ---
    suspend fun exportJson(): String = withContext(Dispatchers.IO) {
        val records = db.identificationDao().getAllSnapshot().map { it.toDomain() }
        val exportItems = records.map {
            mapOf(
                "id" to it.id,
                "kingdom" to it.kingdom.name,
                "commonName" to it.commonName,
                "scientificName" to it.scientificName,
                "confidenceScore" to it.confidenceScore,
                "confidenceTier" to it.confidenceTier.name,
                "modelName" to it.modelName,
                "savedToCollection" to it.isSavedToCollection,
                "favorite" to it.isFavorite,
                "note" to it.userNote,
                "timestampEpochMs" to it.createdAtEpochMs
            )
        }
        val adapter = moshi.adapter<List<Map<String, Any?>>>(
            Types.newParameterizedType(List::class.java, Map::class.java)
        ).indent("  ")
        adapter.toJson(exportItems)
    }

    suspend fun exportCsv(): String = withContext(Dispatchers.IO) {
        val records = db.identificationDao().getAllSnapshot().map { it.toDomain() }
        val sb = StringBuilder()
        sb.appendLine("id,timestamp_ms,kingdom,common_name,scientific_name,confidence_tier,confidence_score,saved,favorite,note")
        for (r in records) {
            fun esc(s: String): String = "\"" + s.replace("\"", "\"\"").replace("\n", " ") + "\""
            sb.appendLine(
                listOf(
                    r.id,
                    r.createdAtEpochMs.toString(),
                    r.kingdom.name,
                    esc(r.commonName),
                    esc(r.scientificName),
                    r.confidenceTier.name,
                    String.format(java.util.Locale.US, "%.4f", r.confidenceScore),
                    r.isSavedToCollection.toString(),
                    r.isFavorite.toString(),
                    esc(r.userNote)
                ).joinToString(",")
            )
        }
        sb.toString()
    }

    suspend fun clearReferenceCache() = withContext(Dispatchers.IO) {
        db.speciesDao().clearOnlineCache()
        context.cacheDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
    }

    suspend fun deleteAllPersonalData() = withContext(Dispatchers.IO) {
        val reminders = db.reminderDao().getPendingReminders()
        reminders.forEach { ReminderScheduler.cancel(context, it.id) }
        db.reminderDao().deleteAll()
        db.collectionDao().deleteAllCollections()
        db.identificationDao().deleteAll()
        db.speciesDao().clearOnlineCache()
        imageProcessor.clearAllPhotos()
        context.cacheDir.listFiles()?.forEach { runCatching { it.deleteRecursively() } }
    }

    suspend fun estimateStorageBytes(): Long = withContext(Dispatchers.IO) {
        val photos = imageProcessor.calculatePhotosSizeBytes()
        val cache = context.cacheDir.walkTopDown().filter { it.isFile }.sumOf { it.length() }
        val dbFile = context.getDatabasePath("naturelens_local.db").let { if (it.exists()) it.length() else 0L }
        photos + cache + dbFile
    }

    // --- Serialization helpers ---
    private fun encodeCandidates(items: List<IdentificationCandidate>): String =
        candidateAdapter.toJson(items.map { CandidateDto(it.scientificName, it.commonName, it.score, it.modelIndex) })

    private fun decodeCandidates(json: String): List<IdentificationCandidate> =
        runCatching {
            candidateAdapter.fromJson(json).orEmpty().map {
                IdentificationCandidate(it.scientificName, it.commonName, it.score, it.modelIndex)
            }
        }.getOrDefault(emptyList())

    private fun encodeStrings(items: List<String>): String = stringListAdapter.toJson(items)
    private fun decodeStrings(json: String): List<String> =
        runCatching { stringListAdapter.fromJson(json).orEmpty() }.getOrDefault(emptyList())

    // --- Mappers ---
    private fun IdentificationEntity.toDomain() = IdentificationRecord(
        id = id,
        localPhotoPath = localPhotoPath,
        kingdom = Kingdom.fromKey(kingdom),
        scientificName = scientificName,
        commonName = commonName,
        confidenceScore = confidenceScore,
        confidenceTier = runCatching { ConfidenceTier.valueOf(confidenceTier) }.getOrDefault(ConfidenceTier.LOW),
        modelName = modelName,
        alternatives = decodeCandidates(alternativesJson),
        isSavedToCollection = isSavedToCollection,
        isFavorite = isFavorite,
        userNote = userNote,
        createdAtEpochMs = createdAtEpochMs,
        qualityWarnings = decodeStrings(qualityWarningsJson)
    )

    private fun CareReminderEntity.toDomain() = CareReminder(
        id = id,
        speciesName = speciesName,
        identificationId = identificationId,
        taskLabel = taskLabel,
        intervalDays = intervalDays,
        nextDueEpochMs = nextDueEpochMs,
        notes = notes,
        isCompleted = isCompleted
    )

    private fun SpeciesInfo.toEntity() = SpeciesCacheEntity(
        scientificName = scientificName,
        commonName = commonName,
        otherNamesCsv = otherNames.joinToString("|"),
        kingdom = kingdom.name,
        family = family,
        category = category.name,
        summary = summary,
        nativeRegion = nativeRegion,
        habitat = habitat,
        plantType = plantType,
        sunlight = sunlight,
        watering = watering,
        soil = soil,
        growthInfo = growthInfo,
        seasonality = seasonality,
        toxicityNote = toxicityNote,
        safetyLevel = safetyLevel.name,
        classification = classification,
        diet = diet,
        ecologicalRole = ecologicalRole,
        lifeCycle = lifeCycle,
        plantImpact = plantImpact,
        safetyGuidance = safetyGuidance,
        drawableKey = drawableKey,
        imageUrl = imageUrl,
        imageAttribution = imageAttribution,
        imageLicense = imageLicense,
        sourceLabel = sourceLabel,
        isBundledVerified = isBundledVerified,
        cachedAtEpochMs = System.currentTimeMillis()
    )

    private fun SpeciesCacheEntity.toDomain() = SpeciesInfo(
        scientificName = scientificName,
        commonName = commonName,
        otherNames = otherNamesCsv.split("|").filter { it.isNotBlank() },
        kingdom = Kingdom.fromKey(kingdom),
        family = family,
        category = runCatching { SpeciesCategory.valueOf(category) }.getOrDefault(
            if (kingdom == Kingdom.INSECT.name) SpeciesCategory.COMMON_INSECTS else SpeciesCategory.OUTDOOR_PLANTS
        ),
        summary = summary,
        nativeRegion = nativeRegion,
        habitat = habitat,
        plantType = plantType,
        sunlight = sunlight,
        watering = watering,
        soil = soil,
        growthInfo = growthInfo,
        seasonality = seasonality,
        toxicityNote = toxicityNote,
        safetyLevel = runCatching { SafetyLevel.valueOf(safetyLevel) }.getOrDefault(SafetyLevel.UNKNOWN),
        classification = classification,
        diet = diet,
        ecologicalRole = ecologicalRole,
        lifeCycle = lifeCycle,
        plantImpact = plantImpact,
        safetyGuidance = safetyGuidance,
        drawableKey = drawableKey,
        imageUrl = imageUrl,
        imageAttribution = imageAttribution,
        imageLicense = imageLicense,
        sourceLabel = sourceLabel,
        isBundledVerified = isBundledVerified
    )
}
