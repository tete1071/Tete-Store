package com.example.ui.screens

import android.annotation.SuppressLint
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.media.projection.MediaProjectionManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import android.util.Log
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.RenderProcessGoneDetail
import android.webkit.WebChromeClient
import android.webkit.WebResourceRequest
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Cast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Computer
import androidx.compose.material.icons.rounded.DirectionsCar
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Map
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Navigation
import androidx.compose.material.icons.rounded.PlayCircle
import androidx.compose.material.icons.rounded.Public
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.StopCircle
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.YolDostuApplication
import com.example.auto.mirror.InstalledAppEntry
import com.example.auto.mirror.MirrorState
import com.example.auto.mirror.ScreenMirrorService
import com.example.location.TelemetryState
import com.example.media.AutoWebMediaJs
import com.example.ui.theme.LocalCockpitAccents

enum class MediaHubMode {
    YOUTUBE,
    YT_MUSIC,
    APPS
}

private data class QuickMediaPreset(
    val id: String,
    val label: String,
    val url: String
)

private data class CuratedFallbackApp(
    val id: String,
    val name: String,
    val category: String,
    val description: String,
    val packageName: String,
    val icon: ImageVector,
    val accentColorIndex: Int
)

private val YOUTUBE_PRESETS = listOf(
    QuickMediaPreset("yt_home", "Ana Sayfa", "https://m.youtube.com"),
    QuickMediaPreset("yt_news", "Canlı Haber", "https://m.youtube.com/results?search_query=canl%C4%B1+haber+t%C3%BCrkiye"),
    QuickMediaPreset("yt_drive_music", "Yol Müzikleri", "https://m.youtube.com/results?search_query=uzun+yol+m%C3%BCzikleri"),
    QuickMediaPreset("yt_podcast", "Podcast", "https://m.youtube.com/results?search_query=t%C3%BCrk%C3%A7e+podcast"),
    QuickMediaPreset("yt_cars", "Otomobil", "https://m.youtube.com/results?search_query=otomobil+inceleme")
)

private val YT_MUSIC_PRESETS = listOf(
    QuickMediaPreset("ytm_home", "YT Music", "https://music.youtube.com"),
    QuickMediaPreset("ytm_tr_pop", "Türkçe Pop", "https://music.youtube.com/search?q=t%C3%BCrk%C3%A7e+pop"),
    QuickMediaPreset("ytm_road", "Yolculuk Mix", "https://music.youtube.com/search?q=yolculuk+%C5%9Fark%C4%B1lar%C4%B1"),
    QuickMediaPreset("ytm_chill", "Lo-Fi & Chill", "https://music.youtube.com/search?q=lofi+chill+beats"),
    QuickMediaPreset("ytm_rock", "Rock & Klasikler", "https://music.youtube.com/search?q=t%C3%BCrk%C3%A7e+rock")
)

private val CURATED_SHORTCUTS = listOf(
    CuratedFallbackApp(
        id = "youtube",
        name = "YouTube (YolDostu İçi)",
        category = "Uygulama İçi",
        description = "Resmi siteye atmadan doğrudan YolDostu içinde oynat",
        packageName = "com.google.android.youtube",
        icon = Icons.Rounded.PlayCircle,
        accentColorIndex = 0
    ),
    CuratedFallbackApp(
        id = "yt_music",
        name = "YT Music (YolDostu İçi)",
        category = "Uygulama İçi",
        description = "Resmi uygulamaya yönlendirmeden YolDostu içinde dinle",
        packageName = "com.google.android.apps.youtube.music",
        icon = Icons.Rounded.LibraryMusic,
        accentColorIndex = 0
    ),
    CuratedFallbackApp(
        id = "spotify",
        name = "Spotify",
        category = "Medya",
        description = "Telefonundaki Spotify uygulamasını araç ekranında aç",
        packageName = "com.spotify.music",
        icon = Icons.Rounded.MusicNote,
        accentColorIndex = 1
    ),
    CuratedFallbackApp(
        id = "maps",
        name = "Google Haritalar",
        category = "Navigasyon",
        description = "Telefondan başlat ve Android Auto yüzeyine yansıt",
        packageName = "com.google.android.apps.maps",
        icon = Icons.Rounded.Map,
        accentColorIndex = 2
    ),
    CuratedFallbackApp(
        id = "waze",
        name = "Waze",
        category = "Navigasyon",
        description = "Topluluk bazlı trafik ve radar uyarıları",
        packageName = "com.waze",
        icon = Icons.Rounded.Navigation,
        accentColorIndex = 2
    ),
    CuratedFallbackApp(
        id = "yandex",
        name = "Yandex Haritalar",
        category = "Navigasyon",
        description = "Alternatif rota ve şehir içi navigasyon",
        packageName = "ru.yandex.yandexmaps",
        icon = Icons.Rounded.DirectionsCar,
        accentColorIndex = 3
    )
)

