package com.example.auto

import android.annotation.SuppressLint
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.SystemClock
import android.view.View
import android.view.ViewGroup
import android.util.Log
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.PermissionRequest
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.Keyboard
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.KeyboardArrowUp
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.media.AutoWebMediaBridge
import com.example.media.AutoWebMediaJs
import com.example.media.WebMediaAction
import com.example.media.WebMediaState
import com.example.ui.theme.LocalCockpitAccents
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.roundToInt

private const val YOUTUBE_HOME_URL = "https://m.youtube.com"
private const val YT_MUSIC_HOME_URL = "https://music.youtube.com"

private val ALLOWED_IN_APP_HOSTS = listOf(
    "youtube.com",
    "youtube-nocookie.com",
    "youtu.be",
    "googlevideo.com",
    "gvt1.com",
    "widevine.com",
    "ytimg.com",
    "ggpht.com",
    "accounts.google.com",
    "gstatic.com",
    "googleusercontent.com",
    "google.com"
)

private fun isAllowedBrowserUrl(uri: Uri): Boolean {
    val scheme = uri.scheme?.lowercase() ?: return false
    if (scheme != "https" && scheme != "http") return false
    val host = uri.host?.lowercase() ?: return false
    return ALLOWED_IN_APP_HOSTS.any { host == it || host.endsWith(".$it") }
}

private fun resolveAutoUserAgent(defaultUa: String, isMusic: Boolean): String {
    if (isMusic) {
        val chromeVersion = Regex("Chrome/([0-9.]+)").find(defaultUa)?.groupValues?.getOrNull(1)
            ?: "131.0.0.0"
        return "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/$chromeVersion Safari/537.36"
    }
    return defaultUa
        .replace("; wv", "")
        .replace(Regex("Version/\\d+\\.\\d+\\s*"), "")
        .trim()
        .ifBlank { defaultUa }
}

private fun extractAutoIntentFallbackUrl(intentUri: String): String? {
    return runCatching {
        val parsed = Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME)
        parsed.getStringExtra("browser_fallback_url")?.takeIf { it.isNotBlank() }
            ?: parsed.dataString?.takeIf { it.startsWith("http://") || it.startsWith("https://") }
    }.getOrNull()
}

@Stable
data class PendingBrowserSearch(
    val isMusic: Boolean,
    val query: String,
    val nonce: Long
)

@Stable
data class AutoBrowserSlotSpec(
    val ownerId: Any,
    val isMusic: Boolean,
    val compact: Boolean,
    val cornerRadiusDp: Float,
    val boundsInRoot: Rect?,
    val onSwitchMode: (isMusic: Boolean) -> Unit,
    val onShowMap: (() -> Unit)?,
    val onExpand: (() -> Unit)?,
    val onExitToApps: () -> Unit
)

@Stable
class AutoBrowserSlotController {
    var activeSlot by mutableStateOf<AutoBrowserSlotSpec?>(null)
        private set

    var rootOriginInRoot by mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)

    val isSlotVisible: Boolean
        get() {
            val bounds = activeSlot?.boundsInRoot ?: return false
            return bounds.width > 8f && bounds.height > 8f
        }

    fun updateSlot(spec: AutoBrowserSlotSpec) {
        activeSlot = spec
    }

    fun clearSlot(ownerId: Any) {
        if (activeSlot?.ownerId === ownerId) {
            activeSlot = null
        }
    }
}

val LocalAutoBrowserSlotController = compositionLocalOf<AutoBrowserSlotController?> { null }

/**
 * Lightweight placeholder placed inside any cockpit card/tab that should show YouTube or YT Music.
 * Leaving composition only parks the persistent WebView invisibly — playback continues uninterrupted!
 */
@Composable
fun AutoInAppBrowserPane(
    isMusic: Boolean,
    speedKmh: Float,
    scrollEvents: SharedFlow<Float>?,
    onSwitchMode: (isMusic: Boolean) -> Unit,
    onExitToApps: () -> Unit,
    compact: Boolean = false,
    onShowMap: (() -> Unit)? = null,
    onExpand: (() -> Unit)? = null,
    cornerRadiusDp: Float = 18f,
    modifier: Modifier = Modifier
) {
    val controller = LocalAutoBrowserSlotController.current
    if (controller == null) {
        // Fallback for standalone preview/usage without a root persistent host
        Box(
            modifier = modifier
                .fillMaxSize()
                .background(Color(0xFF0A0E14)),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = if (isMusic) "YouTube Music" else "YouTube",
                color = Color.White,
                style = MaterialTheme.typography.titleMedium
            )
        }
        return
    }

    val ownerId = remember { Any() }
    var lastBounds by remember { mutableStateOf<Rect?>(null) }

    LaunchedEffect(isMusic, compact, cornerRadiusDp, lastBounds, onSwitchMode, onShowMap, onExpand, onExitToApps) {
        controller.updateSlot(
            AutoBrowserSlotSpec(
                ownerId = ownerId,
                isMusic = isMusic,
                compact = compact,
                cornerRadiusDp = cornerRadiusDp,
                boundsInRoot = lastBounds,
                onSwitchMode = onSwitchMode,
                onShowMap = onShowMap,
                onExpand = onExpand,
                onExitToApps = onExitToApps
            )
        )
    }

    DisposableEffect(controller, ownerId) {
        onDispose {
            controller.clearSlot(ownerId)
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0E14))
            .onGloballyPositioned { coords ->
                val rect = coords.boundsInRoot()
                if (rect.width > 4f && rect.height > 4f && rect != lastBounds) {
                    lastBounds = rect
                    controller.updateSlot(
                        AutoBrowserSlotSpec(
                            ownerId = ownerId,
                            isMusic = isMusic,
                            compact = compact,
                            cornerRadiusDp = cornerRadiusDp,
                            boundsInRoot = rect,
                            onSwitchMode = onSwitchMode,
                            onShowMap = onShowMap,
                            onExpand = onExpand,
                            onExitToApps = onExitToApps
                        )
                    )
                }
            }
    )
}

