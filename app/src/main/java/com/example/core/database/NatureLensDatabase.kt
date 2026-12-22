package com.example.core.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        SpeciesCacheEntity::class,
        IdentificationEntity::class,
        CollectionEntity::class,
        CollectionItemCrossRef::class,
        CareReminderEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class NatureLensDatabase : RoomDatabase() {
    abstract fun speciesDao(): SpeciesDao
    abstract fun identificationDao(): IdentificationDao
    abstract fun collectionDao(): CollectionDao
    abstract fun reminderDao(): ReminderDao

    companion object {
        private const val DB_NAME = "naturelens_local.db"

        fun create(context: Context): NatureLensDatabase =
            Room.databaseBuilder(
                context.applicationContext,
                NatureLensDatabase::class.java,
                DB_NAME
            ).build()
    }
}