private const val DESKTOP_USER_AGENT =
    "Mozilla/5.0 (X11; Linux x86_64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/124.0.0.0 Safari/537.36"

@Composable
fun YouTubeMediaScreen(
    telemetry: TelemetryState,
    passengerConfirmed: Boolean,
    isFullscreen: Boolean,
    onFullscreenChange: (Boolean) -> Unit,
    onConfirmPassenger: () -> Unit,
    onBack: () -> Unit,
    initialMode: MediaHubMode = MediaHubMode.YOUTUBE,
    initialQuery: String = "",
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    val focusManager = LocalFocusManager.current
    val accents = LocalCockpitAccents.current
    val app = context.applicationContext as? YolDostuApplication

    val mirrorState by (app?.screenMirrorHolder?.state?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(MirrorState()) })
    val installedApps by (app?.phoneAppsRepository?.apps?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(emptyList()) })
    val isAssistantDucked by (app?.voiceAlertManager?.duckingActive?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })

    LaunchedEffect(app) {
        app?.phoneAppsRepository?.refreshInstalledApps()
    }

    val mirrorPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.StartActivityForResult()
    ) { result ->
        val data = result.data
        if (result.resultCode == Activity.RESULT_OK && data != null) {
            ScreenMirrorService.start(context, result.resultCode, data)
        }
    }

    var activeMode by rememberSaveable(initialMode) { mutableStateOf(initialMode) }
    var searchQuery by rememberSaveable(initialQuery) { mutableStateOf(initialQuery) }
    var appFilterQuery by rememberSaveable { mutableStateOf("") }
    var youtubeUrl by rememberSaveable(initialMode, initialQuery) {
        mutableStateOf(
            if (initialMode == MediaHubMode.YOUTUBE && initialQuery.isNotBlank()) {
                "https://m.youtube.com/results?search_query=${Uri.encode(initialQuery.trim())}"
            } else {
                "https://m.youtube.com"
            }
        )
    }
    var ytMusicUrl by rememberSaveable(initialMode, initialQuery) {
        mutableStateOf(
            if (initialMode == MediaHubMode.YT_MUSIC && initialQuery.isNotBlank()) {
                "https://music.youtube.com/search?q=${Uri.encode(initialQuery.trim())}"
            } else {
                "https://music.youtube.com"
            }
        )
    }
    var desktopModeForMusic by rememberSaveable { mutableStateOf(true) }
    var desktopModeForVideo by rememberSaveable { mutableStateOf(false) }
    var loadProgress by remember { mutableIntStateOf(100) }
    var webViewFailed by remember { mutableStateOf(false) }
    var webViewRef by remember { mutableStateOf<WebView?>(null) }

    LaunchedEffect(isAssistantDucked, webViewRef) {
        webViewRef?.let { wv ->
            wv.post {
                runCatching {
                    wv.evaluateJavascript(AutoWebMediaJs.jsForDuck(isAssistantDucked), null)
                }
            }
        }
    }

    val currentUrl = when (activeMode) {
        MediaHubMode.YOUTUBE -> youtubeUrl
        MediaHubMode.YT_MUSIC -> ytMusicUrl
        MediaHubMode.APPS -> ""
    }
    val useDesktopUa = when (activeMode) {
        MediaHubMode.YOUTUBE -> desktopModeForVideo
        MediaHubMode.YT_MUSIC -> desktopModeForMusic
        MediaHubMode.APPS -> false
    }

    val isVideoBlockedForSafety = activeMode == MediaHubMode.YOUTUBE &&
        (telemetry.isAutoConnected || telemetry.currentSpeedKmh > 5f) &&
        !passengerConfirmed

    BackHandler {
        val wv = webViewRef
        if (activeMode != MediaHubMode.APPS && !isVideoBlockedForSafety && wv != null && wv.canGoBack()) {
            wv.goBack()
        } else if (isFullscreen) {
            onFullscreenChange(false)
        } else {
            onBack()
        }
    }

    fun submitSearch() {
        val q = searchQuery.trim()
        if (q.isEmpty()) return
        val encoded = Uri.encode(q)
        if (activeMode == MediaHubMode.YT_MUSIC) {
            ytMusicUrl = "https://music.youtube.com/search?q=$encoded"
        } else {
            activeMode = MediaHubMode.YOUTUBE
            youtubeUrl = "https://m.youtube.com/results?search_query=$encoded"
        }
        focusManager.clearFocus()
    }

    fun requestMirrorStart() {
        val mgr = context.getSystemService(Context.MEDIA_PROJECTION_SERVICE) as? MediaProjectionManager
        if (mgr != null) {
            runCatching { mirrorPermissionLauncher.launch(mgr.createScreenCaptureIntent()) }
        }
    }

    Box(
        modifier = modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = if (isFullscreen) 1200.dp else 900.dp)
                .fillMaxSize()
                .padding(horizontal = if (isFullscreen) 6.dp else 14.dp, vertical = if (isFullscreen) 4.dp else 10.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (!isFullscreen) {
                // Header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("youtube_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = stringResource(R.string.back)
                            )
                        }
                        Column {
                            Text(
                                text = stringResource(R.string.youtube_hub_title),
                                style = MaterialTheme.typography.titleLarge,
                                fontWeight = FontWeight.Bold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = when (activeMode) {
                                    MediaHubMode.YOUTUBE -> "Doğrudan YolDostu içinde oynatılır"
                                    MediaHubMode.YT_MUSIC -> "YolDostu içi müzik akışı"
                                    MediaHubMode.APPS -> "Android Auto telefon uygulama yansıtma"
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Surface(
                        shape = CircleShape,
                        color = if (mirrorState.isMirroring) {
                            accents.emerald.copy(alpha = 0.16f)
                        } else {
                            accents.cyan.copy(alpha = 0.14f)
                        },
                        border = BorderStroke(
                            1.dp,
                            if (mirrorState.isMirroring) accents.emerald else accents.cyan.copy(alpha = 0.5f)
                        )
                    ) {
                        Text(
                            text = if (mirrorState.isMirroring) "Yansıtma Aktif" else "YolDostu İçi",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = if (mirrorState.isMirroring) accents.emerald else accents.cyan,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }

                // Mode Switcher Pills
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = activeMode == MediaHubMode.YOUTUBE,
                        onClick = { activeMode = MediaHubMode.YOUTUBE },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.PlayCircle,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (activeMode == MediaHubMode.YOUTUBE) accents.coral else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.youtube_tab_video), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accents.coral.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("youtube_tab_video")
                    )
                    FilterChip(
                        selected = activeMode == MediaHubMode.YT_MUSIC,
                        onClick = { activeMode = MediaHubMode.YT_MUSIC },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.LibraryMusic,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (activeMode == MediaHubMode.YT_MUSIC) accents.amber else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.youtube_tab_music), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accents.amber.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("youtube_tab_music")
                    )
                    FilterChip(
                        selected = activeMode == MediaHubMode.APPS,
                        onClick = { activeMode = MediaHubMode.APPS },
                        leadingIcon = {
                            Icon(
                                Icons.Rounded.Apps,
                                contentDescription = null,
                                modifier = Modifier.size(18.dp),
                                tint = if (activeMode == MediaHubMode.APPS) accents.cyan else MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        },
                        label = { Text(stringResource(R.string.youtube_tab_apps), maxLines = 1) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accents.cyan.copy(alpha = 0.16f)
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("youtube_tab_apps")
                    )
                }
            }

            if (activeMode == MediaHubMode.APPS) {
                PhoneMirrorAndAppsSection(
                    mirrorState = mirrorState,
                    installedApps = installedApps,
                    filterQuery = appFilterQuery,
                    onFilterQueryChange = { appFilterQuery = it },
                    onStartMirror = { requestMirrorStart() },
                    onStopMirror = { ScreenMirrorService.stop(context) },
                    onRefreshApps = { app?.let { /* refreshed on launch */ } },
                    onOpenInAppYouTube = { activeMode = MediaHubMode.YOUTUBE },
                    onOpenInAppYtMusic = { activeMode = MediaHubMode.YT_MUSIC },
                    onLaunchExternalApp = { pkg, label ->
                        app?.screenMirrorHolder?.setActiveAppLabel(label)
                        app?.phoneAppsRepository?.launchApp(pkg)
                    },
                    modifier = Modifier.weight(1f)
                )
            } else {
                if (!isFullscreen) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = searchQuery,
                            onValueChange = { searchQuery = it },
                            placeholder = { Text(stringResource(R.string.youtube_search_hint), maxLines = 1) },
                            leadingIcon = {
                                Icon(Icons.Rounded.Search, contentDescription = null)
                            },
                            singleLine = true,
                            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                            keyboardActions = KeyboardActions(onSearch = { submitSearch() }),
                            modifier = Modifier
                                .weight(1f)
                                .testTag("youtube_search_input")
                        )
                        Button(
                            onClick = { submitSearch() },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                            modifier = Modifier.testTag("youtube_search_button")
                        ) {
                            Text("Ara")
                        }
                    }

                    val presets = if (activeMode == MediaHubMode.YT_MUSIC) YT_MUSIC_PRESETS else YOUTUBE_PRESETS
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(presets, key = { it.id }) { preset ->
                            FilterChip(
                                selected = currentUrl == preset.url,
                                onClick = {
                                    if (activeMode == MediaHubMode.YT_MUSIC) {
                                        ytMusicUrl = preset.url
                                    } else {
                                        youtubeUrl = preset.url
                                    }
                                },
                                label = { Text(preset.label) },
                                modifier = Modifier.testTag("youtube_preset_${preset.id}")
                            )
                        }
                    }
                }

                // Player Toolbar
                Surface(
                    shape = MaterialTheme.shapes.medium,
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.7f),
                    border = BorderStroke(1.dp, accents.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 6.dp, vertical = 2.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            IconButton(
                                onClick = {
                                    val wv = webViewRef
                                    if (wv != null && wv.canGoBack()) wv.goBack()
                                },
                                modifier = Modifier.testTag("youtube_web_back_button")
                            ) {
                                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Önceki Sayfa")
                            }
                            IconButton(
                                onClick = { webViewRef?.reload() },
                                modifier = Modifier.testTag("youtube_web_refresh_button")
                            ) {
                                Icon(Icons.Rounded.Refresh, contentDescription = "Yenile")
                            }
                            FilterChip(
                                selected = useDesktopUa,
                                onClick = {
                                    if (activeMode == MediaHubMode.YT_MUSIC) {
                                        desktopModeForMusic = !desktopModeForMusic
                                    } else {
                                        desktopModeForVideo = !desktopModeForVideo
                                    }
                                },
                                leadingIcon = {
                                    Icon(Icons.Rounded.Computer, contentDescription = null, modifier = Modifier.size(16.dp))
                                },
                                label = { Text(stringResource(R.string.youtube_desktop_mode), maxLines = 1) },
                                modifier = Modifier.testTag("youtube_desktop_toggle")
                            )
                        }

                        IconButton(
                            onClick = { onFullscreenChange(!isFullscreen) },
                            modifier = Modifier.testTag("youtube_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = if (isFullscreen) Icons.Rounded.FullscreenExit else Icons.Rounded.Fullscreen,
                                contentDescription = stringResource(R.string.tv_fullscreen),
                                tint = accents.cyan
                            )
                        }
                    }
                }

                if (loadProgress in 1..99 && !isVideoBlockedForSafety && !webViewFailed) {
                    LinearProgressIndicator(
                        progress = { loadProgress / 100f },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                Card(
                    shape = MaterialTheme.shapes.large,
                    border = BorderStroke(1.dp, accents.cardBorder),
                    colors = CardDefaults.cardColors(containerColor = Color.Black),
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        if (isVideoBlockedForSafety) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.9f))
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.WarningAmber,
                                    contentDescription = null,
                                    tint = accents.amber,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = stringResource(R.string.youtube_safety_warning),
                                    style = MaterialTheme.typography.bodyLarge,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(16.dp))
                                Row(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Button(
                                        onClick = onConfirmPassenger,
                                        modifier = Modifier.testTag("youtube_passenger_confirm_button")
                                    ) {
                                        Text(stringResource(R.string.tv_passenger_confirm))
                                    }
                                    OutlinedButton(
                                        onClick = { activeMode = MediaHubMode.YT_MUSIC },
                                        modifier = Modifier.testTag("youtube_switch_to_music_button")
                                    ) {
                                        Text("YT Music Dinle", color = Color.White)
                                    }
                                }
                            }
                        } else if (webViewFailed) {
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(MaterialTheme.colorScheme.surface)
                                    .padding(24.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = if (activeMode == MediaHubMode.YT_MUSIC) {
                                        Icons.Rounded.LibraryMusic
                                    } else {
                                        Icons.Rounded.PlayCircle
                                    },
                                    contentDescription = null,
                                    tint = accents.coral,
                                    modifier = Modifier.size(48.dp)
                                )
                                Spacer(modifier = Modifier.height(12.dp))
                                Text(
                                    text = "Web oynatıcı bileşeni bu test ortamında başlatılamadı.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    textAlign = TextAlign.Center
                                )
                            }
                        } else {
                            StrictInAppYouTubeWebView(
                                targetUrl = currentUrl,
                                useDesktopUserAgent = useDesktopUa,
                                onProgressChanged = { loadProgress = it },
                                onWebViewCreated = { webViewRef = it },
                                onWebViewUnavailable = { webViewFailed = true },
                                modifier = Modifier.fillMaxSize()
                            )
                        }
                    }
                }
            }
        }
    }
}

