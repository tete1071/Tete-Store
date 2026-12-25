package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Clear
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.GridView
import androidx.compose.material.icons.rounded.List
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.SortByAlpha
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.EqualizerPreset
import com.example.data.radio.RadioCountry
import com.example.data.radio.RadioRepository
import com.example.data.radio.RadioStation
import com.example.data.radio.countryFlag
import com.example.data.radio.countryWithFlag
import com.example.media.M3uTargetMode
import com.example.ui.M3uImportUiState
import com.example.ui.components.M3uImportDialog
import com.example.ui.components.RadioCountryRowCard
import com.example.ui.components.RadioEmblemHero
import com.example.ui.components.RadioStationDirectoryCard
import com.example.ui.components.formatStationCount
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily
import java.util.Locale

private val GoldAccent = Color(0xFFD8BF8A)
private val ObsidianTop = Color(0xFF0B0C0E)
private val ObsidianBottom = Color(0xFF101114)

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
    countries: List<RadioCountry> = emptyList(),
    isLoadingCountries: Boolean = false,
    countriesError: String? = null,
    selectedCountry: RadioCountry? = null,
    directoryStations: List<RadioStation> = emptyList(),
    isLoadingDirectoryStations: Boolean = false,
    hasMoreDirectoryStations: Boolean = false,
    directoryStationsError: String? = null,
    onLoadCountries: (Boolean) -> Unit = {},
    onSelectCountry: (RadioCountry) -> Unit = {},
    onBackToCountries: () -> Unit = {},
    onLoadMoreStations: () -> Unit = {},
    onSearchDirectory: (query: String, countryCode: String?) -> Unit = { _, _ -> },
    onFullscreenChange: (Boolean) -> Unit = {},
    onSelectEqualizer: (EqualizerPreset) -> Unit = {},
    onSelectSleepTimer: (Int?) -> Unit = {},
    onConnectController: () -> Unit,
    onSelectStation: (RadioStation) -> Unit,
    onSelectStationWithQueue: (RadioStation, List<RadioStation>) -> Unit = { st, _ -> onSelectStation(st) },
    onTogglePlayPause: () -> Unit,
    onNextStation: (List<RadioStation>) -> Unit,
    onPrevStation: (List<RadioStation>) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onToggleFavoriteStation: (RadioStation) -> Unit = { onToggleFavorite(it.id) },
    onAddCustomStation: (name: String, category: String, country: String, url: String) -> Unit,
    onRemoveCustomStation: (String) -> Unit,
    onImportM3uUrl: (url: String, mode: M3uTargetMode) -> Unit = { _, _ -> },
    onImportM3uContent: (rawText: String, mode: M3uTargetMode) -> Unit = { _, _ -> },
    onClearCustomStations: () -> Unit = {},
    onClearM3uState: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    var searchVisible by rememberSaveable { mutableStateOf(false) }
    var searchText by rememberSaveable { mutableStateOf("") }
    var sortAlphabetical by rememberSaveable { mutableStateOf(false) }
    var gridMode by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showM3uDialog by rememberSaveable { mutableStateOf(false) }
    var showAudioOptionsDialog by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(Unit) {
        onConnectController()
        onLoadCountries(false)
    }

    BackHandler(enabled = selectedCountry != null || searchVisible) {
        if (searchVisible) {
            searchVisible = false
            searchText = ""
            if (selectedCountry?.isoCode == RadioCountry.CODE_SEARCH) {
                onBackToCountries()
            } else if (selectedCountry != null) {
                onSearchDirectory("", selectedCountry.isoCode)
            }
        } else {
            onBackToCountries()
        }
    }

    val favoriteCount = remember(stations) { stations.count { it.isFavorite } }
    val customCount = remember(stations) { stations.count { it.isCustom } }

    val activeStation = remember(selectedStationId, directoryStations, stations) {
        directoryStations.firstOrNull { it.id == selectedStationId }
            ?: stations.firstOrNull { it.id == selectedStationId }
            ?: stations.firstOrNull()
    }

    val displayedCountries by remember(countries, searchText, sortAlphabetical, selectedCountry) {
        derivedStateOf {
            val base = if (selectedCountry == null && searchText.isNotBlank()) {
                val q = searchText.trim().lowercase(Locale.forLanguageTag("tr-TR"))
                countries.filter {
                    it.name.lowercase(Locale.forLanguageTag("tr-TR")).contains(q) ||
                        it.isoCode.lowercase(Locale.ROOT).contains(q)
                }
            } else {
                countries
            }
            if (sortAlphabetical) base.sortedBy { it.name.lowercase(Locale.forLanguageTag("tr-TR")) }
            else base.sortedByDescending { it.stationCount }
        }
    }

    val displayedStations by remember(directoryStations, searchText, sortAlphabetical) {
        derivedStateOf {
            val filtered = if (searchText.isNotBlank()) {
                val q = searchText.trim().lowercase(Locale.forLanguageTag("tr-TR"))
                directoryStations.filter {
                    it.name.lowercase(Locale.forLanguageTag("tr-TR")).contains(q) ||
                        it.genre.lowercase(Locale.forLanguageTag("tr-TR")).contains(q)
                }
            } else {
                directoryStations
            }
            if (sortAlphabetical) filtered.sortedBy { it.name.lowercase(Locale.forLanguageTag("tr-TR")) }
            else filtered
        }
    }

    val totalWorldStations = remember(countries) { countries.sumOf { it.stationCount } }

    val countryListState = rememberLazyListState()
    val countryGridState = rememberLazyGridState()
    val stationListState = rememberLazyListState()
    val stationGridState = rememberLazyGridState()

    // Trigger infinite scroll pagination smoothly near the bottom of station lists
    val shouldLoadMoreList by remember {
        derivedStateOf {
            val info = stationListState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 8
        }
    }
    val shouldLoadMoreGrid by remember {
        derivedStateOf {
            val info = stationGridState.layoutInfo
            val lastVisible = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && lastVisible >= info.totalItemsCount - 10
        }
    }
    LaunchedEffect(shouldLoadMoreList, shouldLoadMoreGrid, selectedCountry, hasMoreDirectoryStations, isLoadingDirectoryStations) {
        if ((shouldLoadMoreList || shouldLoadMoreGrid) &&
            selectedCountry != null &&
            hasMoreDirectoryStations &&
            !isLoadingDirectoryStations &&
            searchText.isBlank()
        ) {
            onLoadMoreStations()
        }
    }

    val activeQueue = if (displayedStations.isNotEmpty()) displayedStations else stations

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Brush.verticalGradient(listOf(ObsidianTop, ObsidianBottom)))
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 760.dp)
                .align(Alignment.TopCenter),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Top Hero Dial Section (matches reference screenshot!)
            RadioHeroHeader(
                selectedCountry = selectedCountry,
                activeStation = activeStation,
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                playbackError = playbackError,
                totalCountries = countries.size,
                totalStations = totalWorldStations,
                sleepTimerRemainingSec = sleepTimerRemainingSec,
                onTogglePlayPause = onTogglePlayPause,
                onPrev = { onPrevStation(activeQueue) },
                onNext = { onNextStation(activeQueue) },
                onOpenAudioOptions = { showAudioOptionsDialog = true },
                onOpenM3u = { showM3uDialog = true },
                onOpenAdd = { showAddDialog = true }
            )

            // Expandable Search Bar (filters countries locally OR searches live directory)
            AnimatedVisibility(visible = searchVisible) {
                OutlinedTextField(
                    value = searchText,
                    onValueChange = { searchText = it },
                    placeholder = {
                        Text(
                            if (selectedCountry == null) "Ülke veya tüm dünyada radyo ara..."
                            else "${selectedCountry.name} içinde radyo ara..."
                        )
                    },
                    singleLine = true,
                    leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null, tint = GoldAccent) },
                    trailingIcon = {
                        if (searchText.isNotEmpty()) {
                            IconButton(onClick = {
                                searchText = ""
                                if (selectedCountry?.isoCode == RadioCountry.CODE_SEARCH) onBackToCountries()
                                else if (selectedCountry != null) onSearchDirectory("", selectedCountry.isoCode)
                            }) {
                                Icon(Icons.Rounded.Clear, contentDescription = "Temizle")
                            }
                        }
                    },
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = {
                        if (searchText.isNotBlank()) {
                            onSearchDirectory(searchText, selectedCountry?.isoCode)
                        }
                    }),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("world_radio_search_input")
                )
            }

            if (searchVisible && searchText.isNotBlank()) {
                TextButton(
                    onClick = { onSearchDirectory(searchText, selectedCountry?.isoCode) },
                    modifier = Modifier
                        .padding(horizontal = 16.dp)
                        .align(Alignment.End)
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = GoldAccent, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (selectedCountry == null) "Tüm dünyada \"$searchText\" ara" else "Sunucuda \"$searchText\" ara",
                        color = GoldAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                }
            }

            // Main Content: ALL World Countries List OR Selected Country's Stations
            if (selectedCountry == null) {
                // Quick pinned shortcuts row (Türkiye, Favoriler, Özel, Yenile)
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 4.dp),
                    contentPadding = PaddingValues(horizontal = 16.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val trCountry = countries.firstOrNull { it.isoCode.equals("TR", ignoreCase = true) }
                    if (trCountry != null) {
                        item(key = "shortcut_tr") {
                            FilterChip(
                                selected = false,
                                onClick = { onSelectCountry(trCountry) },
                                label = {
                                    Text("${trCountry.flag} Türkiye (${formatStationCount(trCountry.stationCount)})")
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = GoldAccent.copy(alpha = 0.14f),
                                    labelColor = GoldAccent
                                ),
                                modifier = Modifier.testTag("radio_shortcut_tr")
                            )
                        }
                    }
                    item(key = "shortcut_fav") {
                        FilterChip(
                            selected = false,
                            onClick = {
                                onSelectCountry(
                                    RadioCountry("Favoriler", RadioCountry.CODE_FAVORITES, favoriteCount, "⭐")
                                )
                            },
                            label = { Text("Favoriler ($favoriteCount)") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Star, contentDescription = null, tint = Color(0xFFFFD54F), modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                    if (customCount > 0) {
                        item(key = "shortcut_custom") {
                            FilterChip(
                                selected = false,
                                onClick = {
                                    onSelectCountry(
                                        RadioCountry("Özel / M3U", RadioCountry.CODE_CUSTOM, customCount, "📻")
                                    )
                                },
                                label = { Text("Özel ($customCount)") }
                            )
                        }
                    }
                    item(key = "shortcut_refresh") {
                        FilterChip(
                            selected = false,
                            onClick = { onLoadCountries(true) },
                            label = { Text(if (isLoadingCountries) "Güncelleniyor..." else "Yenile") },
                            leadingIcon = {
                                Icon(Icons.Rounded.Refresh, contentDescription = null, tint = accents.cyan, modifier = Modifier.size(16.dp))
                            }
                        )
                    }
                }

                if (isLoadingCountries && countries.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator(color = GoldAccent)
                    }
                } else {
                    countriesError?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.labelSmall,
                            color = accents.amber,
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                        )
                    }
                    if (gridMode) {
                        LazyVerticalGrid(
                            state = countryGridState,
                            columns = GridCells.Fixed(2),
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            items(displayedCountries, key = { "${it.isoCode}_${it.name}" }) { country ->
                                RadioCountryRowCard(
                                    country = country,
                                    accentColor = GoldAccent,
                                    onClick = {
                                        searchVisible = false
                                        searchText = ""
                                        onSelectCountry(country)
                                    }
                                )
                            }
                        }
                    } else {
                        LazyColumn(
                            state = countryListState,
                            contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.weight(1f).fillMaxWidth()
                        ) {
                            items(displayedCountries, key = { "${it.isoCode}_${it.name}" }) { country ->
                                RadioCountryRowCard(
                                    country = country,
                                    accentColor = GoldAccent,
                                    onClick = {
                                        searchVisible = false
                                        searchText = ""
                                        onSelectCountry(country)
                                    }
                                )
                            }
                        }
                    }
                }
            } else {
                // Country Stations View
                directoryStationsError?.let { err ->
                    Text(
                        text = err,
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.amber,
                        textAlign = TextAlign.Center,
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 16.dp, vertical = 2.dp)
                    )
                }

                if (isLoadingDirectoryStations && displayedStations.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(color = GoldAccent)
                            Text(
                                text = "${selectedCountry.flag} ${selectedCountry.name} kanalları yükleniyor...",
                                style = MaterialTheme.typography.bodyMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                        }
                    }
                } else if (displayedStations.isEmpty()) {
                    Box(modifier = Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = "İstasyon bulunamadı.",
                                style = MaterialTheme.typography.titleMedium,
                                color = Color.White.copy(alpha = 0.72f)
                            )
                            OutlinedButton(onClick = {
                                searchText = ""
                                onBackToCountries()
                            }) {
                                Text("Ülkelere Dön")
                            }
                        }
                    }
                } else if (gridMode) {
                    LazyVerticalGrid(
                        state = stationGridState,
                        columns = GridCells.Fixed(2),
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(displayedStations, key = { it.id }) { st ->
                            RadioStationDirectoryCard(
                                station = st,
                                isSelected = st.id == activeStation?.id,
                                isPlaying = isPlaying && st.id == activeStation?.id,
                                onSelect = { onSelectStationWithQueue(st, displayedStations) },
                                onToggleFavorite = { onToggleFavoriteStation(st) },
                                accentColor = GoldAccent,
                                compact = true
                            )
                        }
                        if (isLoadingDirectoryStations) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = GoldAccent, modifier = Modifier.size(28.dp))
                                }
                            }
                        } else if (hasMoreDirectoryStations && searchText.isBlank()) {
                            item {
                                OutlinedButton(onClick = onLoadMoreStations, modifier = Modifier.fillMaxWidth()) {
                                    Text("Daha Fazla")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        state = stationListState,
                        contentPadding = PaddingValues(start = 16.dp, end = 16.dp, top = 6.dp, bottom = 104.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f).fillMaxWidth()
                    ) {
                        items(displayedStations, key = { it.id }) { st ->
                            RadioStationDirectoryCard(
                                station = st,
                                isSelected = st.id == activeStation?.id,
                                isPlaying = isPlaying && st.id == activeStation?.id,
                                onSelect = { onSelectStationWithQueue(st, displayedStations) },
                                onToggleFavorite = { onToggleFavoriteStation(st) },
                                accentColor = GoldAccent
                            )
                        }
                        if (isLoadingDirectoryStations) {
                            item {
                                Box(modifier = Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator(color = GoldAccent, modifier = Modifier.size(28.dp))
                                }
                            }
                        } else if (hasMoreDirectoryStations && searchText.isBlank()) {
                            item {
                                OutlinedButton(
                                    onClick = onLoadMoreStations,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(48.dp)
                                ) {
                                    Text("Daha Fazla İstasyon Yükle (${displayedStations.size} / ${formatStationCount(selectedCountry.stationCount)})")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Screenshot-matching bottom floating pill navigation bar
        RadioBottomFloatingBar(
            title = selectedCountry?.let { "${it.flag} ${it.name}" } ?: "Ülkeler",
            canGoBack = selectedCountry != null,
            searchActive = searchVisible,
            sortAlphabetical = sortAlphabetical,
            gridMode = gridMode,
            onBack = {
                searchVisible = false
                searchText = ""
                onBackToCountries()
            },
            onToggleSearch = {
                searchVisible = !searchVisible
                if (!searchVisible) {
                    searchText = ""
                    if (selectedCountry?.isoCode == RadioCountry.CODE_SEARCH) {
                        onBackToCountries()
                    }
                }
            },
            onToggleSort = { sortAlphabetical = !sortAlphabetical },
            onToggleGrid = { gridMode = !gridMode },
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .windowInsetsPadding(WindowInsets.navigationBars)
                .padding(horizontal = 16.dp, vertical = 10.dp)
                .widthIn(max = 580.dp)
        )
    }

    if (showAudioOptionsDialog) {
        AudioOptionsDialog(
            equalizerPreset = equalizerPreset,
            sleepTimerRemainingSec = sleepTimerRemainingSec,
            onSelectEqualizer = onSelectEqualizer,
            onSelectSleepTimer = onSelectSleepTimer,
            onDismiss = { showAudioOptionsDialog = false }
        )
    }

    if (showAddDialog) {
        AddCustomStationDialog(
            onDismiss = { showAddDialog = false },
            onAdd = { name, country, url ->
                onAddCustomStation(name, country, country, url)
                showAddDialog = false
            }
        )
    }

    if (showM3uDialog) {
        M3uImportDialog(
            defaultTargetMode = M3uTargetMode.RADIO_ONLY,
            importState = m3uImportState,
            customCount = customCount,
            customItemsLabel = "özel radyo",
            onImportUrl = onImportM3uUrl,
            onImportContent = onImportM3uContent,
            onClearCustomItems = onClearCustomStations,
            onClearStatus = onClearM3uState,
            onDismiss = {
                onClearM3uState()
                showM3uDialog = false
            }
        )
    }
}

@Composable
private fun RadioHeroHeader(
    selectedCountry: RadioCountry?,
    activeStation: RadioStation?,
    isPlaying: Boolean,
    isBuffering: Boolean,
    playbackError: String?,
    totalCountries: Int,
    totalStations: Int,
    sleepTimerRemainingSec: Int?,
    onTogglePlayPause: () -> Unit,
    onPrev: () -> Unit,
    onNext: () -> Unit,
    onOpenAudioOptions: () -> Unit,
    onOpenM3u: () -> Unit,
    onOpenAdd: () -> Unit
) {
    val accents = LocalCockpitAccents.current
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 10.dp, bottom = 6.dp, start = 16.dp, end = 16.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.align(Alignment.TopEnd),
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                IconButton(onClick = onOpenAudioOptions) {
                    Icon(
                        imageVector = if (sleepTimerRemainingSec != null) Icons.Rounded.Bedtime else Icons.Rounded.GraphicEq,
                        contentDescription = "Ekolayzer ve Uyku Zamanlayıcı",
                        tint = if (sleepTimerRemainingSec != null) accents.emerald else Color.White.copy(alpha = 0.72f)
                    )
                }
                IconButton(onClick = onOpenM3u) {
                    Icon(
                        imageVector = Icons.Rounded.PlaylistAdd,
                        contentDescription = "M3U İçe Aktar",
                        tint = Color.White.copy(alpha = 0.72f)
                    )
                }
                IconButton(onClick = onOpenAdd) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = "Özel Radyo Ekle",
                        tint = GoldAccent
                    )
                }
            }

            RadioEmblemHero(
                isPlaying = isPlaying,
                isBuffering = isBuffering,
                accentColor = if (isPlaying) accents.emerald else GoldAccent,
                flagEmoji = when {
                    isPlaying && activeStation != null -> activeStation.countryFlag
                    selectedCountry != null && selectedCountry.isoCode != RadioCountry.CODE_SEARCH -> selectedCountry.flag
                    else -> null
                },
                diameter = if (isPlaying || isBuffering) 132.dp else 148.dp,
                modifier = Modifier.align(Alignment.Center)
            )
        }

        Spacer(modifier = Modifier.height(6.dp))

        Text(
            text = when {
                (isPlaying || isBuffering) && activeStation != null -> activeStation.name
                selectedCountry != null -> selectedCountry.name
                else -> "Radyo"
            },
            style = MaterialTheme.typography.headlineSmall,
            fontWeight = FontWeight.Black,
            color = Color.White,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = when {
                playbackError != null -> playbackError
                (isPlaying || isBuffering) && activeStation != null ->
                    if (isBuffering) "Bağlanıyor... • ${activeStation.countryWithFlag}"
                    else "CANLI • ${activeStation.countryWithFlag}"
                selectedCountry != null && selectedCountry.stationCount > 0 ->
                    "${formatStationCount(selectedCountry.stationCount)} istasyon"
                totalStations > 0 ->
                    "Bir istasyon seçin • $totalCountries ülke, ${formatStationCount(totalStations)}+ kanal"
                else -> "Bir istasyon seçin"
            },
            style = MaterialTheme.typography.bodySmall,
            color = when {
                playbackError != null -> accents.coral
                isPlaying -> accents.emerald
                else -> Color.White.copy(alpha = 0.58f)
            },
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (isPlaying || isBuffering || activeStation != null) {
            Spacer(modifier = Modifier.height(8.dp))
            Row(
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                FilledIconButton(
                    onClick = onPrev,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFF23252A),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.SkipPrevious, contentDescription = "Önceki")
                }

                FilledIconButton(
                    onClick = onTogglePlayPause,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = if (isPlaying) accents.emerald else GoldAccent,
                        contentColor = Color(0xFF0A0E12)
                    ),
                    modifier = Modifier.size(56.dp)
                ) {
                    if (isBuffering) {
                        CircularProgressIndicator(
                            color = Color(0xFF0A0E12),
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

                FilledIconButton(
                    onClick = onNext,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color(0xFF23252A),
                        contentColor = Color.White
                    ),
                    modifier = Modifier.size(48.dp)
                ) {
                    Icon(Icons.Rounded.SkipNext, contentDescription = "Sonraki")
                }
            }
        }
    }
}

