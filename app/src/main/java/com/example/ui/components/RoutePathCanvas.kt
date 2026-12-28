package com.example.ui.components

import android.graphics.Bitmap
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Explore
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.MyLocation
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.Remove
import androidx.compose.material.icons.rounded.Route
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.nativeCanvas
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
import com.example.location.TripAnalyticsCalculator
import com.example.ui.theme.LocalCockpitAccents
import kotlinx.coroutines.launch
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.ceil
import kotlin.math.cos
import kotlin.math.floor
import kotlin.math.hypot
import kotlin.math.ln
import kotlin.math.min
import kotlin.math.pow
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.tan

private data class TileCoord(val z: Int, val x: Int, val y: Int)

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
    val gridColor = MaterialTheme.colorScheme.outline.copy(alpha = 0.25f)

    var canvasWidthPx by remember { mutableIntStateOf(0) }
    var canvasHeightPx by remember { mutableIntStateOf(0) }
    var userZoomOffset by remember { mutableFloatStateOf(0f) }
    var panOffsetPx by remember { mutableStateOf(Offset.Zero) }

    val loadedTiles = remember { mutableStateMapOf<TileCoord, Bitmap>() }
    val loadedTrafficTiles = remember { mutableStateMapOf<TileCoord, Bitmap>() }
    var trafficRefreshTick by remember { mutableIntStateOf(0) }
    val cleanTrafficKey = remember(tomtomApiKey) { tomtomApiKey.trim() }
    val trafficActive = showTrafficLayer && cleanTrafficKey.isNotEmpty() && tileStyle != MapTileStyle.RADAR

    // Continuous angle tracking to avoid 359 -> 0 degree jump when rotating map
    var continuousTargetAngle by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(headingUp, bearingDegrees) {
        val desired = if (headingUp && bearingDegrees != null) -bearingDegrees else 0f
        val delta = ((desired - continuousTargetAngle + 540f) % 360f) - 180f
        continuousTargetAngle += delta
    }
    val animatedRotation by animateFloatAsState(
        targetValue = continuousTargetAngle,
        animationSpec = tween(durationMillis = 380),
        label = "mapRotation"
    )

    val allBoundPoints = remember(points, comparisonPoints, parkedCar, currentLat, currentLon, pois, routePins, navigationRoute) {
        buildList {
            if (navigationRoute.size >= 2) {
                navigationRoute.forEach { if (it.first.isFinite() && it.second.isFinite()) add(it) }
            }
            points.forEach { if (it.latitude.isFinite() && it.longitude.isFinite()) add(it.latitude to it.longitude) }
            comparisonPoints.forEach { if (it.latitude.isFinite() && it.longitude.isFinite()) add(it.latitude to it.longitude) }
            if (isEmpty() && currentLat != null && currentLon != null && currentLat.isFinite() && currentLon.isFinite()) {
                add(currentLat to currentLon)
            }
            if (isEmpty() && parkedCar != null && parkedCar.latitude.isFinite() && parkedCar.longitude.isFinite()) {
                add(parkedCar.latitude to parkedCar.longitude)
            }
            if (isEmpty() && pois.isNotEmpty()) {
                pois.take(8).forEach { if (it.latitude.isFinite() && it.longitude.isFinite()) add(it.latitude to it.longitude) }
            }
            if (isEmpty() && routePins.isNotEmpty()) {
                routePins.forEach { if (it.latitude.isFinite() && it.longitude.isFinite()) add(it.latitude to it.longitude) }
            }
        }
    }

    val analysis = remember(points, speedLimitKmh, showHighlights) {
        if (showHighlights && points.size >= 2) {
            TripAnalyticsCalculator.analyze(points, speedLimitKmh)
        } else null
    }

    val followLiveVehicle = headingUp && currentLat != null && currentLon != null && selectedIndex == null

    val camera = remember(
        allBoundPoints,
        canvasWidthPx,
        canvasHeightPx,
        userZoomOffset,
        panOffsetPx,
        followLiveVehicle,
        currentLat,
        currentLon
    ) {
        if (followLiveVehicle && currentLat != null && currentLon != null && canvasWidthPx > 0 && canvasHeightPx > 0) {
            val finalZoom = (17.2f + userZoomOffset).coerceIn(3f, 19f)
            MercatorCamera(
                centerLat = currentLat,
                centerLon = currentLon,
                zoomFloat = finalZoom,
                tileZoom = finalZoom.roundToInt().coerceIn(3, 19),
                panPx = panOffsetPx
            )
        } else {
            computeMercatorCamera(
                coords = allBoundPoints,
                widthPx = canvasWidthPx.toFloat(),
                heightPx = canvasHeightPx.toFloat(),
                zoomOffset = userZoomOffset,
                panPx = panOffsetPx
            )
        }
    }

    val visibleTiles = remember(camera, tileStyle, canvasWidthPx, canvasHeightPx, headingUp) {
        if (tileStyle == MapTileStyle.RADAR || camera == null || canvasWidthPx <= 0 || canvasHeightPx <= 0) {
            emptyList()
        } else {
            computeVisibleTiles(
                camera = camera,
                widthPx = canvasWidthPx.toFloat(),
                heightPx = canvasHeightPx.toFloat(),
                includeRotationPadding = headingUp
            )
        }
    }

    LaunchedEffect(visibleTiles, tileStyle) {
        if (tileStyle == MapTileStyle.RADAR) return@LaunchedEffect
        visibleTiles.forEach { tile ->
            val cached = OsmTileCache.getCachedBitmap(tileStyle, tile.z, tile.x, tile.y)
            if (cached != null) {
                loadedTiles[tile] = cached
            } else if (!loadedTiles.containsKey(tile)) {
                launch {
                    val bmp = OsmTileCache.loadTile(context, tileStyle, tile.z, tile.x, tile.y)
                    if (bmp != null) {
                        loadedTiles[tile] = bmp
                    }
                }
            }
        }
    }

    LaunchedEffect(trafficActive, cleanTrafficKey) {
        loadedTrafficTiles.clear()
        if (!trafficActive) return@LaunchedEffect
        while (true) {
            kotlinx.coroutines.delay(120_000L)
            trafficRefreshTick += 1
        }
    }

    LaunchedEffect(visibleTiles, trafficActive, cleanTrafficKey, trafficRefreshTick) {
        if (!trafficActive) return@LaunchedEffect
        visibleTiles.forEach { tile ->
            val cached = TrafficTileCache.getCachedBitmap(cleanTrafficKey, tile.z, tile.x, tile.y)
            if (cached != null) {
                loadedTrafficTiles[tile] = cached
            } else {
                launch {
                    val bmp = TrafficTileCache.loadTile(cleanTrafficKey, tile.z, tile.x, tile.y)
                    if (bmp != null) {
                        loadedTrafficTiles[tile] = bmp
                    }
                }
            }
        }
    }

    val gestureModifier = if (interactive) {
        Modifier.pointerInput(Unit) {
            detectTransformGestures { _, pan, zoom, _ ->
                if (zoom != 1f) {
                    val deltaZ = ln(zoom.toDouble()).toFloat() / ln(2.0).toFloat()
                    userZoomOffset = (userZoomOffset + deltaZ).coerceIn(-3f, 4f)
                }
                panOffsetPx += pan
            }
        }
    } else {
        Modifier
    }

    Box(
        modifier = modifier
            .onSizeChanged {
                canvasWidthPx = it.width
                canvasHeightPx = it.height
            }
            .then(gestureModifier)
    ) {
        Canvas(modifier = Modifier.fillMaxSize()) {
            drawRadarGrid(gridColor)

            val pivot = Offset(size.width / 2f, size.height / 2f)

            rotate(degrees = animatedRotation, pivot = pivot) {
                if (camera != null && tileStyle != MapTileStyle.RADAR) {
                    val tileSizeOnScreen = 256f * 2f.pow(camera.zoomFloat - camera.tileZoom)
                    val worldScale = 256.0 * 2.0.pow(camera.zoomFloat.toDouble())
                    val centerWorldX = lonToNormX(camera.centerLon) * worldScale
                    val centerWorldY = latToNormY(camera.centerLat) * worldScale
                    val tileFilter = if (tileStyle == MapTileStyle.DARK) DarkNightMapColorFilter else null

                    visibleTiles.forEach { tile ->
                        val bmp = loadedTiles[tile] ?: return@forEach
                        if (bmp.isRecycled) return@forEach
                        val tileWorldX = tile.x * tileSizeOnScreen.toDouble()
                        val tileWorldY = tile.y * tileSizeOnScreen.toDouble()
                        val left = (size.width / 2f + (tileWorldX - centerWorldX) + camera.panPx.x).toFloat()
                        val top = (size.height / 2f + (tileWorldY - centerWorldY) + camera.panPx.y).toFloat()

                        drawImage(
                            image = bmp.asImageBitmap(),
                            dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                            dstSize = IntSize(ceil(tileSizeOnScreen).toInt() + 1, ceil(tileSizeOnScreen).toInt() + 1),
                            colorFilter = tileFilter,
                            filterQuality = androidx.compose.ui.graphics.FilterQuality.High
                        )
                    }

                    // Overlay live transparent TomTom traffic flow tiles (never inverted so red/yellow/green stay vivid)
                    if (trafficActive && loadedTrafficTiles.isNotEmpty()) {
                        visibleTiles.forEach { tile ->
                            val bmp = loadedTrafficTiles[tile] ?: return@forEach
                            if (bmp.isRecycled) return@forEach
                            val tileWorldX = tile.x * tileSizeOnScreen.toDouble()
                            val tileWorldY = tile.y * tileSizeOnScreen.toDouble()
                            val left = (size.width / 2f + (tileWorldX - centerWorldX) + camera.panPx.x).toFloat()
                            val top = (size.height / 2f + (tileWorldY - centerWorldY) + camera.panPx.y).toFloat()

                            drawImage(
                                image = bmp.asImageBitmap(),
                                dstOffset = IntOffset(left.roundToInt(), top.roundToInt()),
                                dstSize = IntSize(ceil(tileSizeOnScreen).toInt() + 1, ceil(tileSizeOnScreen).toInt() + 1),
                                alpha = 0.78f,
                                filterQuality = androidx.compose.ui.graphics.FilterQuality.High
                            )
                        }
                    }
                }

                if (camera != null) {
                    fun latLonToScreen(lat: Double, lon: Double): Offset {
                        val worldScale = 256.0 * 2.0.pow(camera.zoomFloat.toDouble())
                        val ptX = lonToNormX(lon) * worldScale
                        val ptY = latToNormY(lat) * worldScale
                        val cX = lonToNormX(camera.centerLon) * worldScale
                        val cY = latToNormY(camera.centerLat) * worldScale
                        return Offset(
                            x = (size.width / 2f + (ptX - cX) + camera.panPx.x).toFloat(),
                            y = (size.height / 2f + (ptY - cY) + camera.panPx.y).toFloat()
                        )
                    }

                    // Nearby POIs
                    pois.take(30).forEach { poi ->
                        val off = latLonToScreen(poi.latitude, poi.longitude)
                        if (off.x in -150f..(size.width + 150f) && off.y in -150f..(size.height + 150f)) {
                            val poiColor = when (poi.category) {
                                PoiCategory.FUEL -> accents.amber
                                PoiCategory.CHARGING -> accents.emerald
                                PoiCategory.PARKING -> accents.cyan
                                PoiCategory.REST -> Color(0xFFA78BFA)
                                PoiCategory.HOSPITAL -> accents.coral
                                PoiCategory.PHARMACY -> Color(0xFF22C55E)
                            }
                            val letter = when (poi.category) {
                                PoiCategory.FUEL -> "Y"
                                PoiCategory.CHARGING -> "Ş"
                                PoiCategory.PARKING -> "P"
                                PoiCategory.REST -> "M"
                                PoiCategory.HOSPITAL -> "H"
                                PoiCategory.PHARMACY -> "E"
                            }
                            drawCircle(color = poiColor.copy(alpha = 0.28f), radius = 12.dp.toPx(), center = off)
                            drawCircle(color = poiColor, radius = 7.5.dp.toPx(), center = off)
                            drawIntoCanvas { canvas ->
                                val paint = android.graphics.Paint().apply {
                                    color = android.graphics.Color.BLACK
                                    textSize = 9.sp.toPx()
                                    isFakeBoldText = true
                                    textAlign = android.graphics.Paint.Align.CENTER
                                }
                                canvas.nativeCanvas.drawText(letter, off.x, off.y + 3.dp.toPx(), paint)
                            }
                        }
                    }

                    // Comparison route overlay (dashed purple)
                    if (comparisonPoints.size >= 2) {
                        val compDash = PathEffect.dashPathEffect(floatArrayOf(12f, 8f))
                        for (i in 0 until comparisonPoints.lastIndex) {
                            drawLine(
                                color = Color(0xFFA78BFA).copy(alpha = 0.85f),
                                start = latLonToScreen(comparisonPoints[i].latitude, comparisonPoints[i].longitude),
                                end = latLonToScreen(comparisonPoints[i + 1].latitude, comparisonPoints[i + 1].longitude),
                                strokeWidth = 3.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                pathEffect = compDash
                            )
                        }
                    }

                    // Active in-app turn-by-turn navigation route polyline
                    if (navigationRoute.size >= 2) {
                        val navPath = Path().apply {
                            val firstOff = latLonToScreen(navigationRoute.first().first, navigationRoute.first().second)
                            moveTo(firstOff.x, firstOff.y)
                            for (i in 1 until navigationRoute.size) {
                                val off = latLonToScreen(navigationRoute[i].first, navigationRoute[i].second)
                                lineTo(off.x, off.y)
                            }
                        }
                        drawPath(
                            path = navPath,
                            color = Color(0xFF061626).copy(alpha = 0.85f),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 11.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = androidx.compose.ui.graphics.StrokeJoin.Round
                            )
                        )
                        drawPath(
                            path = navPath,
                            color = Color(0xFF22D3EE),
                            style = androidx.compose.ui.graphics.drawscope.Stroke(
                                width = 6.5.dp.toPx(),
                                cap = StrokeCap.Round,
                                join = androidx.compose.ui.graphics.StrokeJoin.Round
                            )
                        )
                        val destOff = latLonToScreen(navigationRoute.last().first, navigationRoute.last().second)
                        drawCircle(color = accents.coral.copy(alpha = 0.3f), radius = 16.dp.toPx(), center = destOff)
                        drawCircle(color = Color.White, radius = 9.dp.toPx(), center = destOff)
                        drawCircle(color = accents.coral, radius = 6.dp.toPx(), center = destOff)
                    }

                    // Main route segments colored by speed
                    if (points.size == 1) {
                        val single = latLonToScreen(points.first().latitude, points.first().longitude)
                        drawCircle(color = accents.cyan.copy(alpha = 0.25f), radius = 16.dp.toPx(), center = single)
                        drawCircle(color = accents.cyan, radius = 6.dp.toPx(), center = single)
                    } else if (points.size >= 2) {
                        for (i in 0 until points.lastIndex) {
                            val p1 = points[i]
                            val p2 = points[i + 1]
                            drawLine(
                                color = Color.Black.copy(alpha = 0.45f),
                                start = latLonToScreen(p1.latitude, p1.longitude),
                                end = latLonToScreen(p2.latitude, p2.longitude),
                                strokeWidth = 8.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        for (i in 0 until points.lastIndex) {
                            val p1 = points[i]
                            val p2 = points[i + 1]
                            val segSpeed = (p1.speedKmh + p2.speedKmh) / 2f
                            val segColor = speedSegmentColor(
                                speed = segSpeed,
                                speedLimitKmh = speedLimitKmh,
                                emerald = accents.emerald,
                                cyan = accents.cyan,
                                amber = accents.amber,
                                coral = accents.coral
                            )
                            drawLine(
                                color = segColor,
                                start = latLonToScreen(p1.latitude, p1.longitude),
                                end = latLonToScreen(p2.latitude, p2.longitude),
                                strokeWidth = 5.dp.toPx(),
                                cap = StrokeCap.Round
                            )
                        }

                        analysis?.stopSpots?.forEach { stopPt ->
                            val off = latLonToScreen(stopPt.latitude, stopPt.longitude)
                            drawCircle(color = accents.amber.copy(alpha = 0.3f), radius = 9.dp.toPx(), center = off)
                            drawCircle(color = accents.amber, radius = 4.dp.toPx(), center = off)
                        }

                        analysis?.maxSpeedPoint?.let { maxPt ->
                            if (maxPt.speedKmh > 15f) {
                                val off = latLonToScreen(maxPt.latitude, maxPt.longitude)
                                drawCircle(color = accents.coral.copy(alpha = 0.3f), radius = 11.dp.toPx(), center = off)
                                drawCircle(color = accents.coral, radius = 5.dp.toPx(), center = off)
                            }
                        }

                        val startOffset = latLonToScreen(points.first().latitude, points.first().longitude)
                        val endOffset = latLonToScreen(points.last().latitude, points.last().longitude)

                        drawCircle(color = accents.emerald, radius = 6.5.dp.toPx(), center = startOffset)
                        drawCircle(color = Color.White, radius = 2.8.dp.toPx(), center = startOffset)

                        if (bearingDegrees != null && selectedIndex == null) {
                            drawDirectionalVehicle(
                                center = endOffset,
                                bearingDegrees = bearingDegrees,
                                primaryColor = accents.cyan
                            )
                        } else {
                            drawCircle(color = accents.cyan.copy(alpha = 0.28f), radius = 14.dp.toPx(), center = endOffset)
                            drawCircle(color = accents.cyan, radius = 6.5.dp.toPx(), center = endOffset)
                            drawCircle(color = Color.White, radius = 2.8.dp.toPx(), center = endOffset)
                        }

                        val selIdx = selectedIndex?.coerceIn(0, points.lastIndex)
                        if (selIdx != null) {
                            val selPt = points[selIdx]
                            val selOff = latLonToScreen(selPt.latitude, selPt.longitude)
                            drawCircle(color = Color.White.copy(alpha = 0.35f), radius = 18.dp.toPx(), center = selOff)
                            drawCircle(color = accents.amber, radius = 9.dp.toPx(), center = selOff)
                            drawCircle(color = Color.White, radius = 4.dp.toPx(), center = selOff)
                        }
                    } else if (currentLat != null && currentLon != null) {
                        val curOff = latLonToScreen(currentLat, currentLon)
                        drawDirectionalVehicle(
                            center = curOff,
                            bearingDegrees = bearingDegrees ?: 0f,
                            primaryColor = Color(0xFFD99A6C)
                        )
                    }

                    // User route pins
                    routePins.forEach { pin ->
                        val pinOff = latLonToScreen(pin.latitude, pin.longitude)
                        val pinColor = when (pin.category) {
                            "RADAR" -> accents.coral
                            "ROADWORK" -> accents.amber
                            "VIEW" -> accents.emerald
                            else -> accents.cyan
                        }
                        drawCircle(color = Color.White, radius = 8.dp.toPx(), center = pinOff)
                        drawCircle(color = pinColor, radius = 6.dp.toPx(), center = pinOff)
                    }

                    // Parked car marker
                    parkedCar?.let { car ->
                        val parkOff = latLonToScreen(car.latitude, car.longitude)
                        drawCircle(color = accents.emerald.copy(alpha = 0.25f), radius = 13.dp.toPx(), center = parkOff)
                        drawCircle(color = accents.emerald, radius = 8.dp.toPx(), center = parkOff)
                        drawIntoCanvas { canvas ->
                            val paint = android.graphics.Paint().apply {
                                color = android.graphics.Color.WHITE
                                textSize = 10.sp.toPx()
                                isFakeBoldText = true
                                textAlign = android.graphics.Paint.Align.CENTER
                            }
                            canvas.nativeCanvas.drawText("P", parkOff.x, parkOff.y + 3.5.dp.toPx(), paint)
                        }
                    }
                }
            }
        }

        if (points.isEmpty() && currentLat == null && parkedCar == null && pois.isEmpty() && routePins.isEmpty() && navigationRoute.isEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.Center)
                    .padding(16.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(
                    imageVector = Icons.Rounded.Route,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                    modifier = Modifier.size(32.dp)
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = emptyMessage,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center
                )
            }
        }

        if (onToggleHeadingUp != null || onToggleFullscreen != null) {
            AnimatedVisibility(
                visible = showOverlays,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(380)),
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.84f)
                ) {
                    Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                        if (onToggleHeadingUp != null) {
                            IconButton(onClick = onToggleHeadingUp) {
                                Icon(
                                    imageVector = if (headingUp) Icons.Rounded.Navigation else Icons.Rounded.Explore,
                                    contentDescription = if (headingUp) "Kuzey Yukarı Moda Geç" else "Gidiş Yönüne Döndür",
                                    tint = if (headingUp) accents.emerald else accents.cyan
                                )
                            }
                        }
                        if (onToggleFullscreen != null) {
                            IconButton(onClick = onToggleFullscreen) {
                                Icon(
                                    imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                    contentDescription = if (isFullscreen) "Tam Ekrandan Çık" else "Tam Ekran Harita",
                                    tint = accents.cyan
                                )
                            }
                        }
                    }
                }
            }
        }

        if (showOverlays && interactive && allBoundPoints.isNotEmpty()) {
            Column(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(8.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = MaterialTheme.colorScheme.surface.copy(alpha = 0.88f)
                ) {
                    Column {
                        IconButton(onClick = { userZoomOffset = (userZoomOffset + 0.8f).coerceAtMost(4f) }) {
                            Icon(Icons.Rounded.Add, contentDescription = "Yakınlaştır", tint = accents.cyan)
                        }
                        IconButton(onClick = { userZoomOffset = (userZoomOffset - 0.8f).coerceAtLeast(-3f) }) {
                            Icon(Icons.Rounded.Remove, contentDescription = "Uzaklaştır", tint = accents.cyan)
                        }
                        if (userZoomOffset != 0f || panOffsetPx != Offset.Zero) {
                            IconButton(
                                onClick = {
                                    userZoomOffset = 0f
                                    panOffsetPx = Offset.Zero
                                }
                            ) {
                                Icon(Icons.Rounded.MyLocation, contentDescription = "Rotaya Ortala", tint = accents.emerald)
                            }
                        }
                    }
                }
            }
        }

        if (tileStyle != MapTileStyle.RADAR && loadedTiles.isNotEmpty()) {
            AnimatedVisibility(
                visible = showOverlays,
                enter = fadeIn(tween(240)),
                exit = fadeOut(tween(380)),
                modifier = Modifier
                    .align(Alignment.BottomStart)
                    .padding(6.dp)
            ) {
                Surface(
                    color = Color.Black.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(4.dp)
                ) {
                    Text(
                        text = if (trafficActive && loadedTrafficTiles.isNotEmpty()) "© OSM • Trafik" else "© OSM",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.White.copy(alpha = 0.72f),
                        modifier = Modifier.padding(horizontal = 5.dp, vertical = 2.dp)
                    )
                }
            }
        }
    }
}

