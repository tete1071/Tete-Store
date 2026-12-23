package com.example.auto

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.EvStation
import androidx.compose.material.icons.rounded.Flag
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LocalGasStation
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Place
import androidx.compose.material.icons.rounded.RoundaboutRight
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Traffic
import androidx.compose.material.icons.rounded.TurnLeft
import androidx.compose.material.icons.rounded.TurnRight
import androidx.compose.material.icons.rounded.TurnSlightLeft
import androidx.compose.material.icons.rounded.TurnSlightRight
import androidx.compose.material.icons.rounded.UTurnLeft
import androidx.compose.material.icons.rounded.Work
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.SavedPlace
import com.example.data.navigation.InAppNavigationState
import com.example.data.navigation.NavigationMath
import com.example.data.navigation.PlaceSearchResult
import com.example.data.navigation.RouteStep
import com.example.data.poi.NearbyPoi
import com.example.data.poi.PoiCategory
import com.example.ui.components.TrafficTileStatus
import com.example.ui.theme.LocalCockpitAccents
import com.example.ui.theme.MonoFontFamily

@Composable
fun AutoTurnGuidanceBanner(
    navState: InAppNavigationState,
    compact: Boolean = false,
    onCancelRoute: () -> Unit,
    modifier: Modifier = Modifier
) {
    val route = navState.activeRoute ?: return
    val progress = navState.progress
    val accents = LocalCockpitAccents.current
    val nextStep = progress?.nextStep
    val arrived = progress?.arrived == true

    Surface(
        color = Color(0xFF06131E).copy(alpha = 0.94f),
        border = BorderStroke(1.3.dp, if (arrived) accents.emerald else accents.cyan.copy(alpha = 0.72f)),
        shape = RoundedCornerShape(16.dp),
        shadowElevation = 6.dp,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = if (compact) 8.dp else 12.dp, vertical = if (compact) 6.dp else 9.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(if (compact) 8.dp else 12.dp)
        ) {
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .size(if (compact) 38.dp else 48.dp)
                    .background(
                        color = if (arrived) accents.emerald.copy(alpha = 0.22f) else accents.cyan.copy(alpha = 0.20f),
                        shape = RoundedCornerShape(12.dp)
                    )
            ) {
                Icon(
                    imageVector = if (arrived) Icons.Rounded.Flag else maneuverIconFor(nextStep),
                    contentDescription = null,
                    tint = if (arrived) accents.emerald else accents.cyan,
                    modifier = Modifier.size(if (compact) 22.dp else 28.dp)
                )
            }

            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(1.dp)) {
                val primaryText = when {
                    arrived -> "Hedefe ulaştınız!"
                    navState.isRerouting -> "Rota yeniden hesaplanıyor..."
                    nextStep != null -> {
                        val turnDist = NavigationMath.formatDistanceTr(progress.distanceToNextStepMeters)
                        if (turnDist.isNotBlank()) "$turnDist • ${nextStep.instruction}" else nextStep.instruction
                    }
                    else -> route.destinationName
                }
                Text(
                    text = primaryText,
                    style = if (compact) MaterialTheme.typography.labelLarge else MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = if (compact) 1 else 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (!arrived && progress != null) {
                        Text(
                            text = "${NavigationMath.formatDurationTr(progress.etaSeconds)} • ${NavigationMath.formatDistanceTr(progress.distanceRemainingMeters)}",
                            fontFamily = MonoFontFamily,
                            fontSize = if (compact) 11.sp else 12.sp,
                            fontWeight = FontWeight.Bold,
                            color = accents.emerald,
                            maxLines = 1
                        )
                    }
                    if (route.trafficDelaySeconds >= 120 && !arrived) {
                        Surface(
                            color = accents.coral.copy(alpha = 0.22f),
                            shape = RoundedCornerShape(6.dp)
                        ) {
                            Text(
                                text = "+${route.trafficDelaySeconds / 60} dk trafik",
                                fontSize = 10.sp,
                                fontWeight = FontWeight.Bold,
                                color = accents.coral,
                                modifier = Modifier.padding(horizontal = 5.dp, vertical = 1.dp),
                                maxLines = 1
                            )
                        }
                    }
                    if (!compact) {
                        Text(
                            text = route.destinationName,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            IconButton(
                onClick = onCancelRoute,
                modifier = Modifier.testTag("auto_nav_cancel_route")
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Rotayı İptal Et",
                    tint = accents.coral
                )
            }
        }
    }
}

