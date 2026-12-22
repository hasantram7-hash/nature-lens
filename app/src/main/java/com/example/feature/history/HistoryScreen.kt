package com.example.feature.history

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bookmark
import androidx.compose.material.icons.outlined.BookmarkBorder
import androidx.compose.material.icons.outlined.DeleteOutline
import androidx.compose.material.icons.outlined.DeleteSweep
import androidx.compose.material.icons.outlined.History
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.data.SeedCatalog
import com.example.core.model.HistorySort
import com.example.core.model.IdentificationRecord
import com.example.core.model.Kingdom
import com.example.core.ui.ConfidenceBadge
import com.example.core.ui.EmptyStateView
import com.example.core.ui.ScientificSubtitle
import com.example.core.ui.SpeciesImage
import com.example.core.ui.formatRelativeDate

@Composable
fun HistoryScreen(
    records: List<IdentificationRecord>,
    onOpenRecord: (String) -> Unit,
    onToggleSave: (IdentificationRecord) -> Unit,
    onDeleteRecord: (IdentificationRecord) -> Unit,
    onClearUnsavedHistory: () -> Unit
) {
    var query by remember { mutableStateOf("") }
    var filterKingdom by remember { mutableStateOf<Kingdom?>(null) }
    var sortMode by remember { mutableStateOf(HistorySort.NEWEST) }
    var confirmClear by remember { mutableStateOf(false) }

    val filtered = remember(records, query, filterKingdom, sortMode) {
        val base = records.filter { item ->
            val kOk = filterKingdom == null || item.kingdom == filterKingdom
            val q = query.trim()
            val tOk = q.isEmpty() ||
                item.commonName.contains(q, true) ||
                item.scientificName.contains(q, true)
            kOk && tOk
        }
        when (sortMode) {
            HistorySort.NEWEST -> base.sortedByDescending { it.createdAtEpochMs }
            HistorySort.OLDEST -> base.sortedBy { it.createdAtEpochMs }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(top = 16.dp, bottom = 32.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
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
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = stringResource(R.string.history_title),
                        style = MaterialTheme.typography.displayLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    if (records.any { !it.isSavedToCollection }) {
                        IconButton(
                            onClick = { confirmClear = true },
                            modifier = Modifier.testTag("history_clear_button")
                        ) {
                            Icon(
                                Icons.Outlined.DeleteSweep,
                                contentDescription = stringResource(R.string.history_clear_all)
                            )
                        }
                    }
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(stringResource(R.string.history_search_hint)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("history_search_input")
                )
            }
        }

        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = filterKingdom == null,
                        onClick = { filterKingdom = null },
                        label = { Text("All") }
                    )
                }
                items(Kingdom.entries) { k ->
                    FilterChip(
                        selected = filterKingdom == k,
                        onClick = { filterKingdom = if (filterKingdom == k) null else k },
                        label = { Text("${k.label}s") }
                    )
                }
                item {
                    FilterChip(
                        selected = sortMode == HistorySort.OLDEST,
                        onClick = {
                            sortMode = if (sortMode == HistorySort.NEWEST) HistorySort.OLDEST else HistorySort.NEWEST
                        },
                        label = { Text("Sort: ${sortMode.label}") }
                    )
                }
            }
        }

        if (filtered.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Outlined.History,
                    title = stringResource(R.string.history_empty_title),
                    body = stringResource(R.string.history_empty_body)
                )
            }
        } else {
            items(filtered, key = { it.id }) { item ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("history_item_${item.id}")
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
                                .size(64.dp)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = item.commonName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ScientificSubtitle(item.scientificName)
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                ConfidenceBadge(
                                    tier = item.confidenceTier,
                                    scorePercent = (item.confidenceScore * 100).toInt().takeIf { it > 0 }
                                )
                                Text(
                                    text = formatRelativeDate(item.createdAtEpochMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        IconButton(onClick = { onToggleSave(item) }) {
                            Icon(
                                if (item.isSavedToCollection) Icons.Outlined.Bookmark else Icons.Outlined.BookmarkBorder,
                                contentDescription = "Save to collection",
                                tint = if (item.isSavedToCollection) MaterialTheme.colorScheme.primary
                                else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        IconButton(onClick = { onDeleteRecord(item) }) {
                            Icon(
                                Icons.Outlined.DeleteOutline,
                                contentDescription = "Delete history item",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }
        }
    }

    if (confirmClear) {
        AlertDialog(
            onDismissRequest = { confirmClear = false },
            title = { Text("Clear unsaved history?") },
            text = {
                Text("Unsaved scans and their temporary photos will be deleted. Items saved in My Collection are kept safe.")
            },
            confirmButton = {
                Button(
                    onClick = {
                        confirmClear = false
                        onClearUnsavedHistory()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                ) {
                    Text(stringResource(R.string.action_delete))
                }
            },
            dismissButton = {
                TextButton(onClick = { confirmClear = false }) {
                    Text(stringResource(R.string.action_cancel))
                }
            }
        )
    }
}