private fun DrawScope.drawDirectionalVehicle(
    center: Offset,
    bearingDegrees: Float,
    primaryColor: Color
) {
    // Soft ambient halo beneath the navigation arrowhead
    drawCircle(color = Color.Black.copy(alpha = 0.36f), radius = 20.dp.toPx(), center = Offset(center.x, center.y + 3.dp.toPx()))
    drawCircle(color = primaryColor.copy(alpha = 0.26f), radius = 22.dp.toPx(), center = center)
    rotate(degrees = bearingDegrees, pivot = center) {
        val r = 15.dp.toPx()
        val outer = Path().apply {
            moveTo(center.x, center.y - r)
            lineTo(center.x + r * 0.80f, center.y + r * 0.72f)
            lineTo(center.x, center.y + r * 0.30f)
            lineTo(center.x - r * 0.80f, center.y + r * 0.72f)
            close()
        }
        drawPath(path = outer, color = Color.White)
        val innerR = 11.dp.toPx()
        val inner = Path().apply {
            moveTo(center.x, center.y - innerR)
            lineTo(center.x + innerR * 0.74f, center.y + innerR * 0.68f)
            lineTo(center.x, center.y + innerR * 0.28f)
            lineTo(center.x - innerR * 0.74f, center.y + innerR * 0.68f)
            close()
        }
        drawPath(path = inner, color = primaryColor)
    }
}

