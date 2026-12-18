package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AddLocationAlt
import androidx.compose.material.icons.rounded.Call
import androidx.compose.material.icons.rounded.Directions
import androidx.compose.material.icons.rounded.Flip
import androidx.compose.material.icons.rounded.LocalHospital
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.RoutePinEntity
import com.example.data.local.UserPreferences
import com.example.data.poi.NearbyPoi
import com.example.data.poi.PoiCategory
import com.example.data.poi.PoiUiState
import com.example.location.GeocoderHelper
import com.example.location.TelemetryState
import com.example.ui.components.RoutePathCanvas
import com.example.ui.theme.LocalCockpitAccents
import java.util.Locale
import kotlin.math.roundToInt

@Composable
fun HudMirrorScreen(
    telemetry: TelemetryState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val accents = LocalCockpitAccents.current
    var mirrorEnabled by rememberSaveable { mutableStateOf(false) }

    val speedInt = telemetry.currentSpeedKmh.roundToInt()
    val isOver = telemetry.speedLimitKmh > 0 && speedInt > telemetry.speedLimitKmh
    val speedColor = if (isOver) accents.coral else accents.cyan

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black)
            .padding(20.dp)
    ) {
        Column(
            modifier = Modifier
                .align(Alignment.Center)
                .graphicsLayer {
                    scaleY = if (mirrorEnabled) -1f else 1f
                },
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Text(
                text = speedInt.toString(),
                fontSize = 112.sp,
                fontWeight = FontWeight.Black,
                color = speedColor
            )
            Text(
                text = "KM/S",
                style = MaterialTheme.typography.headlineSmall,
                color = speedColor.copy(alpha = 0.8f)
            )
            Row(horizontalArrangement = Arrangement.spacedBy(24.dp)) {
                Text(
                    text = if (telemetry.speedLimitKmh > 0) "LİMİT ${telemetry.speedLimitKmh}" else "LİMİT YOK",
                    style = MaterialTheme.typography.titleLarge,
                    color = if (isOver) accents.coral else accents.amber,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = compassLabel(telemetry.bearingDegrees),
                    style = MaterialTheme.typography.titleLarge,
                    color = accents.emerald,
                    fontWeight = FontWeight.Bold
                )
            }
            telemetry.roadSlopePercent?.let { slope ->
                Text(
                    text = String.format(Locale.US, "EĞİM %.1f%%", slope),
                    style = MaterialTheme.typography.titleMedium,
                    color = Color.White.copy(alpha = 0.72f)
                )
            }
        }

        Row(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            OutlinedButton(onClick = onBack, modifier = Modifier.testTag("hud_back_btn")) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = null)
                Text("Çıkış")
            }
            Button(onClick = { mirrorEnabled = !mirrorEnabled }) {
                Icon(Icons.Rounded.Flip, contentDescription = null)
                Text(if (mirrorEnabled) "Normal Görünüm" else "Ön Cam Ayna (Yansıt)")
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun EmergencyCardScreen(
    telemetry: TelemetryState,
    poiState: PoiUiState,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current
    var address by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(telemetry.lastLatitude, telemetry.lastLongitude) {
        val lat = telemetry.lastLatitude
        val lon = telemetry.lastLongitude
        if (lat != null && lon != null) {
            address = GeocoderHelper.reverseGeocodeLabel(context, lat, lon)
        }
    }

    val nearestHospital = remember(poiState) {
        (poiState as? PoiUiState.Success)?.items?.firstOrNull { it.category == PoiCategory.HOSPITAL }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Acil Durum & Konum Kartı") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("emergency_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Card(shape = RoundedCornerShape(18.dp)) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Mevcut Konumunuz", style = MaterialTheme.typography.labelLarge, color = accents.cyan)
                    Text(
                        text = address ?: "Adres çözümleniyor...",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (telemetry.lastLatitude != null && telemetry.lastLongitude != null) {
                            String.format(Locale.US, "GPS: %.5f, %.5f", telemetry.lastLatitude, telemetry.lastLongitude)
                        } else "GPS sinyali bekleniyor",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Button(
                onClick = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:112"))) }
                },
                colors = ButtonDefaults.buttonColors(containerColor = accents.coral, contentColor = Color.White),
                modifier = Modifier.fillMaxWidth().height(56.dp).testTag("call_112_btn")
            ) {
                Icon(Icons.Rounded.Call, contentDescription = null)
                Text("  112 Acil Yardım Ara", fontWeight = FontWeight.Bold)
            }

            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:155"))) } },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("155 Polis")
                }
                OutlinedButton(
                    onClick = { runCatching { context.startActivity(Intent(Intent.ACTION_DIAL, Uri.parse("tel:156"))) } },
                    modifier = Modifier.weight(1f)
                ) {
                    Text("156 Jandarma")
                }
            }

            Button(
                onClick = {
                    val lat = telemetry.lastLatitude
                    val lon = telemetry.lastLongitude
                    val shareText = if (lat != null && lon != null) {
                        "Acil konumum (${address ?: "Bilinmeyen adres"}): https://maps.google.com/?q=$lat,$lon"
                    } else {
                        "Acil yardıma ihtiyacım var."
                    }
                    val intent = Intent(Intent.ACTION_SEND).apply {
                        type = "text/plain"
                        putExtra(Intent.EXTRA_TEXT, shareText)
                    }
                    runCatching { context.startActivity(Intent.createChooser(intent, "Konumu Paylaş")) }
                },
                modifier = Modifier.fillMaxWidth()
            ) {
                Icon(Icons.Rounded.Share, contentDescription = null)
                Text("  Konumumu Paylaş (SMS / Mesaj)")
            }

            nearestHospital?.let { hosp ->
                Card(shape = RoundedCornerShape(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth().padding(14.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.weight(1f)) {
                            Icon(Icons.Rounded.LocalHospital, contentDescription = null, tint = accents.coral)
                            Column {
                                Text("En Yakın Hastane", style = MaterialTheme.typography.labelSmall, color = accents.coral)
                                Text(hosp.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                Text(String.format(Locale.US, "%.1f km", hosp.distanceMeters / 1000.0), style = MaterialTheme.typography.bodySmall)
                            }
                        }
                        Button(onClick = {
                            val uri = Uri.parse("geo:${hosp.latitude},${hosp.longitude}?q=${hosp.latitude},${hosp.longitude}(${Uri.encode(hosp.name)})")
                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                        }) {
                            Icon(Icons.Rounded.Directions, contentDescription = null)
                            Text("Git")
                        }
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun NearbyPoiScreen(
    poiState: PoiUiState,
    hasLocation: Boolean,
    onRefreshPois: () -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current
    var selectedCategory by rememberSaveable { mutableStateOf<PoiCategory?>(null) }

    LaunchedEffect(Unit) {
        if (poiState is PoiUiState.Idle && hasLocation) {
            onRefreshPois()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Yakındaki İstasyon & Noktalar") },
                navigationIcon = {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("poi_back_btn")) {
                        Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                    }
                },
                actions = {
                    IconButton(onClick = onRefreshPois) {
                        Icon(Icons.Rounded.Refresh, contentDescription = "Yenile")
                    }
                }
            )
        }
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = selectedCategory == null,
                    onClick = { selectedCategory = null },
                    label = { Text("Tümü") }
                )
                PoiCategory.entries.forEach { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat.label) }
                    )
                }
            }

            when (poiState) {
                is PoiUiState.Loading -> {
                    Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                        CircularProgressIndicator()
                    }
                }
                is PoiUiState.Error -> {
                    Card(shape = RoundedCornerShape(16.dp)) {
                        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(poiState.message, color = accents.coral)
                            Button(onClick = onRefreshPois) { Text("Tekrar Dene") }
                        }
                    }
                }
                is PoiUiState.Idle -> {
                    Text(
                        text = if (hasLocation) "Çevredeki noktaları görmek için Yenile'ye dokunun." else "Konum izni bekleniyor.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                is PoiUiState.Success -> {
                    val filtered = remember(poiState.items, selectedCategory) {
                        if (selectedCategory == null) poiState.items else poiState.items.filter { it.category == selectedCategory }
                    }
                    if (filtered.isEmpty()) {
                        Text("Seçili kategoride 6 km çevrede nokta bulunamadı.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        LazyColumn(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(filtered, key = { it.id }) { poi ->
                                Card(shape = RoundedCornerShape(14.dp)) {
                                    Row(
                                        modifier = Modifier.fillMaxWidth().padding(12.dp),
                                        horizontalArrangement = Arrangement.SpaceBetween,
                                        verticalAlignment = Alignment.CenterVertically
                                    ) {
                                        Column(modifier = Modifier.weight(1f)) {
                                            Text(poi.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold)
                                            Text(
                                                text = "${poi.category.label} • ${String.format(Locale.US, "%.1f km", poi.distanceMeters / 1000.0)}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = accents.cyan
                                            )
                                        }
                                        Button(onClick = {
                                            val uri = Uri.parse("geo:${poi.latitude},${poi.longitude}?q=${poi.latitude},${poi.longitude}(${Uri.encode(poi.name)})")
                                            runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, uri)) }
                                        }) {
                                            Icon(Icons.Rounded.Directions, contentDescription = null)
                                            Text("Git")
                                        }
                                    }
                                }
                            }
                            item { Spacer(modifier = Modifier.height(16.dp)) }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FullscreenMapScreen(
    telemetry: TelemetryState,
    userPreferences: UserPreferences,
    pois: List<NearbyPoi>,
    pins: List<RoutePinEntity>,
    onToggleHeadingUp: () -> Unit,
    onDropPin: (category: String, label: String) -> Unit,
    onBack: () -> Unit
) {
    BackHandler(onBack = onBack)
    val accents = LocalCockpitAccents.current
    val speed = telemetry.currentSpeedKmh.roundToInt()
    val isOver = telemetry.speedLimitKmh > 0 && speed > telemetry.speedLimitKmh

    Box(modifier = Modifier.fillMaxSize()) {
        RoutePathCanvas(
            points = telemetry.livePoints,
            modifier = Modifier.fillMaxSize(),
            tileStyle = userPreferences.mapTileStyle,
            interactive = true,
            speedLimitKmh = telemetry.speedLimitKmh,
            parkedCar = userPreferences.parkedCar,
            currentLat = telemetry.lastLatitude,
            currentLon = telemetry.lastLongitude,
            bearingDegrees = telemetry.bearingDegrees,
            headingUp = userPreferences.mapFollowHeading,
            onToggleHeadingUp = onToggleHeadingUp,
            onToggleFullscreen = onBack,
            isFullscreen = true,
            pois = pois,
            routePins = pins
        )

        // Speed & Back overlay at TopStart
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier
                .align(Alignment.TopStart)
                .padding(12.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                IconButton(onClick = onBack, modifier = Modifier.testTag("fullscreen_map_back_btn")) {
                    Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                }
                Text(
                    text = "$speed km/s",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Black,
                    color = if (isOver) accents.coral else accents.cyan
                )
                if (telemetry.speedLimitKmh > 0) {
                    Surface(
                        color = if (isOver) accents.coral.copy(alpha = 0.25f) else accents.amber.copy(alpha = 0.2f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text(
                            text = "${telemetry.speedLimitKmh}",
                            color = if (isOver) accents.coral else accents.amber,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                        )
                    }
                }
            }
        }

        // Quick pin bar at BottomCenter
        Surface(
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
            shape = RoundedCornerShape(20.dp),
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .padding(bottom = 14.dp)
        ) {
            Row(
                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(Icons.Rounded.AddLocationAlt, contentDescription = null, tint = accents.cyan)
                listOf(
                    "BREAK" to "Mola",
                    "RADAR" to "Radar",
                    "ROADWORK" to "Çalışma",
                    "VIEW" to "Manzara"
                ).forEach { (cat, lbl) ->
                    FilterChip(
                        selected = false,
                        onClick = { onDropPin(cat, lbl) },
                        label = { Text(lbl) }
                    )
                }
            }
        }
    }
}

private fun compassLabel(bearing: Float?): String {
    if (bearing == null) return "--"
    val dirs = listOf("K", "KD", "D", "GD", "G", "GB", "B", "KB")
    val idx = (((bearing + 22.5f) % 360f) / 45f).toInt().coerceIn(0, 7)
    return "${dirs[idx]} ${bearing.roundToInt()}°"
}
