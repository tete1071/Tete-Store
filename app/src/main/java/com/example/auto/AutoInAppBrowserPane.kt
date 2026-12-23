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
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Home
import androidx.compose.material.icons.rounded.LibraryMusic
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
            .background(MaterialTheme.colorScheme.surface)
    ) {
        // Compact car-friendly browser bar (no screen-mirror permission needed)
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

        if (progress in 1..99) {
            LinearProgressIndicator(
                progress = { progress / 100f },
                color = if (isMusic) accents.amber else accents.coral,
                modifier = Modifier.fillMaxWidth()
            )
        }

        if (!isMusic && speedKmh > 10f) {
            Surface(
                color = accents.amber.copy(alpha = 0.16f),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 4.dp),
                shape = RoundedCornerShape(8.dp)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WarningAmber,
                        contentDescription = null,
                        tint = accents.amber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "Sürüş sırasında gözünüzü yoldan ayırmayın. Sadece ses için YT Music kullanabilirsiniz.",
                        style = MaterialTheme.typography.labelSmall,
                        color = accents.amber,
                        maxLines = 2
                    )
                }
            }
        }

        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            if (initFailed) {
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    Text(
                        text = "Gömülü tarayıcı bu araç ekranında başlatılamadı.",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = "Tekrar deneyebilir veya Uygulamalar listesinden telefon görünümünü açabilirsiniz.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        textAlign = TextAlign.Center
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            initFailed = false
                            lastLoadedMode = null
                        },
                        modifier = Modifier.height(48.dp)
                    ) {
                        Text("Tekrar Dene")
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
