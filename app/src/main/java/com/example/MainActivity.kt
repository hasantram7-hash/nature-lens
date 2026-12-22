package com.example

import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CollectionsBookmark
import androidx.compose.material.icons.filled.Explore
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.CollectionsBookmark
import androidx.compose.material.icons.outlined.Explore
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.core.data.AppPreferences
import com.example.core.model.Kingdom
import com.example.core.model.SpeciesInfo
import com.example.feature.collection.CollectionScreen
import com.example.feature.detail.SpeciesDetailScreen
import com.example.feature.explore.ExploreScreen
import com.example.feature.history.HistoryScreen
import com.example.feature.home.HomeScreen
import com.example.feature.identify.IdentifyScreen
import com.example.feature.onboarding.OnboardingScreen
import com.example.feature.settings.SettingsScreen
import com.example.ui.theme.NatureLensTheme
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.launch

enum class MainTab(
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String
) {
    HOME("Home", Icons.Filled.Home, Icons.Outlined.Home, "nav_home"),
    EXPLORE("Explore", Icons.Filled.Explore, Icons.Outlined.Explore, "nav_explore"),
    COLLECTION("Collection", Icons.Filled.CollectionsBookmark, Icons.Outlined.CollectionsBookmark, "nav_collection"),
    HISTORY("History", Icons.Filled.History, Icons.Outlined.History, "nav_history"),
    SETTINGS("Settings", Icons.Filled.Settings, Icons.Outlined.Settings, "nav_settings")
}

sealed interface AppOverlay {
    data object None : AppOverlay
    data class Identify(val kingdom: Kingdom, val openGallery: Boolean) : AppOverlay
    data class SpeciesDetail(val species: SpeciesInfo? = null, val recordId: String? = null) : AppOverlay
}

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val repository = (application as NatureLensApp).repository

        setContent {
            val prefs by repository.preferences.preferences.collectAsStateWithLifecycle(
                initialValue = AppPreferences()
            )
            NatureLensTheme(themeMode = prefs.themeMode) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    NatureLensRoot(
                        prefs = prefs,
                        repository = repository
                    )
                }
            }
        }
    }
}