@Composable
private fun RadioBottomFloatingBar(
    title: String,
    canGoBack: Boolean,
    searchActive: Boolean,
    sortAlphabetical: Boolean,
    gridMode: Boolean,
    onBack: () -> Unit,
    onToggleSearch: () -> Unit,
    onToggleSort: () -> Unit,
    onToggleGrid: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        color = Color(0xFF17191D).copy(alpha = 0.96f),
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.14f)),
        shape = CircleShape,
        modifier = modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (canGoBack) {
                Surface(
                    onClick = onBack,
                    color = Color(0xFF262930),
                    border = BorderStroke(1.dp, Color.White.copy(alpha = 0.25f)),
                    shape = CircleShape,
                    modifier = Modifier.size(48.dp)
                ) {
                    Box(contentAlignment = Alignment.Center) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Ülkelere Dön",
                            tint = Color.White
                        )
                    }
                }
            }

            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = Color.White,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
                modifier = Modifier
                    .weight(1f)
                    .padding(start = if (canGoBack) 4.dp else 12.dp)
            )

            Surface(
                onClick = onToggleSearch,
                color = if (searchActive) GoldAccent.copy(alpha = 0.24f) else Color(0xFF25282F),
                border = BorderStroke(1.dp, if (searchActive) GoldAccent else Color.White.copy(alpha = 0.14f)),
                shape = CircleShape,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Ara",
                        tint = if (searchActive) GoldAccent else Color.White
                    )
                }
            }

            Surface(
                onClick = onToggleSort,
                color = if (sortAlphabetical) GoldAccent.copy(alpha = 0.24f) else Color(0xFF25282F),
                border = BorderStroke(1.dp, if (sortAlphabetical) GoldAccent else Color.White.copy(alpha = 0.14f)),
                shape = CircleShape,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = Icons.Rounded.SortByAlpha,
                        contentDescription = "Sıralamayı Değiştir",
                        tint = if (sortAlphabetical) GoldAccent else Color.White
                    )
                }
            }

            Surface(
                onClick = onToggleGrid,
                color = if (gridMode) GoldAccent.copy(alpha = 0.24f) else Color(0xFF25282F),
                border = BorderStroke(1.dp, if (gridMode) GoldAccent else Color.White.copy(alpha = 0.14f)),
                shape = CircleShape,
                modifier = Modifier.size(48.dp)
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = if (gridMode) Icons.Rounded.List else Icons.Rounded.GridView,
                        contentDescription = if (gridMode) "Liste Görünümü" else "Izgara Görünümü",
                        tint = if (gridMode) GoldAccent else Color.White
                    )
                }
            }
        }
    }
}

