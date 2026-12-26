package com.example.ui.screens

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.activity.compose.BackHandler
import androidx.annotation.OptIn
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.Headphones
import androidx.compose.material.icons.rounded.LiveTv
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlaylistAdd
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material.icons.rounded.StarOutline
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.PlayerView
import androidx.compose.material.icons.rounded.Bedtime
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.YolDostuApplication
import com.example.data.local.EqualizerPreset
import com.example.data.tv.TvChannel
import com.example.location.TelemetryState
import com.example.media.M3uTargetMode
import com.example.media.MediaAudioEnhancer
import com.example.ui.M3uImportUiState
import com.example.ui.components.M3uImportDialog
import com.example.ui.theme.LocalCockpitAccents
import java.util.Locale

@OptIn(UnstableApi::class)
@kotlin.OptIn(ExperimentalLayoutApi::class)
@Composable
fun LiveTvScreen(
    channels: List<TvChannel>,
    selectedChannelId: String,
    telemetry: TelemetryState,
    passengerConfirmed: Boolean,
    equalizerPreset: EqualizerPreset = EqualizerPreset.NORMAL,
    sleepTimerRemainingSec: Int? = null,
    isFullscreen: Boolean = false,
    m3uImportState: M3uImportUiState = M3uImportUiState.Idle,
    onFullscreenChange: (Boolean) -> Unit = {},
    onSelectEqualizer: (EqualizerPreset) -> Unit = {},
    onSelectSleepTimer: (Int?) -> Unit = {},
    onSelectChannel: (TvChannel) -> Unit,
    onToggleFavorite: (String) -> Unit = {},
    onAddCustomChannel: (name: String, category: String, url: String) -> Unit,
    onRemoveCustomChannel: (String) -> Unit,
    onImportM3uUrl: (url: String, mode: M3uTargetMode) -> Unit = { _, _ -> },
    onImportM3uContent: (rawText: String, mode: M3uTargetMode) -> Unit = { _, _ -> },
    onClearCustomChannels: () -> Unit = {},
    onClearM3uState: () -> Unit = {},
    onConfirmPassenger: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val activity = context as? Activity
    val accents = LocalCockpitAccents.current

    val activeChannel = channels.firstOrNull { it.id == selectedChannelId } ?: channels.firstOrNull()
    var audioOnlyMode by rememberSaveable { mutableStateOf(false) }
    var showAddDialog by rememberSaveable { mutableStateOf(false) }
    var showM3uDialog by rememberSaveable { mutableStateOf(false) }
    var selectedCategory by rememberSaveable { mutableStateOf("Tümü") }
    var isBuffering by remember { mutableStateOf(true) }
    var playbackError by remember { mutableStateOf<String?>(null) }
    var showFullscreenHud by remember { mutableStateOf(true) }
    val customChannelsCount = remember(channels) { channels.count { it.isCustom } }

    val categories = remember(channels) {
        (listOf("Tümü", "Favoriler") + channels.map { it.category }).distinct()
    }
    val filteredChannels = remember(channels, selectedCategory) {
        when (selectedCategory) {
            "Tümü" -> channels
            "Favoriler" -> channels.filter { it.isFavorite }
            else -> channels.filter { it.category == selectedCategory }
        }
    }

    val drivingBlocked = false

    val exoPlayer = remember {
        runCatching {
            val httpFactory = DefaultHttpDataSource.Factory()
                .setAllowCrossProtocolRedirects(true)
                .setConnectTimeoutMs(15_000)
                .setReadTimeoutMs(15_000)
                .setUserAgent("Mozilla/5.0 (Linux; Android 14) YolDostu/1.0")
            val audioAttributes = AudioAttributes.Builder()
                .setUsage(C.USAGE_MEDIA)
                .setContentType(C.AUDIO_CONTENT_TYPE_MOVIE)
                .build()
            ExoPlayer.Builder(context)
                .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
                .setAudioAttributes(audioAttributes, true)
                .build()
        }.getOrNull()
    }

    val audioEnhancer = remember { MediaAudioEnhancer() }
    val app = context.applicationContext as? YolDostuApplication
    val isAssistantDucked by (app?.voiceAlertManager?.duckingActive?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })

    LaunchedEffect(isAssistantDucked, exoPlayer) {
        exoPlayer?.volume = if (isAssistantDucked) 0f else 1f
    }

    DisposableEffect(exoPlayer) {
        val player = exoPlayer
        if (player == null) {
            isBuffering = false
            playbackError = "Video oynatıcı başlatılamadı."
            onDispose {
                audioEnhancer.release()
                runCatching { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
            }
        } else {
            val listener = object : Player.Listener {
                override fun onAudioSessionIdChanged(audioSessionId: Int) {
                    audioEnhancer.apply(audioSessionId, equalizerPreset)
                }

                override fun onPlaybackStateChanged(playbackState: Int) {
                    isBuffering = playbackState == Player.STATE_BUFFERING
                    if (playbackState == Player.STATE_READY) {
                        playbackError = null
                        audioEnhancer.apply(player.audioSessionId, equalizerPreset)
                    }
                }

                override fun onPlayerError(error: PlaybackException) {
                    isBuffering = false
                    playbackError = "Yayın akışı açılamadı (${error.errorCodeName}). İnternet bağlantısını kontrol edin veya başka bir kanal seçin."
                }
            }
            player.addListener(listener)
            onDispose {
                audioEnhancer.release()
                runCatching {
                    player.removeListener(listener)
                    player.release()
                }
                runCatching { activity?.requestedOrientation = ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED }
            }
        }
    }

    LaunchedEffect(equalizerPreset, exoPlayer) {
        val sessionId = exoPlayer?.audioSessionId ?: 0
        if (sessionId > 0) {
            audioEnhancer.apply(sessionId, equalizerPreset)
        }
    }

    LaunchedEffect(sleepTimerRemainingSec, exoPlayer) {
        if (sleepTimerRemainingSec == 0) {
            runCatching { exoPlayer?.pause() }
        }
    }

    LaunchedEffect(activeChannel?.id, activeChannel?.streamUrl, exoPlayer) {
        val channel = activeChannel ?: return@LaunchedEffect
        val player = exoPlayer ?: return@LaunchedEffect
        playbackError = null
        isBuffering = true
        runCatching {
            val itemBuilder = MediaItem.Builder()
                .setMediaId(channel.id)
                .setUri(channel.streamUrl)
            if (channel.streamUrl.contains("m3u8", ignoreCase = true)) {
                itemBuilder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            player.setMediaItem(itemBuilder.build())
            player.prepare()
            player.playWhenReady = true
        }.onFailure { err ->
            isBuffering = false
            playbackError = "Yayın adresi açılamadı (${err.localizedMessage ?: "Hata"})."
        }
    }

    LaunchedEffect(isFullscreen) {
        runCatching {
            activity?.requestedOrientation = if (isFullscreen) {
                ActivityInfo.SCREEN_ORIENTATION_SENSOR_LANDSCAPE
            } else {
                ActivityInfo.SCREEN_ORIENTATION_UNSPECIFIED
            }
        }
        if (isFullscreen) {
            showFullscreenHud = true
        }
    }

    if (isFullscreen) {
        BackHandler { onFullscreenChange(false) }
    }

    if (isFullscreen && !drivingBlocked && !audioOnlyMode) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black)
                .clickable { showFullscreenHud = !showFullscreenHud }
        ) {
            AndroidView(
                factory = { ctx ->
                    PlayerView(ctx).apply {
                        player = exoPlayer
                        useController = false
                        keepScreenOn = true
                        setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                    }
                },
                update = { view -> view.player = exoPlayer },
                modifier = Modifier.fillMaxSize()
            )

            if (isBuffering && playbackError == null) {
                CircularProgressIndicator(
                    color = accents.cyan,
                    modifier = Modifier.align(Alignment.Center)
                )
            }

            playbackError?.let { err ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color.Black.copy(alpha = 0.85f))
                        .padding(18.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(text = err, color = Color.White, textAlign = TextAlign.Center)
                    Spacer(modifier = Modifier.height(10.dp))
                    Button(
                        onClick = {
                            playbackError = null
                            isBuffering = true
                            runCatching {
                                exoPlayer?.prepare()
                                exoPlayer?.playWhenReady = true
                            }.onFailure { err ->
                                isBuffering = false
                                playbackError = err.localizedMessage ?: "Yayın açılamadı."
                            }
                        }
                    ) {
                        Text(stringResource(R.string.tv_retry))
                    }
                }
            }

            if (showFullscreenHud) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(color = accents.coral, shape = CircleShape) {
                        Text(
                            text = "CANLI • ${activeChannel?.name.orEmpty()}",
                            style = MaterialTheme.typography.labelLarge,
                            color = Color.White,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp)
                        )
                    }

                    IconButton(
                        onClick = { onFullscreenChange(false) },
                        modifier = Modifier.testTag("tv_exit_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FullscreenExit,
                            contentDescription = stringResource(R.string.tv_fullscreen),
                            tint = Color.White
                        )
                    }
                }

                Surface(
                    color = Color.Black.copy(alpha = 0.78f),
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .align(Alignment.BottomCenter)
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 10.dp, vertical = 8.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        FilledIconButton(
                            onClick = {
                                if (channels.isNotEmpty()) {
                                    val idx = channels.indexOfFirst { it.id == activeChannel?.id }.coerceAtLeast(0)
                                    val prev = channels[((idx - 1) % channels.size + channels.size) % channels.size]
                                    onSelectChannel(prev)
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.SkipPrevious, contentDescription = "Önceki kanal")
                        }

                        FilledIconButton(
                            onClick = {
                                if (channels.isNotEmpty()) {
                                    val idx = channels.indexOfFirst { it.id == activeChannel?.id }.coerceAtLeast(0)
                                    val next = channels[(idx + 1) % channels.size]
                                    onSelectChannel(next)
                                }
                            },
                            colors = IconButtonDefaults.filledIconButtonColors(
                                containerColor = Color.White.copy(alpha = 0.14f),
                                contentColor = Color.White
                            ),
                            modifier = Modifier.size(48.dp)
                        ) {
                            Icon(Icons.Rounded.SkipNext, contentDescription = "Sonraki kanal")
                        }

                        Row(
                            modifier = Modifier
                                .weight(1f)
                                .horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            channels.forEach { ch ->
                                FilterChip(
                                    selected = ch.id == activeChannel?.id,
                                    onClick = { onSelectChannel(ch) },
                                    label = { Text(ch.name, maxLines = 1) },
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = accents.cyan,
                                        selectedLabelColor = Color(0xFF042229),
                                        containerColor = Color.White.copy(alpha = 0.12f),
                                        labelColor = Color.White
                                    )
                                )
                            }
                        }
                    }
                }
            }
        }
        return
    }

    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 680.dp)
                .fillMaxSize()
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            FlowRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    text = stringResource(R.string.tv_title),
                    style = MaterialTheme.typography.headlineMedium,
                    fontWeight = FontWeight.Bold
                )
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    IconButton(
                        onClick = {
                            audioOnlyMode = false
                            onFullscreenChange(true)
                        },
                        modifier = Modifier.testTag("tv_header_fullscreen_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Fullscreen,
                            contentDescription = stringResource(R.string.tv_fullscreen),
                            tint = accents.cyan
                        )
                    }
                    FilterChip(
                        selected = audioOnlyMode,
                        onClick = { audioOnlyMode = !audioOnlyMode },
                        label = { Text(stringResource(R.string.tv_audio_only)) },
                        leadingIcon = {
                            Icon(
                                imageVector = Icons.Rounded.Headphones,
                                contentDescription = null,
                                modifier = Modifier.size(16.dp)
                            )
                        },
                        modifier = Modifier.testTag("tv_audio_only_chip")
                    )
                    OutlinedButton(
                        onClick = {
                            onClearM3uState()
                            showM3uDialog = true
                        },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("tv_import_m3u_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.m3u_button_label))
                    }
                    OutlinedButton(
                        onClick = { showAddDialog = true },
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 8.dp),
                        modifier = Modifier.testTag("tv_add_channel_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(stringResource(R.string.tv_add_channel))
                    }
                }
            }

            // Video Player Card
            Card(
                colors = CardDefaults.cardColors(containerColor = Color.Black),
                border = BorderStroke(1.dp, accents.cardBorder),
                shape = MaterialTheme.shapes.medium
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(16f / 9f)
                ) {
                    if (drivingBlocked || audioOnlyMode) {
                        Column(
                            modifier = Modifier
                                .fillMaxSize()
                                .background(MaterialTheme.colorScheme.surface)
                                .padding(18.dp),
                            verticalArrangement = Arrangement.Center,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = if (drivingBlocked) Icons.Rounded.WarningAmber else Icons.Rounded.Headphones,
                                contentDescription = null,
                                tint = if (drivingBlocked) accents.amber else accents.cyan,
                                modifier = Modifier.size(36.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = activeChannel?.name ?: "Canlı TV",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = if (drivingBlocked) {
                                    stringResource(R.string.tv_safety_warning)
                                } else {
                                    "Ses modu aktif — video kapalı, yayın sesi devam ediyor."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                            if (drivingBlocked) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = onConfirmPassenger,
                                    modifier = Modifier.testTag("tv_passenger_confirm_button")
                                ) {
                                    Text(stringResource(R.string.tv_passenger_confirm))
                                }
                            }
                        }
                    } else {
                        AndroidView(
                            factory = { ctx ->
                                PlayerView(ctx).apply {
                                    player = exoPlayer
                                    useController = true
                                    keepScreenOn = true
                                    setShowBuffering(PlayerView.SHOW_BUFFERING_WHEN_PLAYING)
                                }
                            },
                            update = { view -> view.player = exoPlayer },
                            modifier = Modifier.fillMaxSize()
                        )

                        if (isBuffering && playbackError == null) {
                            CircularProgressIndicator(
                                color = accents.cyan,
                                modifier = Modifier.align(Alignment.Center)
                            )
                        }

                        playbackError?.let { err ->
                            Column(
                                modifier = Modifier
                                    .fillMaxSize()
                                    .background(Color.Black.copy(alpha = 0.8f))
                                    .padding(16.dp),
                                verticalArrangement = Arrangement.Center,
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = err,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White,
                                    textAlign = TextAlign.Center
                                )
                                Spacer(modifier = Modifier.height(10.dp))
                                Button(
                                    onClick = {
                                        playbackError = null
                                        isBuffering = true
                                        runCatching {
                                            exoPlayer?.prepare()
                                            exoPlayer?.playWhenReady = true
                                        }.onFailure { err ->
                                            isBuffering = false
                                            playbackError = err.localizedMessage ?: "Yayın açılamadı."
                                        }
                                    },
                                    modifier = Modifier.testTag("tv_retry_button")
                                ) {
                                    Icon(Icons.Rounded.Refresh, contentDescription = null)
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text(stringResource(R.string.tv_retry))
                                }
                            }
                        }

                        // Live badge & fullscreen button
                        Surface(
                            color = accents.coral,
                            shape = CircleShape,
                            modifier = Modifier
                                .align(Alignment.TopStart)
                                .padding(10.dp)
                        ) {
                            Text(
                                text = "CANLI • ${activeChannel?.name.orEmpty()}",
                                style = MaterialTheme.typography.labelMedium,
                                color = Color.White,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }

                        IconButton(
                            onClick = { onFullscreenChange(true) },
                            modifier = Modifier
                                .align(Alignment.TopEnd)
                                .padding(4.dp)
                                .testTag("tv_fullscreen_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Fullscreen,
                                contentDescription = stringResource(R.string.tv_fullscreen),
                                tint = Color.White
                            )
                        }
                    }
                }
            }

            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(vertical = 2.dp)
            ) {
                items(categories, key = { it }) { cat ->
                    FilterChip(
                        selected = selectedCategory == cat,
                        onClick = { selectedCategory = cat },
                        label = { Text(cat) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = accents.cyan.copy(alpha = 0.22f),
                            selectedLabelColor = accents.cyan
                        ),
                        modifier = Modifier.testTag("tv_category_chip_$cat")
                    )
                }
                item {
                    val timerLabel = if (sleepTimerRemainingSec != null && sleepTimerRemainingSec > 0) {
                        val m = sleepTimerRemainingSec / 60
                        val s = sleepTimerRemainingSec % 60
                        String.format(Locale.US, "Uyku %02d:%02d", m, s)
                    } else "Uyku"
                    FilterChip(
                        selected = sleepTimerRemainingSec != null && sleepTimerRemainingSec > 0,
                        onClick = {
                            val nextMin = when {
                                sleepTimerRemainingSec == null -> 15
                                sleepTimerRemainingSec <= 15 * 60 -> 30
                                sleepTimerRemainingSec <= 30 * 60 -> 60
                                else -> null
                            }
                            onSelectSleepTimer(nextMin)
                        },
                        leadingIcon = {
                            Icon(Icons.Rounded.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp))
                        },
                        label = { Text(timerLabel) }
                    )
                }
                items(EqualizerPreset.entries) { preset ->
                    FilterChip(
                        selected = equalizerPreset == preset,
                        onClick = { onSelectEqualizer(preset) },
                        label = { Text("EQ: ${preset.label}") }
                    )
                }
            }

            // Channel List
            LazyColumn(
                modifier = Modifier.weight(1f),
                contentPadding = PaddingValues(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(filteredChannels, key = { it.id }) { channel ->
                    val isSelected = channel.id == activeChannel?.id
                    Card(
                        onClick = { onSelectChannel(channel) },
                        colors = CardDefaults.cardColors(
                            containerColor = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.4f)
                            } else {
                                MaterialTheme.colorScheme.surface
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isSelected) accents.cyan else accents.cardBorder
                        ),
                        shape = MaterialTheme.shapes.medium,
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("tv_channel_card_${channel.id}")
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (isSelected) Icons.Rounded.PlayArrow else Icons.Rounded.LiveTv,
                                contentDescription = null,
                                tint = if (isSelected) accents.cyan else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(24.dp)
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = channel.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = if (isSelected) FontWeight.Bold else FontWeight.Medium
                                )
                                Text(
                                    text = channel.category,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            IconButton(
                                onClick = { onToggleFavorite(channel.id) },
                                modifier = Modifier.testTag("tv_favorite_button_${channel.id}")
                            ) {
                                Icon(
                                    imageVector = if (channel.isFavorite) Icons.Rounded.Star else Icons.Rounded.StarOutline,
                                    contentDescription = if (channel.isFavorite) "Favoriden çıkar" else "Favoriye ekle",
                                    tint = if (channel.isFavorite) accents.amber else MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            if (channel.isCustom) {
                                IconButton(
                                    onClick = { onRemoveCustomChannel(channel.id) },
                                    modifier = Modifier.testTag("tv_delete_channel_${channel.id}")
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.DeleteOutline,
                                        contentDescription = "Kanalı sil",
                                        tint = accents.coral
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        var nameInput by remember { mutableStateOf("") }
        var categoryInput by remember { mutableStateOf("Haber") }
        var urlInput by remember { mutableStateOf("") }

        AlertDialog(
            onDismissRequest = { showAddDialog = false },
            title = { Text(stringResource(R.string.tv_add_channel)) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = nameInput,
                        onValueChange = { nameInput = it },
                        label = { Text(stringResource(R.string.tv_channel_name_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("tv_add_name_input")
                    )
                    OutlinedTextField(
                        value = categoryInput,
                        onValueChange = { categoryInput = it },
                        label = { Text("Kategori") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = urlInput,
                        onValueChange = { urlInput = it },
                        label = { Text(stringResource(R.string.tv_channel_url_hint)) },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("tv_add_url_input")
                    )
                    TextButton(
                        onClick = {
                            showAddDialog = false
                            onClearM3uState()
                            showM3uDialog = true
                        },
                        modifier = Modifier.testTag("tv_switch_to_m3u_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlaylistAdd,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Toplu M3U / M3U8 Liste Ekle")
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        if (nameInput.isNotBlank() && urlInput.isNotBlank()) {
                            onAddCustomChannel(nameInput, categoryInput, urlInput)
                            showAddDialog = false
                        }
                    },
                    modifier = Modifier.testTag("tv_add_save_button")
                ) {
                    Text(stringResource(R.string.tv_save))
                }
            },
            dismissButton = {
                TextButton(onClick = { showAddDialog = false }) {
                    Text(stringResource(R.string.tv_cancel))
                }
            }
        )
    }

    if (showM3uDialog) {
        M3uImportDialog(
            defaultTargetMode = M3uTargetMode.TV_ONLY,
            importState = m3uImportState,
            customCount = customChannelsCount,
            customItemsLabel = "Kanalları",
            onImportUrl = onImportM3uUrl,
            onImportContent = onImportM3uContent,
            onClearCustomItems = onClearCustomChannels,
            onClearStatus = onClearM3uState,
            onDismiss = { showM3uDialog = false }
        )
    }
}