@SuppressLint("SetJavaScriptEnabled")
@Composable
fun StrictInAppYouTubeWebView(
    targetUrl: String,
    useDesktopUserAgent: Boolean,
    onProgressChanged: (Int) -> Unit,
    onWebViewCreated: (WebView?) -> Unit,
    onWebViewUnavailable: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val webView = remember(context) {
        runCatching {
            WebView(context).apply {
                layoutParams = ViewGroup.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.MATCH_PARENT
                )
                setBackgroundColor(android.graphics.Color.parseColor("#030303"))
                settings.apply {
                    javaScriptEnabled = true
                    domStorageEnabled = true
                    mediaPlaybackRequiresUserGesture = false
                    loadWithOverviewMode = false
                    useWideViewPort = false
                    layoutAlgorithm = WebSettings.LayoutAlgorithm.NORMAL
                    textZoom = 100
                    builtInZoomControls = false
                    displayZoomControls = false
                    setSupportMultipleWindows(false)
                    javaScriptCanOpenWindowsAutomatically = false
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.LOLLIPOP) {
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                    }
                }
                runCatching {
                    val cm = CookieManager.getInstance()
                    cm.setAcceptCookie(true)
                    cm.setAcceptThirdPartyCookies(this, true)
                }
                webChromeClient = object : WebChromeClient() {
                    override fun onProgressChanged(view: WebView?, newProgress: Int) {
                        onProgressChanged(newProgress)
                    }
                }
                webViewClient = object : WebViewClient() {
                    override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                        onProgressChanged(15)
                    }

                    override fun onPageFinished(view: WebView?, url: String?) {
                        onProgressChanged(100)
                        if (url?.contains("music.youtube.com") == true) {
                            view?.evaluateJavascript(PHONE_YTM_CLEAN_FIT_JS, null)
                            view?.postDelayed({
                                runCatching {
                                    if (view.url?.contains("music.youtube.com") == true) {
                                        view.evaluateJavascript(PHONE_YTM_CLEAN_FIT_JS, null)
                                    }
                                }
                            }, 550L)
                        }
                    }

                    override fun shouldOverrideUrlLoading(
                        view: WebView?,
                        request: WebResourceRequest?
                    ): Boolean {
                        val uri = request?.url ?: return false
                        val rawUrl = uri.toString()
                        val scheme = uri.scheme?.lowercase() ?: return true
                        val host = uri.host?.lowercase().orEmpty()

                        // Never bounce out to Google Play Store, official YouTube app, or external browser!
                        if (scheme == "intent") {
                            val fallback = extractIntentFallbackUrl(rawUrl)
                            if (!fallback.isNullOrBlank() && !fallback.contains("play.google.com")) {
                                view?.loadUrl(fallback)
                            }
                            return true
                        }
                        if (scheme == "vnd.youtube" || scheme == "market" || scheme == "youtube") {
                            return true
                        }
                        if (host.contains("play.google.com") || host.contains("app.link") || rawUrl.contains("get_app")) {
                            return true
                        }
                        if (scheme == "http" || scheme == "https") {
                            // Keep all HTTPS navigation strictly inside YolDostu's WebView.
                            return false
                        }
                        return true
                    }

                    override fun onRenderProcessGone(
                        view: WebView?,
                        detail: RenderProcessGoneDetail?
                    ): Boolean {
                        Log.e("YouTubeMediaScreen", "WebView renderer gone (didCrash=${detail?.didCrash()})")
                        runCatching { view?.destroy() }
                        onWebViewUnavailable()
                        return true
                    }
                }
            }
        }.getOrNull()
    }

    LaunchedEffect(webView) {
        if (webView == null) {
            onWebViewUnavailable()
        } else {
            onWebViewCreated(webView)
        }
    }

    val defaultUa = remember(webView) {
        runCatching { webView?.settings?.userAgentString ?: "" }.getOrDefault("")
    }

    LaunchedEffect(webView, targetUrl, useDesktopUserAgent) {
        val wv = webView ?: return@LaunchedEffect
        runCatching {
            val isMusicUrl = targetUrl.contains("music.youtube.com")
            val wantWideViewport = useDesktopUserAgent && !isMusicUrl
            wv.settings.useWideViewPort = wantWideViewport
            wv.settings.loadWithOverviewMode = wantWideViewport
            val desiredUa = if (useDesktopUserAgent) DESKTOP_USER_AGENT else defaultUa
            val uaChanged = wv.settings.userAgentString != desiredUa
            if (uaChanged) {
                wv.settings.userAgentString = desiredUa
            }
            if (targetUrl.isNotBlank() && (wv.url != targetUrl || uaChanged)) {
                wv.loadUrl(targetUrl)
            }
        }
    }

    DisposableEffect(webView) {
        onDispose {
            runCatching {
                webView?.onPause()
                webView?.stopLoading()
                webView?.destroy()
            }
            onWebViewCreated(null)
        }
    }

    if (webView != null) {
        AndroidView(
            factory = { webView },
            modifier = modifier
        )
    }
}

