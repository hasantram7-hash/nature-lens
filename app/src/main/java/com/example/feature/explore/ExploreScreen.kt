package com.example.feature.explore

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
import androidx.compose.material.icons.outlined.CloudOff
import androidx.compose.material.icons.outlined.Public
import androidx.compose.material.icons.outlined.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.core.model.Kingdom
import com.example.core.model.PublicSpeciesLookupResult
import com.example.core.model.SpeciesCategory
import com.example.core.model.SpeciesInfo
import com.example.core.ui.EmptyStateView
import com.example.core.ui.GroupedCard
import com.example.core.ui.HairlineDivider
import com.example.core.ui.ScientificSubtitle
import com.example.core.ui.SpeciesImage
import kotlinx.coroutines.launch

@Composable
fun ExploreScreen(
    allSpecies: List<SpeciesInfo>,
    onlineEnrichmentEnabled: Boolean,
    onSearchGbif: suspend (String) -> Result<List<PublicSpeciesLookupResult>>,
    onOpenSpecies: (SpeciesInfo) -> Unit
) {
    var query by remember { mutableStateOf("") }
    var selectedCategory by remember { mutableStateOf<SpeciesCategory?>(null) }
    var gbifResults by remember { mutableStateOf<List<PublicSpeciesLookupResult>>(emptyList()) }
    var gbifLoading by remember { mutableStateOf(false) }
    var gbifError by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    val filtered = remember(allSpecies, query, selectedCategory) {
        allSpecies.filter { species ->
            val catOk = selectedCategory == null || species.category == selectedCategory
            val q = query.trim()
            val textOk = q.isEmpty() ||
                species.commonName.contains(q, ignoreCase = true) ||
                species.scientificName.contains(q, ignoreCase = true) ||
                (species.family?.contains(q, ignoreCase = true) == true) ||
                species.category.label.contains(q, ignoreCase = true)
            catOk && textOk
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
                Text(
                    text = stringResource(R.string.explore_title),
                    style = MaterialTheme.typography.displayLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                OutlinedTextField(
                    value = query,
                    onValueChange = {
                        query = it
                        gbifError = null
                        if (it.isBlank()) gbifResults = emptyList()
                    },
                    placeholder = { Text(stringResource(R.string.explore_search_hint)) },
                    leadingIcon = { Icon(Icons.Outlined.Search, contentDescription = null) },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("explore_search_input")
                )
            }
        }

        // 10 Category Filter Chips
        item {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 20.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                item {
                    FilterChip(
                        selected = selectedCategory == null,
                        onClick = { selectedCategory = null },
                        label = { Text("All") },
                        modifier = Modifier.testTag("explore_cat_all")
                    )
                }
                items(SpeciesCategory.entries) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = if (selectedCategory == cat) null else cat },
                        label = { Text(cat.label) },
                        modifier = Modifier.testTag("explore_cat_${cat.name.lowercase()}")
                    )
                }
            }
        }

        // Optional Live GBIF Lookup (strictly opt-in, text-only, zero photos uploaded)
        if (onlineEnrichmentEnabled && query.trim().length >= 3) {
            item {
                Column(
                    modifier = Modifier.padding(horizontal = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            gbifLoading = true
                            gbifError = null
                            scope.launch {
                                onSearchGbif(query.trim())
                                    .onSuccess { gbifResults = it }
                                    .onFailure { gbifError = "Could not reach GBIF right now. Check connection." }
                                gbifLoading = false
                            }
                        },
                        enabled = !gbifLoading,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("explore_gbif_button"),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        if (gbifLoading) {
                            CircularProgressIndicator(modifier = Modifier.size(16.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.Outlined.Public, contentDescription = null, modifier = Modifier.size(18.dp))
                        }
                        Spacer(Modifier.width(8.dp))
                        Text("Search GBIF Backbone Taxonomy for \"${query.trim()}\"")
                    }
                    gbifError?.let {
                        Text(
                            text = it,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        } else if (!onlineEnrichmentEnabled) {
            item {
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp),
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerLow
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            Icons.Outlined.CloudOff,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = stringResource(R.string.explore_offline_note),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            }
        }

        // Bundled verified species list
        if (filtered.isEmpty() && gbifResults.isEmpty()) {
            item {
                EmptyStateView(
                    icon = Icons.Outlined.Search,
                    title = "No matching species",
                    body = "Try another name or enable Optional Public Lookups in Settings to search GBIF."
                )
            }
        } else {
            items(filtered, key = { it.scientificName }) { species ->
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 20.dp)
                        .testTag("explore_species_${species.scientificName.lowercase().replace(' ', '_')}")
                        .clickable { onOpenSpecies(species) },
                    shape = RoundedCornerShape(18.dp),
                    color = MaterialTheme.colorScheme.surface,
                    border = BorderStroke(0.75.dp, MaterialTheme.colorScheme.outlineVariant)
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        SpeciesImage(
                            localPhotoPath = null,
                            imageUrl = species.imageUrl,
                            drawableKey = species.drawableKey,
                            kingdom = species.kingdom,
                            contentDescription = species.commonName,
                            modifier = Modifier
                                .size(72.dp)
                                .clip(RoundedCornerShape(14.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Text(
                                text = species.category.label.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                            Text(
                                text = species.commonName,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            ScientificSubtitle(species.scientificName)
                            species.family?.let {
                                Text(
                                    text = "Family $it",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }

        // Live GBIF Results section
        if (gbifResults.isNotEmpty()) {
            item {
                Text(
                    text = "GBIF Taxonomy Results (Live)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.padding(horizontal = 20.dp, vertical = 4.dp)
                )
            }
            item {
                GroupedCard(modifier = Modifier.padding(horizontal = 20.dp)) {
                    gbifResults.forEachIndexed { idx, hit ->
                        val isInsect = hit.kingdom.equals("Animalia", true)
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onOpenSpecies(
                                        SpeciesInfo(
                                            scientificName = hit.scientificName,
                                            commonName = hit.commonName ?: hit.scientificName,
                                            kingdom = if (isInsect) Kingdom.INSECT else Kingdom.PLANT,
                                            family = hit.family,
                                            category = if (isInsect) SpeciesCategory.COMMON_INSECTS else SpeciesCategory.OUTDOOR_PLANTS,
                                            classification = hit.order?.let { "Order $it" },
                                            sourceLabel = hit.sourceName,
                                            isBundledVerified = false
                                        )
                                    )
                                }
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = hit.commonName ?: hit.scientificName,
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                ScientificSubtitle(hit.scientificName)
                                Text(
                                    text = listOfNotNull(hit.kingdom, hit.family).joinToString(" · "),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        if (idx < gbifResults.lastIndex) HairlineDivider(insetStart = false)
                    }
                }
            }
        }
    }
}