private fun DrawScope.drawRadarGrid(gridColor: Color) {
    val step = 32.dp.toPx()
    val dash = PathEffect.dashPathEffect(floatArrayOf(6f, 6f))
    var x = step
    while (x < size.width) {
        drawLine(
            color = gridColor,
            start = Offset(x, 0f),
            end = Offset(x, size.height),
            strokeWidth = 1f,
            pathEffect = dash
        )
        x += step
    }
    var y = step
    while (y < size.height) {
        drawLine(
            color = gridColor,
            start = Offset(0f, y),
            end = Offset(size.width, y),
            strokeWidth = 1f,
            pathEffect = dash
        )
        y += step
    }
}

private data class MercatorCamera(
    val centerLat: Double,
    val centerLon: Double,
    val zoomFloat: Float,
    val tileZoom: Int,
    val panPx: Offset
)

private fun lonToNormX(lon: Double): Double = (lon + 180.0) / 360.0

private fun latToNormY(lat: Double): Double {
    val clamped = lat.coerceIn(-85.0511, 85.0511)
    val rad = Math.toRadians(clamped)
    return (1.0 - ln(tan(rad) + 1.0 / cos(rad)) / PI) / 2.0
}

private fun computeMercatorCamera(
    coords: List<Pair<Double, Double>>,
    widthPx: Float,
    heightPx: Float,
    zoomOffset: Float,
    panPx: Offset
): MercatorCamera? {
    if (coords.isEmpty() || widthPx <= 0f || heightPx <= 0f) return null

    var minLat = coords.first().first
    var maxLat = coords.first().first
    var minLon = coords.first().second
    var maxLon = coords.first().second
    coords.forEach { (lat, lon) ->
        if (lat < minLat) minLat = lat
        if (lat > maxLat) maxLat = lat
        if (lon < minLon) minLon = lon
        if (lon > maxLon) maxLon = lon
    }

    val centerLat = (minLat + maxLat) / 2.0
    val centerLon = (minLon + maxLon) / 2.0

    val xSpan = abs(lonToNormX(maxLon) - lonToNormX(minLon)).coerceAtLeast(0.00001)
    val ySpan = abs(latToNormY(minLat) - latToNormY(maxLonLatSafe(maxLat))).coerceAtLeast(0.00001)

    val fitZoom = if (coords.size == 1 || (xSpan < 0.000025 && ySpan < 0.000025)) {
        17.2f
    } else {
        val zx = ln((widthPx * 0.76) / (256.0 * xSpan)) / ln(2.0)
        val zy = ln((heightPx * 0.76) / (256.0 * ySpan)) / ln(2.0)
        min(zx, zy).toFloat().coerceIn(4f, 17.5f)
    }

    val finalZoom = (fitZoom + zoomOffset).coerceIn(3f, 19f)
    val tileZoom = finalZoom.roundToInt().coerceIn(3, 19)

    return MercatorCamera(
        centerLat = centerLat,
        centerLon = centerLon,
        zoomFloat = finalZoom,
        tileZoom = tileZoom,
        panPx = panPx
    )
}

