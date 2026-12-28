package com.example.auto

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import com.example.data.poi.NearbyPoi
import com.example.data.poi.PoiCategory
import org.json.JSONArray
import org.json.JSONObject
import java.util.Locale

private class MapBridgeCallback(
    private val mainHandler: Handler,
    private val onReady: () -> Unit,
    private val onError: () -> Unit,
    private val onPoiClicked: (Long) -> Unit
) {
    @JavascriptInterface
    fun onMapReady() {
        mainHandler.post(onReady)
    }

    @JavascriptInterface
    fun onMapError(reason: String?) {
        mainHandler.post(onError)
    }

    @JavascriptInterface
    fun onPoiTap(poiIdStr: String?) {
        val id = poiIdStr?.toLongOrNull() ?: return
        mainHandler.post { onPoiClicked(id) }
    }
}

/**
 * Hardware-accelerated WebGL MapLibre GL JS + OpenFreeMap 3D navigation view.
 * Renders real 3D extruded buildings, tilted perspective pitch, automatic day/night theme,
 * crisp Turkish street labels, interactive POI pins, active navigation route, and a glowing
 * champagne-gold directional arrowhead marker.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AutoOpenFreeMap3DView(
    currentLat: Double?,
    currentLon: Double?,
    bearingDegrees: Float?,
    headingUp: Boolean,
    navigationRoute: List<Pair<Double, Double>>,
    accentHex: String = "#D99A6C",
    isNightTheme: Boolean = true,
    pois: List<NearbyPoi> = emptyList(),
    onPoiSelected: (NearbyPoi) -> Unit = {},
    recenterTick: Int = 0,
    onMapReady: () -> Unit = {},
    onMapError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isPageLoaded by remember { mutableStateOf(false) }

    val latestPois by rememberUpdatedState(pois)
    val latestOnPoiSelected by rememberUpdatedState(onPoiSelected)

    val initialLat = currentLat?.takeIf { it.isFinite() } ?: 39.9208
    val initialLon = currentLon?.takeIf { it.isFinite() } ?: 32.8541
    val initialBearing = if (headingUp) (bearingDegrees ?: 0f) else 0f

    val htmlContent = remember(accentHex) {
        buildOpenFreeMap3DHtml(
            initLat = initialLat,
            initLon = initialLon,
            initBearing = initialBearing,
            accentHex = accentHex,
            initNightTheme = isNightTheme
        )
    }

    val routeJson = remember(navigationRoute) {
        if (navigationRoute.size < 2) {
            "[]"
        } else {
            val arr = JSONArray()
            navigationRoute.forEach { (lat, lon) ->
                if (lat.isFinite() && lon.isFinite()) {
                    arr.put(JSONArray().put(lon).put(lat))
                }
            }
            arr.toString()
        }
    }

    val poisJson = remember(pois) {
        if (pois.isEmpty()) {
            "[]"
        } else {
            val arr = JSONArray()
            pois.take(36).forEach { poi ->
                if (poi.latitude.isFinite() && poi.longitude.isFinite()) {
                    val colorHex = when (poi.category) {
                        PoiCategory.FUEL -> "#F59E0B"
                        PoiCategory.CHARGING -> "#10B981"
                        PoiCategory.PARKING -> "#38BDF8"
                        PoiCategory.REST -> "#A78BFA"
                        PoiCategory.HOSPITAL -> "#EF4444"
                        PoiCategory.PHARMACY -> "#22C55E"
                    }
                    val tag = when (poi.category) {
                        PoiCategory.FUEL -> "Y"
                        PoiCategory.CHARGING -> "⚡"
                        PoiCategory.PARKING -> "P"
                        PoiCategory.REST -> "D"
                        PoiCategory.HOSPITAL -> "H"
                        PoiCategory.PHARMACY -> "E"
                    }
                    arr.put(
                        JSONObject().apply {
                            put("id", poi.id.toString())
                            put("lat", poi.latitude)
                            put("lon", poi.longitude)
                            put("name", poi.name.take(22))
                            put("color", colorHex)
                            put("tag", tag)
                        }
                    )
                }
            }
            arr.toString()
        }
    }

    LaunchedEffect(isPageLoaded, currentLat, currentLon, bearingDegrees, headingUp, recenterTick) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isPageLoaded || currentLat == null || currentLon == null) return@LaunchedEffect
        if (!currentLat.isFinite() || !currentLon.isFinite()) return@LaunchedEffect
        val brg = bearingDegrees ?: 0f
        val js = String.format(
            Locale.US,
            "if(window.ydUpdateVehicle){window.ydUpdateVehicle(%.6f,%.6f,%.2f,%s,%s);}",
            currentLat,
            currentLon,
            brg,
            if (headingUp) "true" else "false",
            if (recenterTick > 0) "true" else "false"
        )
        wv.evaluateJavascript(js, null)
    }

    LaunchedEffect(isPageLoaded, isNightTheme) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isPageLoaded) return@LaunchedEffect
        val bg = if (isNightTheme) "#182030" else "#DCE4F0"
        wv.setBackgroundColor(Color.parseColor(bg))
        wv.evaluateJavascript(
            "if(window.ydSetTheme){window.ydSetTheme(${if (isNightTheme) "true" else "false"});}",
            null
        )
    }

    LaunchedEffect(isPageLoaded, routeJson) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isPageLoaded) return@LaunchedEffect
        wv.evaluateJavascript(
            "if(window.ydSetRoute){window.ydSetRoute($routeJson);}",
            null
        )
    }

    LaunchedEffect(isPageLoaded, poisJson) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isPageLoaded) return@LaunchedEffect
        wv.evaluateJavascript(
            "if(window.ydSetPois){window.ydSetPois($poisJson);}",
            null
        )
    }

    DisposableEffect(Unit) {
        onDispose {
            webViewRef?.let { wv ->
                wv.stopLoading()
                wv.removeJavascriptInterface("YolDostuMap")
                wv.destroy()
            }
            webViewRef = null
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            WebView(ctx).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(Color.parseColor(if (isNightTheme) "#182030" else "#DCE4F0"))
                setLayerType(View.LAYER_TYPE_HARDWARE, null)
                overScrollMode = View.OVER_SCROLL_NEVER
                isVerticalScrollBarEnabled = false
                isHorizontalScrollBarEnabled = false
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    databaseEnabled = true
                    loadWithOverviewMode = true
                    useWideViewPort = true
                    mixedContentMode = WebSettings.MIXED_CONTENT_ALWAYS_ALLOW
                    cacheMode = WebSettings.LOAD_DEFAULT
                    allowFileAccess = false
                }
                addJavascriptInterface(
                    MapBridgeCallback(
                        mainHandler = mainHandler,
                        onReady = {
                            isPageLoaded = true
                            onMapReady()
                        },
                        onError = onMapError,
                        onPoiClicked = { id ->
                            latestPois.firstOrNull { it.id == id }?.let { poi ->
                                latestOnPoiSelected(poi)
                            }
                        }
                    ),
                    "YolDostuMap"
                )
                webChromeClient = WebChromeClient()
                webViewClient = object : WebViewClient() {
                    override fun onReceivedError(
                        view: WebView?,
                        request: WebResourceRequest?,
                        error: WebResourceError?
                    ) {
                        if (request?.isForMainFrame == true) {
                            mainHandler.post(onMapError)
                        }
                    }
                }
                webViewRef = this
                loadDataWithBaseURL(
                    "https://tiles.openfreemap.org/",
                    htmlContent,
                    "text/html",
                    "UTF-8",
                    null
                )
            }
        }
    )
}

private fun buildOpenFreeMap3DHtml(
    initLat: Double,
    initLon: Double,
    initBearing: Float,
    accentHex: String,
    initNightTheme: Boolean
): String {
    val latStr = String.format(Locale.US, "%.6f", initLat)
    val lonStr = String.format(Locale.US, "%.6f", initLon)
    val brgStr = String.format(Locale.US, "%.2f", initBearing)
    val nightBool = if (initNightTheme) "true" else "false"
    val initBg = if (initNightTheme) "#182030" else "#DCE4F0"
    return """
<!DOCTYPE html>
<html>
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
<link href="https://unpkg.com/maplibre-gl@4.7.1/dist/maplibre-gl.css" rel="stylesheet" />
<style>
  html, body, #map {
    margin: 0; padding: 0; width: 100%; height: 100%;
    background: $initBg; overflow: hidden;
    font-family: -apple-system, BlinkMacSystemFont, sans-serif;
  }
  .maplibregl-ctrl-logo, .maplibregl-ctrl-compass, .maplibregl-ctrl-zoom {
    display: none !important;
  }
  .maplibregl-ctrl-bottom-right {
    right: 50% !important;
    transform: translateX(50%) !important;
    bottom: 2px !important;
    display: flex !important;
    justify-content: center !important;
    pointer-events: auto !important;
  }
  .maplibregl-ctrl-attrib {
    background: rgba(12, 16, 24, 0.48) !important;
    color: rgba(255, 255, 255, 0.62) !important;
    font-size: 9px !important;
    padding: 1px 7px !important;
    border-radius: 6px !important;
    margin: 2px 0 !important;
    white-space: nowrap !important;
  }
  .maplibregl-ctrl-attrib a { color: rgba(255,255,255,0.70) !important; text-decoration: none; }
  .yd-vehicle-wrap {
    width: 48px; height: 48px;
    display: flex; align-items: center; justify-content: center;
    pointer-events: none;
    filter: drop-shadow(0 6px 10px rgba(0,0,0,0.58));
  }
  .yd-poi-pin {
    display: flex; align-items: center; gap: 4px;
    cursor: pointer; pointer-events: auto;
    user-select: none;
  }
  .yd-poi-badge {
    width: 24px; height: 24px; border-radius: 50%;
    display: flex; align-items: center; justify-content: center;
    font-weight: 800; font-size: 11px; color: #0B1018;
    border: 2px solid #FFFFFF;
    box-shadow: 0 3px 8px rgba(0,0,0,0.55);
  }
  .yd-poi-lbl {
    background: rgba(14, 18, 26, 0.84);
    color: #F6F2EC; font-size: 10px; font-weight: 600;
    padding: 2px 6px; border-radius: 999px;
    max-width: 110px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
    border: 1px solid rgba(255,255,255,0.22);
    box-shadow: 0 2px 6px rgba(0,0,0,0.45);
  }
</style>
<script>
  window.__ydMapLoadError = function() {
    if (window.YolDostuMap) window.YolDostuMap.onMapError('script_load_failed');
  };
  function initMapLibre() {
    if (typeof maplibregl === 'undefined') {
      if (window.YolDostuMap) window.YolDostuMap.onMapError('maplibre_undefined');
      return;
    }
    try {
      var userInteracting = false;
      var currentHeading = $brgStr;
      var isNight = $nightBool;
      var poiMarkers = [];

      var map = new maplibregl.Map({
        container: 'map',
        style: 'https://tiles.openfreemap.org/styles/liberty',
        center: [$lonStr, $latStr],
        zoom: 17.3,
        pitch: 46,
        bearing: currentHeading,
        antialias: true,
        attributionControl: true,
        maxPitch: 60,
        minZoom: 4,
        maxZoom: 19.5
      });

      map.setPadding({ left: 190, top: 34, right: 150, bottom: 26 });
      var hasSnappedToRealFix = false;
      var lastLat = $latStr;
      var lastLon = $lonStr;

      var canvas = map.getCanvas();
      canvas.addEventListener('webglcontextlost', function(e) {
        e.preventDefault();
        if (window.YolDostuMap) window.YolDostuMap.onMapError('webgl_lost');
      });

      map.on('dragstart', function() { userInteracting = true; });
      map.on('zoomstart', function(e) { if (e && e.originalEvent) userInteracting = true; });
      map.on('rotatestart', function(e) { if (e && e.originalEvent) userInteracting = true; });

      var el = document.createElement('div');
      el.className = 'yd-vehicle-wrap';
      el.innerHTML = '<svg width="42" height="42" viewBox="0 0 48 48" fill="none">' +
        '<circle cx="24" cy="24" r="18" fill="$accentHex" fill-opacity="0.22"/>' +
        '<path d="M24 5L40 39L24 31L8 39L24 5Z" fill="#FFFFFF" stroke="#FFFFFF" stroke-width="2" stroke-linejoin="round"/>' +
        '<path d="M24 10L36 35L24 28.5L12 35L24 10Z" fill="$accentHex"/>' +
        '</svg>';

      var marker = new maplibregl.Marker({
        element: el,
        rotationAlignment: 'map',
        pitchAlignment: 'map',
        anchor: 'center'
      }).setLngLat([$lonStr, $latStr]).addTo(map);

      var destMarker = null;
      var cachedLabelLayerId = null;

      function applyThemeAnd3D(night) {
        isNight = !!night;
        var style = map.getStyle();
        if (!style || !style.layers) return;

        document.documentElement.style.background = isNight ? '#182132' : '#DCE4F0';
        document.body.style.background = isNight ? '#182132' : '#DCE4F0';

        try {
          map.setLight({
            anchor: 'viewport',
            color: isNight ? '#e4eeff' : '#fff8ec',
            intensity: isNight ? 0.50 : 0.42,
            position: isNight ? [1.15, 210, 38] : [1.35, 160, 48]
          });
        } catch(e) {}

        var labelLayerId = null;
        var hasBuiltIn3DBuilding = false;
        var building3DIds = [];

        for (var i = 0; i < style.layers.length; i++) {
          var lyr = style.layers[i];
          var id = (lyr.id || '').toLowerCase();
          var tp = lyr.type;

          if (!labelLayerId && tp === 'symbol' && lyr.layout && lyr.layout['text-field']) {
            labelLayerId = lyr.id;
          }

          try {
            if (tp === 'background') {
              map.setPaintProperty(lyr.id, 'background-color', isNight ? '#182132' : '#E7ECF3');
            } else if (tp === 'fill-extrusion' && id.indexOf('building') >= 0) {
              hasBuiltIn3DBuilding = true;
              building3DIds.push(lyr.id);
              map.setPaintProperty(lyr.id, 'fill-extrusion-color', isNight ? [
                'interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 10],
                0, '#29374f', 20, '#384b69', 60, '#4c6387'
              ] : [
                'interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 10],
                0, '#d3dbe6', 20, '#c0ccd9', 60, '#a8b7c9'
              ]);
              map.setPaintProperty(lyr.id, 'fill-extrusion-opacity', isNight ? 0.86 : 0.78);
            } else if (tp === 'fill' && (id.indexOf('park') >= 0 || id.indexOf('grass') >= 0 || id.indexOf('wood') >= 0 || id.indexOf('forest') >= 0 || id.indexOf('garden') >= 0 || id.indexOf('green') >= 0 || id.indexOf('pitch') >= 0 || id.indexOf('meadow') >= 0 || id.indexOf('scrub') >= 0)) {
              map.setPaintProperty(lyr.id, 'fill-color', isNight ? '#25523e' : '#BFE4C6');
              map.setPaintProperty(lyr.id, 'fill-opacity', isNight ? 0.82 : 0.86);
            } else if (tp === 'fill' && (id.indexOf('water') >= 0 || id.indexOf('ocean') >= 0 || id.indexOf('lake') >= 0 || id.indexOf('river') >= 0)) {
              map.setPaintProperty(lyr.id, 'fill-color', isNight ? '#16385c' : '#8FC4F0');
            } else if (tp === 'line' && id.indexOf('waterway') >= 0) {
              map.setPaintProperty(lyr.id, 'line-color', isNight ? '#1c4a7a' : '#73B2E8');
            } else if (tp === 'fill' && (id.indexOf('hospital') >= 0 || id.indexOf('school') >= 0 || id.indexOf('university') >= 0 || id.indexOf('college') >= 0)) {
              map.setPaintProperty(lyr.id, 'fill-color', isNight ? '#26344a' : '#E3E6ED');
              map.setPaintProperty(lyr.id, 'fill-opacity', 0.72);
            } else if (tp === 'fill' && id.indexOf('cemetery') >= 0) {
              map.setPaintProperty(lyr.id, 'fill-color', isNight ? '#203b34' : '#C8E0CC');
              map.setPaintProperty(lyr.id, 'fill-opacity', 0.72);
            } else if (tp === 'fill' && (id.indexOf('landuse') >= 0 || id.indexOf('landcover') >= 0 || id.indexOf('residential') >= 0 || id.indexOf('commercial') >= 0 || id.indexOf('industrial') >= 0 || id.indexOf('retail') >= 0 || id.indexOf('suburb') >= 0)) {
              map.setPaintProperty(lyr.id, 'fill-color', isNight ? '#1e2a3e' : '#DDE3EC');
              map.setPaintProperty(lyr.id, 'fill-opacity', 0.55);
            } else if (tp === 'fill' && id.indexOf('building') >= 0) {
              map.setPaintProperty(lyr.id, 'fill-color', isNight ? '#2c3c57' : '#CFD7E3');
              map.setPaintProperty(lyr.id, 'fill-outline-color', isNight ? '#42587c' : '#B5C0D1');
              map.setPaintProperty(lyr.id, 'fill-opacity', 0.78);
            } else if (tp === 'line' && (id.indexOf('road') >= 0 || id.indexOf('highway') >= 0 || id.indexOf('street') >= 0 || id.indexOf('bridge') >= 0 || id.indexOf('tunnel') >= 0 || id.indexOf('transportation') >= 0 || id.indexOf('path') >= 0 || id.indexOf('pedestrian') >= 0 || id.indexOf('service') >= 0 || id.indexOf('track') >= 0)) {
              if (id.indexOf('casing') >= 0 || id.indexOf('outline') >= 0) {
                map.setPaintProperty(lyr.id, 'line-color', isNight ? '#3a4e6e' : '#B7C4D6');
              } else if (id.indexOf('motorway') >= 0 || id.indexOf('trunk') >= 0 || id.indexOf('primary') >= 0) {
                map.setPaintProperty(lyr.id, 'line-color', isNight ? '#e6effc' : '#FFFFFF');
              } else if (id.indexOf('secondary') >= 0 || id.indexOf('tertiary') >= 0) {
                map.setPaintProperty(lyr.id, 'line-color', isNight ? '#c6d8f2' : '#F8FAFD');
              } else if (id.indexOf('path') >= 0 || id.indexOf('footway') >= 0 || id.indexOf('steps') >= 0 || id.indexOf('track') >= 0 || id.indexOf('pedestrian') >= 0) {
                map.setPaintProperty(lyr.id, 'line-color', isNight ? '#667fa3' : '#9AA9BE');
              } else if (id.indexOf('rail') < 0 && id.indexOf('ferry') < 0 && id.indexOf('aeroway') < 0) {
                map.setPaintProperty(lyr.id, 'line-color', isNight ? '#96afd1' : '#EFF3F8');
              }
            } else if (tp === 'line' && id.indexOf('boundary') >= 0) {
              map.setPaintProperty(lyr.id, 'line-color', isNight ? '#475c7a' : '#A0AEC0');
            } else if (tp === 'symbol' && lyr.layout && lyr.layout['text-field']) {
              var isRoadName = id.indexOf('highway') >= 0 || id.indexOf('road') >= 0 || id.indexOf('street') >= 0 || id.indexOf('transportation') >= 0;
              var isPoi = id.indexOf('poi') >= 0 || id.indexOf('amenity') >= 0 || id.indexOf('shop') >= 0;
              var isWater = id.indexOf('water') >= 0;
              if (isWater) {
                map.setPaintProperty(lyr.id, 'text-color', isNight ? '#7db8f0' : '#2E6FA3');
              } else if (isRoadName) {
                map.setPaintProperty(lyr.id, 'text-color', isNight ? '#f8fbff' : '#1A2433');
                map.setPaintProperty(lyr.id, 'text-halo-color', isNight ? 'rgba(10, 16, 28, 0.96)' : 'rgba(255, 255, 255, 0.95)');
                map.setPaintProperty(lyr.id, 'text-halo-width', 2.2);
                map.setLayoutProperty(lyr.id, 'text-padding', 2);
                map.setLayoutProperty(lyr.id, 'text-optional', false);
                if (id.indexOf('minor') >= 0) {
                  map.setLayerZoomRange(lyr.id, 13.0, 24);
                  map.setLayoutProperty(lyr.id, 'text-size', ['interpolate', ['linear'], ['zoom'], 13.5, 10.5, 16, 12.5, 18, 14]);
                } else if (id.indexOf('major') >= 0) {
                  map.setLayerZoomRange(lyr.id, 11.5, 24);
                  map.setLayoutProperty(lyr.id, 'text-size', ['interpolate', ['linear'], ['zoom'], 12, 11, 15, 13, 18, 15]);
                } else if (id.indexOf('path') >= 0) {
                  map.setLayerZoomRange(lyr.id, 14.5, 24);
                }
              } else if (isPoi) {
                map.setPaintProperty(lyr.id, 'text-color', isNight ? '#d8e6fb' : '#2D3A4B');
                map.setPaintProperty(lyr.id, 'text-halo-color', isNight ? 'rgba(11, 16, 26, 0.94)' : 'rgba(255, 255, 255, 0.92)');
                map.setPaintProperty(lyr.id, 'text-halo-width', 1.7);
                map.setPaintProperty(lyr.id, 'icon-opacity', 0.92);
              } else {
                map.setPaintProperty(lyr.id, 'text-color', isNight ? '#eef4ff' : '#1E293B');
                map.setPaintProperty(lyr.id, 'text-halo-color', isNight ? 'rgba(12, 18, 30, 0.92)' : 'rgba(255, 255, 255, 0.90)');
                map.setPaintProperty(lyr.id, 'text-halo-width', 1.8);
              }
              if (isPoi || id.indexOf('label') >= 0 || id.indexOf('place') >= 0) {
                map.setLayoutProperty(lyr.id, 'text-field', ['coalesce', ['get', 'name:tr'], ['get', 'name'], ['get', 'name:latin']]);
              }
            }
          } catch(err) {}
        }

        cachedLabelLayerId = labelLayerId;

        if (labelLayerId && building3DIds.length > 0) {
          for (var b = 0; b < building3DIds.length; b++) {
            try { map.moveLayer(building3DIds[b], labelLayerId); } catch(e) {}
          }
        }

        if (!hasBuiltIn3DBuilding) {
          if (!map.getSource('openfreemap')) {
            map.addSource('openfreemap', { type: 'vector', url: 'https://tiles.openfreemap.org/planet' });
          }
          if (!map.getLayer('yd-3d-buildings')) {
            map.addLayer({
              id: 'yd-3d-buildings',
              source: 'openfreemap',
              'source-layer': 'building',
              type: 'fill-extrusion',
              minzoom: 14,
              paint: {
                'fill-extrusion-color': isNight ? [
                  'interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 10],
                  0, '#29374f', 20, '#384b69', 60, '#4c6387'
                ] : [
                  'interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 10],
                  0, '#d3dbe6', 20, '#c0ccd9', 60, '#a8b7c9'
                ],
                'fill-extrusion-height': ['interpolate', ['linear'], ['zoom'], 14, 0, 14.4, ['coalesce', ['get', 'render_height'], 10]],
                'fill-extrusion-base': ['interpolate', ['linear'], ['zoom'], 14, 0, 14.4, ['coalesce', ['get', 'render_min_height'], 0]],
                'fill-extrusion-opacity': isNight ? 0.86 : 0.78
              }
            }, labelLayerId || undefined);
          }
        }

        if (!map.getSource('yd-route')) {
          map.addSource('yd-route', {
            type: 'geojson',
            data: { type: 'FeatureCollection', features: [] }
          });
          map.addLayer({
            id: 'yd-route-casing',
            type: 'line',
            source: 'yd-route',
            layout: { 'line-join': 'round', 'line-cap': 'round' },
            paint: { 'line-color': '#0b1929', 'line-width': 13, 'line-opacity': 0.84 }
          }, cachedLabelLayerId || undefined);
          map.addLayer({
            id: 'yd-route-line',
            type: 'line',
            source: 'yd-route',
            layout: { 'line-join': 'round', 'line-cap': 'round' },
            paint: { 'line-color': '#38bdf8', 'line-width': 7.5 }
          }, cachedLabelLayerId || undefined);
        }
      }

      map.on('load', function() {
        applyThemeAnd3D(isNight);
        if (window.YolDostuMap) window.YolDostuMap.onMapReady();
      });

      window.ydSetTheme = function(night) {
        applyThemeAnd3D(night);
      };

      window.ydSetPois = function(items) {
        for (var i = 0; i < poiMarkers.length; i++) {
          poiMarkers[i].remove();
        }
        poiMarkers = [];
        if (!Array.isArray(items) || items.length === 0) return;
        for (var j = 0; j < items.length; j++) {
          (function(item) {
            if (!item || !isFinite(item.lat) || !isFinite(item.lon)) return;
            var wrap = document.createElement('div');
            wrap.className = 'yd-poi-pin';
            var badge = document.createElement('div');
            badge.className = 'yd-poi-badge';
            badge.style.background = item.color || '#F59E0B';
            badge.textContent = item.tag || '•';
            var lbl = document.createElement('div');
            lbl.className = 'yd-poi-lbl';
            lbl.textContent = item.name || '';
            wrap.appendChild(badge);
            if (item.name) wrap.appendChild(lbl);
            wrap.addEventListener('click', function(ev) {
              ev.stopPropagation();
              if (window.YolDostuMap && window.YolDostuMap.onPoiTap) {
                window.YolDostuMap.onPoiTap(String(item.id));
              }
            });
            var m = new maplibregl.Marker({ element: wrap, anchor: 'left' })
              .setLngLat([item.lon, item.lat])
              .addTo(map);
            poiMarkers.push(m);
          })(items[j]);
        }
      };

      function approxMeters(lat1, lon1, lat2, lon2) {
        var dx = (lon2 - lon1) * 111320 * Math.cos(lat1 * Math.PI / 180);
        var dy = (lat2 - lat1) * 110540;
        return Math.sqrt(dx * dx + dy * dy);
      }

      window.ydUpdateVehicle = function(lat, lon, bearing, isHeadingUp, forceRecenter) {
        if (!isFinite(lat) || !isFinite(lon)) return;
        var moveM = approxMeters(lastLat, lastLon, lat, lon);
        if (!hasSnappedToRealFix) {
          hasSnappedToRealFix = true;
          lastLat = lat;
          lastLon = lon;
          marker.setLngLat([lon, lat]);
          if (isFinite(bearing)) currentHeading = bearing;
          marker.setRotation(currentHeading);
          map.jumpTo({
            center: [lon, lat],
            bearing: isHeadingUp ? currentHeading : 0,
            pitch: 46,
            zoom: 17.3
          });
          return;
        }
        if (!forceRecenter && moveM < 1.8) {
          if (isFinite(bearing) && Math.abs(bearing - currentHeading) > 6) {
            currentHeading = bearing;
            marker.setRotation(currentHeading);
          }
          return;
        }
        lastLat = lat;
        lastLon = lon;
        marker.setLngLat([lon, lat]);
        if (isFinite(bearing)) {
          var delta = ((bearing - currentHeading + 540) % 360) - 180;
          currentHeading = ((currentHeading + delta * 0.45) % 360 + 360) % 360;
        }
        marker.setRotation(currentHeading);
        if (forceRecenter) {
          userInteracting = false;
        }
        if (!userInteracting) {
          map.easeTo({
            center: [lon, lat],
            bearing: isHeadingUp ? currentHeading : 0,
            pitch: 46,
            zoom: forceRecenter ? 17.3 : Math.max(map.getZoom(), 16.8),
            duration: forceRecenter ? 450 : 420,
            essential: true
          });
        }
      };

      window.ydSetRoute = function(coords) {
        var src = map.getSource('yd-route');
        if (!src) return;
        if (!Array.isArray(coords) || coords.length < 2) {
          src.setData({ type: 'FeatureCollection', features: [] });
          if (destMarker) { destMarker.remove(); destMarker = null; }
          return;
        }
        src.setData({
          type: 'Feature',
          geometry: { type: 'LineString', coordinates: coords }
        });
        var last = coords[coords.length - 1];
        if (last && last.length === 2) {
          if (!destMarker) {
            var pin = document.createElement('div');
            pin.style.width = '18px';
            pin.style.height = '18px';
            pin.style.borderRadius = '50%';
            pin.style.background = '#ff6b57';
            pin.style.border = '3px solid #ffffff';
            pin.style.boxShadow = '0 4px 10px rgba(0,0,0,0.6)';
            destMarker = new maplibregl.Marker({ element: pin }).setLngLat(last).addTo(map);
          } else {
            destMarker.setLngLat(last);
          }
        }
      };

      window.__ydMapInstance = map;
    } catch (err) {
      if (window.YolDostuMap) window.YolDostuMap.onMapError(String(err));
    }
  }
</script>
</head>
<body>
<div id="map"></div>
<script src="https://unpkg.com/maplibre-gl@4.7.1/dist/maplibre-gl.js"
        onload="initMapLibre()"
        onerror="var s=document.createElement('script');s.src='https://cdn.jsdelivr.net/npm/maplibre-gl@4.7.1/dist/maplibre-gl.js';s.onload=initMapLibre;s.onerror=window.__ydMapLoadError;document.head.appendChild(s);"></script>
</body>
</html>
    """.trimIndent()
}
