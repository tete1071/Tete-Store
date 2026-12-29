package com.example.auto

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.Typeface
import android.util.Log
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import com.example.BuildConfig
import com.example.data.poi.NearbyPoi
import com.example.data.poi.PoiCategory
import com.google.android.gms.maps.CameraUpdateFactory
import com.google.android.gms.maps.GoogleMap
import com.google.android.gms.maps.GoogleMapOptions
import com.google.android.gms.maps.MapView
import com.google.android.gms.maps.MapsInitializer
import com.google.android.gms.maps.model.BitmapDescriptor
import com.google.android.gms.maps.model.BitmapDescriptorFactory
import com.google.android.gms.maps.model.CameraPosition
import com.google.android.gms.maps.model.JointType
import com.google.android.gms.maps.model.LatLng
import com.google.android.gms.maps.model.MapStyleOptions
import com.google.android.gms.maps.model.Marker
import com.google.android.gms.maps.model.MarkerOptions
import com.google.android.gms.maps.model.Polyline
import com.google.android.gms.maps.model.PolylineOptions
import com.google.android.gms.maps.model.RoundCap
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sqrt

fun isGoogleMapsKeyConfigured(): Boolean {
    val key = BuildConfig.MAPS_API_KEY.trim()
    return key.isNotEmpty() && key != "MAPS_API_KEY_DEFAULT_VALUE"
}

/**
 * Native Google Maps SDK for Android 3D navigation cockpit view.
 * Renders real Google Maps vector tiles, 3D extruded buildings, optional live traffic,
 * luxury night / crisp day styling, active route polylines, custom vehicle arrowhead,
 * and clickable POI pins.
 */