@Composable
private fun AudioOptionsDialog(
    equalizerPreset: EqualizerPreset,
    sleepTimerRemainingSec: Int?,
    onSelectEqualizer: (EqualizerPreset) -> Unit,
    onSelectSleepTimer: (Int?) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Ses & Uyku Zamanlayıcı") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                Text("Ekolayzer", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(EqualizerPreset.entries) { preset ->
                        FilterChip(
                            selected = equalizerPreset == preset,
                            onClick = { onSelectEqualizer(preset) },
                            label = { Text(preset.label) }
                        )
                    }
                }
                Text(
                    text = sleepTimerRemainingSec?.let {
                        "Uyku zamanlayıcısı (${it / 60}:${(it % 60).toString().padStart(2, '0')})"
                    } ?: "Uyku zamanlayıcısı",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    item {
                        FilterChip(
                            selected = sleepTimerRemainingSec == null,
                            onClick = { onSelectSleepTimer(null) },
                            label = { Text("Kapalı") }
                        )
                    }
                    items(listOf(15, 30, 45, 60)) { mins ->
                        FilterChip(
                            selected = false,
                            onClick = { onSelectSleepTimer(mins) },
                            label = { Text("$mins dk") }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Tamam") }
        }
    )
}

@Composable
private fun AddCustomStationDialog(
    onDismiss: () -> Unit,
    onAdd: (name: String, country: String, url: String) -> Unit
) {
    var name by remember { mutableStateOf("") }
    var country by remember { mutableStateOf("Türkiye") }
    var url by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Özel Radyo İstasyonu Ekle") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("İstasyon Adı") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = country,
                    onValueChange = { country = it },
                    label = { Text("Ülke") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = url,
                    onValueChange = { url = it },
                    label = { Text("Yayın URL (MP3 / AAC / M3U8)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onAdd(name, country, url) },
                enabled = name.isNotBlank() && url.isNotBlank()
            ) {
                Text("Ekle")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("İptal") }
        }
    )
}
