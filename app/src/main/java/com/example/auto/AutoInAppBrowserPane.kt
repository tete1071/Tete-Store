package com.example.auto

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.net.Uri
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.OpenInFull
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.ui.theme.LocalCockpitAccents
import kotlinx.coroutines.flow.SharedFlow
import kotlin.math.roundToInt

private const val YOUTUBE_HOME_URL = "https://m.youtube.com"
private const val YT_MUSIC_HOME_URL = "https://music.youtube.com"
private const val AUTO_DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

private val ALLOWED_IN_APP_HOSTS = listOf(
    "youtube.com",
    "youtu.be",
    "googlevideo.com",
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

@SuppressLint("SetJavaScriptEnabled")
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
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val homeUrl = if (isMusic) YT_MUSIC_HOME_URL else YOUTUBE_HOME_URL
    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var progress by remember { mutableIntStateOf(0) }
    var pageTitle by remember(isMusic) { mutableStateOf(if (isMusic) "YouTube Music" else "YouTube") }
    var initFailed by remember(isMusic) { mutableStateOf(false) }
    var lastLoadedMode by remember { mutableStateOf<Boolean?>(null) }

    LaunchedEffect(scrollEvents, webViewRef) {
        val view = webViewRef ?: return@LaunchedEffect
        scrollEvents?.collect { delta ->
            view.scrollBy(0, delta.roundToInt())
        }
    }

    LaunchedEffect(isMusic, webViewRef) {
        val view = webViewRef ?: return@LaunchedEffect
        if (lastLoadedMode != isMusic) {
            lastLoadedMode = isMusic
            runCatching {
                view.settings.userAgentString = if (isMusic) AUTO_DESKTOP_USER_AGENT else null
                view.loadUrl(homeUrl)
            }
        }
    }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(Color(0xFF0A0E14))
    ) {
        if (compact) {
            // Sleek single-line header for the embedded cockpit map/media card
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.96f))
                    .padding(horizontal = 6.dp, vertical = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                FilledIconButton(
                    onClick = {
                        val view = webViewRef
                        if (view != null && view.canGoBack()) {
                            view.goBack()
                        } else {
                            onShowMap?.invoke() ?: onExitToApps()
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
                    onClick = { webViewRef?.loadUrl(homeUrl) },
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

                Spacer(modifier = Modifier.weight(1f))

                if (onShowMap != null) {
                    Surface(
                        onClick = onShowMap,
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
                                contentDescription = "Harita",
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
                    onClick = { onSwitchMode(!isMusic) },
                    contentPadding = PaddingValues(horizontal = 10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isMusic) accents.coral else accents.amber,
                        contentColor = if (isMusic) Color.White else Color.Black
                    ),
                    shape = CircleShape,
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = if (isMusic) Icons.Rounded.PlayCircle else Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(4.dp))
                    Text(
                        text = if (isMusic) "YT" else "Müzik",
                        style = MaterialTheme.typography.labelMedium,
                        fontWeight = FontWeight.Bold,
                        maxLines = 1
                    )
                }

                if (onExpand != null) {
                    FilledIconButton(
                        onClick = onExpand,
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
            // Full car-friendly browser bar (no screen-mirror permission needed)
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 6.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                FilledIconButton(
                    onClick = {
                        val view = webViewRef
                        if (view != null && view.canGoBack()) {
                            view.goBack()
                        } else {
                            onExitToApps()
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
                    onClick = { webViewRef?.loadUrl(homeUrl) },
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
                        text = "Uygulama içi tarayıcı • Telefon ekranı gerekmez",
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.emerald,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (onShowMap != null) {
                    Surface(
                        onClick = onShowMap,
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
                    onClick = { onSwitchMode(!isMusic) },
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isMusic) accents.coral else accents.amber,
                        contentColor = if (isMusic) Color.White else Color.Black
                    ),
                    modifier = Modifier.height(48.dp)
                ) {
                    Icon(
                        imageVector = if (isMusic) Icons.Rounded.PlayCircle else Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (isMusic) "YouTube" else "YT Music", maxLines = 1)
                }
            }
        }

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                color = if (isMusic) accents.amber else accents.coral,
                modifier = Modifier
                    .fillMaxWidth()
                    .height(2.5.dp)
            )
        }

        if (!isMusic && speedKmh > 10f) {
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

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (initFailed) {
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
                        if (onShowMap != null) {
                            Button(
                                onClick = onShowMap,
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
                                // Software layer avoids EGL/GPU composition crashes on Android 12-16 / One UI VirtualDisplay.
                                setLayerType(View.LAYER_TYPE_SOFTWARE, null)
                                setBackgroundColor(android.graphics.Color.BLACK)
                                settings.apply {
                                    javaScriptEnabled = true
                                    domStorageEnabled = true
                                    mediaPlaybackRequiresUserGesture = false
                                    loadWithOverviewMode = true
                                    useWideViewPort = true
                                    setSupportZoom(false)
                                    mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                                    cacheMode = WebSettings.LOAD_DEFAULT
                                    if (isMusic) {
                                        userAgentString = AUTO_DESKTOP_USER_AGENT
                                    }
                                }
                                runCatching {
                                    val cm = CookieManager.getInstance()
                                    cm.setAcceptCookie(true)
                                    cm.setAcceptThirdPartyCookies(this, true)
                                }
                                webChromeClient = object : WebChromeClient() {
                                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                                        progress = newProgress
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
                                    }

                                    override fun onPageFinished(view: WebView?, url: String?) {
                                        progress = 100
                                    }

                                    override fun shouldOverrideUrlLoading(
                                        view: WebView?,
                                        request: WebResourceRequest?
                                    ): Boolean {
                                        val uri = request?.url ?: return true
                                        // Keep YouTube & YT Music navigation inside the in-app browser
                                        // and never kick out to external phone apps.
                                        return !isAllowedBrowserUrl(uri)
                                    }
                                }
                                lastLoadedMode = isMusic
                                loadUrl(homeUrl)
                                webViewRef = this
                            }
                        }.getOrElse {
                            initFailed = true
                            View(ctx)
                        }
                    },
                    onRelease = { view ->
                        val wv = view as? WebView ?: return@AndroidView
                        if (webViewRef === wv) webViewRef = null
                        runCatching {
                            wv.stopLoading()
                            wv.onPause()
                            wv.removeAllViews()
                            wv.destroy()
                        }
                    },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }
}