private fun maxLonLatSafe(lat: Double): Double = lat.coerceIn(-85.0, 85.0)

private fun computeVisibleTiles(
    camera: MercatorCamera,
    widthPx: Float,
    heightPx: Float,
    includeRotationPadding: Boolean = false
): List<TileCoord> {
    val tileSizeOnScreen = 256f * 2f.pow(camera.zoomFloat - camera.tileZoom)
    if (tileSizeOnScreen <= 4f) return emptyList()

    val worldScale = 256.0 * 2.0.pow(camera.zoomFloat.toDouble())
    val centerWorldX = lonToNormX(camera.centerLon) * worldScale - camera.panPx.x
    val centerWorldY = latToNormY(camera.centerLat) * worldScale - camera.panPx.y

    val halfW = if (includeRotationPadding) hypot(widthPx.toDouble(), heightPx.toDouble()) / 2.0 else widthPx / 2.0
    val halfH = if (includeRotationPadding) hypot(widthPx.toDouble(), heightPx.toDouble()) / 2.0 else heightPx / 2.0

    val leftWorld = centerWorldX - halfW
    val rightWorld = centerWorldX + halfW
    val topWorld = centerWorldY - halfH
    val bottomWorld = centerWorldY + halfH

    val minTx = floor(leftWorld / tileSizeOnScreen).toInt()
    val maxTx = floor(rightWorld / tileSizeOnScreen).toInt()
    val minTy = floor(topWorld / tileSizeOnScreen).toInt()
    val maxTy = floor(bottomWorld / tileSizeOnScreen).toInt()

    val maxIndex = (1 shl camera.tileZoom) - 1
    val centerTx = centerWorldX / tileSizeOnScreen
    val centerTy = centerWorldY / tileSizeOnScreen
    val result = mutableListOf<TileCoord>()
    for (tx in minTx..maxTx) {
        for (ty in minTy.coerceAtLeast(0)..maxTy.coerceAtMost(maxIndex)) {
            val wrappedX = ((tx % (maxIndex + 1)) + (maxIndex + 1)) % (maxIndex + 1)
            result.add(TileCoord(camera.tileZoom, wrappedX, ty))
        }
    }
    // Load from screen center outward so visible center area always fills immediately
    result.sortBy { coord ->
        val dx = (coord.x + 0.5) - centerTx
        val dy = (coord.y + 0.5) - centerTy
        dx * dx + dy * dy
    }
    return if (result.size > 180) result.take(180) else result
}

private val DarkNightMapColorFilter: ColorFilter by lazy {
    val desat = ColorMatrix().apply { setToSaturation(0.32f) }
    val slateNight = ColorMatrix(
        floatArrayOf(
            -0.84f, 0f, 0f, 0f, 242f,
            0f, -0.78f, 0f, 0f, 244f,
            0f, 0f, -0.68f, 0f, 250f,
            0f, 0f, 0f, 1f, 0f
        )
    )
    slateNight *= desat
    ColorFilter.colorMatrix(slateNight)
}

private fun speedSegmentColor(
    speed: Float,
    speedLimitKmh: Int,
    emerald: Color,
    cyan: Color,
    amber: Color,
    coral: Color
): Color = when {
    speedLimitKmh > 0 && speed > speedLimitKmh -> coral
    speed < 45f -> emerald
    speed < 90f -> cyan
    speed < 125f -> amber
    else -> coral
}
