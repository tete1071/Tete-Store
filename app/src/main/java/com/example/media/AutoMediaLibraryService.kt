package com.example.media

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.example.YolDostuApplication
import com.example.data.local.EqualizerPreset
import com.example.data.radio.RadioStation
import com.example.data.tv.TvChannel
import com.google.common.collect.ImmutableList
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

@OptIn(UnstableApi::class)
class AutoMediaLibraryService : MediaLibraryService() {

    private var player: ExoPlayer? = null
    private var mediaLibrarySession: MediaLibrarySession? = null
    private val audioEnhancer = MediaAudioEnhancer()
    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var latestEqPreset: EqualizerPreset = EqualizerPreset.NORMAL
    @Volatile
    private var cachedChannels: List<TvChannel> = emptyList()
    @Volatile
    private var cachedStations: List<RadioStation> = emptyList()

    private val libraryCallback = object : MediaLibrarySession.Callback {
        override fun onGetLibraryRoot(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val rootItem = MediaItem.Builder()
                .setMediaId(ROOT_ID)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle("Yol Dostu")
                        .setIsBrowsable(true)
                        .setIsPlayable(false)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                        .build()
                )
                .build()
            return Futures.immediateFuture(LibraryResult.ofItem(rootItem, params))
        }

        override fun onGetItem(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            mediaId: String
        ): ListenableFuture<LibraryResult<MediaItem>> {
            val item = when {
                mediaId == ROOT_ID -> buildFolderItem(ROOT_ID, "Yol Dostu", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                mediaId == FOLDER_RADIO_ROOT -> buildFolderItem(FOLDER_RADIO_ROOT, "Dünya Radyoları", MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                mediaId == FOLDER_TV_ROOT -> buildFolderItem(FOLDER_TV_ROOT, "Canlı TV (Ses)", MediaMetadata.MEDIA_TYPE_FOLDER_MIXED)
                mediaId.startsWith(RADIO_CATEGORY_PREFIX) -> {
                    val category = mediaId.removePrefix(RADIO_CATEGORY_PREFIX)
                    buildFolderItem(mediaId, category, MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS)
                }
                else -> {
                    loadStationsSync().firstOrNull { it.id == mediaId }?.toMediaItem()
                        ?: loadChannelsSync().firstOrNull { it.id == mediaId }?.toMediaItem()
                }
            }
            return if (item != null) {
                Futures.immediateFuture(LibraryResult.ofItem(item, null))
            } else {
                Futures.immediateFuture(LibraryResult.ofError(SessionError.ERROR_BAD_VALUE))
            }
        }

        override fun onGetChildren(
            session: MediaLibrarySession,
            browser: MediaSession.ControllerInfo,
            parentId: String,
            page: Int,
            pageSize: Int,
            params: LibraryParams?
        ): ListenableFuture<LibraryResult<ImmutableList<MediaItem>>> {
            val items: List<MediaItem> = when {
                parentId == ROOT_ID -> listOf(
                    buildFolderItem(
                        id = FOLDER_RADIO_ROOT,
                        title = "Dünya Radyoları",
                        mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS
                    ),
                    buildFolderItem(
                        id = FOLDER_TV_ROOT,
                        title = "Canlı TV (Ses)",
                        mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_MIXED
                    )
                )

                parentId == FOLDER_RADIO_ROOT -> {
                    val stations = loadStationsSync()
                    stations.map { it.category }.distinct().map { category ->
                        buildFolderItem(
                            id = "$RADIO_CATEGORY_PREFIX$category",
                            title = category,
                            mediaType = MediaMetadata.MEDIA_TYPE_FOLDER_RADIO_STATIONS
                        )
                    }
                }

                parentId.startsWith(RADIO_CATEGORY_PREFIX) -> {
                    val category = parentId.removePrefix(RADIO_CATEGORY_PREFIX)
                    loadStationsSync()
                        .filter { it.category == category }
                        .map { it.toMediaItem() }
                }

                parentId == FOLDER_TV_ROOT -> {
                    loadChannelsSync().map { it.toMediaItem() }
                }

                else -> emptyList()
            }
            return Futures.immediateFuture(LibraryResult.ofItemList(ImmutableList.copyOf(items), params))
        }

        override fun onAddMediaItems(
            mediaSession: MediaSession,
            controller: MediaSession.ControllerInfo,
            mediaItems: MutableList<MediaItem>
        ): ListenableFuture<MutableList<MediaItem>> {
            val channels = loadChannelsSync()
            val stations = loadStationsSync()
            val resolved = mediaItems.mapNotNull { item ->
                runCatching {
                    val tvMatch = channels.firstOrNull { it.id == item.mediaId }
                    val radioMatch = stations.firstOrNull { it.id == item.mediaId }
                    when {
                        radioMatch != null -> radioMatch.toMediaItem()
                        tvMatch != null -> tvMatch.toMediaItem()
                        else -> {
                            val uri = item.requestMetadata.mediaUri ?: item.localConfiguration?.uri
                            if (uri != null) {
                                val builder = item.buildUpon().setUri(uri)
                                if (uri.toString().contains("m3u8", ignoreCase = true)) {
                                    builder.setMimeType(MimeTypes.APPLICATION_M3U8)
                                }
                                builder.build()
                            } else {
                                item
                            }
                        }
                    }
                }.getOrNull()
            }.toMutableList()
            return Futures.immediateFuture(resolved)
        }
    }

    private fun buildFolderItem(id: String, title: String, mediaType: Int): MediaItem {
        return MediaItem.Builder()
            .setMediaId(id)
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(title)
                    .setIsBrowsable(true)
                    .setIsPlayable(false)
                    .setMediaType(mediaType)
                    .build()
            )
            .build()
    }

