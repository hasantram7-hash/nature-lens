package com.example.feature.detail

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.outlined.ArrowBack
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.data.NatureLensRepository
import com.example.core.model.IdentificationRecord
import com.example.core.model.Kingdom
import com.example.core.model.SafetyLevel
import com.example.core.model.SpeciesInfo
import com.example.core.model.UserCollection
import com.example.core.ui.ConfidenceBadge
import com.example.core.ui.GroupedCard
import com.example.core.ui.HairlineDivider
import com.example.core.ui.SafetyBanner
import com.example.core.ui.SpeciesImage
import com.example.core.ui.formatRelativeDate
import com.example.feature.collection.AddReminderDialog
import kotlinx.coroutines.launch

@Composable
fun SpeciesDetailScreen(
    repository: NatureLensRepository,
    species: SpeciesInfo?,
    record: IdentificationRecord?,
    collections: List<UserCollection>,
    assignedCollectionIds: Set<String>,
    onlineEnrichmentEnabled: Boolean,
    onBack: () -> Unit,
    onDeleted: () -> Unit
) {
    val scope = rememberCoroutineScope()
    var liveSpecies by remember(species) { mutableStateOf(species) }
    var noteDraft by remember(record?.id) { mutableStateOf(record?.userNote ?: "") }
    var fetchingPublic by remember { mutableStateOf(false) }
    var fetchError by remember { mutableStateOf<String?>(null) }
    var showGroupsDialog by remember { mutableStateOf(false) }
    var showReminderDialog by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }
    var localBookmarkFeedback by remember { mutableStateOf(false) }

    val kingdom = liveSpecies?.kingdom ?: record?.kingdom ?: Kingdom.PLANT
    val displayCommon = liveSpecies?.commonName ?: record?.commonName ?: "Unknown Specimen"
    val displaySci = liveSpecies?.scientificName ?: record?.scientificName ?: ""

    LaunchedEffect(displaySci) {
        if (liveSpecies == null && displaySci.isNotBlank() && !displaySci.startsWith("Unconfirmed")) {
            liveSpecies = repository.getSpecies(displaySci)
        }
    }

    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
        ) {
            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("detail_back_button")) {
                    Icon(Icons.AutoMirrored.Outlined.ArrowBack, contentDescription = stringResource(R.string.back_cd))
                }
                Row {
                    if (record != null) {
                        IconButton(
                            onClick = { scope.launch { repository.setFavorite(record.id, !record.isFavorite) } },
                            modifier = Modifier.testTag("detail_favorite_button")
                        ) {
                            Icon(
                                if (record.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (record.isFavorite) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = {
                                scope.launch { repository.setSaved(record.id, !record.isSavedToCollection) }
                            },
                            modifier = Modifier.testTag("detail_save_button")
                        ) {
                            Icon(
                                if (record.isSavedToCollection) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Save to collection",
                                tint = if (record.isSavedToCollection) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                        IconButton(
                            onClick = { confirmDelete = true },
                            modifier = Modifier.testTag("detail_delete_button")
                        ) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = stringResource(R.string.action_delete)
                            )
                        }
                    } else if (liveSpecies != null) {
                        IconButton(
                            onClick = {
                                scope.launch {
                                    repository.bookmarkSpeciesToCollection(liveSpecies!!)
                                    localBookmarkFeedback = true
                                }
                            },
                            modifier = Modifier.testTag("detail_bookmark_species_button")
                        ) {
                            Icon(
                                if (localBookmarkFeedback) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Save species to collection",
                                tint = if (localBookmarkFeedback) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurface
                            )
                        }
                    }
                }
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                SpeciesImage(
                    localPhotoPath = record?.localPhotoPath,
                    imageUrl = liveSpecies?.imageUrl,
                    drawableKey = liveSpecies?.drawableKey,
                    kingdom = kingdom,
                    contentDescription = displayCommon,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(250.dp)
                        .clip(RoundedCornerShape(24.dp))
                )

                // Title block
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (record != null) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            ConfidenceBadge(
                                tier = record.confidenceTier,
                                scorePercent = (record.confidenceScore * 100).toInt().takeIf { it > 0 }
                            )
                            Text(
                                text = formatRelativeDate(record.createdAtEpochMs),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    } else {
                        Text(
                            text = (liveSpecies?.category?.label ?: kingdom.label).uppercase(),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                    Text(
                        text = displayCommon,
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (displaySci.isNotBlank() && !displaySci.startsWith("Unconfirmed")) {
                        Text(
                            text = displaySci,
                            style = MaterialTheme.typography.bodyLarge.copy(fontStyle = FontStyle.Italic),
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    liveSpecies?.otherNames?.takeIf { it.isNotEmpty() }?.let { names ->
                        Text(
                            text = "Also known as: ${names.joinToString(", ")}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                // Safety banners
                if (kingdom == Kingdom.INSECT) {
                    SafetyBanner(
                        title = "Safety Guidance",
                        body = liveSpecies?.safetyGuidance ?: stringResource(R.string.safety_insect_banner),
                        level = liveSpecies?.safetyLevel?.takeIf {
                            it == SafetyLevel.WARNING || it == SafetyLevel.CAUTION
                        } ?: SafetyLevel.CAUTION
                    )
                } else if (liveSpecies?.toxicityNote != null &&
                    (liveSpecies?.safetyLevel == SafetyLevel.WARNING || liveSpecies?.safetyLevel == SafetyLevel.CAUTION)
                ) {
                    SafetyBanner(
                        title = stringResource(R.string.safety_toxicity_title),
                        body = liveSpecies!!.toxicityNote!!,
                        level = liveSpecies!!.safetyLevel
                    )
                }

                // Model Prediction section (kept explicitly separate from verified reference!)
                if (record != null) {
                    DetailSectionTitle(stringResource(R.string.section_prediction))
                    GroupedCard {
                        InfoRow("Source model", record.modelName)
                        HairlineDivider(insetStart = false)
                        InfoRow("Category", record.kingdom.label)
                        HairlineDivider(insetStart = false)
                        InfoRow(
                            "Confidence",
                            "${(record.confidenceScore * 100).toInt()}% (${record.confidenceTier.label})"
                        )
                    }
                }

                // Reference Overview
                val sp = liveSpecies
                if (sp != null) {
                    DetailSectionTitle(stringResource(R.string.section_reference))
                    GroupedCard {
                        if (!sp.summary.isNullOrBlank()) {
                            Text(
                                text = sp.summary,
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.padding(16.dp)
                            )
                            HairlineDivider(insetStart = false)
                        }
                        InfoRow("Family", sp.family ?: stringResource(R.string.info_unavailable))
                        HairlineDivider(insetStart = false)
                        if (kingdom == Kingdom.PLANT) {
                            InfoRow("Plant type", sp.plantType ?: stringResource(R.string.info_unavailable))
                        } else {
                            InfoRow("Classification", sp.classification ?: stringResource(R.string.info_unavailable))
                        }
                        HairlineDivider(insetStart = false)
                        InfoRow("Native region", sp.nativeRegion ?: stringResource(R.string.info_unavailable))
                        HairlineDivider(insetStart = false)
                        InfoRow("Habitat", sp.habitat ?: stringResource(R.string.info_unavailable))
                    }

                    if (kingdom == Kingdom.PLANT) {
                        DetailSectionTitle(stringResource(R.string.section_care))
                        GroupedCard {
                            InfoRow("Sunlight", sp.sunlight ?: stringResource(R.string.info_unavailable))
                            HairlineDivider(insetStart = false)
                            InfoRow("Watering", sp.watering ?: stringResource(R.string.info_unavailable))
                            HairlineDivider(insetStart = false)
                            InfoRow("Soil", sp.soil ?: stringResource(R.string.info_unavailable))
                            HairlineDivider(insetStart = false)
                            InfoRow("Growth", sp.growthInfo ?: stringResource(R.string.info_unavailable))
                            HairlineDivider(insetStart = false)
                            InfoRow("Seasonality", sp.seasonality ?: stringResource(R.string.info_unavailable))
                            HairlineDivider(insetStart = false)
                            InfoRow("Toxicity", sp.toxicityNote ?: stringResource(R.string.info_unavailable))
                        }
                        Text(
                            text = stringResource(R.string.safety_disease_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    } else {
                        DetailSectionTitle(stringResource(R.string.section_ecology))
                        GroupedCard {
                            InfoRow("Diet", sp.diet ?: stringResource(R.string.info_unavailable))
                            HairlineDivider(insetStart = false)
                            InfoRow("Ecological role", sp.ecologicalRole ?: stringResource(R.string.info_unavailable))
                            HairlineDivider(insetStart = false)
                            InfoRow("Life cycle", sp.lifeCycle ?: stringResource(R.string.info_unavailable))
                            HairlineDivider(insetStart = false)
                            InfoRow("Plant impact", sp.plantImpact ?: stringResource(R.string.info_unavailable))
                        }
                    }
                } else {
                    GroupedCard {
                        Text(
                            text = "Detailed botanical or insect notes for this species are not bundled offline. Enable Optional Public Lookups in Settings to fetch public Wikipedia & GBIF text using the species name only (never sends your photo).",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }

                // Optional Manual Public Reference Lookup button
                if (onlineEnrichmentEnabled && displaySci.isNotBlank() && !displaySci.startsWith("Unconfirmed")) {
                    OutlinedButton(
                        onClick = {
                            fetchingPublic = true
                            fetchError = null
                            scope.launch {
                                repository.enrichSpeciesFromPublicSources(displaySci)
                                    .onSuccess { liveSpecies = it }
                                    .onFailure { fetchError = "Could not fetch public summary right now." }
                                fetchingPublic = false
                            }
                        },
                        enabled = !fetchingPublic,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("detail_fetch_public_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (fetchingPublic) {
                            CircularProgressIndicator(Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Public, null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.identify_lookup_online))
                    }
                    fetchError?.let {
                        Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }

                // Record actions: notes, groups, reminders
                if (record != null) {
                    DetailSectionTitle(stringResource(R.string.section_notes))
                    OutlinedTextField(
                        value = noteDraft,
                        onValueChange = { noteDraft = it },
                        placeholder = { Text("Add location, observation date, or care notes…") },
                        minLines = 3,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("detail_note_input")
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Button(
                            onClick = { scope.launch { repository.updateNote(record.id, noteDraft) } },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_save_note_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Text("Save Note")
                        }
                        OutlinedButton(
                            onClick = { showGroupsDialog = true },
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .testTag("detail_assign_group_button"),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Icon(Icons.Outlined.Folder, null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Groups (${assignedCollectionIds.size})")
                        }
                    }
                }

                if (kingdom == Kingdom.PLANT) {
                    OutlinedButton(
                        onClick = { showReminderDialog = true },
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("detail_add_reminder_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Icon(Icons.Outlined.WaterDrop, null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text(stringResource(R.string.action_add_reminder))
                    }
                }

                // Sources & Attribution
                DetailSectionTitle(stringResource(R.string.section_sources))
                GroupedCard {
                    InfoRow("Reference", liveSpecies?.sourceLabel ?: "On-device AIY model label")
                    if (!liveSpecies?.imageAttribution.isNullOrBlank()) {
                        HairlineDivider(insetStart = false)
                        InfoRow("Photo credit", liveSpecies?.imageAttribution ?: "")
                    }
                    if (!liveSpecies?.imageLicense.isNullOrBlank()) {
                        HairlineDivider(insetStart = false)
                        InfoRow("License", liveSpecies?.imageLicense ?: "")
                    }
                }

                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showGroupsDialog && record != null) {
        AlertDialog(
            onDismissRequest = { showGroupsDialog = false },
            title = { Text("Add to Collections") },
            text = {
                if (collections.isEmpty()) {
                    Text("No custom collections yet. Create one in the Collection tab.")
                } else {
                    Column {
                        collections.forEach { col ->
                            val checked = col.id in assignedCollectionIds
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable {
                                        scope.launch {
                                            repository.toggleItemInCollection(col.id, record.id, !checked)
                                        }
                                    }
                                    .padding(vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Checkbox(
                                    checked = checked,
                                    onCheckedChange = {
                                        scope.launch {
                                            repository.toggleItemInCollection(col.id, record.id, it)
                                        }
                                    }
                                )
                                Text(col.name, style = MaterialTheme.typography.bodyLarge)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { showGroupsDialog = false }) {
                    Text(stringResource(R.string.action_done))
                }
            }
        )
    }

    if (showReminderDialog) {
        AddReminderDialog(
            suggestedPlant = displayCommon,
            onDismiss = { showReminderDialog = false },
            onSave = { plant, task, days, notes ->
                scope.launch {
                    repository.addReminder(plant, record?.id, task, days, notes)
                }
                showReminderDialog = false
            }
        )
    }

    if (confirmDelete && record != null) {
        AlertDialog(
            onDismissRequest = { confirmDelete = false },
            title = { Text("Delete this record?") },
            text = { Text("This removes the identification entry, notes, and its private saved photo.") },
            confirmButton = {
                Button(
                    onClick = {
                        confirmDelete = false
                        scope.launch {
                            repository.deleteRecord(record.id)
                            onDeleted()
                        }
                    }
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmDelete = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}

@Composable
private fun DetailSectionTitle(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleMedium,
        color = MaterialTheme.colorScheme.onBackground
    )
}

@Composable
private fun InfoRow(label: String, value: String) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.Top
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.width(104.dp)
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            modifier = Modifier.weight(1f)
        )
    }
}