/**
 * Single persistent WebView host rendered once at the root of [AutoSurfaceCockpit].
 * Switching between Harita, Spor, Hava, Radyo, TV, or home layouts parks the WebView off-slot
 * without pausing or destroying it so YouTube / YT Music audio never cuts off.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
fun AutoPersistentBrowserOverlay(
    controller: AutoBrowserSlotController,
    speedKmh: Float,
    scrollEvents: SharedFlow<Float>?,
    pendingSearch: PendingBrowserSearch? = null,
    forceParked: Boolean = false,
    onHtmlFullscreenChanged: (Boolean) -> Unit = {},
    onVoiceSearch: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    val slot = controller.activeSlot
    val bounds = slot?.boundsInRoot
    val isVisible = !forceParked && slot != null && bounds != null && bounds.width > 8f && bounds.height > 8f

    var hasEverBeenOpened by remember { mutableStateOf(false) }
    var activeIsMusic by remember { mutableStateOf(true) }
    var lastLoadedMode by remember { mutableStateOf<Boolean?>(null) }
    var lastHandledSearchNonce by remember { mutableStateOf(0L) }
    var pendingAutoPlayResult by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var defaultUa by remember { mutableStateOf("") }
    var progress by remember { mutableIntStateOf(0) }
    var pageTitle by remember { mutableStateOf("YouTube Music") }
    var currentUrl by remember { mutableStateOf("") }
    var initFailed by remember { mutableStateOf(false) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customFullscreenCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }
    val latestOnHtmlFullscreenChanged by rememberUpdatedState(onHtmlFullscreenChanged)

    var isKeyboardOpen by remember { mutableStateOf(false) }
    var keyboardIsSearchMode by remember { mutableStateOf(true) }
    var keyboardValue by remember { mutableStateOf("") }
    var keyboardLabel by remember { mutableStateOf("YouTube Music'te ara...") }
    var keyboardIsPassword by remember { mutableStateOf(false) }
    var lastKeyboardDismissMs by remember { mutableLongStateOf(0L) }
    val recentSearches = remember { mutableStateListOf<String>() }

    val latestIsVisible by rememberUpdatedState(isVisible)
    val latestForceParked by rememberUpdatedState(forceParked)
    val latestHasCustomFullscreen by rememberUpdatedState(customFullscreenView != null)

    val exitHtmlFullscreen: () -> Unit = remember {
        {
            val cb = customFullscreenCallback
            customFullscreenView = null
            customFullscreenCallback = null
            runCatching { cb?.onCustomViewHidden() }
        }
    }

    val openSearchKeyboard: (Boolean) -> Unit = remember {
        { isMusicMode ->
            keyboardIsSearchMode = true
            keyboardIsPassword = false
            keyboardValue = ""
            keyboardLabel = if (isMusicMode) "YouTube Music'te ara..." else "YouTube'da ara..."
            isKeyboardOpen = true
        }
    }

    val dismissKeyboard: () -> Unit = remember {
        {
            isKeyboardOpen = false
            lastKeyboardDismissMs = SystemClock.elapsedRealtime()
            webViewRef?.post {
                runCatching {
                    webViewRef?.evaluateJavascript(AutoWebMediaJs.BLUR_ACTIVE_INPUT, null)
                }
            }
        }
    }

    LaunchedEffect(customFullscreenView) {
        val enteringFs = customFullscreenView != null
        if (enteringFs) isKeyboardOpen = false
        latestOnHtmlFullscreenChanged(enteringFs)
    }

    LaunchedEffect(forceParked, isVisible) {
        if (forceParked || !isVisible) {
            isKeyboardOpen = false
        }
    }

    val ownerToken = remember { Any() }

    if (pendingSearch != null && pendingSearch.nonce != lastHandledSearchNonce) {
        hasEverBeenOpened = true
        activeIsMusic = pendingSearch.isMusic
        pageTitle = pendingSearch.query
    }

    if (slot != null && !hasEverBeenOpened) {
        hasEverBeenOpened = true
        activeIsMusic = slot.isMusic
        pageTitle = if (slot.isMusic) "YouTube Music" else "YouTube"
    }

    LaunchedEffect(slot?.isMusic) {
        val target = slot?.isMusic ?: return@LaunchedEffect
        if (target != activeIsMusic) {
            activeIsMusic = target
            pageTitle = if (target) "YouTube Music" else "YouTube"
        }
    }

    // Do NOT create the WebView until the user opens YouTube / YT Music at least once
    // (saves RAM & keeps startup snappy on head units).
    if (!hasEverBeenOpened) return

    val homeUrl = if (activeIsMusic) YT_MUSIC_HOME_URL else YOUTUBE_HOME_URL
    val accents = LocalCockpitAccents.current
    val density = LocalDensity.current

    // Register steering-wheel / MediaSession handlers against the live persistent WebView
    DisposableEffect(webViewRef, ownerToken) {
        val wv = webViewRef
        if (wv != null) {
            AutoWebMediaBridge.registerHandlers(
                ownerToken = ownerToken,
                onAction = { action ->
                    wv.post {
                        runCatching {
                            val pollStatusNow: () -> Unit = {
                                runCatching {
                                    wv.evaluateJavascript(AutoWebMediaJs.POLL_STATUS) { raw ->
                                        val parsed = AutoWebMediaJs.parsePollDetails(raw) ?: return@evaluateJavascript
                                        val effTitle = parsed.title.ifBlank { pageTitle }
                                        if (parsed.title.isNotBlank() && parsed.title != pageTitle) {
                                            pageTitle = parsed.title
                                        }
                                        AutoWebMediaBridge.updateWebStatus(
                                            isMusic = activeIsMusic,
                                            isPlaying = parsed.isPlaying,
                                            title = effTitle,
                                            url = currentUrl.ifBlank { homeUrl },
                                            hasLoadedSession = true,
                                            positionMs = parsed.positionMs,
                                            durationMs = parsed.durationMs,
                                            artworkUrl = parsed.artworkUrl
                                        )
                                    }
                                }
                            }
                            val isSkip = action == WebMediaAction.NEXT || action == WebMediaAction.PREVIOUS
                            wv.evaluateJavascript(AutoWebMediaJs.jsForAction(action)) { rawResult ->
                                val result = rawResult?.trim('"').orEmpty()
                                if (isSkip) {
                                    Log.d("AutoInAppBrowser", "Skip $action -> $result")
                                    if (result == "btn" || result == "key") {
                                        wv.postDelayed({
                                            runCatching {
                                                wv.evaluateJavascript(
                                                    AutoWebMediaJs.verifyOrFallbackSkipJs(action == WebMediaAction.NEXT)
                                                ) { fbRes ->
                                                    Log.d("AutoInAppBrowser", "Skip verify $action -> ${fbRes?.trim('"')}")
                                                    pollStatusNow()
                                                }
                                            }
                                        }, 850L)
                                    }
                                }
                            }
                            if (isSkip) {
                                wv.postDelayed(pollStatusNow, 450L)
                                wv.postDelayed(pollStatusNow, 1_150L)
                                wv.postDelayed(pollStatusNow, 2_100L)
                            }
                        }
                    }
                },
                onPauseOnly = {
                    wv.post {
                        runCatching {
                            wv.evaluateJavascript(AutoWebMediaJs.PAUSE_ONLY, null)
                        }
                    }
                },
                onDuckChanged = { ducked ->
                    wv.post {
                        runCatching {
                            wv.evaluateJavascript(AutoWebMediaJs.jsForDuck(ducked), null)
                        }
                    }
                },
                onSeek = { targetMs ->
                    wv.post {
                        runCatching {
                            wv.evaluateJavascript(AutoWebMediaJs.seekToSecJs(targetMs / 1000.0), null)
                        }
                    }
                }
            )
        }
        onDispose {
            AutoWebMediaBridge.clearHandlers(ownerToken)
        }
    }

    // Destroy the single WebView strictly when AutoSurfaceCockpit itself is disposed (session ends)
    DisposableEffect(Unit) {
        onDispose {
            latestOnHtmlFullscreenChanged(false)
            val cb = customFullscreenCallback
            customFullscreenView = null
            customFullscreenCallback = null
            runCatching { cb?.onCustomViewHidden() }
            AutoWebMediaBridge.clearHandlers(ownerToken)
            AutoWebMediaBridge.resetSession()
            webViewRef?.let { wv ->
                runCatching {
                    wv.removeJavascriptInterface("YolDostuKeyboard")
                    wv.stopLoading()
                    wv.onPause()
                    wv.removeAllViews()
                    wv.destroy()
                }
            }
            webViewRef = null
        }
    }

    LaunchedEffect(isVisible, webViewRef) {
        AutoWebMediaBridge.isBrowserSlotVisible = isVisible
        if (isVisible) {
            webViewRef?.let { wv ->
                runCatching {
                    wv.onResume()
                    wv.resumeTimers()
                }
            }
        }
    }

    val scrollWebView: (Int) -> Unit = remember(webViewRef) {
        { rawDelta ->
            val view = webViewRef
            if (view != null) {
                val delta = if (rawDelta == 0) 0 else rawDelta
                view.post {
                    runCatching {
                        view.scrollBy(0, delta)
                        view.evaluateJavascript(AutoWebMediaJs.scrollByJs(delta), null)
                    }
                }
            }
        }
    }

    LaunchedEffect(scrollEvents, webViewRef, isVisible) {
        if (!isVisible) return@LaunchedEffect
        val view = webViewRef ?: return@LaunchedEffect
        scrollEvents?.collect { delta ->
            val scaled = (delta * 1.45f).roundToInt()
            val step = if (scaled == 0) 0 else scaled
            if (step != 0) {
                runCatching {
                    view.scrollBy(0, step)
                    view.evaluateJavascript(AutoWebMediaJs.scrollByJs(step), null)
                }
            }
        }
    }

    // Handle voice-triggered YouTube / YT Music search and queue first-result auto-play
    LaunchedEffect(pendingSearch?.nonce, webViewRef) {
        val search = pendingSearch ?: return@LaunchedEffect
        val view = webViewRef ?: return@LaunchedEffect
        if (search.nonce == lastHandledSearchNonce) return@LaunchedEffect
        lastHandledSearchNonce = search.nonce
        lastLoadedMode = search.isMusic
        activeIsMusic = search.isMusic
        pendingAutoPlayResult = true
        val encoded = Uri.encode(search.query)
        val searchUrl = if (search.isMusic) {
            "$YT_MUSIC_HOME_URL/search?q=$encoded"
        } else {
            "$YOUTUBE_HOME_URL/results?search_query=$encoded"
        }
        runCatching {
            val base = defaultUa.ifBlank { view.settings.userAgentString.orEmpty() }
            view.settings.userAgentString = resolveAutoUserAgent(base, search.isMusic)
            view.onResume()
            view.resumeTimers()
            view.loadUrl(searchUrl)
            AutoWebMediaBridge.updateWebStatus(
                isMusic = search.isMusic,
                isPlaying = false,
                title = search.query,
                url = searchUrl,
                hasLoadedSession = true
            )
        }
    }

    // After a voice search finishes loading, attempt to play the first result cleanly once the SPA renders
    LaunchedEffect(pendingAutoPlayResult, progress, webViewRef) {
        if (!pendingAutoPlayResult || progress < 100) return@LaunchedEffect
        val view = webViewRef ?: return@LaunchedEffect
        pendingAutoPlayResult = false
        delay(1_800L)
        runCatching {
            view.evaluateJavascript(AutoWebMediaJs.AUTO_PLAY_FIRST_SEARCH_RESULT) { res ->
                if (res == "\"none\"" || res == "null") {
                    view.postDelayed({
                        runCatching {
                            view.evaluateJavascript(AutoWebMediaJs.AUTO_PLAY_FIRST_SEARCH_RESULT, null)
                        }
                    }, 1_600L)
                }
            }
        }
    }

    // Only load a new home URL when actually switching between YouTube <-> YT Music.
    // Re-showing the same mode after visiting Harita/Spor preserves the playing track!
    LaunchedEffect(activeIsMusic, webViewRef) {
        val view = webViewRef ?: return@LaunchedEffect
        if (lastLoadedMode != activeIsMusic) {
            lastLoadedMode = activeIsMusic
            runCatching {
                val base = defaultUa.ifBlank { view.settings.userAgentString.orEmpty() }
                view.settings.userAgentString = resolveAutoUserAgent(base, activeIsMusic)
                view.onResume()
                view.resumeTimers()
                view.loadUrl(homeUrl)
                AutoWebMediaBridge.updateWebStatus(
                    isMusic = activeIsMusic,
                    isPlaying = false,
                    title = if (activeIsMusic) "YouTube Music" else "YouTube",
                    url = homeUrl,
                    hasLoadedSession = true
                )
            }
        }
    }

    val compact = slot?.compact == true
    val panelZoom = 1.0f
    val latestIsMusic by rememberUpdatedState(activeIsMusic)
    val latestPanelZoom by rememberUpdatedState(panelZoom)
    val latestCompact by rememberUpdatedState(compact)

    val applyFitJs: (WebView?) -> Unit = remember(activeIsMusic, panelZoom, compact) {
        { targetView ->
            targetView?.post {
                runCatching {
                    val desiredTextZoom = 100
                    if (targetView.settings.textZoom != desiredTextZoom) {
                        targetView.settings.textZoom = desiredTextZoom
                    }
                    targetView.evaluateJavascript(
                        AutoWebMediaJs.fitToPanelJs(
                            isMusic = activeIsMusic,
                            zoom = panelZoom,
                            compact = compact
                        ),
                        null
                    )
                    targetView.evaluateJavascript(AutoWebMediaJs.INPUT_TRACKER_BIND, null)
                }
            }
        }
    }

    LaunchedEffect(webViewRef, activeIsMusic, panelZoom, compact, isVisible) {
        if (isVisible) {
            applyFitJs(webViewRef)
        }
    }

    // Adaptive JS playback poll: fast when visible, relaxed while parked to save battery/CPU
    LaunchedEffect(webViewRef, activeIsMusic, panelZoom, compact, isVisible) {
        val view = webViewRef ?: return@LaunchedEffect
        while (true) {
            val pollDelayMs = when {
                isVisible -> 1_200L
                AutoWebMediaBridge.state.value.isPlaying -> 3_500L
                else -> 10_000L
            }
            delay(pollDelayMs)
            runCatching {
                if (isVisible) {
                    view.evaluateJavascript(
                        AutoWebMediaJs.fitToPanelJs(
                            isMusic = activeIsMusic,
                            zoom = panelZoom,
                            compact = compact
                        ),
                        null
                    )
                    view.evaluateJavascript(AutoWebMediaJs.INPUT_TRACKER_BIND, null)
                }
                view.evaluateJavascript(AutoWebMediaJs.POLL_STATUS) { raw ->
                    val parsed = AutoWebMediaJs.parsePollDetails(raw) ?: return@evaluateJavascript
                    val effectiveTitle = parsed.title.ifBlank { pageTitle }
                    if (parsed.title.isNotBlank() && parsed.title != pageTitle) {
                        pageTitle = parsed.title
                    }
                    AutoWebMediaBridge.updateWebStatus(
                        isMusic = activeIsMusic,
                        isPlaying = parsed.isPlaying,
                        title = effectiveTitle,
                        url = currentUrl.ifBlank { homeUrl },
                        hasLoadedSession = true,
                        positionMs = parsed.positionMs,
                        durationMs = parsed.durationMs,
                        artworkUrl = parsed.artworkUrl
                    )
                }
            }
        }
    }

    val isHtmlFullscreenVisible = !forceParked && customFullscreenView != null
    val boxModifier = when {
        isHtmlFullscreenVisible -> {
            Modifier
                .fillMaxSize()
                .background(Color.Black)
        }
        isVisible && bounds != null -> {
            val localLeft = (bounds.left - controller.rootOriginInRoot.x).roundToInt()
            val localTop = (bounds.top - controller.rootOriginInRoot.y).roundToInt()
            val widthDp = with(density) { bounds.width.toDp() }
            val heightDp = with(density) { bounds.height.toDp() }
            val radius = (slot.cornerRadiusDp).dp
            Modifier
                .offset { IntOffset(localLeft, localTop) }
                .size(widthDp, heightDp)
                .clip(RoundedCornerShape(radius))
                .background(Color(0xFF0A0E14))
        }
        else -> {
            // Keep attached at 1dp x 1dp with alpha 0f so audio stays alive and touch events are never blocked
            Modifier
                .offset { IntOffset(-8, -8) }
                .size(1.dp, 1.dp)
                .graphicsLayer { alpha = 0f }
        }
    }

    Box(modifier = modifier.then(boxModifier)) {
        Column(modifier = Modifier.fillMaxSize()) {
            if (isVisible && !isHtmlFullscreenVisible && slot != null) {
                if (compact) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                            .horizontalScroll(rememberScrollState())
                            .padding(horizontal = 4.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        FilledIconButton(
                            onClick = {
                                val view = webViewRef
                                if (view != null && activeIsMusic) {
                                    view.evaluateJavascript(AutoWebMediaJs.CLOSE_PLAYER_PAGE) { res ->
                                        val closedPlayer = res == "\"btn\"" || res == "\"fn\"" || res == "\"attr\""
                                        if (!closedPlayer) {
                                            view.post {
                                                if (view.canGoBack()) {
                                                    view.goBack()
                                                } else {
                                                    slot.onShowMap?.invoke() ?: slot.onExitToApps()
                                                }
                                            }
                                        }
                                    }
                                } else if (view != null && view.canGoBack()) {
                                    view.goBack()
                                } else {
                                    slot.onShowMap?.invoke() ?: slot.onExitToApps()
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Geri",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                val view = webViewRef
                                if (view != null && activeIsMusic) {
                                    view.evaluateJavascript(AutoWebMediaJs.CLOSE_PLAYER_PAGE) { res ->
                                        val closedPlayer = res == "\"btn\"" || res == "\"fn\"" || res == "\"attr\""
                                        if (!closedPlayer) {
                                            view.post { view.loadUrl(homeUrl) }
                                        }
                                    }
                                } else {
                                    view?.loadUrl(homeUrl)
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Home,
                                contentDescription = "Ana Sayfa",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        Surface(
                            onClick = { openSearchKeyboard(activeIsMusic) },
                            color = accents.cyan.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.7f)),
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Search,
                                    contentDescription = "Ara ve Klavye",
                                    tint = accents.cyan,
                                    modifier = Modifier.size(17.dp)
                                )
                                Text(
                                    text = "Ara",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }

                        if (onVoiceSearch != null) {
                            FilledIconButton(
                                onClick = {
                                    isKeyboardOpen = false
                                    onVoiceSearch()
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = accents.cyan.copy(alpha = 0.16f)
                                ),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Sesli Ara",
                                    tint = accents.cyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        FilledIconButton(
                            onClick = {
                                val step = ((webViewRef?.height ?: 420) * 0.65f).roundToInt().coerceAtLeast(260)
                                scrollWebView(-step)
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = accents.cyan.copy(alpha = 0.18f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Yukarı Kaydır",
                                tint = accents.cyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                val step = ((webViewRef?.height ?: 420) * 0.65f).roundToInt().coerceAtLeast(260)
                                scrollWebView(step)
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = accents.cyan.copy(alpha = 0.18f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Aşağı Kaydır",
                                tint = accents.cyan,
                                modifier = Modifier.size(22.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                initFailed = false
                                webViewRef?.reload()
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Refresh,
                                contentDescription = "Yenile",
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                AutoWebMediaBridge.stopAndHandOffToRadio()
                                slot.onShowMap?.invoke() ?: slot.onExitToApps()
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = accents.coral.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Durdur ve Kapat",
                                tint = accents.coral,
                                modifier = Modifier.size(18.dp)
                            )
                        }

                        if (slot.onShowMap != null) {
                            Surface(
                                onClick = slot.onShowMap,
                                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.65f),
                                border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.45f)),
                                shape = CircleShape,
                                modifier = Modifier.height(48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Map,
                                        contentDescription = "Harita (müzik devam eder)",
                                        tint = accents.cyan,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Harita",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White,
                                        maxLines = 1
                                    )
                                }
                            }
                        }

                        Button(
                            onClick = { slot.onSwitchMode(!activeIsMusic) },
                            contentPadding = PaddingValues(horizontal = 10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeIsMusic) accents.coral else accents.amber,
                                contentColor = if (activeIsMusic) Color.White else Color.Black
                            ),
                            shape = CircleShape,
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (activeIsMusic) Icons.Rounded.PlayCircle else Icons.Rounded.LibraryMusic,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = if (activeIsMusic) "YT" else "Müzik",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1
                            )
                        }

                        if (slot.onExpand != null) {
                            FilledIconButton(
                                onClick = slot.onExpand,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f)
                                ),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "Tam Ekran Aç",
                                    tint = accents.cyan,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    }
                } else {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilledIconButton(
                            onClick = {
                                val view = webViewRef
                                if (view != null && activeIsMusic) {
                                    view.evaluateJavascript(AutoWebMediaJs.CLOSE_PLAYER_PAGE) { res ->
                                        val closedPlayer = res == "\"btn\"" || res == "\"fn\"" || res == "\"attr\""
                                        if (!closedPlayer) {
                                            view.post {
                                                if (view.canGoBack()) {
                                                    view.goBack()
                                                } else {
                                                    slot.onExitToApps()
                                                }
                                            }
                                        }
                                    }
                                } else if (view != null && view.canGoBack()) {
                                    view.goBack()
                                } else {
                                    slot.onExitToApps()
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Geri")
                        }

                        FilledIconButton(
                            onClick = {
                                val view = webViewRef
                                if (view != null && activeIsMusic) {
                                    view.evaluateJavascript(AutoWebMediaJs.CLOSE_PLAYER_PAGE) { res ->
                                        val closedPlayer = res == "\"btn\"" || res == "\"fn\"" || res == "\"attr\""
                                        if (!closedPlayer) {
                                            view.post { view.loadUrl(homeUrl) }
                                        }
                                    }
                                } else {
                                    view?.loadUrl(homeUrl)
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Home, contentDescription = "Ana Sayfa")
                        }

                        FilledIconButton(
                            onClick = {
                                initFailed = false
                                webViewRef?.reload()
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.Refresh, contentDescription = "Yenile")
                        }

                        Surface(
                            onClick = { openSearchKeyboard(activeIsMusic) },
                            color = accents.cyan.copy(alpha = 0.22f),
                            border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.7f)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Keyboard,
                                    contentDescription = "Klavye ile Ara",
                                    tint = accents.cyan,
                                    modifier = Modifier.size(18.dp)
                                )
                                Text(
                                    text = "Ara",
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = Color.White,
                                    maxLines = 1
                                )
                            }
                        }

                        if (onVoiceSearch != null) {
                            FilledIconButton(
                                onClick = {
                                    isKeyboardOpen = false
                                    onVoiceSearch()
                                },
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = accents.cyan.copy(alpha = 0.18f)
                                ),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Mic,
                                    contentDescription = "Sesli Ara",
                                    tint = accents.cyan
                                )
                            }
                        }

                        FilledIconButton(
                            onClick = { AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS) },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Önceki")
                        }

                        FilledIconButton(
                            onClick = { AutoWebMediaBridge.executeAction(WebMediaAction.NEXT) },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = MaterialTheme.colorScheme.surfaceVariant
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Sonraki")
                        }

                        FilledIconButton(
                            onClick = {
                                val step = ((webViewRef?.height ?: 480) * 0.65f).roundToInt().coerceAtLeast(300)
                                scrollWebView(-step)
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = accents.cyan.copy(alpha = 0.18f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowUp,
                                contentDescription = "Yukarı Kaydır",
                                tint = accents.cyan
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                val step = ((webViewRef?.height ?: 480) * 0.65f).roundToInt().coerceAtLeast(300)
                                scrollWebView(step)
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = accents.cyan.copy(alpha = 0.18f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.KeyboardArrowDown,
                                contentDescription = "Aşağı Kaydır",
                                tint = accents.cyan
                            )
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .padding(horizontal = 6.dp)
                        ) {
                            Text(
                                text = pageTitle,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "Arka planda kesintisiz çalar • Direksiyon tuşları aktif",
                                style = MaterialTheme.typography.labelSmall,
                                color = accents.emerald,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        FilledIconButton(
                            onClick = {
                                AutoWebMediaBridge.stopAndHandOffToRadio()
                                slot.onShowMap?.invoke() ?: slot.onExitToApps()
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = accents.coral.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Stop,
                                contentDescription = "Durdur",
                                tint = accents.coral
                            )
                        }

                        if (slot.onShowMap != null) {
                            Surface(
                                onClick = slot.onShowMap,
                                color = MaterialTheme.colorScheme.surfaceVariant,
                                border = BorderStroke(1.dp, accents.cyan.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier.height(48.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(Icons.Rounded.Map, contentDescription = null, tint = accents.cyan, modifier = Modifier.size(18.dp))
                                    Text("Harita", style = MaterialTheme.typography.labelLarge, color = Color.White, maxLines = 1)
                                }
                            }
                        }

                        Button(
                            onClick = { slot.onSwitchMode(!activeIsMusic) },
                            colors = ButtonDefaults.buttonColors(
                                containerColor = if (activeIsMusic) accents.coral else accents.amber,
                                contentColor = if (activeIsMusic) Color.White else Color.Black
                            ),
                            modifier = Modifier.height(48.dp)
                        ) {
                            Icon(
                                imageVector = if (activeIsMusic) Icons.Rounded.PlayCircle else Icons.Rounded.LibraryMusic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(if (activeIsMusic) "YouTube" else "YT Music", maxLines = 1)
                        }

                        if (slot.cornerRadiusDp == 0f) {
                            FilledIconButton(
                                onClick = slot.onExitToApps,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FullscreenExit,
                                    contentDescription = "Tam Ekrandan Çık",
                                    tint = accents.cyan
                                )
                            }
                        } else if (slot.onExpand != null) {
                            FilledIconButton(
                                onClick = slot.onExpand,
                                colors = IconButtonDefaults.filledIconButtonColors(
                                    containerColor = MaterialTheme.colorScheme.surfaceVariant
                                ),
                                modifier = Modifier.size(48.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.OpenInFull,
                                    contentDescription = "Tam Ekran Aç",
                                    tint = accents.cyan
                                )
                            }
                        }
                    }
                }

                if (progress in 1..99) {
                    LinearProgressIndicator(
                        progress = { progress / 100f },
                        color = if (activeIsMusic) accents.amber else accents.coral,
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(2.5.dp)
                    )
                }

                if (!activeIsMusic && speedKmh > 15f) {
                    Surface(
                        color = accents.amber.copy(alpha = 0.16f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = if (compact) 3.dp else 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.WarningAmber,
                                contentDescription = null,
                                tint = accents.amber,
                                modifier = Modifier.size(if (compact) 14.dp else 18.dp)
                            )
                            Text(
                                text = if (compact) {
                                    "Sürüş güvenliği: Gözünüzü yoldan ayırmayın."
                                } else {
                                    "Sürüş sırasında gözünüzü yoldan ayırmayın. Sadece ses için YT Music kullanabilirsiniz."
                                },
                                style = MaterialTheme.typography.labelSmall,
                                color = accents.amber,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                if (initFailed && isVisible) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        Text(
                            text = "Gömülü tarayıcı bu araç ekranında başlatılamadı.",
                            style = if (compact) MaterialTheme.typography.titleSmall else MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = "Tekrar deneyebilir veya Harita görünümüne dönebilirsiniz.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(10.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Button(
                                onClick = {
                                    initFailed = false
                                    lastLoadedMode = null
                                },
                                modifier = Modifier.height(48.dp)
                            ) {
                                Text("Tekrar Dene")
                            }
                            if (slot?.onShowMap != null) {
                                Button(
                                    onClick = slot.onShowMap,
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceVariant,
                                        contentColor = Color.White
                                    ),
                                    modifier = Modifier.height(48.dp)
                                ) {
                                    Text("Harita")
                                }
                            }
                        }
                    }
                } else {
                    AndroidView(
                        factory = { ctx ->
                            runCatching {
                                WebView(ctx).apply {
                                    layoutParams = ViewGroup.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                    // Hardware layer is required for Chromium HTML5 <video> texture compositing on Android Auto.
                                    setLayerType(View.LAYER_TYPE_HARDWARE, null)
                                    setBackgroundColor(android.graphics.Color.parseColor("#030303"))
                                    isVerticalScrollBarEnabled = true
                                    isHorizontalScrollBarEnabled = false
                                    isScrollbarFadingEnabled = false
                                    overScrollMode = View.OVER_SCROLL_ALWAYS
                                    isNestedScrollingEnabled = true
                                    val capturedDefaultUa = settings.userAgentString.orEmpty()
                                    defaultUa = capturedDefaultUa
                                    settings.apply {
                                        javaScriptEnabled = true
                                        domStorageEnabled = true
                                        allowContentAccess = true
                                        allowFileAccess = false
                                        mediaPlaybackRequiresUserGesture = false
                                        javaScriptCanOpenWindowsAutomatically = false
                                        setSupportMultipleWindows(false)
                                        loadWithOverviewMode = false
                                        useWideViewPort = false
                                        layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
                                        textZoom = 100
                                        setSupportZoom(false)
                                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                        cacheMode = WebSettings.LOAD_DEFAULT
                                        userAgentString = resolveAutoUserAgent(capturedDefaultUa, latestIsMusic)
                                    }
                                    runCatching {
                                        val cm = CookieManager.getInstance()
                                        cm.setAcceptCookie(true)
                                        cm.setAcceptThirdPartyCookies(this, true)
                                    }
                                    val posterBitmap = Bitmap.createBitmap(1, 1, Bitmap.Config.ARGB_8888).apply {
                                        eraseColor(android.graphics.Color.BLACK)
                                    }
                                    val keyboardBridge = object {
                                        @JavascriptInterface
                                        fun onInputFocused(value: String?, type: String?, placeholder: String?) {
                                            val hostView = this@apply
                                            hostView.post {
                                                if (!latestIsVisible || latestForceParked || latestHasCustomFullscreen) return@post
                                                val elapsed = SystemClock.elapsedRealtime() - lastKeyboardDismissMs
                                                if (elapsed < 420L) return@post
                                                val safeType = type.orEmpty().lowercase()
                                                keyboardIsSearchMode = false
                                                keyboardIsPassword = safeType == "password"
                                                keyboardValue = value.orEmpty()
                                                keyboardLabel = placeholder?.takeIf { it.isNotBlank() }
                                                    ?: when (safeType) {
                                                        "email" -> "E-posta adresi..."
                                                        "password" -> "Şifre..."
                                                        "search" -> if (latestIsMusic) "YouTube Music'te ara..." else "YouTube'da ara..."
                                                        else -> "Metin girin..."
                                                    }
                                                isKeyboardOpen = true
                                            }
                                        }
                                    }
                                    runCatching {
                                        addJavascriptInterface(keyboardBridge, "YolDostuKeyboard")
                                    }
                                    webChromeClient = object : WebChromeClient() {
                                        override fun getDefaultVideoPoster(): Bitmap = posterBitmap

                                        override fun onShowCustomView(view: View?, callback: WebChromeClient.CustomViewCallback?) {
                                            if (view == null) {
                                                runCatching { callback?.onCustomViewHidden() }
                                                return
                                            }
                                            if (customFullscreenView != null) {
                                                runCatching { callback?.onCustomViewHidden() }
                                                return
                                            }
                                            (view.parent as? ViewGroup)?.removeView(view)
                                            customFullscreenView = view
                                            customFullscreenCallback = callback
                                        }

                                        override fun onHideCustomView() {
                                            customFullscreenView = null
                                            val cb = customFullscreenCallback
                                            customFullscreenCallback = null
                                            runCatching { cb?.onCustomViewHidden() }
                                        }

                                        override fun onPermissionRequest(request: PermissionRequest?) {
                                            request ?: return
                                            val granted = request.resources.filter {
                                                it == PermissionRequest.RESOURCE_PROTECTED_MEDIA_ID
                                            }.toTypedArray()
                                            if (granted.isNotEmpty()) {
                                                runCatching { request.grant(granted) }
                                            } else {
                                                runCatching { request.deny() }
                                            }
                                        }

                                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                            progress = newProgress
                                            if (newProgress >= 45) {
                                                view?.let { v ->
                                                    runCatching {
                                                        v.evaluateJavascript(
                                                            AutoWebMediaJs.fitToPanelJs(
                                                                isMusic = latestIsMusic,
                                                                zoom = latestPanelZoom,
                                                                compact = latestCompact
                                                            ),
                                                            null
                                                        )
                                                        v.evaluateJavascript(AutoWebMediaJs.INPUT_TRACKER_BIND, null)
                                                    }
                                                }
                                            }
                                        }

                                        override fun onReceivedTitle(view: WebView?, title: String?) {
                                            if (!title.isNullOrBlank()) {
                                                pageTitle = title
                                            }
                                        }
                                    }
                                    webViewClient = object : WebViewClient() {
                                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                                            progress = 10
                                            if (!url.isNullOrBlank()) currentUrl = url
                                        }

                                        override fun onPageFinished(view: WebView?, url: String?) {
                                            progress = 100
                                            if (!url.isNullOrBlank()) currentUrl = url
                                            view?.let { v ->
                                                runCatching {
                                                    v.onResume()
                                                    v.resumeTimers()
                                                    v.evaluateJavascript(
                                                        AutoWebMediaJs.fitToPanelJs(
                                                            isMusic = latestIsMusic,
                                                            zoom = latestPanelZoom,
                                                            compact = latestCompact
                                                        ),
                                                        null
                                                    )
                                                    v.evaluateJavascript(AutoWebMediaJs.INPUT_TRACKER_BIND, null)
                                                }
                                            }
                                        }

                                        override fun shouldOverrideUrlLoading(
                                            view: WebView?,
                                            request: WebResourceRequest?
                                        ): Boolean {
                                            val uri = request?.url ?: return true
                                            val scheme = uri.scheme?.lowercase() ?: return true
                                            if (scheme == "intent") {
                                                val fallback = extractAutoIntentFallbackUrl(uri.toString())
                                                if (!fallback.isNullOrBlank()) {
                                                    val parsed = Uri.parse(fallback)
                                                    if (isAllowedBrowserUrl(parsed)) {
                                                        view?.loadUrl(fallback)
                                                    }
                                                }
                                                return true
                                            }
                                            return !isAllowedBrowserUrl(uri)
                                        }

                                        override fun onReceivedError(
                                            view: WebView?,
                                            request: WebResourceRequest?,
                                            error: WebResourceError?
                                        ) {
                                            if (request?.isForMainFrame == true) {
                                                val errCode = error?.errorCode ?: 0
                                                Log.w(
                                                    "AutoInAppBrowser",
                                                    "Main-frame load error ($errCode): ${error?.description}"
                                                )
                                                val failingUrl = request.url?.toString()
                                                if (!failingUrl.isNullOrBlank() &&
                                                    (errCode == WebViewClient.ERROR_HOST_LOOKUP ||
                                                        errCode == WebViewClient.ERROR_CONNECT ||
                                                        errCode == WebViewClient.ERROR_TIMEOUT)
                                                ) {
                                                    view?.postDelayed({
                                                        if (webViewRef === view && view.url == failingUrl) {
                                                            runCatching { view.reload() }
                                                        }
                                                    }, 3_000L)
                                                }
                                            }
                                        }

                                        override fun onRenderProcessGone(
                                            view: WebView?,
                                            detail: RenderProcessGoneDetail?
                                        ): Boolean {
                                            Log.e(
                                                "AutoInAppBrowser",
                                                "WebView renderer gone (didCrash=${detail?.didCrash()}); recovering"
                                            )
                                            runCatching {
                                                view?.removeJavascriptInterface("YolDostuKeyboard")
                                                view?.destroy()
                                            }
                                            if (webViewRef === view) {
                                                webViewRef = null
                                            }
                                            customFullscreenView = null
                                            customFullscreenCallback = null
                                            initFailed = true
                                            return true
                                        }
                                    }
                                    onResume()
                                    resumeTimers()
                                    lastLoadedMode = latestIsMusic
                                    loadUrl(homeUrl)
                                    webViewRef = this
                                }
                            }.getOrElse {
                                initFailed = true
                                View(ctx)
                            }
                        },
                        update = { view ->
                            // Prevent parked WebView from stealing touch/focus while staying enabled for JS media controls
                            val interactive = isVisible && !isHtmlFullscreenVisible
                            view.isEnabled = true
                            view.isClickable = interactive
                            view.isFocusable = interactive
                            view.isFocusableInTouchMode = interactive
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }

        if (isHtmlFullscreenVisible) {
            val activeCustomView = customFullscreenView
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black)
            ) {
                if (activeCustomView != null) {
                    AndroidView(
                        factory = { ctx ->
                            android.widget.FrameLayout(ctx).apply {
                                layoutParams = ViewGroup.LayoutParams(
                                    ViewGroup.LayoutParams.MATCH_PARENT,
                                    ViewGroup.LayoutParams.MATCH_PARENT
                                )
                                setBackgroundColor(android.graphics.Color.BLACK)
                            }
                        },
                        update = { container ->
                            val alreadyAttached = container.childCount == 1 && container.getChildAt(0) === activeCustomView
                            if (!alreadyAttached) {
                                container.removeAllViews()
                                (activeCustomView.parent as? ViewGroup)?.removeView(activeCustomView)
                                container.addView(
                                    activeCustomView,
                                    android.widget.FrameLayout.LayoutParams(
                                        ViewGroup.LayoutParams.MATCH_PARENT,
                                        ViewGroup.LayoutParams.MATCH_PARENT
                                    )
                                )
                            }
                        },
                        onRelease = { container ->
                            container.removeAllViews()
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }

                FilledIconButton(
                    onClick = exitHtmlFullscreen,
                    colors = IconButtonDefaults.filledIconButtonColors(
                        containerColor = Color.Black.copy(alpha = 0.62f),
                        contentColor = Color.White
                    ),
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(12.dp)
                        .size(48.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FullscreenExit,
                        contentDescription = "Tam Ekrandan Çık"
                    )
                }
            }
        }
    }

    // Sibling full-width Turkish Q keyboard overlay at root screen level (never squeezed into split card!)
    if (isKeyboardOpen && isVisible && !isHtmlFullscreenVisible && !forceParked) {
        val defaultChips = remember(activeIsMusic) {
            if (activeIsMusic) {
                listOf("Türkçe Pop", "Slow", "Damar", "Rock", "Caz", "90'lar", "Lo-Fi", "Klasik")
            } else {
                listOf("Müzik", "Haber", "Belgesel", "Otomobil", "Komedi", "Spor", "Canlı")
            }
        }
        val combinedSuggestions = remember(recentSearches.toList(), defaultChips) {
            (recentSearches + defaultChips).distinct().take(10)
        }
        AutoWebTurkishKeyboardOverlay(
            value = keyboardValue,
            label = keyboardLabel,
            isPassword = keyboardIsPassword,
            isSearchMode = keyboardIsSearchMode,
            isMusic = activeIsMusic,
            quickSuggestions = combinedSuggestions,
            onValueChange = { updated ->
                keyboardValue = updated
                if (!keyboardIsSearchMode) {
                    webViewRef?.post {
                        runCatching {
                            webViewRef?.evaluateJavascript(
                                AutoWebMediaJs.setInputValueJs(updated, submit = false),
                                null
                            )
                        }
                    }
                }
            },
            onSubmit = { submitted ->
                val trimmed = submitted.trim()
                if (keyboardIsSearchMode) {
                    isKeyboardOpen = false
                    lastKeyboardDismissMs = SystemClock.elapsedRealtime()
                    if (trimmed.isNotEmpty()) {
                        recentSearches.remove(trimmed)
                        recentSearches.add(0, trimmed)
                        while (recentSearches.size > 6) recentSearches.removeAt(recentSearches.lastIndex)
                        val encoded = Uri.encode(trimmed)
                        val targetUrl = if (activeIsMusic) {
                            "$YT_MUSIC_HOME_URL/search?q=$encoded"
                        } else {
                            "$YOUTUBE_HOME_URL/results?search_query=$encoded"
                        }
                        webViewRef?.let { wv ->
                            wv.post {
                                runCatching {
                                    wv.evaluateJavascript(AutoWebMediaJs.BLUR_ACTIVE_INPUT, null)
                                    wv.onResume()
                                    wv.resumeTimers()
                                    wv.loadUrl(targetUrl)
                                }
                            }
                        }
                        pageTitle = trimmed
                        AutoWebMediaBridge.updateWebStatus(
                            isMusic = activeIsMusic,
                            isPlaying = AutoWebMediaBridge.state.value.isPlaying,
                            title = trimmed,
                            url = targetUrl,
                            hasLoadedSession = true
                        )
                    }
                } else {
                    isKeyboardOpen = false
                    lastKeyboardDismissMs = SystemClock.elapsedRealtime()
                    webViewRef?.post {
                        runCatching {
                            webViewRef?.evaluateJavascript(
                                AutoWebMediaJs.setInputValueJs(submitted, submit = true),
                                null
                            )
                        }
                    }
                }
            },
            onDismiss = dismissKeyboard,
            onVoiceSearch = onVoiceSearch
        )
    }
}

/**
 * Compact floating/inline bar displayed when YouTube or YT Music continues playing in the
 * background while the user is viewing Harita, Spor, Hava, Radyo, or another home layout.
 */
