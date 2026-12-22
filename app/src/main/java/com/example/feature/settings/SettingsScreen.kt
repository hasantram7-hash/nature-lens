package com.example.feature.settings

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.KeyboardArrowRight
import androidx.compose.material.icons.outlined.CleaningServices
import androidx.compose.material.icons.outlined.Code
import androidx.compose.material.icons.outlined.DeleteForever
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.Description
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Feedback
import androidx.compose.material.icons.outlined.Info
import androidx.compose.material.icons.outlined.Memory
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.example.BuildConfig
import com.example.R
import com.example.core.ui.NatureLensLogoMark
import com.example.core.model.ThemeMode
import com.example.core.ui.GroupedCard
import com.example.core.ui.HairlineDivider
import com.example.core.ui.formatBytes

@Composable
fun SettingsScreen(
    themeMode: ThemeMode,
    onlineEnrichmentEnabled: Boolean,
    onSelectTheme: (ThemeMode) -> Unit,
    onToggleOnlineEnrichment: (Boolean) -> Unit,
    onEstimateStorage: suspend () -> Long,
    onClearCache: () -> Unit,
    onClearHistory: () -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit,
    onDeleteAllData: () -> Unit
) {
    val context = LocalContext.current
    var storageBytes by remember { mutableLongStateOf(0L) }
    var showPrivacyDialog by remember { mutableStateOf(false) }
    var showModelsDialog by remember { mutableStateOf(false) }
    var showLicensesDialog by remember { mutableStateOf(false) }
    var showAboutDialog by remember { mutableStateOf(false) }
    var showDeleteAllConfirm by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(statusMessage) {
        storageBytes = onEstimateStorage()
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 16.dp, bottom = 36.dp, start = 20.dp, end = 20.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        item {
            Text(
                text = stringResource(R.string.settings_title),
                style = MaterialTheme.typography.displayLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        // Appearance
        item {
            SettingsGroup(title = stringResource(R.string.settings_appearance)) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Icon(
                            Icons.Outlined.Palette,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Text("Theme", style = MaterialTheme.typography.bodyLarge)
                    }
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        ThemeMode.entries.forEachIndexed { idx, mode ->
                            SegmentedButton(
                                selected = themeMode == mode,
                                onClick = { onSelectTheme(mode) },
                                shape = SegmentedButtonDefaults.itemShape(idx, ThemeMode.entries.size),
                                modifier = Modifier.testTag("settings_theme_${mode.storageKey}")
                            ) {
                                Text(mode.label)
                            }
                        }
                    }
                }
            }
        }

        // Privacy & Network
        item {
            SettingsGroup(title = stringResource(R.string.settings_privacy)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(
                        Icons.Outlined.Public,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = stringResource(R.string.settings_online_enrichment),
                            style = MaterialTheme.typography.bodyLarge
                        )
                        Text(
                            text = stringResource(R.string.settings_online_enrichment_sub),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    Switch(
                        checked = onlineEnrichmentEnabled,
                        onCheckedChange = onToggleOnlineEnrichment,
                        modifier = Modifier.testTag("settings_online_toggle")
                    )
                }
                HairlineDivider()
                SettingsRow(
                    icon = Icons.Outlined.Shield,
                    title = stringResource(R.string.settings_privacy_policy),
                    subtitle = "No Firebase, no accounts, no photo uploads",
                    onClick = { showPrivacyDialog = true },
                    modifier = Modifier.testTag("settings_privacy_row")
                )
            }
        }

        // Models
        item {
            SettingsGroup(title = stringResource(R.string.settings_models)) {
                SettingsRow(
                    icon = Icons.Outlined.Memory,
                    title = "On-Device LiteRT Classifiers",
                    subtitle = "Plants (2,101) & Insects (1,021) · Apache 2.0",
                    onClick = { showModelsDialog = true },
                    modifier = Modifier.testTag("settings_models_row")
                )
            }
        }

        // Storage & Data
        item {
            SettingsGroup(title = stringResource(R.string.settings_data)) {
                SettingsRow(
                    icon = Icons.Outlined.CleaningServices,
                    title = stringResource(R.string.settings_clear_cache),
                    subtitle = "Local storage in use: ${formatBytes(storageBytes)}",
                    onClick = {
                        onClearCache()
                        statusMessage = "Reference cache cleared."
                    },
                    modifier = Modifier.testTag("settings_clear_cache_row")
                )
                HairlineDivider()
                SettingsRow(
                    icon = Icons.Outlined.DeleteSweep,
                    title = stringResource(R.string.history_clear_all),
                    subtitle = "Removes unsaved scans only",
                    onClick = {
                        onClearHistory()
                        statusMessage = "Unsaved history cleared."
                    },
                    modifier = Modifier.testTag("settings_clear_history_row")
                )
                HairlineDivider()
                SettingsRow(
                    icon = Icons.Outlined.Download,
                    title = "${stringResource(R.string.settings_export)} (JSON)",
                    subtitle = "Save portable backup via Files",
                    onClick = onExportJson,
                    modifier = Modifier.testTag("settings_export_json_row")
                )
                HairlineDivider()
                SettingsRow(
                    icon = Icons.Outlined.Description,
                    title = "${stringResource(R.string.settings_export)} (CSV)",
                    subtitle = "Spreadsheet-compatible journal export",
                    onClick = onExportCsv,
                    modifier = Modifier.testTag("settings_export_csv_row")
                )
                HairlineDivider()
                SettingsRow(
                    icon = Icons.Outlined.DeleteForever,
                    title = stringResource(R.string.settings_delete_all),
                    subtitle = "Permanently wipe records, photos & reminders",
                    destructive = true,
                    onClick = { showDeleteAllConfirm = true },
                    modifier = Modifier.testTag("settings_delete_all_row")
                )
            }
        }

        statusMessage?.let { msg ->
            item {
                Text(
                    text = msg,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.primary
                )
            }
        }

        // About & Support
        item {
            SettingsGroup(title = stringResource(R.string.settings_about)) {
                SettingsRow(
                    icon = Icons.Outlined.Code,
                    title = stringResource(R.string.settings_licenses),
                    subtitle = "LiteRT, Jetpack Compose, Room, GBIF, Wikimedia",
                    onClick = { showLicensesDialog = true }
                )
                HairlineDivider()
                SettingsRow(
                    icon = Icons.Outlined.Feedback,
                    title = stringResource(R.string.settings_feedback),
                    subtitle = "Share notes or report a misidentification",
                    onClick = {
                        val shareIntent = Intent(Intent.ACTION_SEND).apply {
                            type = "text/plain"
                            putExtra(Intent.EXTRA_SUBJECT, "NatureLens ${BuildConfig.VERSION_NAME} Feedback")
                            putExtra(Intent.EXTRA_TEXT, "NatureLens feedback:\n")
                        }
                        runCatching {
                            context.startActivity(Intent.createChooser(shareIntent, "Send Feedback"))
                        }
                    }
                )
                HairlineDivider()
                SettingsRow(
                    icon = Icons.Outlined.Info,
                    title = "About NatureLens",
                    subtitle = "Version ${BuildConfig.VERSION_NAME} · Zero mandatory cost",
                    onClick = { showAboutDialog = true }
                )
            }
        }
    }

    if (showPrivacyDialog) {
        InfoDialog(
            title = "Privacy Policy",
            body = """
                NatureLens is designed around local-first privacy:

                • No accounts, no Firebase, no ads, no analytics, and no tracking SDKs.
                • All plant and insect image classification runs locally on this device using bundled LiteRT models. Your photographs are never uploaded to any server.
                • Camera captures and imported photos are stripped of GPS and camera EXIF metadata and stored privately inside the app's sandboxed storage.
                • Optional Public Lookups (OFF by default): when enabled, manual searches or reference fetches send only the text species name over HTTPS to GBIF (api.gbif.org) or Wikipedia REST (en.wikipedia.org).
                • Gallery imports use Android Photo Picker with zero broad storage permissions.
                • Deleting a record or choosing Delete All Personal Data immediately erases the database entries and local image files.
            """.trimIndent(),
            onDismiss = { showPrivacyDialog = false }
        )
    }

    if (showModelsDialog) {
        InfoDialog(
            title = "On-Device AI Models",
            body = """
                1. Google AIY Plants Classifier (plants_v1.tflite)
                   • Coverage: 2,101 plant species + background class
                   • Size: ~4.9 MB · Input: 224×224 RGB UINT8
                   • License: Apache License 2.0
                   • Runtime: Google AI Edge LiteRT 1.4.2

                2. Google AIY Insects Classifier (insects_v1.tflite)
                   • Coverage: 1,021 insect species + background class
                   • Size: ~3.5 MB · Input: 224×224 RGB UINT8
                   • License: Apache License 2.0
                   • Runtime: Google AI Edge LiteRT 1.4.2

                Limitations:
                Both models are trained on subsets of natural-world photographs. Rare species, cultivars, seedlings, larvae, and poorly lit images may yield uncertain scores. Always verify safety, toxicity, or edibility with authoritative local references.
            """.trimIndent(),
            onDismiss = { showModelsDialog = false }
        )
    }

    if (showLicensesDialog) {
        InfoDialog(
            title = "Open-Source Licenses & Credits",
            body = """
                • Kotlin, Jetpack Compose, AndroidX, CameraX, Room, DataStore, WorkManager, ExifInterface — Apache 2.0
                • Google AI Edge LiteRT & AIY Vision Models — Apache 2.0
                • Retrofit, OkHttp, Moshi, Coil — Apache 2.0
                • Fonts: Newsreader & Plus Jakarta Sans — SIL Open Font License 1.1
                • Optional online taxonomy: GBIF Backbone Taxonomy (CC BY 4.0)
                • Optional online summaries: Wikipedia REST API (CC BY-SA 4.0)
            """.trimIndent(),
            onDismiss = { showLicensesDialog = false }
        )
    }

    if (showAboutDialog) {
        InfoDialog(
            title = "About NatureLens",
            body = "NatureLens ${BuildConfig.VERSION_NAME}\n\nAn offline-first, privacy-respecting Android field guide built with Kotlin, Jetpack Compose, Room, CameraX, and on-device LiteRT inference. Operates at zero mandatory cost with no subscription or cloud requirement.",
            icon = {
                NatureLensLogoMark(
                    size = 44.dp,
                    veinColor = MaterialTheme.colorScheme.surfaceContainerHigh
                )
            },
            onDismiss = { showAboutDialog = false }
        )
    }

    if (showDeleteAllConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteAllConfirm = false },
            title = { Text("Delete all personal data?") },
            text = {
                Text("This permanently wipes saved identifications, private photos, custom collections, notes, reminders, and cached online references.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        showDeleteAllConfirm = false
                        onDeleteAllData()
                        statusMessage = "All local personal data deleted."
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteAllConfirm = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun SettingsGroup(title: String, content: @Composable androidx.compose.foundation.layout.ColumnScope.() -> Unit) {
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title.uppercase(),
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(horizontal = 4.dp)
        )
        GroupedCard(content = content)
    }
}

@Composable
private fun SettingsRow(
    icon: ImageVector,
    title: String,
    subtitle: String? = null,
    destructive: Boolean = false,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val tint = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Icon(icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.bodyLarge,
                color = if (destructive) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
            )
            if (!subtitle.isNullOrBlank()) {
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            Icons.AutoMirrored.Outlined.KeyboardArrowRight,
            contentDescription = null,
            tint = MaterialTheme.colorScheme.outline,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun InfoDialog(
    title: String,
    body: String,
    icon: (@Composable () -> Unit)? = null,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        icon = icon,
        title = { Text(title) },
        text = {
            Column(modifier = Modifier.verticalScroll(rememberScrollState())) {
                Text(text = body, style = MaterialTheme.typography.bodyMedium)
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_close))
            }
        }
    )
}