private const val PHONE_YTM_CLEAN_FIT_JS = """
(function() {
    try {
        var oldFit = document.getElementById('yd-auto-fit-style');
        if (oldFit && oldFit.parentNode) oldFit.parentNode.removeChild(oldFit);
        var id = 'yd-phone-ytm-fit';
        var st = document.getElementById(id);
        if (!st) {
            st = document.createElement('style');
            st.id = id;
            (document.head || document.documentElement).appendChild(st);
        }
        st.textContent = 'ytmusic-mealbar-promo-renderer,ytmusic-promo-banner-renderer,ytmusic-upsell-dialog-renderer{display:none!important;}ytmusic-nav-bar{background:#030303!important;}ytmusic-app,ytmusic-app-layout{--ytmusic-guide-width:0px!important;--ytmusic-mini-guide-width:0px!important;}html,body{background:#030303!important;margin:0!important;padding:0!important;}ytmusic-app-layout,ytmusic-app-layout>#content,#browse-page,ytmusic-browse-response{max-height:none!important;height:auto!important;overflow-y:visible!important;}';
        if (document.documentElement) {
            document.documentElement.style.zoom = '';
            document.documentElement.style.overflowX = '';
        }
        if (document.body) {
            document.body.style.overflowX = '';
        }
        window.dispatchEvent(new Event('resize'));
    } catch (e) {}
})();
"""