@Composable
fun AutoGoogleMap3DView(
    currentLat: Double?,
    currentLon: Double?,
    bearingDegrees: Float?,
    headingUp: Boolean,
    navigationRoute: List<Pair<Double, Double>>,
    accentColorInt: Int = Color.parseColor("#D99A6C"),
    isNightTheme: Boolean = true,
    trafficEnabled: Boolean = false,
    pois: List<NearbyPoi> = emptyList(),
    onPoiSelected: (NearbyPoi) -> Unit = {},
    recenterTick: Int = 0,
    onMapReady: () -> Unit = {},
    onMapError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val density = LocalDensity.current

    val latestOnPoiSelected by rememberUpdatedState(onPoiSelected)
    val latestOnMapReady by rememberUpdatedState(onMapReady)
    val latestOnMapError by rememberUpdatedState(onMapError)

    val padLeftPx = remember(density) { with(density) { 190.dp.roundToPx() } }
    val padTopPx = remember(density) { with(density) { 36.dp.roundToPx() } }
    val padRightPx = remember(density) { with(density) { 150.dp.roundToPx() } }
    val padBottomPx = remember(density) { with(density) { 26.dp.roundToPx() } }

    var googleMapRef by remember { mutableStateOf<GoogleMap?>(null) }
    var vehicleMarker by remember { mutableStateOf<Marker?>(null) }
    var destMarker by remember { mutableStateOf<Marker?>(null) }
    var routeCasing by remember { mutableStateOf<Polyline?>(null) }
    var routeLine by remember { mutableStateOf<Polyline?>(null) }
    var poiMarkers by remember { mutableStateOf<Map<Marker, NearbyPoi>>(emptyMap()) }
    var userInteracting by remember { mutableStateOf(false) }
    var hasSnappedToFix by remember { mutableStateOf(false) }
    var lastVehicleLatLng by remember { mutableStateOf<LatLng?>(null) }
    var smoothedHeading by remember { mutableStateOf(0f) }

    var vehicleIcon by remember { mutableStateOf<BitmapDescriptor?>(null) }
    val poiIconCache = remember { HashMap<PoiCategory, BitmapDescriptor>() }

    LaunchedEffect(googleMapRef, accentColorInt) {
        if (googleMapRef != null) {
            vehicleIcon = runCatching {
                createVehicleArrowBitmapDescriptor(accentColorInt)
            }.onFailure { err ->
                Log.w("AutoGoogleMap3D", "Failed to build vehicle icon", err)
            }.getOrNull()
        }
    }

    val mapView = remember(context) {
        runCatching {
            MapsInitializer.initialize(context.applicationContext, MapsInitializer.Renderer.LATEST) {}
            val opts = GoogleMapOptions()
                .zOrderOnTop(false)
                .compassEnabled(false)
                .mapToolbarEnabled(false)
                .zoomControlsEnabled(false)
                .rotateGesturesEnabled(true)
                .tiltGesturesEnabled(true)
                .scrollGesturesEnabled(true)
                .zoomGesturesEnabled(true)
            MapView(context, opts)
        }.onFailure { err ->
            Log.e("AutoGoogleMap3D", "Failed to initialize Google MapView", err)
            latestOnMapError()
        }.getOrNull()
    }

    if (mapView == null) {
        LaunchedEffect(Unit) { latestOnMapError() }
        return
    }

    // Properly forward Android Lifecycle events to MapView (handles already-RESUMED Presentation context)
    DisposableEffect(lifecycleOwner, mapView) {
        var created = false
        var started = false
        var resumed = false

        fun ensureUpTo(target: Lifecycle.State) {
            runCatching {
                if (!created && target.isAtLeast(Lifecycle.State.CREATED)) {
                    mapView.onCreate(null)
                    created = true
                }
                if (!started && target.isAtLeast(Lifecycle.State.STARTED)) {
                    mapView.onStart()
                    started = true
                }
                if (!resumed && target.isAtLeast(Lifecycle.State.RESUMED)) {
                    mapView.onResume()
                    resumed = true
                }
            }.onFailure {
                latestOnMapError()
            }
        }

        val initialState = lifecycleOwner.lifecycle.currentState
        if (initialState != Lifecycle.State.DESTROYED) {
            ensureUpTo(initialState.coerceAtLeast(Lifecycle.State.RESUMED))
        }

        val observer = LifecycleEventObserver { _, event ->
            runCatching {
                when (event) {
                    Lifecycle.Event.ON_CREATE -> ensureUpTo(Lifecycle.State.CREATED)
                    Lifecycle.Event.ON_START -> ensureUpTo(Lifecycle.State.STARTED)
                    Lifecycle.Event.ON_RESUME -> ensureUpTo(Lifecycle.State.RESUMED)
                    Lifecycle.Event.ON_PAUSE -> if (resumed) { mapView.onPause(); resumed = false }
                    Lifecycle.Event.ON_STOP -> if (started) { mapView.onStop(); started = false }
                    Lifecycle.Event.ON_DESTROY -> {
                        if (resumed) { mapView.onPause(); resumed = false }
                        if (started) { mapView.onStop(); started = false }
                        if (created) { mapView.onDestroy(); created = false }
                    }
                    else -> Unit
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)

        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
            runCatching {
                if (resumed) mapView.onPause()
                if (started) mapView.onStop()
                if (created) mapView.onDestroy()
            }
        }
    }

    // Apply styling, traffic, and padding whenever map or theme changes
    LaunchedEffect(googleMapRef, isNightTheme, trafficEnabled, padLeftPx, padTopPx, padRightPx, padBottomPx) {
        val map = googleMapRef ?: return@LaunchedEffect
        runCatching {
            map.setPadding(padLeftPx, padTopPx, padRightPx, padBottomPx)
            map.isBuildingsEnabled = true
            map.isIndoorEnabled = false
            map.isTrafficEnabled = trafficEnabled
            map.setMapStyle(
                if (isNightTheme) MapStyleOptions(GOOGLE_MAP_NIGHT_STYLE_JSON) else null
            )
        }
    }

    // Update vehicle marker & tilted 3D camera smoothly
    LaunchedEffect(googleMapRef, vehicleIcon, currentLat, currentLon, bearingDegrees, headingUp, recenterTick) {
        val map = googleMapRef ?: return@LaunchedEffect
        val lat = currentLat?.takeIf { it.isFinite() } ?: return@LaunchedEffect
        val lon = currentLon?.takeIf { it.isFinite() } ?: return@LaunchedEffect
        val target = LatLng(lat, lon)
        val rawBrg = bearingDegrees?.takeIf { it.isFinite() } ?: smoothedHeading

        val prev = lastVehicleLatLng
        val movedMeters = if (prev != null) approxDistanceMeters(prev, target) else Double.MAX_VALUE

        if (!hasSnappedToFix) {
            hasSnappedToFix = true
            lastVehicleLatLng = target
            smoothedHeading = rawBrg
            val icon = vehicleIcon
            if (icon != null) {
                vehicleMarker = vehicleMarker?.apply {
                    position = target
                    rotation = rawBrg
                    setIcon(icon)
                } ?: map.addMarker(
                    MarkerOptions()
                        .position(target)
                        .icon(icon)
                        .anchor(0.5f, 0.5f)
                        .flat(true)
                        .rotation(rawBrg)
                        .zIndex(10f)
                )
            }
            map.moveCamera(
                CameraUpdateFactory.newCameraPosition(
                    CameraPosition.Builder()
                        .target(target)
                        .zoom(17.2f)
                        .tilt(48f)
                        .bearing(if (headingUp) rawBrg else 0f)
                        .build()
                )
            )
            return@LaunchedEffect
        }

        if (recenterTick > 0) {
            userInteracting = false
        }

        if (recenterTick == 0 && movedMeters < 1.8 && vehicleMarker != null) {
            if (abs(rawBrg - smoothedHeading) > 5f) {
                smoothedHeading = rawBrg
                vehicleMarker?.rotation = rawBrg
            }
            return@LaunchedEffect
        }

        lastVehicleLatLng = target
        val delta = ((rawBrg - smoothedHeading + 540f) % 360f) - 180f
        smoothedHeading = ((smoothedHeading + delta * 0.45f) % 360f + 360f) % 360f

        val icon = vehicleIcon
        vehicleMarker?.apply {
            position = target
            rotation = smoothedHeading
            if (icon != null) setIcon(icon)
        } ?: if (icon != null) {
            vehicleMarker = map.addMarker(
                MarkerOptions()
                    .position(target)
                    .icon(icon)
                    .anchor(0.5f, 0.5f)
                    .flat(true)
                    .rotation(smoothedHeading)
                    .zIndex(10f)
            )
        } else {
            Unit
        }

        if (!userInteracting) {
            val currentZoom = map.cameraPosition.zoom
            val targetZoom = if (recenterTick > 0) 17.2f else currentZoom.coerceAtLeast(16.6f)
            val camPos = CameraPosition.Builder()
                .target(target)
                .zoom(targetZoom)
                .tilt(48f)
                .bearing(if (headingUp) smoothedHeading else 0f)
                .build()
            map.animateCamera(CameraUpdateFactory.newCameraPosition(camPos), 420, null)
        }
    }

    // Update active navigation route polyline & destination pin
    LaunchedEffect(googleMapRef, navigationRoute) {
        val map = googleMapRef ?: return@LaunchedEffect
        routeCasing?.remove()
        routeLine?.remove()
        destMarker?.remove()
        routeCasing = null
        routeLine = null
        destMarker = null

        val latLngs = navigationRoute
            .filter { it.first.isFinite() && it.second.isFinite() }
            .map { LatLng(it.first, it.second) }

        if (latLngs.size >= 2) {
            routeCasing = map.addPolyline(
                PolylineOptions()
                    .addAll(latLngs)
                    .color(Color.parseColor("#0B1929"))
                    .width(22f)
                    .jointType(JointType.ROUND)
                    .startCap(RoundCap())
                    .endCap(RoundCap())
                    .zIndex(4f)
            )
            routeLine = map.addPolyline(
                PolylineOptions()
                    .addAll(latLngs)
                    .color(Color.parseColor("#38BDF8"))
                    .width(12f)
                    .jointType(JointType.ROUND)
                    .startCap(RoundCap())
                    .endCap(RoundCap())
                    .zIndex(5f)
            )
            destMarker = map.addMarker(
                MarkerOptions()
                    .position(latLngs.last())
                    .icon(createDestPinDescriptor())
                    .anchor(0.5f, 0.5f)
                    .zIndex(8f)
            )
        }
    }

    // Render interactive POI markers using cached category icons
    LaunchedEffect(googleMapRef, pois) {
        val map = googleMapRef ?: return@LaunchedEffect
        poiMarkers.keys.forEach { it.remove() }
        val nextMap = LinkedHashMap<Marker, NearbyPoi>(pois.size)
        pois.take(36).forEach { poi ->
            if (!poi.latitude.isFinite() || !poi.longitude.isFinite()) return@forEach
            val icon = poiIconCache.getOrPut(poi.category) {
                createPoiBadgeDescriptor(context, poi.category)
            }
            val m = map.addMarker(
                MarkerOptions()
                    .position(LatLng(poi.latitude, poi.longitude))
                    .title(poi.name)
                    .icon(icon)
                    .anchor(0.5f, 0.5f)
                    .zIndex(7f)
            )
            if (m != null) {
                nextMap[m] = poi
            }
        }
        poiMarkers = nextMap
    }

    AndroidView(
        modifier = modifier,
        factory = {
            mapView.apply {
                getMapAsync { map ->
                    googleMapRef = map
                    runCatching {
                        map.uiSettings.apply {
                            isCompassEnabled = false
                            isMapToolbarEnabled = false
                            isMyLocationButtonEnabled = false
                            isZoomControlsEnabled = false
                        }
                        map.isBuildingsEnabled = true
                        map.isIndoorEnabled = false
                        map.isTrafficEnabled = trafficEnabled
                        map.setPadding(padLeftPx, padTopPx, padRightPx, padBottomPx)
                        map.setMapStyle(
                            if (isNightTheme) MapStyleOptions(GOOGLE_MAP_NIGHT_STYLE_JSON) else null
                        )
                        map.setOnCameraMoveStartedListener { reason ->
                            if (reason == GoogleMap.OnCameraMoveStartedListener.REASON_GESTURE) {
                                userInteracting = true
                            }
                        }
                        map.setOnMarkerClickListener { clicked ->
                            val poi = poiMarkers[clicked]
                            if (poi != null) {
                                latestOnPoiSelected(poi)
                                true
                            } else {
                                false
                            }
                        }
                        map.setOnMapLoadedCallback {
                            latestOnMapReady()
                        }
                        val initLat = currentLat?.takeIf { it.isFinite() } ?: 39.9208
                        val initLon = currentLon?.takeIf { it.isFinite() } ?: 32.8541
                        map.moveCamera(
                            CameraUpdateFactory.newCameraPosition(
                                CameraPosition.Builder()
                                    .target(LatLng(initLat, initLon))
                                    .zoom(17.2f)
                                    .tilt(48f)
                                    .bearing(if (headingUp) (bearingDegrees ?: 0f) else 0f)
                                    .build()
                            )
                        )
                    }.onFailure {
                        latestOnMapError()
                    }
                }
            }
        }
    )
}

private fun approxDistanceMeters(a: LatLng, b: LatLng): Double {
    val dx = (b.longitude - a.longitude) * 111_320.0 * cos(Math.toRadians(a.latitude))
    val dy = (b.latitude - a.latitude) * 110_540.0
    return sqrt(dx * dx + dy * dy)
}

private fun createVehicleArrowBitmapDescriptor(accentColor: Int): BitmapDescriptor {
    val size = 128
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)

    // Soft halo circle
    val haloPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        alpha = 68
    }
    canvas.drawCircle(64f, 64f, 50f, haloPaint)

    // White outer border arrowhead
    val outerPath = Path().apply {
        moveTo(64f, 12f)
        lineTo(106f, 102f)
        lineTo(64f, 80f)
        lineTo(22f, 102f)
        close()
    }
    val whitePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.WHITE
        style = Paint.Style.FILL
    }
    canvas.drawPath(outerPath, whitePaint)

    // Champagne-gold inner arrowhead
    val innerPath = Path().apply {
        moveTo(64f, 24f)
        lineTo(94f, 90f)
        lineTo(64f, 72f)
        lineTo(34f, 90f)
        close()
    }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColor
        style = Paint.Style.FILL
    }
    canvas.drawPath(innerPath, fillPaint)

    return BitmapDescriptorFactory.fromBitmap(bmp)
}

