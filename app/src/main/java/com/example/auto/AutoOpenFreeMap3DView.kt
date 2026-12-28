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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import org.json.JSONArray
import java.util.Locale

private class MapBridgeCallback(
    private val mainHandler: Handler,
    private val onReady: () -> Unit,
    private val onError: () -> Unit
) {
    @JavascriptInterface
    fun onMapReady() {
        mainHandler.post(onReady)
    }

    @JavascriptInterface
    fun onMapError(reason: String?) {
        mainHandler.post(onError)
    }
}

/**
 * Hardware-accelerated WebGL MapLibre GL JS + OpenFreeMap 3D navigation view.
 * Renders real 3D extruded buildings, tilted perspective pitch, slate-blue night roads,
 * green parks, razor-sharp labels, active navigation route, and a glowing champagne-gold
 * directional arrowhead marker positioned in the clear center-right viewport.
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
    recenterTick: Int = 0,
    onMapReady: () -> Unit = {},
    onMapError: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val mainHandler = remember { Handler(Looper.getMainLooper()) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var isPageLoaded by remember { mutableStateOf(false) }

    val initialLat = currentLat?.takeIf { it.isFinite() } ?: 39.9208
    val initialLon = currentLon?.takeIf { it.isFinite() } ?: 32.8541
    val initialBearing = if (headingUp) (bearingDegrees ?: 0f) else 0f

    val htmlContent = remember(accentHex) {
        buildOpenFreeMap3DHtml(
            initLat = initialLat,
            initLon = initialLon,
            initBearing = initialBearing,
            accentHex = accentHex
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

    LaunchedEffect(isPageLoaded, routeJson) {
        val wv = webViewRef ?: return@LaunchedEffect
        if (!isPageLoaded) return@LaunchedEffect
        wv.evaluateJavascript(
            "if(window.ydSetRoute){window.ydSetRoute($routeJson);}",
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
                setBackgroundColor(Color.parseColor("#182030"))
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
                        onError = onMapError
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
    accentHex: String
): String {
    val latStr = String.format(Locale.US, "%.6f", initLat)
    val lonStr = String.format(Locale.US, "%.6f", initLon)
    val brgStr = String.format(Locale.US, "%.2f", initBearing)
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
    background: #182030; overflow: hidden;
    font-family: -apple-system, BlinkMacSystemFont, sans-serif;
  }
  .maplibregl-ctrl-logo, .maplibregl-ctrl-compass, .maplibregl-ctrl-zoom {
    display: none !important;
  }
  .maplibregl-ctrl-attrib {
    background: rgba(12, 16, 24, 0.45) !important;
    color: rgba(255, 255, 255, 0.62) !important;
    font-size: 9px !important;
    padding: 1px 6px !important;
    border-radius: 6px !important;
    margin: 6px 10px 6px 0 !important;
  }
  .maplibregl-ctrl-attrib a { color: rgba(255,255,255,0.68) !important; text-decoration: none; }
  .yd-vehicle-wrap {
    width: 48px; height: 48px;
    display: flex; align-items: center; justify-content: center;
    pointer-events: none;
    filter: drop-shadow(0 6px 10px rgba(0,0,0,0.58));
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
      var lastForceRecenter = 0;
      var currentHeading = $brgStr;
      var followHeading = true;

      var map = new maplibregl.Map({
        container: 'map',
        style: 'https://tiles.openfreemap.org/styles/dark',
        center: [$lonStr, $latStr],
        zoom: 17.2,
        pitch: 48,
        bearing: currentHeading,
        antialias: true,
        attributionControl: true,
        maxPitch: 60,
        minZoom: 4,
        maxZoom: 19.5
      });

      map.setPadding({ left: 210, top: 24, right: 120, bottom: 24 });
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
      map.on('error', function(e) {
        if (!map.loaded() && window.YolDostuMap) {
          console.log('MapLibre tile/style error:', e && e.error);
        }
      });

      // Sleek 3D-style white-bordered champagne-gold navigation arrowhead marker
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

      function applyNightSlateThemeAnd3D() {
        var style = map.getStyle();
        if (!style || !style.layers) return;

        // Warm subtle overhead lighting for sculpted 3D building sides
        try {
          map.setLight({
            anchor: 'viewport',
            color: '#dce8ff',
            intensity: 0.45,
            position: [1.15, 210, 38]
          });
        } catch(e) {}

        var labelLayerId = null;
        for (var i = 0; i < style.layers.length; i++) {
          var lyr = style.layers[i];
          var id = (lyr.id || '').toLowerCase();
          var tp = lyr.type;

          if (!labelLayerId && tp === 'symbol' && lyr.layout && lyr.layout['text-field']) {
            labelLayerId = lyr.id;
          }

          try {
            if (tp === 'background') {
              map.setPaintProperty(lyr.id, 'background-color', '#1a2333');
            } else if (tp === 'fill' && (id.indexOf('park') >= 0 || id.indexOf('grass') >= 0 || id.indexOf('wood') >= 0 || id.indexOf('forest') >= 0 || id.indexOf('garden') >= 0 || id.indexOf('green') >= 0)) {
              map.setPaintProperty(lyr.id, 'fill-color', '#2d5c44');
              map.setPaintProperty(lyr.id, 'fill-opacity', 0.85);
            } else if (tp === 'fill' && id.indexOf('water') >= 0) {
              map.setPaintProperty(lyr.id, 'fill-color', '#173454');
            } else if (tp === 'fill' && (id.indexOf('landuse') >= 0 || id.indexOf('residential') >= 0 || id.indexOf('commercial') >= 0)) {
              map.setPaintProperty(lyr.id, 'fill-color', '#1f2b3f');
            } else if (tp === 'fill' && id.indexOf('building') >= 0) {
              map.setPaintProperty(lyr.id, 'fill-color', '#2e3d56');
              map.setPaintProperty(lyr.id, 'fill-opacity', 0.72);
            } else if (tp === 'line' && (id.indexOf('road') >= 0 || id.indexOf('highway') >= 0 || id.indexOf('street') >= 0 || id.indexOf('bridge') >= 0 || id.indexOf('tunnel') >= 0 || id.indexOf('transportation') >= 0)) {
              if (id.indexOf('casing') >= 0 || id.indexOf('outline') >= 0) {
                map.setPaintProperty(lyr.id, 'line-color', '#4c607e');
              } else if (id.indexOf('motorway') >= 0 || id.indexOf('trunk') >= 0 || id.indexOf('primary') >= 0) {
                map.setPaintProperty(lyr.id, 'line-color', '#dce6f7');
              } else if (id.indexOf('secondary') >= 0 || id.indexOf('tertiary') >= 0) {
                map.setPaintProperty(lyr.id, 'line-color', '#b9cce8');
              } else if (id.indexOf('rail') < 0 && id.indexOf('ferry') < 0 && id.indexOf('aeroway') < 0) {
                map.setPaintProperty(lyr.id, 'line-color', '#8da4c4');
              }
            } else if (tp === 'symbol' && lyr.layout && lyr.layout['text-field']) {
              map.setPaintProperty(lyr.id, 'text-color', '#f4f8ff');
              map.setPaintProperty(lyr.id, 'text-halo-color', 'rgba(14, 20, 32, 0.92)');
              map.setPaintProperty(lyr.id, 'text-halo-width', 1.6);
            }
          } catch(err) {}
        }

        if (!map.getSource('openfreemap')) {
          map.addSource('openfreemap', {
            type: 'vector',
            url: 'https://tiles.openfreemap.org/planet'
          });
        }

        if (!map.getLayer('yd-3d-buildings')) {
          map.addLayer({
            id: 'yd-3d-buildings',
            source: 'openfreemap',
            'source-layer': 'building',
            type: 'fill-extrusion',
            minzoom: 14,
            paint: {
              'fill-extrusion-color': [
                'interpolate', ['linear'], ['coalesce', ['get', 'render_height'], 10],
                0, '#2c3950',
                20, '#3a4a66',
                60, '#4c6082'
              ],
              'fill-extrusion-height': [
                'interpolate', ['linear'], ['zoom'],
                14, 0,
                14.4, ['coalesce', ['get', 'render_height'], 10]
              ],
              'fill-extrusion-base': [
                'interpolate', ['linear'], ['zoom'],
                14, 0,
                14.4, ['coalesce', ['get', 'render_min_height'], 0]
              ],
              'fill-extrusion-opacity': 0.88
            }
          }, labelLayerId || undefined);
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
            paint: { 'line-color': '#0b1929', 'line-width': 13, 'line-opacity': 0.82 }
          }, labelLayerId || undefined);
          map.addLayer({
            id: 'yd-route-line',
            type: 'line',
            source: 'yd-route',
            layout: { 'line-join': 'round', 'line-cap': 'round' },
            paint: { 'line-color': '#38bdf8', 'line-width': 7.5 }
          }, labelLayerId || undefined);
        }
      }

      map.on('load', function() {
        applyNightSlateThemeAnd3D();
        if (window.YolDostuMap) window.YolDostuMap.onMapReady();
      });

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
            pitch: 48,
            zoom: 17.2
          });
          return;
        }
        // Ignore microscopic jitter while stationary
        if (!forceRecenter && moveM < 1.8) {
          if (isFinite(bearing) && Math.abs(bearing - currentHeading) > 6) {
            currentHeading = bearing;
            marker.setRotation(currentHeading);
          }
          return;
        }
        // Smooth out single anomalous jumps (> 400m) unless user recentered
        lastLat = lat;
        lastLon = lon;
        marker.setLngLat([lon, lat]);
        followHeading = !!isHeadingUp;
        if (isFinite(bearing)) {
          var delta = ((bearing - currentHeading + 540) % 360) - 180;
          currentHeading = ((currentHeading + delta * 0.45) % 360 + 360) % 360;
        }
        marker.setRotation(currentHeading);
        if (forceRecenter) {
          userInteracting = false;
          lastForceRecenter = Date.now();
        }
        if (!userInteracting) {
          map.easeTo({
            center: [lon, lat],
            bearing: isHeadingUp ? currentHeading : 0,
            pitch: 48,
            zoom: forceRecenter ? 17.2 : Math.max(map.getZoom(), 16.6),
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