@Composable
private fun NatureLensRoot(
    prefs: AppPreferences,
    repository: com.example.core.data.NatureLensRepository
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val snackbarHostState = remember { SnackbarHostState() }

    var activeTab by remember { mutableStateOf(MainTab.HOME) }
    var overlay by remember { mutableStateOf<AppOverlay>(AppOverlay.None) }
    var selectedCollectionId by remember { mutableStateOf<String?>(null) }

    val allSpecies by repository.observeSpecies().collectAsStateWithLifecycle(initialValue = emptyList())
    val history by repository.observeHistory().collectAsStateWithLifecycle(initialValue = emptyList())
    val savedItems by repository.observeSavedCollection().collectAsStateWithLifecycle(initialValue = emptyList())
    val collections by repository.observeCollections().collectAsStateWithLifecycle(initialValue = emptyList())
    val reminders by repository.observeReminders().collectAsStateWithLifecycle(initialValue = emptyList())

    val selectedCollectionItemIds by remember(selectedCollectionId) {
        selectedCollectionId?.let { repository.observeItemIdsForCollection(it) } ?: flowOf(emptySet())
    }.collectAsState(initial = emptySet())

    var pendingExportFormat by remember { mutableStateOf<String?>(null) }
    val exportLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.CreateDocument("application/octet-stream")
    ) { uri: Uri? ->
        val fmt = pendingExportFormat
        pendingExportFormat = null
        if (uri != null && fmt != null) {
            scope.launch {
                runCatching {
                    val content = if (fmt == "csv") repository.exportCsv() else repository.exportJson()
                    context.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(content.toByteArray(Charsets.UTF_8))
                    } ?: error("Could not open export file.")
                }.onSuccess {
                    snackbarHostState.showSnackbar("Exported ${fmt.uppercase()} successfully.")
                }.onFailure {
                    snackbarHostState.showSnackbar("Export failed. Please try another location.")
                }
            }
        }
    }

    fun startExport(format: String) {
        pendingExportFormat = format
        val fileName = if (format == "csv") "naturelens_export.csv" else "naturelens_export.json"
        exportLauncher.launch(fileName)
    }

    if (!prefs.onboardingCompleted) {
        OnboardingScreen(
            onFinished = {
                scope.launch { repository.preferences.setOnboardingCompleted(true) }
            }
        )
        return
    }

    // Sub-screen overlays handle system back cleanly
    when (val activeOverlay = overlay) {
        is AppOverlay.Identify -> {
            BackHandler { overlay = AppOverlay.None }
            IdentifyScreen(
                repository = repository,
                initialKingdom = activeOverlay.kingdom,
                launchGalleryImmediately = activeOverlay.openGallery,
                onClose = { overlay = AppOverlay.None },
                onOpenRecordDetails = { id ->
                    overlay = AppOverlay.SpeciesDetail(recordId = id)
                }
            )
            return
        }

        is AppOverlay.SpeciesDetail -> {
            BackHandler { overlay = AppOverlay.None }
            val record by remember(activeOverlay.recordId) {
                activeOverlay.recordId?.let { repository.observeRecord(it) } ?: flowOf(null)
            }.collectAsStateWithLifecycle(initialValue = null)
            val assignedIds by remember(activeOverlay.recordId) {
                activeOverlay.recordId?.let { repository.observeCollectionIdsForItem(it) } ?: flowOf(emptySet())
            }.collectAsStateWithLifecycle(initialValue = emptySet())

            SpeciesDetailScreen(
                repository = repository,
                species = activeOverlay.species,
                record = record,
                collections = collections,
                assignedCollectionIds = assignedIds,
                onlineEnrichmentEnabled = prefs.onlineEnrichmentEnabled,
                onBack = { overlay = AppOverlay.None },
                onDeleted = { overlay = AppOverlay.None }
            )
            return
        }

        AppOverlay.None -> Unit
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 840.dp

        Scaffold(
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        containerColor = MaterialTheme.colorScheme.surface,
                        tonalElevation = 0.dp
                    ) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(containerColor = MaterialTheme.colorScheme.surface) {
                        MainTab.entries.forEach { tab ->
                            val selected = activeTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { activeTab = tab },
                                icon = {
                                    Icon(
                                        if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label) },
                                modifier = Modifier.testTag(tab.testTag)
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    when (activeTab) {
                        MainTab.HOME -> HomeScreen(
                            recentHistory = history,
                            savedItems = savedItems,
                            reminders = reminders,
                            onIdentifyPlant = {
                                overlay = AppOverlay.Identify(Kingdom.PLANT, openGallery = false)
                            },
                            onIdentifyInsect = {
                                overlay = AppOverlay.Identify(Kingdom.INSECT, openGallery = false)
                            },
                            onOpenGalleryPicker = {
                                overlay = AppOverlay.Identify(Kingdom.PLANT, openGallery = true)
                            },
                            onOpenExplore = { activeTab = MainTab.EXPLORE },
                            onOpenHistory = { activeTab = MainTab.HISTORY },
                            onOpenCollection = { activeTab = MainTab.COLLECTION },
                            onOpenRecord = { id -> overlay = AppOverlay.SpeciesDetail(recordId = id) },
                            onOpenSpecies = { sp -> overlay = AppOverlay.SpeciesDetail(species = sp) },
                            onToggleReminder = { r -> scope.launch { repository.toggleReminderCompleted(r) } }
                        )

                        MainTab.EXPLORE -> ExploreScreen(
                            allSpecies = allSpecies,
                            onlineEnrichmentEnabled = prefs.onlineEnrichmentEnabled,
                            onSearchGbif = { q -> repository.searchGbifLive(q) },
                            onOpenSpecies = { sp -> overlay = AppOverlay.SpeciesDetail(species = sp) }
                        )

                        MainTab.COLLECTION -> CollectionScreen(
                            savedItems = savedItems,
                            collections = collections,
                            reminders = reminders,
                            selectedCollectionId = selectedCollectionId,
                            selectedCollectionItemIds = selectedCollectionItemIds,
                            onSelectCollection = { selectedCollectionId = it },
                            onCreateCollection = { name, desc ->
                                scope.launch {
                                    repository.createCollection(name, desc).onFailure {
                                        snackbarHostState.showSnackbar("Collection name already exists or is empty.")
                                    }
                                }
                            },
                            onRenameCollection = { id, name, desc ->
                                scope.launch { repository.renameCollection(id, name, desc) }
                            },
                            onDeleteCollection = { id ->
                                scope.launch {
                                    if (selectedCollectionId == id) selectedCollectionId = null
                                    repository.deleteCollection(id)
                                }
                            },
                            onToggleFavorite = { item ->
                                scope.launch { repository.setFavorite(item.id, !item.isFavorite) }
                            },
                            onRemoveFromCollection = { item ->
                                scope.launch { repository.setSaved(item.id, false) }
                            },
                            onOpenRecord = { id -> overlay = AppOverlay.SpeciesDetail(recordId = id) },
                            onAddReminder = { plant, task, days, notes ->
                                scope.launch {
                                    repository.addReminder(plant, null, task, days, notes)
                                    snackbarHostState.showSnackbar("Local care reminder scheduled.")
                                }
                            },
                            onToggleReminder = { r -> scope.launch { repository.toggleReminderCompleted(r) } },
                            onDeleteReminder = { id -> scope.launch { repository.deleteReminder(id) } },
                            onExportJson = { startExport("json") },
                            onExportCsv = { startExport("csv") }
                        )

                        MainTab.HISTORY -> HistoryScreen(
                            records = history,
                            onOpenRecord = { id -> overlay = AppOverlay.SpeciesDetail(recordId = id) },
                            onToggleSave = { item ->
                                scope.launch { repository.setSaved(item.id, !item.isSavedToCollection) }
                            },
                            onDeleteRecord = { item ->
                                scope.launch { repository.deleteRecord(item.id) }
                            },
                            onClearUnsavedHistory = {
                                scope.launch {
                                    repository.clearUnsavedHistory()
                                    snackbarHostState.showSnackbar("Unsaved history cleared.")
                                }
                            }
                        )

                        MainTab.SETTINGS -> SettingsScreen(
                            themeMode = prefs.themeMode,
                            onlineEnrichmentEnabled = prefs.onlineEnrichmentEnabled,
                            onSelectTheme = { mode -> scope.launch { repository.preferences.setThemeMode(mode) } },
                            onToggleOnlineEnrichment = { enabled ->
                                scope.launch { repository.preferences.setOnlineEnrichmentEnabled(enabled) }
                            },
                            onEstimateStorage = { repository.estimateStorageBytes() },
                            onClearCache = { scope.launch { repository.clearReferenceCache() } },
                            onClearHistory = { scope.launch { repository.clearUnsavedHistory() } },
                            onExportJson = { startExport("json") },
                            onExportCsv = { startExport("csv") },
                            onDeleteAllData = {
                                scope.launch {
                                    repository.deleteAllPersonalData()
                                    selectedCollectionId = null
                                }
                            }
                        )
                    }
                }
            }
        }
    }
}
