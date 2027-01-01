package com.example.auto

import android.annotation.SuppressLint
import android.graphics.Color as AndroidColor
import android.util.Log
import android.view.View
import android.view.ViewGroup
import android.webkit.ConsoleMessage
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
import org.json.JSONArray
import org.json.JSONObject

/**
 * Hardware-accelerated, 100% free, zero-API-key 3D vector navigation map powered by
 * MapLibre GL JS + OpenFreeMap (Fiord dark night / Liberty day + extruded 3D buildings).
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
    showTrafficLayer: Boolean = false,
    tomtomApiKey: String = "",
    onTrafficStatus: (Int) -> Unit = {},
    onMapReady: () -> Unit = {},
    onMapError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val latestOnPoiSelected by rememberUpdatedState(onPoiSelected)
    val latestOnTrafficStatus by rememberUpdatedState(onTrafficStatus)
    val latestOnMapReady by rememberUpdatedState(onMapReady)
    val latestOnMapError by rememberUpdatedState(onMapError)
    val latestPois by rememberUpdatedState(pois)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var pageReady by remember { mutableStateOf(false) }

    val initialLat = remember { currentLat?.takeIf { it.isFinite() } ?: 39.9208 }
    val initialLon = remember { currentLon?.takeIf { it.isFinite() } ?: 32.8541 }
    val initialBearing = remember { bearingDegrees?.takeIf { it.isFinite() } ?: 0f }
    val initialNight = remember { isNightTheme }
    val cleanTrafficKey = remember(tomtomApiKey) { tomtomApiKey.trim() }
    val initialTrafficEnabled = remember { showTrafficLayer }
    val initialTrafficKey = remember { cleanTrafficKey }

    val htmlContent = remember(initialLat, initialLon, initialBearing, initialNight, accentHex) {
        buildOpenFreeMap3DHtml(
            initLat = initialLat,
            initLon = initialLon,
            initBearing = initialBearing,
            isNight = initialNight,
            accentHex = accentHex,
            initTrafficEnabled = initialTrafficEnabled,
            initTrafficKey = initialTrafficKey
        )
    }

    // Push live vehicle pose & heading smoothly without reloading HTML
    LaunchedEffect(pageReady, currentLat, currentLon, bearingDegrees, headingUp, recenterTick) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        val lat = currentLat?.takeIf { it.isFinite() } ?: return@LaunchedEffect
        val lon = currentLon?.takeIf { it.isFinite() } ?: return@LaunchedEffect
        val brg = bearingDegrees?.takeIf { it.isFinite() } ?: 0f
        val forceRecenter = recenterTick > 0
        wv.evaluateJavascript(
            "window.ydUpdateVehicle && window.ydUpdateVehicle($lat,$lon,$brg,$headingUp,$forceRecenter);",
            null
        )
    }

    // Push theme change seamlessly
    LaunchedEffect(pageReady, isNightTheme, accentHex) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        val safeAccent = JSONObject.quote(accentHex)
        wv.evaluateJavascript(
            "window.ydSetTheme && window.ydSetTheme($isNightTheme,$safeAccent);",
            null
        )
    }

    // Push live TomTom traffic layer state without reloading WebView
    LaunchedEffect(pageReady, showTrafficLayer, cleanTrafficKey) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        val safeKey = JSONObject.quote(cleanTrafficKey)
        wv.evaluateJavascript(
            "window.ydSetTraffic && window.ydSetTraffic($showTrafficLayer,$safeKey);",
            null
        )
    }

    // Push active navigation route polyline
    LaunchedEffect(pageReady, navigationRoute) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        val arr = JSONArray()
        navigationRoute.forEach { (lat, lon) ->
            if (lat.isFinite() && lon.isFinite()) {
                arr.put(JSONArray().put(lon).put(lat))
            }
        }
        wv.evaluateJavascript("window.ydSetRoute && window.ydSetRoute(${arr});", null)
    }

    // Push clickable POI markers
    LaunchedEffect(pageReady, pois) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!pageReady) return@LaunchedEffect
        val arr = JSONArray()
        pois.take(36).forEach { poi ->
            if (poi.latitude.isFinite() && poi.longitude.isFinite()) {
                arr.put(
                    JSONObject()
                        .put("id", poi.id)
                        .put("name", poi.name)
                        .put("cat", poi.category.name)
                        .put("lat", poi.latitude)
                        .put("lon", poi.longitude)
                )
            }
        }
        wv.evaluateJavascript("window.ydSetPois && window.ydSetPois(${arr});", null)
    }

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                webViewRef?.apply {
                    removeJavascriptInterface("YolDostuMapBridge")
                    stopLoading()
                    destroy()
                }
            }
            webViewRef = null
            pageReady = false
        }
    }

    AndroidView(
        modifier = modifier,
        factory = { ctx ->
            runCatching {
                WebView(ctx).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    // Hardware layer is required for Chromium WebGL compositing inside Android Auto Presentation.
                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                    setBackgroundColor(AndroidColor.TRANSPARENT)
                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        cacheMode = WebSettings.LOAD_DEFAULT
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        useWideViewPort = true
                        loadWithOverviewMode = true
                        setSupportZoom(false)
                        mediaPlaybackRequiresUserGesture = true
                    }
                    onResume()
                    resumeTimers()
                    addJavascriptInterface(
                        object {
                            @JavascriptInterface
                            fun onReady() {
                                post {
                                    pageReady = true
                                    latestOnMapReady()
                                }
                            }

                            @JavascriptInterface
                            fun onError(msg: String?) {
                                Log.w("AutoOpenFreeMap3D", "Map JS error: ${msg.orEmpty()}")
                                post { latestOnMapError() }
                            }

                            @JavascriptInterface
                            fun onPoiClick(id: Long) {
                                post {
                                    latestPois.firstOrNull { it.id == id }?.let(latestOnPoiSelected)
                                }
                            }

                            @JavascriptInterface
                            fun onTrafficStatus(httpCode: Int) {
                                post { latestOnTrafficStatus(httpCode) }
                            }
                        },
                        "YolDostuMapBridge"
                    )
                    webChromeClient = object : WebChromeClient() {
                        override fun onConsoleMessage(consoleMessage: ConsoleMessage?): Boolean {
                            if (consoleMessage?.messageLevel() == ConsoleMessage.MessageLevel.ERROR) {
                                Log.w("AutoOpenFreeMap3D", "JS: ${consoleMessage.message()}")
                            }
                            return true
                        }
                    }
                    webViewClient = object : WebViewClient() {
                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            if (request?.isForMainFrame == true) {
                                Log.w("AutoOpenFreeMap3D", "Main-frame error: ${error?.description}")
                                post { latestOnMapError() }
                            }
                        }

                        override fun onRenderProcessGone(
                            view: WebView?,
                            detail: RenderProcessGoneDetail?
                        ): Boolean {
                            Log.e("AutoOpenFreeMap3D", "Map renderer crashed (didCrash=${detail?.didCrash()})")
                            runCatching {
                                view?.removeJavascriptInterface("YolDostuMapBridge")
                                view?.destroy()
                            }
                            webViewRef = null
                            pageReady = false
                            latestOnMapError()
                            return true
                        }
                    }
                    loadDataWithBaseURL(
                        "https://tiles.openfreemap.org/",
                        htmlContent,
                        "text/html",
                        "UTF-8",
                        null
                    )
                    webViewRef = this
                }
            }.onFailure { err ->
                Log.e("AutoOpenFreeMap3D", "Failed to create MapLibre WebView", err)
                latestOnMapError()
            }.getOrElse {
                android.view.View(ctx)
            }
        }
    )
}

private fun buildOpenFreeMap3DHtml(
    initLat: Double,
    initLon: Double,
    initBearing: Float,
    isNight: Boolean,
    accentHex: String,
    initTrafficEnabled: Boolean,
    initTrafficKey: String
): String {
    val safeAccent = accentHex.replace("\"", "").replace("'", "")
    val safeTrafficKeyJs = JSONObject.quote(initTrafficKey)
    return """
<!DOCTYPE html>
<html lang="tr">
<head>
<meta charset="utf-8" />
<meta name="viewport" content="width=device-width,initial-scale=1,maximum-scale=1,user-scalable=no" />
<style>
  html, body, #map { margin:0; padding:0; width:100%; height:100%; overflow:hidden; background:transparent; }
  .maplibregl-ctrl-attrib { font-size:9px !important; opacity:0.55; background:rgba(12,12,15,0.45) !important; color:#d8d1c7 !important; border-radius:6px 0 0 0; }
  .maplibregl-ctrl-attrib a { color:#d8d1c7 !important; }
  .yd-vehicle {
    width:46px; height:46px; display:flex; align-items:center; justify-content:center;
    pointer-events:none; filter:drop-shadow(0 0 12px ${safeAccent}AA);
    transition: transform 0.28s ease-out;
  }
  .yd-poi {
    width:26px; height:26px; border-radius:50%; border:2px solid #fff;
    color:#0B1018; font:700 12px system-ui,sans-serif; display:flex;
    align-items:center; justify-content:center; box-shadow:0 3px 10px rgba(0,0,0,0.45);
    cursor:pointer;
  }
  .yd-dest {
    width:20px; height:20px; border-radius:50%; border:3px solid #fff;
    background:#FF6B57; box-shadow:0 0 14px rgba(255,107,87,0.8);
  }
</style>
</head>
<body>
<div id="map"></div>
<script>
(function() {
  var cssUrls = [
    'https://unpkg.com/maplibre-gl@4.7.1/dist/maplibre-gl.css',
    'https://cdn.jsdelivr.net/npm/maplibre-gl@4.7.1/dist/maplibre-gl.css'
  ];
  var jsUrls = [
    'https://unpkg.com/maplibre-gl@4.7.1/dist/maplibre-gl.js',
    'https://cdn.jsdelivr.net/npm/maplibre-gl@4.7.1/dist/maplibre-gl.js'
  ];
  var link = document.createElement('link');
  link.rel = 'stylesheet';
  link.href = cssUrls[0];
  link.onerror = function() {
    var alt = document.createElement('link');
    alt.rel = 'stylesheet';
    alt.href = cssUrls[1];
    document.head.appendChild(alt);
  };
  document.head.appendChild(link);

  function loadMapLibre(idx) {
    if (typeof maplibregl !== 'undefined') { bootMap(); return; }
    if (idx >= jsUrls.length) {
      window.YolDostuMapBridge && window.YolDostuMapBridge.onError('MapLibre CDN load failed');
      return;
    }
    var s = document.createElement('script');
    s.src = jsUrls[idx];
    s.async = true;
    s.onload = function() { bootMap(); };
    s.onerror = function() { loadMapLibre(idx + 1); };
    document.body.appendChild(s);
  }

  function hasWebGL() {
    try {
      var c = document.createElement('canvas');
      return !!(c.getContext('webgl2') || c.getContext('webgl') || c.getContext('experimental-webgl'));
    } catch (e) { return false; }
  }

  function bootMap() {
    if (typeof maplibregl === 'undefined') {
      window.YolDostuMapBridge && window.YolDostuMapBridge.onError('MapLibre library undefined');
      return;
    }
    if (!hasWebGL()) {
      window.YolDostuMapBridge && window.YolDostuMapBridge.onError('WebGL unavailable');
      return;
    }

  var currentNight = ${if (isNight) "true" else "false"};
  var currentAccent = '${safeAccent}';
  var trafficEnabled = ${if (initTrafficEnabled) "true" else "false"};
  var trafficApiKey = $safeTrafficKeyJs;
  var trafficRefreshTimer = null;
  var trafficLoadedReported = false;
  var styleIndex = 0;
  var styleLoaded = false;
  var hadRealFix = false;
  var nightStyles = [
    'https://tiles.openfreemap.org/styles/fiord',
    'https://tiles.openfreemap.org/styles/dark'
  ];
  var dayStyles = [
    'https://tiles.openfreemap.org/styles/liberty',
    'https://tiles.openfreemap.org/styles/positron'
  ];
  function getStyleUrl(night) {
    var list = night ? nightStyles : dayStyles;
    return list[Math.min(styleIndex, list.length - 1)];
  }

  var userPanning = false;
  var readySent = false;
  var latestRoute = [];
  var latestPois = [];
  var poiMarkers = [];
  var destMarker = null;

  var map;
  try {
    map = new maplibregl.Map({
      container: 'map',
      style: getStyleUrl(currentNight),
      center: [${initLon}, ${initLat}],
      zoom: 16.2,
      pitch: 50,
      bearing: ${initBearing},
      antialias: true,
      attributionControl: true,
      maxPitch: 65
    });
  } catch (err) {
    window.YolDostuMapBridge && window.YolDostuMapBridge.onError('Map init failed: ' + err);
    return;
  }

  map.getCanvas().addEventListener('webglcontextlost', function(e) {
    e.preventDefault();
    window.YolDostuMapBridge && window.YolDostuMapBridge.onError('webglcontextlost');
  });

  function applyCockpitPadding() {
    if (!map) return;
    var w = window.innerWidth || 0;
    if (w > 0) {
      map.setPadding({
        left: Math.round(Math.min(w * 0.26, 220)),
        right: Math.round(Math.min(w * 0.16, 150)),
        top: 32,
        bottom: 24
      });
    }
    try { map.resize(); } catch (e) {}
  }
  applyCockpitPadding();
  window.addEventListener('resize', applyCockpitPadding);

  // Vehicle glowing arrowhead marker
  var vehicleEl = document.createElement('div');
  vehicleEl.className = 'yd-vehicle';
  vehicleEl.innerHTML =
    '<svg width="42" height="42" viewBox="0 0 64 64" fill="none">' +
    '<circle cx="32" cy="32" r="24" fill="' + currentAccent + '" fill-opacity="0.24"/>' +
    '<path d="M32 8L50 50L32 40L14 50L32 8Z" fill="#FFFFFF"/>' +
    '<path d="M32 15L44 45L32 37L20 45L32 15Z" fill="' + currentAccent + '"/>' +
    '</svg>';
  var vehicleMarker = new maplibregl.Marker({ element: vehicleEl, rotationAlignment: 'map', pitchAlignment: 'map' })
    .setLngLat([${initLon}, ${initLat}])
    .addTo(map);

  function add3DBuildings() {
    try {
      if (map.getLayer('yd-3d-buildings')) return;
      var layers = (map.getStyle() && map.getStyle().layers) || [];
      var labelLayerId = null;
      for (var i = 0; i < layers.length; i++) {
        if (layers[i].type === 'symbol' && layers[i].layout && layers[i].layout['text-field']) {
          labelLayerId = layers[i].id;
          break;
        }
      }
      if (!map.getSource('openmaptiles')) {
        if (!map.getSource('openfreemap')) {
          map.addSource('openfreemap', { type: 'vector', url: 'https://tiles.openfreemap.org/planet' });
        }
      }
      var src = map.getSource('openmaptiles') ? 'openmaptiles' : 'openfreemap';
      map.addLayer({
        id: 'yd-3d-buildings',
        source: src,
        'source-layer': 'building',
        type: 'fill-extrusion',
        minzoom: 14,
        paint: {
          'fill-extrusion-color': currentNight ? '#2a2626' : '#d8dee6',
          'fill-extrusion-height': ['coalesce', ['get', 'render_height'], 8],
          'fill-extrusion-base': ['coalesce', ['get', 'render_min_height'], 0],
          'fill-extrusion-opacity': currentNight ? 0.82 : 0.72
        }
      }, labelLayerId || undefined);
    } catch (e) {}
  }

  function renderRouteLayer() {
    try {
      var geo = {
        type: 'Feature',
        geometry: { type: 'LineString', coordinates: latestRoute || [] }
      };
      if (map.getSource('yd-route')) {
        map.getSource('yd-route').setData(geo);
      } else {
        map.addSource('yd-route', { type: 'geojson', data: geo });
        map.addLayer({
          id: 'yd-route-casing',
          type: 'line',
          source: 'yd-route',
          layout: { 'line-join': 'round', 'line-cap': 'round' },
          paint: { 'line-color': '#0B1929', 'line-width': 11, 'line-opacity': 0.85 }
        });
        map.addLayer({
          id: 'yd-route-line',
          type: 'line',
          source: 'yd-route',
          layout: { 'line-join': 'round', 'line-cap': 'round' },
          paint: { 'line-color': '#38BDF8', 'line-width': 6 }
        });
      }
      if (destMarker) { destMarker.remove(); destMarker = null; }
      if (latestRoute && latestRoute.length >= 2) {
        var last = latestRoute[latestRoute.length - 1];
        var el = document.createElement('div');
        el.className = 'yd-dest';
        destMarker = new maplibregl.Marker({ element: el }).setLngLat(last).addTo(map);
      }
    } catch (e) {}
  }

  function poiMeta(cat) {
    switch (cat) {
      case 'FUEL': return { bg:'#F59E0B', ch:'Y' };
      case 'CHARGING': return { bg:'#10B981', ch:'Ş' };
      case 'PARKING': return { bg:'#38BDF8', ch:'P' };
      case 'REST': return { bg:'#A78BFA', ch:'D' };
      case 'HOSPITAL': return { bg:'#EF4444', ch:'H' };
      case 'PHARMACY': return { bg:'#22C55E', ch:'E' };
      default: return { bg:'#38BDF8', ch:'•' };
    }
  }

  function renderPois() {
    while (poiMarkers.length) { poiMarkers.pop().remove(); }
    if (!latestPois || !latestPois.length) return;
    latestPois.forEach(function(p) {
      var meta = poiMeta(p.cat);
      var el = document.createElement('div');
      el.className = 'yd-poi';
      el.style.background = meta.bg;
      el.textContent = meta.ch;
      el.title = p.name || '';
      el.addEventListener('click', function(ev) {
        ev.stopPropagation();
        window.YolDostuMapBridge && window.YolDostuMapBridge.onPoiClick(p.id);
      });
      poiMarkers.push(new maplibregl.Marker({ element: el }).setLngLat([p.lon, p.lat]).addTo(map));
    });
  }

  function findFirstSymbolLayerId() {
    try {
      var layers = (map.getStyle() && map.getStyle().layers) || [];
      for (var i = 0; i < layers.length; i++) {
        if (layers[i].type === 'symbol' && layers[i].layout && layers[i].layout['text-field']) {
          return layers[i].id;
        }
      }
    } catch (e) {}
    return undefined;
  }

  function buildTrafficTileUrl(key) {
    var bucket = Math.floor(Date.now() / 120000);
    return 'https://api.tomtom.com/traffic/map/4/tile/flow/relative0/{z}/{x}/{y}.png?key=' +
      encodeURIComponent(key) + '&tileSize=256&thickness=5&v=' + bucket;
  }

  function removeTrafficLayer() {
    try {
      if (map.getLayer('yd-traffic-layer')) map.removeLayer('yd-traffic-layer');
      if (map.getSource('yd-traffic')) map.removeSource('yd-traffic');
    } catch (e) {}
  }

  function scheduleTrafficRefresh() {
    if (trafficRefreshTimer) { clearInterval(trafficRefreshTimer); trafficRefreshTimer = null; }
    if (!trafficEnabled || !trafficApiKey) return;
    trafficRefreshTimer = setInterval(function() {
      if (!styleLoaded || !trafficEnabled || !trafficApiKey) return;
      try {
        var src = map.getSource('yd-traffic');
        if (src && typeof src.setTiles === 'function') {
          src.setTiles([buildTrafficTileUrl(trafficApiKey)]);
        } else {
          renderTrafficLayer();
        }
      } catch (e) {}
    }, 120000);
  }

  function renderTrafficLayer() {
    if (!styleLoaded) return;
    if (!trafficEnabled || !trafficApiKey) {
      removeTrafficLayer();
      if (trafficRefreshTimer) { clearInterval(trafficRefreshTimer); trafficRefreshTimer = null; }
      return;
    }
    try {
      var tileUrl = buildTrafficTileUrl(trafficApiKey);
      var existing = map.getSource('yd-traffic');
      if (existing) {
        if (typeof existing.setTiles === 'function') {
          existing.setTiles([tileUrl]);
        } else {
          removeTrafficLayer();
          existing = null;
        }
      }
      if (!existing) {
        map.addSource('yd-traffic', {
          type: 'raster',
          tiles: [tileUrl],
          tileSize: 256,
          minzoom: 5,
          maxzoom: 19,
          attribution: '© TomTom'
        });
      }
      if (!map.getLayer('yd-traffic-layer')) {
        var beforeId = findFirstSymbolLayerId();
        map.addLayer({
          id: 'yd-traffic-layer',
          type: 'raster',
          source: 'yd-traffic',
          paint: {
            'raster-opacity': currentNight ? 0.92 : 0.85,
            'raster-fade-duration': 180
          }
        }, beforeId);
      } else {
        map.setPaintProperty('yd-traffic-layer', 'raster-opacity', currentNight ? 0.92 : 0.85);
      }
      scheduleTrafficRefresh();
    } catch (e) {}
  }

  function notifyReadyOnce() {
    if (!readySent) {
      readySent = true;
      try { document.body.style.background = currentNight ? '#141317' : '#E6EDF5'; } catch (e) {}
      try { map.resize(); } catch (e) {}
      window.YolDostuMapBridge && window.YolDostuMapBridge.onReady();
    }
  }

  map.on('style.load', function() {
    styleLoaded = true;
    add3DBuildings();
    renderTrafficLayer();
    renderRouteLayer();
    renderPois();
    map.once('render', function() {
      setTimeout(notifyReadyOnce, 180);
    });
  });

  map.on('load', function() {
    styleLoaded = true;
    add3DBuildings();
    renderTrafficLayer();
    renderRouteLayer();
    renderPois();
    notifyReadyOnce();
  });

  map.on('sourcedata', function(e) {
    if (e && e.sourceId === 'yd-traffic' && e.isSourceLoaded && !trafficLoadedReported) {
      trafficLoadedReported = true;
      window.YolDostuMapBridge && window.YolDostuMapBridge.onTrafficStatus(200);
    }
  });

  setTimeout(function() {
    if (!styleLoaded && styleIndex === 0) {
      styleIndex = 1;
      try { map.setStyle(getStyleUrl(currentNight)); } catch (err) {}
    }
  }, 4500);

  setTimeout(function() {
    if (!readySent) {
      window.YolDostuMapBridge && window.YolDostuMapBridge.onError('style load timeout');
    }
  }, 8500);

  map.on('dragstart', function() { userPanning = true; });
  map.on('error', function(e) {
    if (e && e.sourceId === 'yd-traffic') {
      var status = e.error && e.error.status;
      if (status === 401 || status === 403 || (status >= 400 && status < 600)) {
        window.YolDostuMapBridge && window.YolDostuMapBridge.onTrafficStatus(status);
      }
      return;
    }
    if (!styleLoaded && styleIndex === 0) {
      styleIndex = 1;
      try { map.setStyle(getStyleUrl(currentNight)); } catch (err) {}
    } else if (!readySent && !styleLoaded) {
      window.YolDostuMapBridge && window.YolDostuMapBridge.onError((e && e.error && e.error.message) || 'style error');
    }
  });

  window.ydUpdateVehicle = function(lat, lon, bearing, headingUp, recenter) {
    vehicleMarker.setLngLat([lon, lat]);
    vehicleMarker.setRotation(bearing || 0);
    if (recenter) userPanning = false;
    if (!hadRealFix) {
      hadRealFix = true;
      if (!userPanning) {
        map.jumpTo({
          center: [lon, lat],
          bearing: headingUp ? (bearing || 0) : 0,
          pitch: 50,
          zoom: 16.2
        });
      }
      return;
    }
    if (!userPanning) {
      map.easeTo({
        center: [lon, lat],
        bearing: headingUp ? (bearing || 0) : 0,
        pitch: 50,
        zoom: recenter ? 16.2 : Math.max(map.getZoom(), 15.4),
        duration: 420
      });
    }
  };

  window.ydSetTheme = function(night, accent) {
    var changed = (night !== currentNight);
    currentNight = !!night;
    if (accent) {
      currentAccent = accent;
      vehicleEl.innerHTML =
        '<svg width="42" height="42" viewBox="0 0 64 64" fill="none">' +
        '<circle cx="32" cy="32" r="24" fill="' + currentAccent + '" fill-opacity="0.24"/>' +
        '<path d="M32 8L50 50L32 40L14 50L32 8Z" fill="#FFFFFF"/>' +
        '<path d="M32 15L44 45L32 37L20 45L32 15Z" fill="' + currentAccent + '"/>' +
        '</svg>';
    }
    if (changed) {
      if (readySent) {
        document.body.style.background = currentNight ? '#141317' : '#E6EDF5';
      }
      map.setStyle(getStyleUrl(currentNight));
    }
  };

  window.ydSetRoute = function(coords) {
    latestRoute = Array.isArray(coords) ? coords : [];
    renderRouteLayer();
  };

  window.ydSetPois = function(list) {
    latestPois = Array.isArray(list) ? list : [];
    renderPois();
  };

  window.ydSetTraffic = function(enabled, apiKey) {
    var nextEnabled = !!enabled;
    var nextKey = (typeof apiKey === 'string') ? apiKey.trim() : '';
    var changed = (nextEnabled !== trafficEnabled) || (nextKey !== trafficApiKey);
    trafficEnabled = nextEnabled;
    trafficApiKey = nextKey;
    if (changed) {
      trafficLoadedReported = false;
      renderTrafficLayer();
    }
  };
  } // end bootMap

  loadMapLibre(0);
})();
</script>
</body>
</html>
""".trimIndent()
}