private fun createDestPinDescriptor(): BitmapDescriptor {
    val size = 56
    val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val white = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val red = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor("#FF6B57") }
    canvas.drawCircle(28f, 28f, 24f, white)
    canvas.drawCircle(28f, 28f, 18f, red)
    return BitmapDescriptorFactory.fromBitmap(bmp)
}

private fun createPoiBadgeDescriptor(context: Context, category: PoiCategory): BitmapDescriptor {
    val colorHex = when (category) {
        PoiCategory.FUEL -> "#F59E0B"
        PoiCategory.CHARGING -> "#10B981"
        PoiCategory.PARKING -> "#38BDF8"
        PoiCategory.REST -> "#A78BFA"
        PoiCategory.HOSPITAL -> "#EF4444"
        PoiCategory.PHARMACY -> "#22C55E"
    }
    val label = when (category) {
        PoiCategory.FUEL -> "Y"
        PoiCategory.CHARGING -> "Ş"
        PoiCategory.PARKING -> "P"
        PoiCategory.REST -> "D"
        PoiCategory.HOSPITAL -> "H"
        PoiCategory.PHARMACY -> "E"
    }
    val px = (34f * context.resources.displayMetrics.density).toInt().coerceIn(48, 84)
    val bmp = Bitmap.createBitmap(px, px, Bitmap.Config.ARGB_8888)
    val canvas = Canvas(bmp)
    val c = px / 2f
    val borderPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.WHITE }
    val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.parseColor(colorHex) }
    val textPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = Color.parseColor("#0B1018")
        textSize = px * 0.48f
        textAlign = Paint.Align.CENTER
        typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
    }
    canvas.drawCircle(c, c, c - 2f, borderPaint)
    canvas.drawCircle(c, c, c - 6f, fillPaint)
    val textY = c - (textPaint.descent() + textPaint.ascent()) / 2f
    canvas.drawText(label, c, textY, textPaint)
    return BitmapDescriptorFactory.fromBitmap(bmp)
}

