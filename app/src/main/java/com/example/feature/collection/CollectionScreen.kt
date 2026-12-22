package com.example.feature.collection

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Add
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.CheckCircle
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.Download
import androidx.compose.material.icons.outlined.Edit
import androidx.compose.material.icons.outlined.Favorite
import androidx.compose.material.icons.outlined.FavoriteBorder
import androidx.compose.material.icons.outlined.Folder
import androidx.compose.material.icons.outlined.MoreVert
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material.icons.outlined.WaterDrop
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import com.example.R
import com.example.core.data.SeedCatalog
import com.example.core.model.CareReminder
import com.example.core.model.CollectionSort
import com.example.core.model.IdentificationRecord
import com.example.core.model.Kingdom
import com.example.core.model.UserCollection
import com.example.core.ui.EmptyStateView
import com.example.core.ui.GroupedCard
import com.example.core.ui.HairlineDivider
import com.example.core.ui.ScientificSubtitle
import com.example.core.ui.SpeciesImage
import com.example.core.ui.formatRelativeDate

@Composable
fun CollectionScreen(
    savedItems: List<IdentificationRecord>,
    collections: List<UserCollection>,
    reminders: List<CareReminder>,
    selectedCollectionId: String?,
    selectedCollectionItemIds: Set<String>,
    onSelectCollection: (String?) -> Unit,
    onCreateCollection: (String, String) -> Unit,
    onRenameCollection: (String, String, String) -> Unit,
    onDeleteCollection: (String) -> Unit,
    onToggleFavorite: (IdentificationRecord) -> Unit,
    onRemoveFromCollection: (IdentificationRecord) -> Unit,
    onOpenRecord: (String) -> Unit,
    onAddReminder: (String, String, Int, String) -> Unit,
    onToggleReminder: (CareReminder) -> Unit,
    onDeleteReminder: (String) -> Unit,
    onExportJson: () -> Unit,
    onExportCsv: () -> Unit
) {
    val context = LocalContext.current
    var query by remember { mutableStateOf("") }
    var filterKingdom by remember { mutableStateOf<Kingdom?>(null) }
    var onlyFavorites by remember { mutableStateOf(false) }
    var sortMode by remember { mutableStateOf(CollectionSort.DATE_NEWEST) }
    var showMenu by remember { mutableStateOf(false) }
    var showCreateGroupDialog by remember { mutableStateOf(false) }
    var editingGroup by remember { mutableStateOf<UserCollection?>(null) }
    var showAddReminderDialog by remember { mutableStateOf(false) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { /* Scheduled reminder proceeds gracefully; notification respects OS permission */ }

    val visibleItems = remember(
        savedItems, query, filterKingdom, onlyFavorites, sortMode, selectedCollectionId, selectedCollectionItemIds
    ) {
        val base = savedItems.filter { item ->
            val groupOk = selectedCollectionId == null || item.id in selectedCollectionItemIds
            val kingdomOk = filterKingdom == null || item.kingdom == filterKingdom
            val favOk = !onlyFavorites || item.isFavorite
            val q = query.trim()
            val textOk = q.isEmpty() ||
                item.commonName.contains(q, true) ||
                item.scientificName.contains(q, true) ||
                item.userNote.contains(q, true)
            groupOk && kingdomOk && favOk && textOk
        }
        when (sortMode) {
            CollectionSort.DATE_NEWEST -> base.sortedByDescending { it.createdAtEpochMs }
            CollectionSort.NAME_ASC -> base.sortedBy { it.commonName.lowercase() }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.collection_title),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row {
                        IconButton(
                            onClick = { showCreateGroupDialog = true },
                            modifier = Modifier.testTag("collection_new_group_button")
                        ) {
                            Icon(Icons.Outlined.Add, contentDescription = stringResource(R.string.collection_new))
                        }
                        IconButton(
                            onClick = { showMenu = true },
                            modifier = Modifier.testTag("collection_menu_button")
                        ) {
                            Icon(Icons.Outlined.MoreVert, contentDescription = "More options")
                            DropdownMenu(expanded = showMenu, onDismissRequest = { showMenu = false }) {
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.collection_export_json)) },
                                    leadingIcon = { Icon(Icons.Outlined.Download, null) },
                                    onClick = {
                                        showMenu = false
                                        onExportJson()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text(stringResource(R.string.collection_export_csv)) },
                                    leadingIcon = { Icon(Icons.Outlined.Download, null) },
                                    onClick = {
                                        showMenu = false
                                        onExportCsv()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (sortMode == CollectionSort.DATE_NEWEST) "Sort: Name A–Z"
                                            else "Sort: Newest"
                                        )
                                    },
                                    onClick = {
                                        showMenu = false
                                        sortMode = if (sortMode == CollectionSort.DATE_NEWEST) {
                                            CollectionSort.NAME_ASC
                                        } else {
                                            CollectionSort.DATE_NEWEST
                                        }
                                    }
                                )
                            }
                        }
                    }
                }

                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.collection_search_hint)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("collection_search_input")
                )
            }
        }

        // Filter chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filterKingdom == null && !onlyFavorites,
                        onClick = {
                            filterKingdom = null
                            onlyFavorites = false
                        },
                        label = { Text("All (${savedItems.size})") }
                    )
                }
                item {
                    FilterChip(
                        selected = onlyFavorites,
                        onClick = { onlyFavorites = !onlyFavorites },
                        label = { Text("Favorites") },
                        leadingIcon = {
                            Icon(
                                if (onlyFavorites) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    )
                }
                items(Kingdom.entries) { k ->
                    FilterChip(
                        selected = filterKingdom == k,
                        onClick = { filterKingdom = if (filterKingdom == k) null else k },
                        label = { Text("${k.label}s") }
                    )
                }
            }
        }

        // Custom collections row
        if (collections.isNotEmpty()) {
            item {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = 20.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Surface(
                            modifier = Modifier.clickable { onSelectCollection(null) },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selectedCollectionId == null) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surface
                            },
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(Icons.Outlined.Folder, null, modifier = Modifier.size(16.dp))
                                Text("All Groups", style = MaterialTheme.typography.labelMedium)
                            }
                        }
                    }
                    items(collections, key = { it.id }) { col ->
                        val selected = selectedCollectionId == col.id
                        Surface(
                            modifier = Modifier.clickable {
                                onSelectCollection(if (selected) null else col.id)
                            },
                            shape = RoundedCornerShape(14.dp),
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer
                            else MaterialTheme.colorScheme.surface,
                            border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                        ) {
                            Row(
                                modifier = Modifier.padding(start = 14.dp, end = 4.dp, top = 4.dp, bottom = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    "${col.name} (${col.itemCount})",
                                    style = MaterialTheme.typography.labelMedium
                                )
                                IconButton(
                                    onClick = { editingGroup = col }
                                ) {
                                    Icon(
                                        Icons.Outlined.Edit,
                                        contentDescription = "Manage ${col.name}",
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Saved items list
        if (visibleItems.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Outlined.BookmarkBorder,
                    title = stringResource(R.string.collection_empty_title),
                    body = stringResource(R.string.collection_empty_body)
                )
            }
        } else {
            items(visibleItems, key = { it.id }) { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("collection_item_${item.id}")
                        .clickable { onOpenRecord(item.id) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        SpeciesImage(
                            localPhotoPath = item.localPhotoPath,
                            imageUrl = null,
                            drawableKey = SeedCatalog.findByScientificName(item.scientificName)?.drawableKey,
                            kingdom = item.kingdom,
                            contentDescription = item.commonName,
                            modifier = Modifier
                                .size(62.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            Text(
                                text = item.commonName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ScientificSubtitle(item.scientificName)
                            if (item.userNote.isNotBlank()) {
                                Text(
                                    text = item.userNote,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            } else {
                                Text(
                                    text = formatRelativeDate(item.createdAtEpochMs),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onToggleFavorite(item) }) {
                            Icon(
                                if (item.isFavorite) Icons.Outlined.Favorite else Icons.Outlined.FavoriteBorder,
                                contentDescription = "Toggle favorite",
                                tint = if (item.isFavorite) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onRemoveFromCollection(item) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Remove from collection",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }

        // Local Plant Care Reminders Section
        item {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.section_reminders),
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    OutlinedButton(
                        onClick = {
                            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
                                ContextCompat.checkSelfPermission(
                                    context,
                                    Manifest.permission.POST_NOTIFICATIONS
                                ) != PackageManager.PERMISSION_GRANTED
                            ) {
                                notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                            }
                            showAddReminderDialog = true
                        },
                        modifier = Modifier.testTag("collection_add_reminder_button"),
                        shape = RoundedCornerShape(12.dp)
                    ) {
                        Icon(Icons.Outlined.WaterDrop, null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(stringResource(R.string.action_add_reminder))
                    }
                }

                if (reminders.isEmpty()) {
                    GroupedCard {
                        Text(
                            text = "Schedule local watering or care checks for your saved plants. Reminders stay strictly on this device.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                } else {
                    GroupedCard {
                        reminders.forEachIndexed { idx, r ->
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onToggleReminder(r) }
                                    .padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(
                                    Icons.Outlined.CheckCircle,
                                    contentDescription = "Mark complete",
                                    tint = if (r.isCompleted) MaterialTheme.colorScheme.primary
                                    else MaterialTheme.colorScheme.outline
                                )
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "${r.taskLabel} · ${r.speciesName}",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = if (r.isCompleted) MaterialTheme.colorScheme.onSurfaceVariant
                                        else MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = if (r.isCompleted) "Completed · Every ${r.intervalDays}d"
                                        else "Due ${formatRelativeDate(r.nextDueEpochMs)} · Every ${r.intervalDays}d",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                IconButton(onClick = { onDeleteReminder(r.id) }) {
                                    Icon(
                                        Icons.Outlined.DeleteOutline,
                                        contentDescription = "Delete reminder",
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                            if (idx < reminders.lastIndex) HairlineDivider()
                        }
                    }
                }
            }
        }
    }

    if (showCreateGroupDialog) {
        GroupEditorDialog(
            title = "New Collection Group",
            initialName = "",
            initialDescription = "",
            onDismiss = { showCreateGroupDialog = false },
            onConfirm = { name, desc ->
                onCreateCollection(name, desc)
                showCreateGroupDialog = false
            }
        )
    }

    editingGroup?.let { group ->
        GroupEditorDialog(
            title = "Edit Collection",
            initialName = group.name,
            initialDescription = group.description,
            onDismiss = { editingGroup = null },
            onDelete = {
                onDeleteCollection(group.id)
                editingGroup = null
            },
            onConfirm = { name, desc ->
                onRenameCollection(group.id, name, desc)
                editingGroup = null
            }
        )
    }

    if (showAddReminderDialog) {
        AddReminderDialog(
            suggestedPlant = savedItems.firstOrNull { it.kingdom == Kingdom.PLANT }?.commonName ?: "",
            onDismiss = { showAddReminderDialog = false },
            onSave = { plant, task, days, notes ->
                onAddReminder(plant, task, days, notes)
                showAddReminderDialog = false
            }
        )
    }
}

@Composable
private fun GroupEditorDialog(
    title: String,
    initialName: String,
    initialDescription: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var name by remember { mutableStateOf(initialName) }
    var description by remember { mutableStateOf(initialDescription) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Description (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, description) },
                enabled = name.trim().isNotEmpty()
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            Row {
                if (onDelete != null) {
                    TextButton(onClick = onDelete) {
                        Text(
                            stringResource(R.string.action_delete),
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
                TextButton(onClick = onDismiss) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        }
    )
}

@Composable
fun AddReminderDialog(
    suggestedPlant: String,
    onDismiss: () -> Unit,
    onSave: (speciesName: String, taskLabel: String, intervalDays: Int, notes: String) -> Unit
) {
    var speciesName by remember { mutableStateOf(suggestedPlant) }
    var taskLabel by remember { mutableStateOf("Water plant") }
    var days by remember { mutableIntStateOf(7) }
    var notes by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("New Care Reminder") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = speciesName,
                    onValueChange = { speciesName = it },
                    label = { Text("Plant name") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = taskLabel,
                    onValueChange = { taskLabel = it },
                    label = { Text("Task") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text("Repeat:", style = MaterialTheme.typography.bodySmall)
                    listOf(3, 7, 14, 30).forEach { opt ->
                        FilterChip(
                            selected = days == opt,
                            onClick = { days = opt },
                            label = { Text("${opt}d") }
                        )
                    }
                }
                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    label = { Text("Sunlight or soil notes (optional)") },
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onSave(speciesName, taskLabel, days, notes) },
                enabled = speciesName.trim().isNotEmpty()
            ) {
                Text(stringResource(R.string.action_save))
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text(stringResource(R.string.action_cancel))
            }
        }
    )
}
