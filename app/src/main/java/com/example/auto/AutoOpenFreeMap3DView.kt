package com.example.auto

import android.annotation.SuppressLint
import android.graphics.Color
import android.os.Handler
import android.os.Looper
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.JavascriptInterface
import android.webkit.RenderProcessGoneDetail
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
        val bg = if (isNightTheme) "#141317" else "#E6EDF5"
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
                setBackgroundColor(Color.parseColor(if (isNightTheme) "#141317" else "#E6EDF5"))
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
                    mixedContentMode = WebSettings.MIXED_CONTENT_NEVER_ALLOW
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
                            Log.w("AutoOpenFreeMap3D", "Main-frame error: ${error?.description}")
                            mainHandler.post(onMapError)
                        }
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        Log.e("AutoOpenFreeMap3D", "Map renderer crashed (didCrash=${detail?.didCrash()})")
                        runCatching {
                            view?.removeJavascriptInterface("YolDostuMap")
                            view?.destroy()
                        }
                        if (webViewRef === view) {
                            webViewRef = null
                        }
                        mainHandler.post(onMapError)
                        return true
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
    val initBg = if (initNightTheme) "#141317" else "#E6EDF5"
    val initHorizon = if (initNightTheme) "rgba(14, 13, 16, 0.72)" else "rgba(214, 229, 245, 0.68)"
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
    font-family: -apple-system, BlinkMacSystemFont, 'Roboto', sans-serif;
  }
  #yd-horizon {
    position: fixed; left: 0; right: 0; top: 0; height: 22%;
    pointer-events: none; z-index: 2;
    background: linear-gradient(180deg, $initHorizon 0%, rgba(0,0,0,0) 100%);
    transition: background 0.45s ease;
  }
  .maplibregl-ctrl-logo, .maplibregl-ctrl-compass, .maplibregl-ctrl-zoom, .maplibregl-ctrl-attrib-button {
    display: none !important;
  }
  .maplibregl-ctrl-top-right {
    top: 4px !important;
    right: 10px !important;
    z-index: 3 !important;
  }
  .maplibregl-ctrl-attrib {
    background: transparent !important;
    color: rgba(255, 255, 255, 0.46) !important;
    font-size: 9px !important;
    padding: 0 4px !important;
    margin: 0 !important;
    box-shadow: none !important;
    white-space: nowrap !important;
  }
  .maplibregl-ctrl-attrib a { color: rgba(255,255,255,0.52) !important; text-decoration: none; }
  .maplibregl-ctrl-attrib.maplibregl-compact {
    min-height: 0 !important; padding: 0 !important; border-radius: 0 !important;
  }
  .maplibregl-ctrl-attrib.maplibregl-compact .maplibregl-ctrl-attrib-inner {
    display: block !important;
  }
  .yd-vehicle-wrap {
    width: 60px; height: 60px;
    display: flex; align-items: center; justify-content: center;
    pointer-events: none;
    position: relative;
  }
  .yd-vehicle-halo {
    position: absolute; width: 46px; height: 46px; border-radius: 50%;
    background: radial-gradient(circle, ${accentHex}48 0%, ${accentHex}16 58%, transparent 72%);
    border: 1.5px solid ${accentHex}66;
    animation: ydPulse 2.6s ease-out infinite;
  }
  @keyframes ydPulse {
    0% { transform: scale(0.86); opacity: 0.92; }
    70% { transform: scale(1.24); opacity: 0.22; }
    100% { transform: scale(1.28); opacity: 0; }
  }
  .yd-vehicle-arrow {
    position: relative; z-index: 2;
    filter: drop-shadow(0 5px 10px rgba(0,0,0,0.52));
  }
  .yd-poi-pin {
    display: flex; align-items: center; gap: 4px;
    cursor: pointer; pointer-events: auto;
    user-select: none;
  }
  .yd-poi-badge {
    width: 26px; height: 26px; border-radius: 50%;
    display: flex; align-items: center; justify-content: center;
    font-weight: 800; font-size: 11px; color: #0B1018;
    border: 2px solid #FFFFFF;
    box-shadow: 0 4px 10px rgba(0,0,0,0.48);
  }
  .yd-poi-lbl {
    background: rgba(14, 19, 28, 0.88);
    color: #F6F2EC; font-size: 10.5px; font-weight: 600;
    padding: 2.5px 7px; border-radius: 999px;
    max-width: 118px; white-space: nowrap; overflow: hidden; text-overflow: ellipsis;
    border: 1px solid rgba(255,255,255,0.22);
    box-shadow: 0 3px 8px rgba(0,0,0,0.42);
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
      var latestRouteCoords = [];
      var styleReadySent = false;

      function styleUrlFor(night) {
        return night
          ? 'https://tiles.openfreemap.org/styles/fiord'
          : 'https://tiles.openfreemap.org/styles/liberty';
      }

      var map = new maplibregl.Map({
        container: 'map',
        style: styleUrlFor(isNight),
        center: [$lonStr, $latStr],
        zoom: 17.1,
        pitch: 50,
        bearing: currentHeading,
        antialias: true,
        attributionControl: false,
        maxPitch: 60,
        minZoom: 4,
        maxZoom: 19.5
      });

      map.addControl(new maplibregl.AttributionControl({ compact: false }), 'top-right');
      map.setPadding({ left: 195, top: 68, right: 155, bottom: 26 });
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
      el.innerHTML =
        '<div class="yd-vehicle-halo"></div>' +
        '<svg class="yd-vehicle-arrow" width="40" height="40" viewBox="0 0 48 48" fill="none">' +
        '<path d="M24 4L41 40L24 31.5L7 40L24 4Z" fill="#FFFFFF" stroke="#FFFFFF" stroke-width="2.2" stroke-linejoin="round"/>' +
        '<path d="M24 10L36.5 35.5L24 28.8L11.5 35.5L24 10Z" fill="$accentHex"/>' +
        '</svg>';

      var marker = new maplibregl.Marker({
        element: el,
        rotationAlignment: 'map',
        pitchAlignment: 'map',
        anchor: 'center'
      }).setLngLat([$lonStr, $latStr]).addTo(map);

      var destMarker = null;
      var cachedLabelLayerId = null;

      function updateHorizon(night) {
        var h = document.getElementById('yd-horizon');
        if (h) {
          h.style.background = night
            ? 'linear-gradient(180deg, rgba(14, 13, 16, 0.72) 0%, rgba(14, 13, 16, 0) 100%)'
            : 'linear-gradient(180deg, rgba(214, 229, 245, 0.68) 0%, rgba(214, 229, 245, 0) 100%)';
        }
      }

      function decorateCurrentStyle(night) {
        var style = map.getStyle();
        if (!style || !style.layers) return;

        document.documentElement.style.background = night ? '#141317' : '#E6EDF5';
        document.body.style.background = night ? '#141317' : '#E6EDF5';
        updateHorizon(night);

        try {
          map.setLight({
            anchor: 'viewport',
            color: night ? '#f2ece4' : '#fffaf0',
            intensity: night ? 0.48 : 0.42,
            position: night ? [1.25, 200, 40] : [1.35, 165, 48]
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
            if (tp === 'fill-extrusion' && id.indexOf('building') >= 0) {
              hasBuiltIn3DBuilding = true;
              building3DIds.push(lyr.id);
              map.setPaintProperty(lyr.id, 'fill-extrusion-vertical-gradient', true);
              map.setPaintProperty(lyr.id, 'fill-extrusion-color', night ? [
                'interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 10],
                0, '#1F2026', 18, '#2C2E37', 55, '#3C3F4B'
              ] : [
                'interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 10],
                0, '#E3E8F0', 20, '#D0D9E6', 60, '#B8C5D6'
              ]);
              map.setPaintProperty(lyr.id, 'fill-extrusion-opacity', night ? 0.92 : 0.84);
            }

            if (night) {
              // Sleek obsidian-espresso night palette matching luxury bronze cockpit
              if (tp === 'background') {
                map.setPaintProperty(lyr.id, 'background-color', '#141317');
              } else if (tp === 'fill' && (id.indexOf('park') >= 0 || id.indexOf('grass') >= 0 || id.indexOf('wood') >= 0 || id.indexOf('forest') >= 0 || id.indexOf('garden') >= 0 || id.indexOf('green') >= 0 || id.indexOf('pitch') >= 0 || id.indexOf('meadow') >= 0 || id.indexOf('scrub') >= 0)) {
                map.setPaintProperty(lyr.id, 'fill-color', '#142B1A');
                map.setPaintProperty(lyr.id, 'fill-opacity', 0.90);
              } else if (tp === 'fill' && (id.indexOf('water') >= 0 || id.indexOf('ocean') >= 0 || id.indexOf('lake') >= 0 || id.indexOf('river') >= 0)) {
                map.setPaintProperty(lyr.id, 'fill-color', '#0E2438');
              } else if (tp === 'line' && id.indexOf('waterway') >= 0) {
                map.setPaintProperty(lyr.id, 'line-color', '#143350');
              } else if (tp === 'fill' && (id.indexOf('hospital') >= 0 || id.indexOf('school') >= 0 || id.indexOf('university') >= 0 || id.indexOf('college') >= 0)) {
                map.setPaintProperty(lyr.id, 'fill-color', '#1D1D24');
                map.setPaintProperty(lyr.id, 'fill-opacity', 0.82);
              } else if (tp === 'fill' && (id.indexOf('residential') >= 0 || id.indexOf('commercial') >= 0 || id.indexOf('industrial') >= 0 || id.indexOf('retail') >= 0 || id.indexOf('landuse') >= 0 || id.indexOf('landcover') >= 0)) {
                map.setPaintProperty(lyr.id, 'fill-color', '#18181D');
                map.setPaintProperty(lyr.id, 'fill-opacity', 0.72);
              } else if (tp === 'fill' && id.indexOf('building') >= 0) {
                map.setPaintProperty(lyr.id, 'fill-color', '#21222A');
                map.setPaintProperty(lyr.id, 'fill-outline-color', '#323541');
                map.setPaintProperty(lyr.id, 'fill-opacity', 0.86);
              } else if (tp === 'line' && (id.indexOf('road') >= 0 || id.indexOf('highway') >= 0 || id.indexOf('street') >= 0 || id.indexOf('bridge') >= 0 || id.indexOf('tunnel') >= 0 || id.indexOf('transportation') >= 0 || id.indexOf('path') >= 0 || id.indexOf('pedestrian') >= 0 || id.indexOf('service') >= 0 || id.indexOf('track') >= 0)) {
                if (id.indexOf('rail') >= 0 || id.indexOf('ferry') >= 0 || id.indexOf('aeroway') >= 0) {
                  // leave rail/ferry/aero untouched
                } else if (id.indexOf('casing') >= 0 || id.indexOf('outline') >= 0) {
                  map.setPaintProperty(lyr.id, 'line-color', '#0D0E12');
                } else if (id.indexOf('motorway') >= 0 || id.indexOf('trunk') >= 0) {
                  map.setPaintProperty(lyr.id, 'line-color', '#B88B52');
                } else if (id.indexOf('primary') >= 0) {
                  map.setPaintProperty(lyr.id, 'line-color', '#5B6578');
                } else if (id.indexOf('secondary') >= 0 || id.indexOf('tertiary') >= 0) {
                  map.setPaintProperty(lyr.id, 'line-color', '#475061');
                } else if (id.indexOf('path') >= 0 || id.indexOf('footway') >= 0 || id.indexOf('steps') >= 0 || id.indexOf('track') >= 0 || id.indexOf('pedestrian') >= 0) {
                  map.setPaintProperty(lyr.id, 'line-color', '#2A2D36');
                } else {
                  map.setPaintProperty(lyr.id, 'line-color', '#3A404E');
                }
              }
            }

            // Crisp Turkish street & place labels for both Night and Day
            if (tp === 'symbol' && lyr.layout && lyr.layout['text-field']) {
              var isRoadName = id.indexOf('highway') >= 0 || id.indexOf('road') >= 0 || id.indexOf('street') >= 0 || id.indexOf('transportation') >= 0;
              var isPoi = id.indexOf('poi') >= 0 || id.indexOf('amenity') >= 0 || id.indexOf('shop') >= 0;
              var isWater = id.indexOf('water') >= 0;
              if (night) {
                if (isWater) {
                  map.setPaintProperty(lyr.id, 'text-color', '#6DA3D6');
                } else if (isRoadName) {
                  map.setPaintProperty(lyr.id, 'text-color', '#E5E8EE');
                  map.setPaintProperty(lyr.id, 'text-halo-color', 'rgba(13, 13, 16, 0.96)');
                  map.setPaintProperty(lyr.id, 'text-halo-width', 2.2);
                } else if (isPoi) {
                  map.setPaintProperty(lyr.id, 'text-color', '#C7CBD4');
                  map.setPaintProperty(lyr.id, 'text-halo-color', 'rgba(13, 13, 16, 0.90)');
                  map.setPaintProperty(lyr.id, 'text-halo-width', 1.6);
                } else {
                  map.setPaintProperty(lyr.id, 'text-color', '#E3CAA6');
                  map.setPaintProperty(lyr.id, 'text-halo-color', 'rgba(13, 13, 16, 0.92)');
                  map.setPaintProperty(lyr.id, 'text-halo-width', 1.8);
                }
              } else {
                if (isRoadName) {
                  map.setPaintProperty(lyr.id, 'text-color', '#1E293B');
                  map.setPaintProperty(lyr.id, 'text-halo-color', 'rgba(255, 255, 255, 0.96)');
                  map.setPaintProperty(lyr.id, 'text-halo-width', 2.2);
                }
              }
              if (isRoadName) {
                if (id.indexOf('minor') >= 0) {
                  map.setLayerZoomRange(lyr.id, 13.5, 24);
                  map.setLayoutProperty(lyr.id, 'text-size', ['interpolate', ['linear'], ['zoom'], 14, 11, 16, 12.5, 18, 14]);
                } else if (id.indexOf('major') >= 0) {
                  map.setLayerZoomRange(lyr.id, 11.5, 24);
                  map.setLayoutProperty(lyr.id, 'text-size', ['interpolate', ['linear'], ['zoom'], 12, 11.5, 15, 13.5, 18, 15]);
                }
              }
              if (isPoi || id.indexOf('label') >= 0 || id.indexOf('place') >= 0 || isRoadName) {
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
                'fill-extrusion-vertical-gradient': true,
                'fill-extrusion-color': night ? [
                  'interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 10],
                  0, '#1F2026', 18, '#2C2E37', 55, '#3C3F4B'
                ] : [
                  'interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 10],
                  0, '#E3E8F0', 20, '#D0D9E6', 60, '#B8C5D6'
                ],
                'fill-extrusion-height': ['interpolate', ['linear'], ['zoom'], 14, 0, 14.4, ['coalesce', ['get', 'render_height'], 10]],
                'fill-extrusion-base': ['interpolate', ['linear'], ['zoom'], 14, 0, 14.4, ['coalesce', ['get', 'render_min_height'], 0]],
                'fill-extrusion-opacity': night ? 0.92 : 0.84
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
            id: 'yd-route-glow',
            type: 'line',
            source: 'yd-route',
            layout: { 'line-join': 'round', 'line-cap': 'round' },
            paint: { 'line-color': '#38bdf8', 'line-width': 20, 'line-opacity': 0.24, 'line-blur': 6 }
          }, cachedLabelLayerId || undefined);
          map.addLayer({
            id: 'yd-route-casing',
            type: 'line',
            source: 'yd-route',
            layout: { 'line-join': 'round', 'line-cap': 'round' },
            paint: { 'line-color': '#08203E', 'line-width': 13, 'line-opacity': 0.92 }
          }, cachedLabelLayerId || undefined);
          map.addLayer({
            id: 'yd-route-line',
            type: 'line',
            source: 'yd-route',
            layout: { 'line-join': 'round', 'line-cap': 'round' },
            paint: { 'line-color': '#2B9BFF', 'line-width': 8 }
          }, cachedLabelLayerId || undefined);
          map.addLayer({
            id: 'yd-route-sheen',
            type: 'line',
            source: 'yd-route',
            layout: { 'line-join': 'round', 'line-cap': 'round' },
            paint: { 'line-color': '#E0F2FE', 'line-width': 2, 'line-opacity': 0.65 }
          }, cachedLabelLayerId || undefined);
        }

        if (latestRouteCoords && latestRouteCoords.length >= 2) {
          applyRouteCoords(latestRouteCoords);
        }
      }

      function applyRouteCoords(coords) {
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
            pin.style.width = '20px';
            pin.style.height = '20px';
            pin.style.borderRadius = '50%';
            pin.style.background = '#ff5a47';
            pin.style.border = '3px solid #ffffff';
            pin.style.boxShadow = '0 4px 12px rgba(0,0,0,0.55)';
            destMarker = new maplibregl.Marker({ element: pin }).setLngLat(last).addTo(map);
          } else {
            destMarker.setLngLat(last);
          }
        }
      }

      map.on('style.load', function() {
        decorateCurrentStyle(isNight);
        if (!styleReadySent) {
          styleReadySent = true;
          if (window.YolDostuMap) window.YolDostuMap.onMapReady();
        }
      });

      window.ydSetTheme = function(night) {
        var next = !!night;
        if (next === isNight) return;
        isNight = next;
        map.setStyle(styleUrlFor(isNight), { diff: false });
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
            pitch: 50,
            zoom: 17.1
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
            pitch: 50,
            zoom: forceRecenter ? 17.1 : Math.max(map.getZoom(), 16.7),
            duration: forceRecenter ? 450 : 420,
            essential: true
          });
        }
      };

      window.ydSetRoute = function(coords) {
        latestRouteCoords = Array.isArray(coords) ? coords : [];
        applyRouteCoords(latestRouteCoords);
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
<div id="yd-horizon"></div>
<script src="https://unpkg.com/maplibre-gl@4.7.1/dist/maplibre-gl.js"
        onload="initMapLibre()"
        onerror="var s=document.createElement('script');s.src='https://cdn.jsdelivr.net/npm/maplibre-gl@4.7.1/dist/maplibre-gl.js';s.onload=initMapLibre;s.onerror=window.__ydMapLoadError;document.head.appendChild(s);"></script>
</body>
</html>
    """.trimIndent()
}