private fun extractIntentFallbackUrl(intentUri: String): String? {
    return runCatching {
        val parsed = Intent.parseUri(intentUri, Intent.URI_INTENT_SCHEME)
        val fallback = parsed.getStringExtra("browser_fallback_url")
        if (!fallback.isNullOrBlank()) return fallback
        val dataUrl = parsed.dataString
        if (!dataUrl.isNullOrBlank() && (dataUrl.startsWith("http://") || dataUrl.startsWith("https://"))) {
            dataUrl
        } else {
            null
        }
    }.getOrNull()
}

@Composable
private fun PhoneMirrorAndAppsSection(
    mirrorState: MirrorState,
    installedApps: List<InstalledAppEntry>,
    filterQuery: String,
    onFilterQueryChange: (String) -> Unit,
    onStartMirror: () -> Unit,
    onStopMirror: () -> Unit,
    onRefreshApps: () -> Unit,
    onOpenInAppYouTube: () -> Unit,
    onOpenInAppYtMusic: () -> Unit,
    onLaunchExternalApp: (packageName: String, label: String) -> Unit,
    modifier: Modifier = Modifier
) {
    val accents = LocalCockpitAccents.current
    val filteredInstalled = remember(installedApps, filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) {
            installedApps
        } else {
            installedApps.filter {
                it.label.lowercase().contains(q) || it.packageName.lowercase().contains(q)
            }
        }
    }
    val filteredCurated = remember(filterQuery) {
        val q = filterQuery.trim().lowercase()
        if (q.isEmpty()) {
            CURATED_SHORTCUTS
        } else {
            CURATED_SHORTCUTS.filter {
                it.name.lowercase().contains(q) || it.category.lowercase().contains(q)
            }
        }
    }

    LazyColumn(
        modifier = modifier
            .fillMaxWidth()
            .testTag("apps_lazy_column"),
        verticalArrangement = Arrangement.spacedBy(10.dp),
        contentPadding = PaddingValues(bottom = 16.dp)
    ) {
        // Android Auto Mirroring & Accessibility Control Card
        item {
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.surface
                ),
                border = BorderStroke(
                    1.5.dp,
                    if (mirrorState.isMirroring) accents.emerald else accents.cyan.copy(alpha = 0.6f)
                ),
                shape = MaterialTheme.shapes.large
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Icon(
                            imageVector = if (mirrorState.isMirroring) Icons.Rounded.CastConnected else Icons.Rounded.Cast,
                            contentDescription = null,
                            tint = if (mirrorState.isMirroring) accents.emerald else accents.cyan,
                            modifier = Modifier.size(24.dp)
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Android Auto Uygulama Yansıtma Sistemi",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = stringResource(R.string.apps_launcher_notice),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (mirrorState.isMirroring) {
                            Button(
                                onClick = onStopMirror,
                                colors = ButtonDefaults.buttonColors(containerColor = accents.coral),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mirror_stop_button")
                            ) {
                                Icon(Icons.Rounded.StopCircle, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Yansıtmayı Durdur", maxLines = 1)
                            }
                        } else {
                            Button(
                                onClick = onStartMirror,
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = accents.cyan,
                                    contentColor = Color(0xFF042229)
                                ),
                                modifier = Modifier
                                    .weight(1f)
                                    .height(48.dp)
                                    .testTag("mirror_start_button")
                            ) {
                                Icon(Icons.Rounded.Cast, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Ekran Yansıtmayı Aç", maxLines = 1)
                            }
                        }
                    }

                    mirrorState.errorMessage?.let { err ->
                        Text(
                            text = err,
                            style = MaterialTheme.typography.bodySmall,
                            color = accents.coral
                        )
                    }
                }
            }
        }

        // Search phone apps
        item {
            OutlinedTextField(
                value = filterQuery,
                onValueChange = onFilterQueryChange,
                placeholder = { Text("Telefondaki uygulamalarda ara...") },
                leadingIcon = { Icon(Icons.Rounded.Search, contentDescription = null) },
                singleLine = true,
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("apps_search_input")
            )
        }

        // In-App YouTube & YT Music pinned cards + curated shortcuts
        items(filteredCurated, key = { "curated_${it.id}" }) { app ->
            val accent = when (app.accentColorIndex) {
                0 -> accents.coral
                1 -> accents.emerald
                2 -> accents.cyan
                else -> accents.amber
            }
            val isInAppTarget = app.id == "youtube" || app.id == "yt_music"
            Card(
                onClick = {
                    when (app.id) {
                        "youtube" -> onOpenInAppYouTube()
                        "yt_music" -> onOpenInAppYtMusic()
                        else -> onLaunchExternalApp(app.packageName, app.name)
                    }
                },
                shape = MaterialTheme.shapes.medium,
                border = BorderStroke(1.dp, if (isInAppTarget) accent.copy(alpha = 0.6f) else accents.cardBorder),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("app_shortcut_${app.id}")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(14.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = accent.copy(alpha = 0.16f),
                        modifier = Modifier.size(44.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                imageVector = app.icon,
                                contentDescription = app.name,
                                tint = accent,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                    }

                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = app.name,
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = app.description,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }

                    Surface(
                        shape = RoundedCornerShape(50),
                        color = accent.copy(alpha = 0.16f)
                    ) {
                        Text(
                            text = if (isInAppTarget) "İçeride Aç" else "Aç",
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = accent,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }

        // All discovered phone applications (for mirroring onto Android Auto)
        val extraInstalled = filteredInstalled.filter { entry ->
            CURATED_SHORTCUTS.none { it.packageName == entry.packageName }
        }
        if (extraInstalled.isNotEmpty()) {
            item {
                Text(
                    text = "Telefondaki Tüm Uygulamalar (${extraInstalled.size})",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold,
                    color = accents.cyan,
                    modifier = Modifier.padding(top = 6.dp)
                )
            }
            items(extraInstalled, key = { "pkg_${it.packageName}" }) { entry ->
                Card(
                    onClick = { onLaunchExternalApp(entry.packageName, entry.label) },
                    shape = MaterialTheme.shapes.medium,
                    border = BorderStroke(1.dp, accents.cardBorder),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        AppEntryIcon(icon = entry.icon, label = entry.label)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.label,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = entry.packageName,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = accents.emerald.copy(alpha = 0.16f)
                        ) {
                            Text(
                                text = "Yansıt & Aç",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = accents.emerald,
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AppEntryIcon(icon: ImageBitmap?, label: String) {
    if (icon != null) {
        Image(
            bitmap = icon,
            contentDescription = label,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .size(42.dp)
                .clip(RoundedCornerShape(10.dp))
        )
    } else {
        Surface(
            shape = RoundedCornerShape(10.dp),
            color = MaterialTheme.colorScheme.surfaceVariant,
            modifier = Modifier.size(42.dp)
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(Icons.Rounded.Public, contentDescription = label, modifier = Modifier.size(22.dp))
            }
        }
    }
}