/**
 * Refined Google Maps Night Navigation style: rich blue-slate ground, clear roads,
 * sculpted 3D buildings, emerald parks, sapphire water, and crisp legible labels.
 */
private const val GOOGLE_MAP_NIGHT_STYLE_JSON = """
[
  {"elementType":"geometry","stylers":[{"color":"#242f3e"}]},
  {"elementType":"labels.text.stroke","stylers":[{"color":"#182230"},{"weight":3}]},
  {"elementType":"labels.text.fill","stylers":[{"color":"#e6edf7"}]},
  {"featureType":"administrative.locality","elementType":"labels.text.fill","stylers":[{"color":"#f2d0a4"}]},
  {"featureType":"poi","elementType":"labels.text.fill","stylers":[{"color":"#cbd7e8"}]},
  {"featureType":"poi.park","elementType":"geometry","stylers":[{"color":"#214a3b"}]},
  {"featureType":"poi.park","elementType":"labels.text.fill","stylers":[{"color":"#78c2a4"}]},
  {"featureType":"road","elementType":"geometry","stylers":[{"color":"#495d78"}]},
  {"featureType":"road","elementType":"geometry.stroke","stylers":[{"color":"#1c2738"}]},
  {"featureType":"road","elementType":"labels.text.fill","stylers":[{"color":"#eef4ff"}]},
  {"featureType":"road.arterial","elementType":"geometry","stylers":[{"color":"#5c7596"}]},
  {"featureType":"road.highway","elementType":"geometry","stylers":[{"color":"#7492ba"}]},
  {"featureType":"road.highway","elementType":"geometry.stroke","stylers":[{"color":"#1f2e42"}]},
  {"featureType":"road.highway","elementType":"labels.text.fill","stylers":[{"color":"#ffffff"}]},
  {"featureType":"road.local","elementType":"geometry","stylers":[{"color":"#3f526b"}]},
  {"featureType":"transit","elementType":"geometry","stylers":[{"color":"#2f3e52"}]},
  {"featureType":"water","elementType":"geometry","stylers":[{"color":"#143456"}]},
  {"featureType":"water","elementType":"labels.text.fill","stylers":[{"color":"#7eb6eb"}]}
]
"""