@Composable
fun AutoNavigationSearchOverlay(
    visible: Boolean,
    navState: InAppNavigationState,
    trafficStatus: TrafficTileStatus,
    trafficEnabled: Boolean,
    hasTomTomKey: Boolean,
    homePlace: SavedPlace?,
    workPlace: SavedPlace?,
    pois: List<NearbyPoi>,
    onSearch: (String) -> Unit,
    onSelectResult: (PlaceSearchResult) -> Unit,
    onSelectSavedPlace: (SavedPlace, String) -> Unit,
    onToggleTraffic: () -> Unit,
    onVoiceDestination: () -> Unit,
    onCancelRoute: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    if (!visible) return
    val accents = LocalCockpitAccents.current
    var queryDraft by remember(navState.lastQuery) { mutableStateOf(navState.lastQuery) }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    listOf(Color(0xF5050B12), Color(0xF5081421))
                )
            )
            .clickable(enabled = true, onClick = {})
            .padding(horizontal = 18.dp, vertical = 48.dp)
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 760.dp)
                .fillMaxSize()
                .align(Alignment.Center),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            // Header row
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = onDismiss) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri", tint = Color.White)
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Adres Ara & Rota Oluştur",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Black,
                        color = Color.White
                    )
                    val trafficBadgeText = when {
                        hasTomTomKey && trafficStatus.authError -> "TomTom anahtarı geçersiz • Trafik devre dışı"
                        hasTomTomKey && trafficEnabled -> "Canlı trafik aktif (TomTom)"
                        hasTomTomKey && !trafficEnabled -> "Canlı trafik kapalı"
                        else -> "Ücretsiz rota aktif • Trafik için Ayarlar'dan TomTom anahtarı ekleyin"
                    }
                    val trafficBadgeColor = when {
                        hasTomTomKey && trafficStatus.authError -> accents.coral
                        hasTomTomKey && trafficEnabled -> accents.emerald
                        else -> accents.amber
                    }
                    Text(
                        text = trafficBadgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = trafficBadgeColor,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                OutlinedButton(
                    onClick = onToggleTraffic,
                    border = BorderStroke(1.dp, if (trafficEnabled && hasTomTomKey) accents.emerald else accents.cardBorder),
                    contentPadding = PaddingValues(horizontal = 12.dp),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        Icons.Rounded.Traffic,
                        contentDescription = null,
                        tint = if (trafficEnabled && hasTomTomKey) accents.emerald else Color.White,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        text = if (trafficEnabled) "Trafik Açık" else "Trafik Kapalı",
                        color = Color.White,
                        maxLines = 1
                    )
                }
            }

            // Search input + Search button + Voice button
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedTextField(
                    value = queryDraft,
                    onValueChange = { queryDraft = it },
                    placeholder = { Text("Adres, ilçe veya mekan yazın (örn. Kadıköy)", maxLines = 1) },
                    singleLine = true,
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = accents.cyan,
                        unfocusedBorderColor = accents.cardBorder,
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        focusedContainerColor = Color(0xFF0C1826),
                        unfocusedContainerColor = Color(0xFF0C1826)
                    ),
                    shape = RoundedCornerShape(14.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSearch(queryDraft) }),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("auto_nav_search_input")
                )
                Button(
                    onClick = { onSearch(queryDraft) },
                    colors = ButtonDefaults.buttonColors(containerColor = accents.cyan, contentColor = Color(0xFF042229)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("auto_nav_search_button")
                ) {
                    Icon(Icons.Rounded.Search, contentDescription = "Ara")
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Ara", fontWeight = FontWeight.Bold)
                }
                Button(
                    onClick = onVoiceDestination,
                    colors = ButtonDefaults.buttonColors(containerColor = accents.emerald, contentColor = Color(0xFF042229)),
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier
                        .height(52.dp)
                        .testTag("auto_nav_voice_button")
                ) {
                    Icon(Icons.Rounded.Mic, contentDescription = "Sesle Adres Söyle")
                }
            }

            // Quick destination chips
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                homePlace?.let { home ->
                    QuickDestChip(
                        label = "Ev",
                        icon = Icons.Rounded.Home,
                        accent = accents.cyan,
                        onClick = { onSelectSavedPlace(home, "Ev") }
                    )
                }
                workPlace?.let { work ->
                    QuickDestChip(
                        label = "İş",
                        icon = Icons.Rounded.Work,
                        accent = accents.amber,
                        onClick = { onSelectSavedPlace(work, "İş") }
                    )
                }
                pois.firstOrNull { it.category == PoiCategory.FUEL }?.let { fuel ->
                    QuickDestChip(
                        label = "En Yakın Yakıt",
                        icon = Icons.Rounded.LocalGasStation,
                        accent = accents.amber,
                        onClick = {
                            onSelectResult(
                                PlaceSearchResult("poi_${fuel.id}", fuel.name, "Akaryakıt İstasyonu", fuel.latitude, fuel.longitude, fuel.distanceMeters)
                            )
                        }
                    )
                }
                pois.firstOrNull { it.category == PoiCategory.CHARGING }?.let { ch ->
                    QuickDestChip(
                        label = "En Yakın Şarj",
                        icon = Icons.Rounded.EvStation,
                        accent = accents.emerald,
                        onClick = {
                            onSelectResult(
                                PlaceSearchResult("poi_${ch.id}", ch.name, "Şarj İstasyonu", ch.latitude, ch.longitude, ch.distanceMeters)
                            )
                        }
                    )
                }
                pois.firstOrNull { it.category == PoiCategory.HOSPITAL }?.let { hosp ->
                    QuickDestChip(
                        label = "En Yakın Hastane",
                        icon = Icons.Rounded.LocalHospital,
                        accent = accents.coral,
                        onClick = {
                            onSelectResult(
                                PlaceSearchResult("poi_${hosp.id}", hosp.name, "Hastane", hosp.latitude, hosp.longitude, hosp.distanceMeters)
                            )
                        }
                    )
                }
                if (navState.activeRoute != null) {
                    QuickDestChip(
                        label = "Aktif Rotayı İptal Et",
                        icon = Icons.Rounded.Close,
                        accent = accents.coral,
                        onClick = onCancelRoute
                    )
                }
            }

            // Status / Results
            when {
                navState.isSearching || navState.isRouting -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(10.dp)) {
                            CircularProgressIndicator(color = accents.cyan)
                            Text(
                                text = navState.statusMessage ?: "Aranıyor...",
                                color = Color.White,
                                style = MaterialTheme.typography.titleMedium
                            )
                        }
                    }
                }
                navState.searchResults.isNotEmpty() -> {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().weight(1f),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        items(navState.searchResults, key = { it.id }) { item ->
                            Surface(
                                onClick = { onSelectResult(item) },
                                color = Color(0xFF0E1B2A),
                                border = BorderStroke(1.dp, accents.cardBorder),
                                shape = RoundedCornerShape(14.dp),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Icon(Icons.Rounded.Place, contentDescription = null, tint = accents.cyan)
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = item.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = Color.White,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        if (item.subtitle.isNotBlank()) {
                                            Text(
                                                text = item.subtitle,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                                maxLines = 1,
                                                overflow = TextOverflow.Ellipsis
                                            )
                                        }
                                    }
                                    item.distanceMeters?.let { dist ->
                                        Text(
                                            text = NavigationMath.formatDistanceTr(dist),
                                            fontFamily = MonoFontFamily,
                                            color = accents.emerald,
                                            fontWeight = FontWeight.Bold
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
                else -> {
                    Box(modifier = Modifier.fillMaxWidth().weight(1f), contentAlignment = Alignment.Center) {
                        Text(
                            text = navState.errorMessage ?: "Gitmek istediğiniz adresi yazın veya yeşil mikrofon butonuyla söyleyin.\nÖrnek: \"Kadıköy'e git\", \"Sabiha Gökçen rota\".",
                            color = if (navState.errorMessage != null) accents.coral else MaterialTheme.colorScheme.onSurfaceVariant,
                            style = MaterialTheme.typography.bodyLarge
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun QuickDestChip(
    label: String,
    icon: ImageVector,
    accent: Color,
    onClick: () -> Unit
) {
    Surface(
        onClick = onClick,
        color = accent.copy(alpha = 0.16f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.55f)),
        shape = CircleShape,
        modifier = Modifier.height(48.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Icon(icon, contentDescription = null, tint = accent, modifier = Modifier.size(18.dp))
            Text(label, color = Color.White, fontWeight = FontWeight.SemiBold, maxLines = 1)
        }
    }
}

private fun maneuverIconFor(step: RouteStep?): ImageVector {
    if (step == null) return Icons.Rounded.ArrowUpward
    val t = step.maneuverType.lowercase()
    val m = step.maneuverModifier.lowercase()
    return when {
        t == "arrive" -> Icons.Rounded.Flag
        t == "roundabout" || t == "rotary" -> Icons.Rounded.RoundaboutRight
        m == "uturn" -> Icons.Rounded.UTurnLeft
        m == "slight left" -> Icons.Rounded.TurnSlightLeft
        m == "slight right" -> Icons.Rounded.TurnSlightRight
        m.contains("left") -> Icons.Rounded.TurnLeft
        m.contains("right") -> Icons.Rounded.TurnRight
        else -> Icons.AutoMirrored.Rounded.ArrowForward
    }
}
