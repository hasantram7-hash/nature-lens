package com.example.core.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import androidx.room.Update
import kotlinx.coroutines.flow.Flow

data class CollectionWithCountRow(
    val id: String,
    val name: String,
    val description: String,
    val createdAtEpochMs: Long,
    val itemCount: Int
)

@Dao
interface SpeciesDao {
    @Query("SELECT * FROM species_cache ORDER BY commonName ASC")
    fun observeAllSpecies(): Flow<List<SpeciesCacheEntity>>

    @Query("SELECT * FROM species_cache WHERE scientificName = :scientificName LIMIT 1")
    suspend fun getByScientificName(scientificName: String): SpeciesCacheEntity?

    @Query("SELECT * FROM species_cache WHERE isBundledVerified = 1 ORDER BY commonName ASC")
    suspend fun getBundledSpecies(): List<SpeciesCacheEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<SpeciesCacheEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: SpeciesCacheEntity)

    @Query("DELETE FROM species_cache WHERE isBundledVerified = 0")
    suspend fun clearOnlineCache()
}

@Dao
interface IdentificationDao {
    @Query("SELECT * FROM identifications ORDER BY createdAtEpochMs DESC")
    fun observeAllHistory(): Flow<List<IdentificationEntity>>

    @Query("SELECT * FROM identifications WHERE isSavedToCollection = 1 ORDER BY createdAtEpochMs DESC")
    fun observeSavedCollection(): Flow<List<IdentificationEntity>>

    @Query("SELECT * FROM identifications WHERE id = :id LIMIT 1")
    fun observeById(id: String): Flow<IdentificationEntity?>

    @Query("SELECT * FROM identifications WHERE id = :id LIMIT 1")
    suspend fun getById(id: String): IdentificationEntity?

    @Query("SELECT * FROM identifications ORDER BY createdAtEpochMs DESC")
    suspend fun getAllSnapshot(): List<IdentificationEntity>

    @Query("SELECT localPhotoPath FROM identifications WHERE localPhotoPath IS NOT NULL")
    suspend fun getAllPhotoPaths(): List<String>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(entity: IdentificationEntity)

    @Update
    suspend fun update(entity: IdentificationEntity)

    @Query("UPDATE identifications SET isSavedToCollection = :saved WHERE id = :id")
    suspend fun setSaved(id: String, saved: Boolean)

    @Query("UPDATE identifications SET isFavorite = :favorite, isSavedToCollection = CASE WHEN :favorite THEN 1 ELSE isSavedToCollection END WHERE id = :id")
    suspend fun setFavorite(id: String, favorite: Boolean)

    @Query("UPDATE identifications SET userNote = :note WHERE id = :id")
    suspend fun updateNote(id: String, note: String)

    @Query("DELETE FROM identifications WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM identifications WHERE isSavedToCollection = 0")
    suspend fun clearUnsavedHistory()

    @Query("DELETE FROM identifications")
    suspend fun deleteAll()
}

@Dao
interface CollectionDao {
    @Query(
        """
        SELECT c.id, c.name, c.description, c.createdAtEpochMs,
               COUNT(ci.identificationId) AS itemCount
        FROM user_collections c
        LEFT JOIN collection_items ci ON c.id = ci.collectionId
        GROUP BY c.id
        ORDER BY c.createdAtEpochMs DESC
        """
    )
    fun observeCollectionsWithCounts(): Flow<List<CollectionWithCountRow>>

    @Query("SELECT collectionId FROM collection_items WHERE identificationId = :identificationId")
    fun observeCollectionIdsForItem(identificationId: String): Flow<List<String>>

    @Query("SELECT identificationId FROM collection_items WHERE collectionId = :collectionId")
    fun observeItemIdsForCollection(collectionId: String): Flow<List<String>>

    @Insert(onConflict = OnConflictStrategy.ABORT)
    suspend fun insertCollection(collection: CollectionEntity)

    @Query("UPDATE user_collections SET name = :name, description = :description WHERE id = :id")
    suspend fun renameCollection(id: String, name: String, description: String)

    @Query("DELETE FROM user_collections WHERE id = :id")
    suspend fun deleteCollection(id: String)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun addItemToCollection(crossRef: CollectionItemCrossRef)

    @Query("DELETE FROM collection_items WHERE collectionId = :collectionId AND identificationId = :identificationId")
    suspend fun removeItemFromCollection(collectionId: String, identificationId: String)

    @Query("DELETE FROM user_collections")
    suspend fun deleteAllCollections()
}

@Dao
interface ReminderDao {
    @Query("SELECT * FROM care_reminders ORDER BY isCompleted ASC, nextDueEpochMs ASC")
    fun observeAllReminders(): Flow<List<CareReminderEntity>>

    @Query("SELECT * FROM care_reminders WHERE isCompleted = 0 ORDER BY nextDueEpochMs ASC")
    suspend fun getPendingReminders(): List<CareReminderEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(reminder: CareReminderEntity)

    @Query("UPDATE care_reminders SET isCompleted = :completed, nextDueEpochMs = :nextDue WHERE id = :id")
    suspend fun updateCompletion(id: String, completed: Boolean, nextDue: Long)

    @Query("DELETE FROM care_reminders WHERE id = :id")
    suspend fun deleteById(id: String)

    @Query("DELETE FROM care_reminders")
    suspend fun deleteAll()
}
