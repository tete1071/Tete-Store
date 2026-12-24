package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Radio
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.material.icons.rounded.Bedtime
import com.example.R
import com.example.data.local.EqualizerPreset
import com.example.data.radio.RadioRepository
import com.example.data.radio.RadioStation
import com.example.data.radio.countryFlag
import com.example.data.radio.countryFlagFor
import com.example.data.radio.countryWithFlag
import com.example.media.M3uTargetMode
import com.example.ui.M3uImportUiState
import com.example.ui.components.M3uImportDialog
import com.example.ui.theme.LocalCockpitAccents
import java.util.Locale

@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun WorldRadioScreen(
    stations: List<RadioStation>,
    selectedStationId: String,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackError: String?,
    equalizerPreset: EqualizerPreset = EqualizerPreset.NORMAL,
    sleepTimerRemainingSec: Int? = null,
    isFullscreen: Boolean = false,
    m3uImportState: M3uImportUiState = M3uImportUiState.Idle,
    onFullscreenChange: (Boolean) -> Unit = {},
    onSelectEqualizer: (EqualizerPreset) -> Unit = {},
    onSelectSleepTimer: (Int?) -> Unit = {},
    onConnectController: () -> Unit,
    onSelectStation: (RadioStation) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextStation: (List<RadioStation>) -> Unit,
    onPrevStation: (List<RadioStation>) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onAddCustomStation: (name: String, category: String, country: String, url: String) -> Unit,
    onRemoveCustomStation: (String) -> Unit,
    onImportM3uUrl: (url: String, mode: M3uTargetMode) -> Unit = { _, _ -> },
    onImportM3uContent: (rawText: String, mode: M3uTargetMode) -> Unit = { _, _ -> },
    onClearCustomStations: () -> Unit = {},
    onClearM3uState: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val allLabel = stringResource(R.string.radio_all_categories)
    val favLabel = "Favoriler"

    var selectedCategory by rememberSaveable { mutableStateOf(allLabel) }
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showM3uDialog by rememberSaveable { mutableStateOf(false) }
    val customStationsCount = remember(stations) { stations.count { it.isCustom } }

    LaunchedEffect(Unit) {
        onConnectController()
    }

    val countryCounts by remember(stations) {
        derivedStateOf {
            stations.groupingBy { it.country.trim().ifBlank { "Diğer" } }
                .eachCount()
                .entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, Int>> { it.key.equals("Türkiye", ignoreCase = true) }
                        .thenByDescending { it.value }
                        .thenBy { it.key }
                )
                .map { it.key to it.value }
        }
    }
    val favoriteCount by remember(stations) {
        derivedStateOf { stations.count { it.isFavorite } }
    }

    val categories by remember(countryCounts, allLabel) {
        derivedStateOf {
            listOf(allLabel, favLabel) + countryCounts.map { it.first }
        }
    }

    val countryCountMap by remember(countryCounts) {
        derivedStateOf { countryCounts.toMap() }
    }

    val filteredStations by remember(stations, selectedCategory, searchQuery, allLabel) {
        derivedStateOf {
            val q = searchQuery.trim().lowercase()
            stations.filter { station ->
                val normalizedCountry = station.country.trim().ifBlank { "Diğer" }
                val matchesCat = when (selectedCategory) {
                    allLabel -> true
                    favLabel -> station.isFavorite
                    else -> normalizedCountry == selectedCategory
                }
                val matchesQuery = q.isEmpty() ||
                    station.name.lowercase().contains(q) ||
                    station.country.lowercase().contains(q) ||
                    station.genre.lowercase().contains(q) ||
                    station.category.lowercase().contains(q)
                matchesCat && matchesQuery
            }
        }
    }

    val groupedStations by remember(filteredStations) {
        derivedStateOf {
            filteredStations
                .groupBy { it.country.trim().ifBlank { "Diğer" } }
                .entries
                .sortedWith(
                    compareByDescending<Map.Entry<String, List<RadioStation>>> { it.key.equals("Türkiye", ignoreCase = true) }
                        .thenByDescending { it.value.size }
                        .thenBy { it.key }
                )
                .associate { it.key to it.value }
        }
    }

    val activeStation = stations.firstOrNull { it.id == selectedStationId } ?: stations.firstOrNull()

    if (isFullscreen) {
        BackHandler { onFullscreenChange(false) }
        FullScreenRadioPlayer(
            activeStation = activeStation,
            categories = categories,
            allLabel = allLabel,
            favLabel = favLabel,
            totalCount = stations.size,
            favoriteCount = favoriteCount,
            countryCountMap = countryCountMap,
            selectedCategory = selectedCategory,
            filteredStations = filteredStations,
            isPlaying = isPlaying,
            isBuffering = isBuffering,
            playbackError = playbackError,
            onSelectCategory = { selectedCategory = it },
            onSelectStation = onSelectStation,
            onTogglePlayPause = onTogglePlayPause,
            onNextStation = { onNextStation(filteredStations) },
            onPrevStation = { onPrevStation(filteredStations) },
            onExitFullscreen = { onFullscreenChange(false) },
            modifier = modifier
        )
        return
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Header
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Public,
                        contentDescription = null,
                        tint = accents.cyan,
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = stringResource(R.string.radio_title),
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = { onFullscreenChange(true) },
                        modifier = Modifier.testTag("radio_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = stringResource(R.string.tv_fullscreen),
                            tint = accents.cyan
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            onClearM3uState()
                            showM3uDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("radio_import_m3u_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.m3u_button_label))
                    }

                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("radio_add_station_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.radio_add_station))
                    }
                }
            }

            // Now Playing Cockpit Card
            activeStation?.let { current ->
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(
                        1.dp,
                        if (isPlaying) accents.emerald else accents.cardBorder
                    ),
                    shape = MaterialTheme.shapes.medium
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(
                                Brush.horizontalGradient(
                                    colors = listOf(
                                        accents.cyan.copy(alpha = 0.14f),
                                        MaterialTheme.colorScheme.surface
                                    )
                                )
                            )
                            .padding(16.dp)
                    ) {
                        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Surface(
                                    color = when {
                                        playbackError != null -> accents.coral
                                        isPlaying -> accents.emerald
                                        isBuffering -> accents.amber
                                        else -> MaterialTheme.colorScheme.surfaceVariant
                                    },
                                    shape = CircleShape
                                ) {
                                    Row(
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
                                            contentDescription = null,
                                            tint = if (isPlaying || playbackError != null || isBuffering) Color.Black else MaterialTheme.colorScheme.onSurface,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Text(
                                            text = when {
                                                playbackError != null -> "BAĞLANTI HATASI"
                                                isBuffering -> "BAĞLANIYOR..."
                                                isPlaying -> "CANLI YAYIN"
                                                else -> "HAZIR"
                                            },
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = if (isPlaying || playbackError != null || isBuffering) Color.Black else MaterialTheme.colorScheme.onSurface
                                        )
                                    }
                                }

                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "${current.countryWithFlag} • ${current.genre}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = current.name,
                                        style = MaterialTheme.typography.titleLarge,
                                        fontWeight = FontWeight.Bold,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = current.genre,
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }

                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    IconButton(
                                        onClick = { onPrevStation(filteredStations) },
                                        modifier = Modifier.testTag("radio_prev_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipPrevious,
                                            contentDescription = "Önceki istasyon"
                                        )
                                    }

                                    FilledIconButton(
                                        onClick = onTogglePlayPause,
                                        colors = IconButtonDefaults.filledIconButtonColors(
                                            containerColor = accents.cyan,
                                            contentColor = Color(0xFF042229)
                                        ),
                                        modifier = Modifier
                                            .size(50.dp)
                                            .testTag("radio_play_pause_button")
                                    ) {
                                        if (isBuffering) {
                                            CircularProgressIndicator(
                                                color = Color(0xFF042229),
                                                strokeWidth = 2.5.dp,
                                                modifier = Modifier.size(22.dp)
                                            )
                                        } else {
                                            Icon(
                                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                                contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                                                modifier = Modifier.size(28.dp)
                                            )
                                        }
                                    }

                                    IconButton(
                                        onClick = { onNextStation(filteredStations) },
                                        modifier = Modifier.testTag("radio_next_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.SkipNext,
                                            contentDescription = "Sonraki istasyon"
                                        )
                                    }
                                }
                            }

                            playbackError?.let { errorMsg ->
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Text(
                                        text = errorMsg,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = accents.coral,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    TextButton(
                                        onClick = { onSelectStation(current) },
                                        colors = ButtonDefaults.textButtonColors(contentColor = accents.cyan),
                                        modifier = Modifier.testTag("radio_retry_button")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.Refresh,
                                            contentDescription = null,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(stringResource(R.string.tv_retry))
                                    }
                                }
                            }

                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                item {
                                    val timerLabel = if (sleepTimerRemainingSec != null && sleepTimerRemainingSec > 0) {
                                        val m = sleepTimerRemainingSec / 60
                                        val s = sleepTimerRemainingSec % 60
                                        String.format(Locale.US, "Uyku %02d:%02d", m, s)
                                    } else "Uyku Zamanlayıcı"
                                    FilterChip(
                                        selected = sleepTimerRemainingSec != null && sleepTimerRemainingSec > 0,
                                        onClick = {
                                            val nextMin = when {
                                                sleepTimerRemainingSec == null -> 15
                                                sleepTimerRemainingSec <= 15 * 60 -> 30
                                                sleepTimerRemainingSec <= 30 * 60 -> 60
                                                else -> null
                                            }
                                            onSelectSleepTimer(nextMin)
                                        },
                                        leadingIcon = {
                                            Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                                        },
                                        label = { Text(timerLabel) }
                                    )
                                }
                                items(EqualizerPreset.entries) { preset ->
                                    FilterChip(
                                        selected = equalizerPreset == preset,
                                        onClick = { onSelectEqualizer(preset) },
                                        label = { Text(preset.label) }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Search Input
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                placeholder = { Text(stringResource(R.string.radio_search_hint)) },
                leadingIcon = {
                    Icon(imageVector = Icons.Rounded.Search, contentDescription = null)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(
                                imageVector = Icons.Rounded.Clear,
                                contentDescription = "Aramayı temizle"
                            )
                        }
                    }
                },
                singleLine = true,
                shape = MaterialTheme.shapes.medium,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("radio_search_input")
            )

            // Country Filter Chips
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(categories, key = { it }) { category ->
                    val isSelected = selectedCategory == category
                    val chipText = when (category) {
                        allLabel -> "🌍 $allLabel (${stations.size})"
                        favLabel -> "⭐ $favLabel ($favoriteCount)"
                        else -> "${countryFlagFor(category)} $category (${countryCountMap[category] ?: 0})"
                    }
                    FilterChip(
                        selected = isSelected,
                        onClick = { selectedCategory = category },
                        label = { Text(chipText, maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accents.cyan.copy(alpha = 0.22f),
                            selectedLabelColor = accents.cyan
                        ),
                        modifier = Modifier.testTag("radio_category_chip_$category")
                    )
                }
            }

            // Categorized Stations List
            if (filteredStations.isEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Radio,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(40.dp)
                        )
                        Text(
                            text = "Eşleşen radyo istasyonu bulunamadı.",
                            style = MaterialTheme.typography.bodyLarge,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.weight(1f),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    groupedStations.forEach { (countryName, countryStations) ->
                        item(key = "header_$countryName") {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(top = 6.dp, bottom = 2.dp),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "${countryFlagFor(countryName)} $countryName",
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.Bold,
                                    color = accents.cyan
                                )
                                Surface(
                                    color = MaterialTheme.colorScheme.surfaceVariant,
                                    shape = CircleShape
                                ) {
                                    Text(
                                        text = "${countryStations.size} istasyon",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                            }
                        }

                        items(countryStations, key = { it.id }) { station ->
                            val isSelected = station.id == activeStation?.id
                            val isActivePlaying = isSelected && isPlaying
                            Card(
                                onClick = { onSelectStation(station) },
                                colors = CardDefaults.cardColors(
                                    containerColor = if (isSelected) {
                                        MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.42f)
                                    } else {
                                        MaterialTheme.colorScheme.surface
                                    }
                                ),
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) accents.cyan else accents.cardBorder
                                ),
                                shape = MaterialTheme.shapes.medium,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("radio_station_card_${station.id}")
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Box(
                                        contentAlignment = Alignment.Center,
                                        modifier = Modifier.size(32.dp)
                                    ) {
                                        if (isActivePlaying) {
                                            Icon(
                                                imageVector = Icons.Rounded.GraphicEq,
                                                contentDescription = null,
                                                tint = accents.emerald,
                                                modifier = Modifier.size(24.dp)
                                            )
                                        } else {
                                            Text(
                                                text = station.countryFlag,
                                                fontSize = 22.sp
                                            )
                                        }
                                    }
                                    Spacer(modifier = Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = station.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${station.countryWithFlag} • ${station.genre}",
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                    IconButton(
                                        onClick = { onToggleFavorite(station.id) },
                                        modifier = Modifier.testTag("radio_favorite_button_${station.id}")
                                    ) {
                                        Icon(
                                            imageVector = if (station.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                            contentDescription = if (station.isFavorite) "Favoriden çıkar" else "Favoriye ekle",
                                            tint = if (station.isFavorite) accents.amber else MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (station.isCustom) {
                                        IconButton(
                                            onClick = { onRemoveCustomStation(station.id) },
                                            modifier = Modifier.testTag("radio_delete_station_${station.id}")
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.DeleteOutline,
                                                contentDescription = "Radyoyu sil",
                                                tint = accents.coral
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var nameInput by remember { mutableStateOf("") }
        var categoryInput by remember { mutableStateOf(RadioRepository.CAT_CUSTOM) }
        var countryInput by remember { mutableStateOf("Türkiye") }
        var urlInput by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.radio_add_station)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(stringResource(R.string.radio_station_name_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("radio_add_name_input")
                    )
                    OutlinedTextField(
                        value = categoryInput,
                        onValueChange = { categoryInput = it },
                        label = { Text("Kategori") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = countryInput,
                        onValueChange = { countryInput = it },
                        label = { Text(stringResource(R.string.radio_station_country_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text(stringResource(R.string.radio_station_url_hint)) },
                        singleLine = true,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("radio_add_url_input")
                    )
                    TextButton(
                        onClick = {
                            showAddDialog = false
                            onClearM3uState()
                            showM3uDialog = true
                        },
                        modifier = Modifier.testTag("radio_switch_to_m3u_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Toplu M3U / M3U8 Liste Ekle")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameInput.isNotBlank() && urlInput.isNotBlank()) {
                            onAddCustomStation(nameInput, categoryInput, countryInput, urlInput)
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("radio_add_save_button")
                ) {
                    Text(stringResource(R.string.tv_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.tv_cancel))
                }
            }
        )
    }

    if (showM3uDialog) {
        M3uImportDialog(
            defaultTargetMode = M3uTargetMode.RADIO_ONLY,
            importState = m3uImportState,
            customCount = customStationsCount,
            customItemsLabel = "Radyoları",
            onImportUrl = onImportM3uUrl,
            onImportContent = onImportM3uContent,
            onClearCustomItems = onClearCustomStations,
            onClearStatus = onClearM3uState,
            onDismiss = { showM3uDialog = false }
        )
    }
}

@Composable
private fun FullScreenRadioPlayer(
    activeStation: RadioStation?,
    categories: List<String>,
    allLabel: String,
    favLabel: String,
    totalCount: Int,
    favoriteCount: Int,
    countryCountMap: Map<String, Int>,
    selectedCategory: String,
    filteredStations: List<RadioStation>,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackError: String?,
    onSelectCategory: (String) -> Unit,
    onSelectStation: (RadioStation) -> Unit,
    onTogglePlayPause: () -> Unit,
    onNextStation: () -> Unit,
    onPrevStation: () -> Unit,
    onExitFullscreen: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    BoxWithConstraints(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.radialGradient(
                    colors = listOf(
                        accents.cyan.copy(alpha = 0.16f),
                        MaterialTheme.colorScheme.background
                    )
                )
            )
            .padding(horizontal = 20.dp, vertical = 16.dp)
    ) {
        val isWide = maxWidth >= 660.dp

        Column(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Surface(
                    color = when {
                        playbackError != null -> accents.coral
                        isPlaying -> accents.emerald
                        isBuffering -> accents.amber
                        else -> MaterialTheme.colorScheme.surfaceVariant
                    },
                    shape = CircleShape
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Radio,
                            contentDescription = null,
                            tint = if (isPlaying || playbackError != null || isBuffering) Color.Black else MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = when {
                                playbackError != null -> "BAĞLANTI HATASI"
                                isBuffering -> "BAĞLANIYOR..."
                                isPlaying -> "CANLI RADYO YAYINI"
                                else -> "RADYO OYNATICI"
                            },
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.Bold,
                            color = if (isPlaying || playbackError != null || isBuffering) Color.Black else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }

                IconButton(
                    onClick = onExitFullscreen,
                    modifier = Modifier.testTag("radio_exit_fullscreen_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FullscreenExit,
                        contentDescription = stringResource(R.string.tv_fullscreen),
                        tint = Color.White
                    )
                }
            }

            // Main center content: Dial + Controls (+ quick list in landscape)
            if (isWide) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(20.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(
                        modifier = Modifier.weight(1f),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        RadioDialDisplay(
                            station = activeStation,
                            isPlaying = isPlaying,
                            isBuffering = isBuffering,
                            playbackError = playbackError,
                            onTogglePlayPause = onTogglePlayPause,
                            onNextStation = onNextStation,
                            onPrevStation = onPrevStation
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .fillMaxSize(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(categories, key = { it }) { cat ->
                                val labelText = when (cat) {
                                    allLabel -> "🌍 $allLabel ($totalCount)"
                                    favLabel -> "⭐ $favLabel ($favoriteCount)"
                                    else -> "${countryFlagFor(cat)} $cat (${countryCountMap[cat] ?: 0})"
                                }
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { onSelectCategory(cat) },
                                    label = { Text(labelText, maxLines = 1) }
                                )
                            }
                        }
                        LazyColumn(
                            verticalArrangement = Arrangement.spacedBy(8.dp),
                            modifier = Modifier.weight(1f)
                        ) {
                            items(filteredStations, key = { it.id }) { st ->
                                val selected = st.id == activeStation?.id
                                Card(
                                    onClick = { onSelectStation(st) },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) accents.cyan else accents.cardBorder
                                    )
                                ) {
                                    Row(
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .padding(horizontal = 14.dp, vertical = 12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        if (selected && isPlaying) {
                                            Icon(
                                                imageVector = Icons.Rounded.GraphicEq,
                                                contentDescription = null,
                                                tint = accents.emerald
                                            )
                                        } else {
                                            Text(
                                                text = st.countryFlag,
                                                fontSize = 20.sp
                                            )
                                        }
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(
                                                text = st.name,
                                                style = MaterialTheme.typography.titleMedium,
                                                fontWeight = FontWeight.Bold,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                            Text(
                                                text = "${st.countryWithFlag} • ${st.genre}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            } else {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.SpaceEvenly
                ) {
                    RadioDialDisplay(
                        station = activeStation,
                        isPlaying = isPlaying,
                        isBuffering = isBuffering,
                        playbackError = playbackError,
                        onTogglePlayPause = onTogglePlayPause,
                        onNextStation = onNextStation,
                        onPrevStation = onPrevStation
                    )

                    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(categories, key = { it }) { cat ->
                                val labelText = when (cat) {
                                    allLabel -> "🌍 $allLabel ($totalCount)"
                                    favLabel -> "⭐ $favLabel ($favoriteCount)"
                                    else -> "${countryFlagFor(cat)} $cat (${countryCountMap[cat] ?: 0})"
                                }
                                FilterChip(
                                    selected = selectedCategory == cat,
                                    onClick = { onSelectCategory(cat) },
                                    label = { Text(labelText, maxLines = 1) }
                                )
                            }
                        }
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(filteredStations, key = { it.id }) { st ->
                                val selected = st.id == activeStation?.id
                                Card(
                                    onClick = { onSelectStation(st) },
                                    colors = CardDefaults.cardColors(
                                        containerColor = if (selected) {
                                            MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f)
                                        } else {
                                            MaterialTheme.colorScheme.surface
                                        }
                                    ),
                                    border = BorderStroke(
                                        1.dp,
                                        if (selected) accents.cyan else accents.cardBorder
                                    )
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp)
                                    ) {
                                        Text(
                                            text = st.name,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold
                                        )
                                        Text(
                                            text = st.countryWithFlag,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun RadioDialDisplay(
    station: RadioStation?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackError: String?,
    onTogglePlayPause: () -> Unit,
    onNextStation: () -> Unit,
    onPrevStation: () -> Unit
) {
    val accents = LocalCockpitAccents.current
    Surface(
        shape = CircleShape,
        color = (if (isPlaying) accents.emerald else accents.cyan).copy(alpha = 0.16f),
        border = BorderStroke(2.dp, if (isPlaying) accents.emerald else accents.cyan),
        modifier = Modifier.size(136.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            if (station != null) {
                Text(
                    text = station.countryFlag,
                    fontSize = 56.sp
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.GraphicEq else Icons.Rounded.Public,
                    contentDescription = null,
                    tint = if (isPlaying) accents.emerald else accents.cyan,
                    modifier = Modifier.size(64.dp)
                )
            }
        }
    }

    Column(
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(4.dp)
    ) {
        Text(
            text = station?.name ?: "Dünya Radyoları",
            style = MaterialTheme.typography.headlineMedium,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = station?.let { "${it.countryWithFlag} • ${it.genre}" }.orEmpty(),
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        playbackError?.let {
            Text(
                text = it,
                style = MaterialTheme.typography.bodySmall,
                color = accents.coral
            )
        }
    }

    Row(
        horizontalArrangement = Arrangement.spacedBy(24.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        FilledIconButton(
            onClick = onPrevStation,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.size(58.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Önceki istasyon",
                modifier = Modifier.size(30.dp)
            )
        }

        FilledIconButton(
            onClick = onTogglePlayPause,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = accents.cyan,
                contentColor = Color(0xFF042229)
            ),
            modifier = Modifier.size(76.dp)
        ) {
            if (isBuffering) {
                CircularProgressIndicator(
                    color = Color(0xFF042229),
                    strokeWidth = 3.dp,
                    modifier = Modifier.size(30.dp)
                )
            } else {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Duraklat" else "Oynat",
                    modifier = Modifier.size(38.dp)
                )
            }
        }

        FilledIconButton(
            onClick = onNextStation,
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.surfaceVariant
            ),
            modifier = Modifier.size(58.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Sonraki istasyon",
                modifier = Modifier.size(30.dp)
            )
        }
    }
}