    override fun onCreate() {
        super.onCreate()
        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val httpFactory = DefaultHttpDataSource.Factory()
            .setAllowCrossProtocolRedirects(true)
            .setConnectTimeoutMs(15_000)
            .setReadTimeoutMs(15_000)
            .setUserAgent("Mozilla/5.0 (Linux; Android 14) YolDostu/1.0")

        val exoPlayer = ExoPlayer.Builder(this)
            .setMediaSourceFactory(DefaultMediaSourceFactory(httpFactory))
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()
        exoPlayer.addListener(object : Player.Listener {
            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEnhancer.apply(audioSessionId, latestEqPreset)
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    audioEnhancer.apply(exoPlayer.audioSessionId, latestEqPreset)
                }
            }
        })
        player = exoPlayer

        mediaLibrarySession = MediaLibrarySession.Builder(this, exoPlayer, libraryCallback)
            .build()

        val app = application as YolDostuApplication
        cachedChannels = app.tvChannelRepository.builtInChannels
        cachedStations = app.radioRepository.builtInStations
        serviceScope.launch {
            app.tvChannelRepository.channels.collect { list ->
                cachedChannels = list
            }
        }
        serviceScope.launch {
            app.radioRepository.stations.collect { list ->
                cachedStations = list
            }
        }
        serviceScope.launch {
            app.userPreferencesRepository.preferences.collect { prefs ->
                latestEqPreset = prefs.equalizerPreset
                player?.let { p ->
                    audioEnhancer.apply(p.audioSessionId, latestEqPreset)
                }
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaLibrarySession?.player
        if (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        audioEnhancer.release()
        mediaLibrarySession?.run {
            player.release()
            release()
        }
        mediaLibrarySession = null
        player = null
        super.onDestroy()
    }

    private fun loadChannelsSync(): List<TvChannel> {
        val current = cachedChannels
        return if (current.isNotEmpty()) {
            current
        } else {
            (application as YolDostuApplication).tvChannelRepository.builtInChannels
        }
    }

    private fun loadStationsSync(): List<RadioStation> {
        val current = cachedStations
        return if (current.isNotEmpty()) {
            current
        } else {
            (application as YolDostuApplication).radioRepository.builtInStations
        }
    }

    companion object {
        const val ROOT_ID = "yoldostu_media_root"
        const val FOLDER_RADIO_ROOT = "yoldostu_radio_root"
        const val FOLDER_TV_ROOT = "yoldostu_tv_root"
        const val RADIO_CATEGORY_PREFIX = "radio_cat_"

        fun TvChannel.toMediaItem(): MediaItem {
            val builder = MediaItem.Builder()
                .setMediaId(id)
                .setUri(streamUrl)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(name)
                        .setArtist("$category • Canlı Ses Yayını")
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                        .build()
                )
            if (streamUrl.contains("m3u8", ignoreCase = true)) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            return builder.build()
        }

        fun RadioStation.toMediaItem(): MediaItem {
            val builder = MediaItem.Builder()
                .setMediaId(id)
                .setUri(streamUrl)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(name)
                        .setArtist("$country • $genre")
                        .setAlbumTitle(category)
                        .setIsBrowsable(false)
                        .setIsPlayable(true)
                        .setMediaType(MediaMetadata.MEDIA_TYPE_RADIO_STATION)
                        .build()
                )
            if (streamUrl.contains("m3u8", ignoreCase = true)) {
                builder.setMimeType(MimeTypes.APPLICATION_M3U8)
            }
            return builder.build()
        }
    }
}
