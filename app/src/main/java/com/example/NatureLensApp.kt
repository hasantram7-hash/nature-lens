package com.example

import android.app.Application
import com.example.core.data.NatureLensRepository
import com.example.core.data.PreferencesRepository
import com.example.core.data.SeedCatalog
import com.example.core.database.NatureLensDatabase
import com.example.core.identification.ImageProcessor
import com.example.core.identification.LiteRtClassifier
import com.example.core.network.PublicNatureClient
import com.example.core.notifications.ReminderWorker
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class NatureLensApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var repository: NatureLensRepository
        private set

    override fun onCreate() {
        super.onCreate()
        ReminderWorker.createChannel(this)

        val db = NatureLensDatabase.create(this)
        val prefs = PreferencesRepository(this)
        val imageProcessor = ImageProcessor(this)
        val classifier = LiteRtClassifier(this) { scientificName ->
            SeedCatalog.commonNameFor(scientificName)
        }
        val publicApi = PublicNatureClient()

        repository = NatureLensRepository(
            context = this,
            db = db,
            preferences = prefs,
            imageProcessor = imageProcessor,
            classifier = classifier,
            publicApi = publicApi
        )

        appScope.launch {
            repository.ensureSeeded()
        }
    }
}
