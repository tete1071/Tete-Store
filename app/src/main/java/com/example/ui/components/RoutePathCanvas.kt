package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableDoubleStateOf
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.ColorMatrix
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.local.MapTileStyle
import com.example.data.local.ParkedCarLocation
import com.example.data.local.RoutePinEntity
import com.example.data.local.TrackPointEntity
import com.example.data.poi.NearbyPoi
import com.example.data.poi.PoiCategory
import com.example.ui.theme.LocalCockpitAccents
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.ln
import kotlin.math.max
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private data class SlippyTile(val z: Int, val x: Int, val y: Int)

/**
 * GPU dark-mode filter (invert + 180° hue-rotate) that turns free standard OpenStreetMap tiles
 * into a warm obsidian night map keeping blue water, green parks, amber highways, and crisp labels.
 */
private val DarkNightMapColorFilter = ColorFilter.colorMatrix(
    ColorMatrix(
        floatArrayOf(
            0.4879f, -1.2155f, -0.1224f, 0.0f, 239f,
            -0.3621f, -0.3655f, -0.1224f, 0.0f, 239f,
            -0.3621f, -1.2155f, 0.7276f, 0.0f, 243f,
            0.0f, 0.0f, 0.0f, 1.0f, 0.0f
        )
    )
)

/**
 * 100% free, zero-API-key native raster map canvas powered by OpenStreetMap tiles
 * with disk+memory caching, optional TomTom traffic overlay, smooth touch pan/zoom, live vehicle arrow,
 * active route polylines, recorded GPS tracks, comparison route, pins, parked car, and POIs.
 */