@Composable
fun AutoBackgroundWebMediaBar(
    webState: WebMediaState,
    onOpenBrowser: (isMusic: Boolean) -> Unit,
    onStop: () -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val accent = if (webState.isMusic) accents.amber else accents.coral
    val sourceLabel = if (webState.isMusic) "YT Music" else "YouTube"
    val transition = rememberInfiniteTransition(label = "bg_web_eq")
    val b1 by transition.animateFloat(
        initialValue = 0.25f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(420, easing = LinearEasing), RepeatMode.Reverse),
        label = "wb1"
    )
    val b2 by transition.animateFloat(
        initialValue = 0.85f,
        targetValue = 0.2f,
        animationSpec = infiniteRepeatable(tween(340, easing = LinearEasing), RepeatMode.Reverse),
        label = "wb2"
    )
    val b3 by transition.animateFloat(
        initialValue = 0.4f,
        targetValue = 0.95f,
        animationSpec = infiniteRepeatable(tween(500, easing = LinearEasing), RepeatMode.Reverse),
        label = "wb3"
    )

    Surface(
        onClick = { onOpenBrowser(webState.isMusic) },
        color = Color(0xFF0A1018).copy(alpha = 0.96f),
        border = BorderStroke(1.2.dp, accent.copy(alpha = 0.72f)),
        shape = CircleShape,
        modifier = modifier
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 2.dp, bottom = 2.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (webState.isPlaying) {
                Row(
                    modifier = Modifier.height(18.dp),
                    verticalAlignment = Alignment.Bottom,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    listOf(b1, b2, b3).forEach { frac ->
                        Box(
                            modifier = Modifier
                                .width(3.dp)
                                .fillMaxHeight(frac.coerceIn(0.2f, 1f))
                                .clip(CircleShape)
                                .background(accent)
                        )
                    }
                }
            } else {
                Icon(
                    imageVector = if (webState.isMusic) Icons.Rounded.LibraryMusic else Icons.Rounded.PlayCircle,
                    contentDescription = sourceLabel,
                    tint = accent,
                    modifier = Modifier.size(18.dp)
                )
            }

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = webState.title.ifBlank { sourceLabel },
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.Bold,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (webState.isPlaying) "$sourceLabel • Arka planda çalıyor" else "$sourceLabel • Duraklatıldı",
                    style = MaterialTheme.typography.labelSmall,
                    color = accent,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            IconButton(onClick = { AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS) }) {
                Icon(
                    imageVector = Icons.Rounded.SkipPrevious,
                    contentDescription = "Önceki Şarkı",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            FilledIconButton(
                onClick = { AutoWebMediaBridge.executeAction(WebMediaAction.PLAY_PAUSE) },
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = accent,
                    contentColor = if (webState.isMusic) Color.Black else Color.White
                ),
                modifier = Modifier.size(48.dp)
            ) {
                Icon(
                    imageVector = if (webState.isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (webState.isPlaying) "Duraklat" else "Oynat",
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = { AutoWebMediaBridge.executeAction(WebMediaAction.NEXT) }) {
                Icon(
                    imageVector = Icons.Rounded.SkipNext,
                    contentDescription = "Sonraki Şarkı",
                    tint = Color.White,
                    modifier = Modifier.size(20.dp)
                )
            }
            IconButton(onClick = onStop) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Kapat",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}