@Composable
fun RoutePathCanvas(
    points: List<TrackPointEntity>,
    modifier: Modifier = Modifier,
    emptyMessage: String = "Rota izi, yol kaydı başlatıldığında burada çizilir.",
    tileStyle: MapTileStyle = MapTileStyle.DARK,
    interactive: Boolean = false,
    selectedIndex: Int? = null,
    comparisonPoints: List<TrackPointEntity> = emptyList(),
    speedLimitKmh: Int = 90,
    parkedCar: ParkedCarLocation? = null,
    currentLat: Double? = null,
    currentLon: Double? = null,
    bearingDegrees: Float? = null,
    showHighlights: Boolean = true,
    headingUp: Boolean = false,
    onToggleHeadingUp: (() -> Unit)? = null,
    onToggleFullscreen: (() -> Unit)? = null,
    isFullscreen: Boolean = false,
    pois: List<NearbyPoi> = emptyList(),
    routePins: List<RoutePinEntity> = emptyList(),
    navigationRoute: List<Pair<Double, Double>> = emptyList(),
    showTrafficLayer: Boolean = false,
    tomtomApiKey: String = "",
    showOverlays: Boolean = true
) {
    val context = LocalContext.current
    val accents = LocalCockpitAccents.current
    val cleanTrafficKey = remember(tomtomApiKey) { tomtomApiKey.trim() }
    val trafficActive = showTrafficLayer && cleanTrafficKey.isNotEmpty() && tileStyle != MapTileStyle.RADAR

    var widthPx by remember { mutableIntStateOf(0) }
    var heightPx by remember { mutableIntStateOf(0) }
    var zoomFloat by remember { mutableFloatStateOf(15.2f) }
    var centerLat by remember { mutableDoubleStateOf(39.9208) }
    var centerLon by remember { mutableDoubleStateOf(32.8541) }
    var userPanned by remember { mutableStateOf(false) }
    var initializedCamera by remember { mutableStateOf(false) }
    var recenterTick by remember { mutableIntStateOf(0) }

    val loadedTiles = remember { mutableStateMapOf<SlippyTile, Bitmap>() }
    val trafficTiles = remember { mutableStateMapOf<SlippyTile, Bitmap>() }

    // Fit camera to live GPS fix or route bounds
    LaunchedEffect(
        currentLat,
        currentLon,
        points.size,
        comparisonPoints.size,
        navigationRoute.size,
        parkedCar,
        recenterTick,
        widthPx,
        heightPx
    ) {
        if (userPanned && recenterTick == 0) return@LaunchedEffect
        val liveValid = currentLat != null && currentLon != null && currentLat.isFinite() && currentLon.isFinite()
        if (liveValid) {
            centerLat = currentLat!!
            centerLon = currentLon!!
            if (!initializedCamera || recenterTick > 0) {
                zoomFloat = if (isFullscreen) 16.0f else 15.2f
                initializedCamera = true
            }
            return@LaunchedEffect
        }
        if (initializedCamera && recenterTick == 0) return@LaunchedEffect
        val allLats = buildList {
            points.forEach { if (it.latitude.isFinite()) add(it.latitude) }
            comparisonPoints.forEach { if (it.latitude.isFinite()) add(it.latitude) }
            navigationRoute.forEach { if (it.first.isFinite()) add(it.first) }
            parkedCar?.let { if (it.latitude.isFinite()) add(it.latitude) }
        }
        val allLons = buildList {
            points.forEach { if (it.longitude.isFinite()) add(it.longitude) }
            comparisonPoints.forEach { if (it.longitude.isFinite()) add(it.longitude) }
            navigationRoute.forEach { if (it.second.isFinite()) add(it.second) }
            parkedCar?.let { if (it.longitude.isFinite()) add(it.longitude) }
        }
        if (allLats.isNotEmpty() && allLons.isNotEmpty()) {
            val minLat = allLats.minOrNull()!!
            val maxLat = allLats.maxOrNull()!!
            val minLon = allLons.minOrNull()!!
            val maxLon = allLons.maxOrNull()!!
            centerLat = (minLat + maxLat) / 2.0
            centerLon = (minLon + maxLon) / 2.0
            val spanLat = (maxLat - minLat).coerceAtLeast(0.002)
            val spanLon = (maxLon - minLon).coerceAtLeast(0.002)
            val fitZoom = min(
                ln(180.0 / spanLat) / ln(2.0),
                ln(360.0 / spanLon) / ln(2.0)
            ).toFloat()
            zoomFloat = fitZoom.coerceIn(10f, 16.5f)
            initializedCamera = true
        }
    }

    val tileZ = zoomFloat.roundToInt().coerceIn(3, 18)
    val visibleTiles = remember(centerLat, centerLon, tileZ, widthPx, heightPx, tileStyle) {
        if (tileStyle == MapTileStyle.RADAR || widthPx <= 0 || heightPx <= 0) {
            emptyList()
        } else {
            val cx = lonToTileX(centerLon, tileZ)
            val cy = latToTileY(centerLat, tileZ)
            val halfCols = ceil(widthPx / 512.0).toInt() + 1
            val halfRows = ceil(heightPx / 512.0).toInt() + 1
            val maxTile = 1 shl tileZ
            buildList {
                for (dx in -halfCols..halfCols) {
                    for (dy in -halfRows..halfRows) {
                        val ty = cy.toInt() + dy
                        if (ty in 0 until maxTile) {
                            val tx = (((cx.toInt() + dx) % maxTile) + maxTile) % maxTile
                            add(Triple(dx * dx + dy * dy, SlippyTile(tileZ, tx, ty), Unit))
                        }
                    }
                }
            }
                .sortedBy { it.first }
                .take(64)
                .map { it.second }
        }
    }

    LaunchedEffect(visibleTiles, tileStyle) {
        if (tileStyle == MapTileStyle.RADAR) return@LaunchedEffect
        if (loadedTiles.size > 160) {
            val keep = visibleTiles.toSet()
            loadedTiles.keys.toList().forEach { k ->
                if (k !in keep) loadedTiles.remove(k)
            }
        }
        visibleTiles.forEach { tile ->
            val cached = OsmTileCache.getCachedBitmap(tileStyle, tile.z, tile.x, tile.y)
            if (cached != null) {
                loadedTiles[tile] = cached
            } else if (!loadedTiles.containsKey(tile)) {
                launch {
                    OsmTileCache.loadTile(context, tileStyle, tile.z, tile.x, tile.y)?.let { bmp ->
                        loadedTiles[tile] = bmp
                    }
                }
            }
        }
    }

    LaunchedEffect(visibleTiles, trafficActive, cleanTrafficKey) {
        if (!trafficActive) {
            trafficTiles.clear()
            return@LaunchedEffect
        }
        val keep = visibleTiles.toSet()
        trafficTiles.keys.toList().forEach { k ->
            if (k !in keep) trafficTiles.remove(k)
        }
        visibleTiles.forEach { tile ->
            val cached = TrafficTileCache.getCachedBitmap(cleanTrafficKey, tile.z, tile.x, tile.y)
            if (cached != null) {
                trafficTiles[tile] = cached
            } else {
                launch {
                    TrafficTileCache.loadTile(cleanTrafficKey, tile.z, tile.x, tile.y)?.let { bmp ->
                        trafficTiles[tile] = bmp
                    }
                }
            }
        }
    }

    val bgColor = when (tileStyle) {
        MapTileStyle.STANDARD -> Color(0xFFE6EDF5)
        MapTileStyle.RADAR -> Color(0xFF0A0F14)
        MapTileStyle.DARK -> Color(0xFF141317)
    }

    Box(
        modifier = modifier
            .clipToBounds()
            .background(bgColor)
            .onSizeChanged {
                widthPx = it.width
                heightPx = it.height
            }
            .then(
                if (interactive) {
                    Modifier.pointerInput(tileZ) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            userPanned = true
                            val nextZoom = (zoomFloat + (ln(zoom.toDouble()) / ln(2.0)).toFloat()).coerceIn(5f, 18f)
                            val worldSize = 256.0 * 2.0.pow(nextZoom.toDouble())
                            val dLon = (-pan.x / worldSize) * 360.0
                            val dLat = (pan.y / worldSize) * 360.0 * cos(Math.toRadians(centerLat)).coerceAtLeast(0.15)
                            zoomFloat = nextZoom
                            centerLon = (centerLon + dLon).coerceIn(-180.0, 180.0)
                            centerLat = (centerLat + dLat).coerceIn(-85.0, 85.0)
                        }
                    }
                } else {
                    Modifier
                }
            )
    ) {
        val mapRotation = if (headingUp && bearingDegrees != null && bearingDegrees.isFinite()) -bearingDegrees else 0f
        val accentColor = accents.cyan

        Canvas(modifier = Modifier.fillMaxSize()) {
            val w = size.width
            val h = size.height
            val cxPx = w / 2f
            val cyPx = h / 2f
            val scale = 2.0.pow((zoomFloat - tileZ).toDouble()).toFloat()
            val tileDrawSize = (256f * scale).roundToInt().coerceAtLeast(1)
            val centerTileX = lonToTileX(centerLon, tileZ)
            val centerTileY = latToTileY(centerLat, tileZ)

            fun project(lat: Double, lon: Double): Offset {
                val tx = lonToTileX(lon, tileZ)
                val ty = latToTileY(lat, tileZ)
                return Offset(
                    x = cxPx + ((tx - centerTileX) * 256.0 * scale).toFloat(),
                    y = cyPx + ((ty - centerTileY) * 256.0 * scale).toFloat()
                )
            }

            rotate(degrees = mapRotation, pivot = Offset(cxPx, cyPx)) {
                // 1. Tiles or Radar grid
                if (tileStyle == MapTileStyle.RADAR) {
                    val step = 64f
                    val gridCol = Color(0xFF1E3245)
                    var gx = 0f
                    while (gx <= w) {
                        drawLine(gridCol, Offset(gx, 0f), Offset(gx, h), strokeWidth = 1f)
                        gx += step
                    }
                    var gy = 0f
                    while (gy <= h) {
                        drawLine(gridCol, Offset(0f, gy), Offset(w, gy), strokeWidth = 1f)
                        gy += step
                    }
                    drawCircle(gridCol.copy(alpha = 0.7f), radius = min(w, h) * 0.25f, center = Offset(cxPx, cyPx), style = Stroke(1.5f))
                    drawCircle(gridCol.copy(alpha = 0.45f), radius = min(w, h) * 0.45f, center = Offset(cxPx, cyPx), style = Stroke(1.5f))
                } else {
                    val maxTile = 1 shl tileZ
                    visibleTiles.forEach { tile ->
                        val bmp = loadedTiles[tile]
                        var dx = tile.x - centerTileX
                        if (dx > maxTile / 2.0) dx -= maxTile
                        if (dx < -maxTile / 2.0) dx += maxTile
                        val left = (cxPx + dx * 256.0 * scale).roundToInt()
                        val top = (cyPx + (tile.y - centerTileY) * 256.0 * scale).roundToInt()
                        if (bmp != null) {
                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset(left, top),
                                dstSize = IntSize(tileDrawSize + 1, tileDrawSize + 1),
                                colorFilter = if (tileStyle == MapTileStyle.DARK) DarkNightMapColorFilter else null
                            )
                        }
                        if (trafficActive) {
                            trafficTiles[tile]?.let { tbmp ->
                                drawImage(
                                    image = tbmp.asImageBitmap(),
                                    dstOffset = IntOffset(left, top),
                                    dstSize = IntSize(tileDrawSize + 1, tileDrawSize + 1),
                                    alpha = 0.85f
                                )
                            }
                        }
                    }
                }

                // 2. Comparison route
                if (comparisonPoints.size >= 2) {
                    val path = Path()
                    comparisonPoints.forEachIndexed { idx, pt ->
                        if (pt.latitude.isFinite() && pt.longitude.isFinite()) {
                            val o = project(pt.latitude, pt.longitude)
                            if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFFA78BFA),
                        style = Stroke(
                            width = 6f,
                            cap = StrokeCap.Round,
                            join = StrokeJoin.Round,
                            pathEffect = PathEffect.dashPathEffect(floatArrayOf(16f, 10f))
                        )
                    )
                }

                // 3. Recorded GPS track
                if (points.size >= 2) {
                    val path = Path()
                    points.forEachIndexed { idx, pt ->
                        if (pt.latitude.isFinite() && pt.longitude.isFinite()) {
                            val o = project(pt.latitude, pt.longitude)
                            if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFF0A0F14).copy(alpha = 0.65f),
                        style = Stroke(width = 11f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = path,
                        color = accentColor,
                        style = Stroke(width = 6.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                }

                // 4. Active navigation route
                if (navigationRoute.size >= 2) {
                    val path = Path()
                    navigationRoute.forEachIndexed { idx, (lat, lon) ->
                        if (lat.isFinite() && lon.isFinite()) {
                            val o = project(lat, lon)
                            if (idx == 0) path.moveTo(o.x, o.y) else path.lineTo(o.x, o.y)
                        }
                    }
                    drawPath(
                        path = path,
                        color = Color(0xFF0B1929),
                        style = Stroke(width = 15f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    drawPath(
                        path = path,
                        color = Color(0xFF38BDF8),
                        style = Stroke(width = 8.5f, cap = StrokeCap.Round, join = StrokeJoin.Round)
                    )
                    val dest = navigationRoute.last()
                    val destOff = project(dest.first, dest.second)
                    drawCircle(Color.White, radius = 12f, center = destOff)
                    drawCircle(Color(0xFFFF6B57), radius = 8f, center = destOff)
                }

                // 5. Start/end dots on recorded trips
                if (showHighlights && currentLat == null && points.size >= 2) {
                    val startOff = project(points.first().latitude, points.first().longitude)
                    val endOff = project(points.last().latitude, points.last().longitude)
                    drawCircle(Color.White, radius = 10f, center = startOff)
                    drawCircle(Color(0xFF22C55E), radius = 7f, center = startOff)
                    drawCircle(Color.White, radius = 10f, center = endOff)
                    drawCircle(Color(0xFFEF4444), radius = 7f, center = endOff)
                }

                // 6. POIs
                pois.take(28).forEach { poi ->
                    if (poi.latitude.isFinite() && poi.longitude.isFinite()) {
                        val o = project(poi.latitude, poi.longitude)
                        val c = when (poi.category) {
                            PoiCategory.FUEL -> Color(0xFFF59E0B)
                            PoiCategory.CHARGING -> Color(0xFF10B981)
                            PoiCategory.PARKING -> Color(0xFF38BDF8)
                            PoiCategory.REST -> Color(0xFFA78BFA)
                            PoiCategory.HOSPITAL -> Color(0xFFEF4444)
                            PoiCategory.PHARMACY -> Color(0xFF22C55E)
                        }
                        drawCircle(Color.White, radius = 9f, center = o)
                        drawCircle(c, radius = 6.5f, center = o)
                    }
                }

                // 7. Route pins
                routePins.take(40).forEach { pin ->
                    if (pin.latitude.isFinite() && pin.longitude.isFinite()) {
                        val o = project(pin.latitude, pin.longitude)
                        drawCircle(Color.White, radius = 8f, center = o)
                        drawCircle(Color(0xFF38BDF8), radius = 5.5f, center = o)
                    }
                }

                // 8. Parked car
                if (parkedCar != null && parkedCar.latitude.isFinite() && parkedCar.longitude.isFinite()) {
                    val o = project(parkedCar.latitude, parkedCar.longitude)
                    drawCircle(Color.White, radius = 11f, center = o)
                    drawCircle(Color(0xFFF59E0B), radius = 8f, center = o)
                }

                // 9. Scrubber highlight
                selectedIndex?.let { idx -> points.getOrNull(idx) }?.let { pt ->
                    if (pt.latitude.isFinite() && pt.longitude.isFinite()) {
                        val o = project(pt.latitude, pt.longitude)
                        drawCircle(accentColor.copy(alpha = 0.35f), radius = 16f, center = o)
                        drawCircle(Color.White, radius = 8f, center = o)
                    }
                }

                // 10. Live vehicle arrowhead
                if (currentLat != null && currentLon != null && currentLat.isFinite() && currentLon.isFinite()) {
                    val o = project(currentLat, currentLon)
                    val arrowDeg = bearingDegrees?.takeIf { it.isFinite() } ?: 0f
                    rotate(degrees = arrowDeg, pivot = o) {
                        drawCircle(accentColor.copy(alpha = 0.28f), radius = 24f, center = o)
                        val outer = Path().apply {
                            moveTo(o.x, o.y - 18f)
                            lineTo(o.x + 14f, o.y + 13f)
                            lineTo(o.x, o.y + 6f)
                            lineTo(o.x - 14f, o.y + 13f)
                            close()
                        }
                        val inner = Path().apply {
                            moveTo(o.x, o.y - 13f)
                            lineTo(o.x + 9.5f, o.y + 9f)
                            lineTo(o.x, o.y + 3.5f)
                            lineTo(o.x - 9.5f, o.y + 9f)
                            close()
                        }
                        drawPath(outer, Color.White)
                        drawPath(inner, accentColor)
                    }
                }
            }
        }

        if (points.isEmpty() && comparisonPoints.isEmpty() && navigationRoute.isEmpty() &&
            currentLat == null && parkedCar == null && showOverlays
        ) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(10.dp)
            ) {
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }

        if (showOverlays && tileStyle != MapTileStyle.RADAR) {
            Text(
                text = "© OpenStreetMap",
                fontSize = 9.sp,
                color = if (tileStyle == MapTileStyle.STANDARD) Color.Black.copy(alpha = 0.6f) else Color.White.copy(alpha = 0.52f),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(horizontal = 8.dp, vertical = 4.dp)
            )
        }

        if (showOverlays && (onToggleHeadingUp != null || onToggleFullscreen != null)) {
            Row(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(8.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                if (onToggleHeadingUp != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accents.cardBorder)
                    ) {
                        IconButton(onClick = onToggleHeadingUp) {
                            Icon(
                                imageVector = if (headingUp) Icons.Rounded.Navigation else Icons.Rounded.Explore,
                                contentDescription = if (headingUp) "Yöne Göre Dönük" else "Kuzey Yukarı",
                                tint = if (headingUp) accents.cyan else MaterialTheme.colorScheme.onSurface,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
                if (onToggleFullscreen != null) {
                    Surface(
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                        shape = RoundedCornerShape(12.dp),
                        border = BorderStroke(1.dp, accents.cardBorder)
                    ) {
                        IconButton(onClick = onToggleFullscreen) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = if (isFullscreen) "Tam Ekrandan Çık" else "Tam Ekran",
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }

        if (showOverlays && interactive) {
            Surface(
                color = MaterialTheme.colorScheme.surface.copy(alpha = 0.9f),
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, accents.cardBorder),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Column {
                    IconButton(onClick = { zoomFloat = (zoomFloat + 1f).coerceAtMost(18f) }) {
                        Icon(Icons.Rounded.Add, contentDescription = "Yakınlaştır", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { zoomFloat = (zoomFloat - 1f).coerceAtLeast(5f) }) {
                        Icon(Icons.Rounded.Remove, contentDescription = "Uzaklaştır", modifier = Modifier.size(20.dp))
                    }
                    IconButton(onClick = { userPanned = false; recenterTick++ }) {
                        Icon(Icons.Rounded.MyLocation, contentDescription = "Ortala", modifier = Modifier.size(20.dp))
                    }
                }
            }
        }
    }
}

private fun lonToTileX(lon: Double, zoom: Int): Double {
    return (lon + 180.0) / 360.0 * (1 shl zoom)
}

private fun latToTileY(lat: Double, zoom: Int): Double {
    val clamped = lat.coerceIn(-85.0511, 85.0511)
    val rad = Math.toRadians(clamped)
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0 * (1 shl zoom)
}
