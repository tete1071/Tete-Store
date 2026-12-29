package com.example.media

import android.app.PendingIntent
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.view.KeyEvent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.FlagSet
import androidx.media3.common.ForwardingPlayer
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.session.LibraryResult
import androidx.media3.session.MediaLibraryService
import androidx.media3.session.MediaSession
import androidx.media3.session.SessionError
import com.example.MainActivity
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
import java.util.concurrent.CopyOnWriteArraySet

@OptIn(UnstableApi::class)
class AutoMediaLibraryService : MediaLibraryService() {

    private var player: ExoPlayer? = null
    private var steeringPlayer: AutoSteeringMediaPlayer? = null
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

        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            val base = super.onConnect(session, controller)
            val commands = base.availablePlayerCommands.buildUpon()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_PREPARE,
                    Player.COMMAND_STOP,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                    Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_FORWARD,
                    Player.COMMAND_SEEK_BACK,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_METADATA,
                    Player.COMMAND_GET_TIMELINE,
                    Player.COMMAND_CHANGE_MEDIA_ITEMS,
                    Player.COMMAND_SET_MEDIA_ITEM
                )
                .build()
            return MediaSession.ConnectionResult.AcceptedResultBuilder(session)
                .setAvailableSessionCommands(base.availableSessionCommands)
                .setAvailablePlayerCommands(commands)
                .build()
        }

        override fun onMediaButtonEvent(
            session: MediaSession,
            controllerInfo: MediaSession.ControllerInfo,
            intent: Intent
        ): Boolean {
            if (intent.action != Intent.ACTION_MEDIA_BUTTON) {
                return super.onMediaButtonEvent(session, controllerInfo, intent)
            }
            val keyEvent: KeyEvent? = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT, KeyEvent::class.java)
            } else {
                @Suppress("DEPRECATION")
                intent.getParcelableExtra(Intent.EXTRA_KEY_EVENT)
            }
            val wrapper = steeringPlayer ?: return super.onMediaButtonEvent(session, controllerInfo, intent)
            if (keyEvent == null) return super.onMediaButtonEvent(session, controllerInfo, intent)

            val isHandledKey = when (keyEvent.keyCode) {
                KeyEvent.KEYCODE_MEDIA_NEXT,
                KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
                KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD,
                KeyEvent.KEYCODE_MEDIA_STEP_FORWARD,
                KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                KeyEvent.KEYCODE_MEDIA_REWIND,
                KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD,
                KeyEvent.KEYCODE_MEDIA_STEP_BACKWARD,
                KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                KeyEvent.KEYCODE_HEADSETHOOK,
                KeyEvent.KEYCODE_MEDIA_PLAY,
                KeyEvent.KEYCODE_MEDIA_PAUSE,
                KeyEvent.KEYCODE_MEDIA_STOP -> true
                else -> false
            }
            if (!isHandledKey) {
                return super.onMediaButtonEvent(session, controllerInfo, intent)
            }

            if (keyEvent.action == KeyEvent.ACTION_DOWN && keyEvent.repeatCount == 0) {
                when (keyEvent.keyCode) {
                    KeyEvent.KEYCODE_MEDIA_NEXT,
                    KeyEvent.KEYCODE_MEDIA_FAST_FORWARD,
                    KeyEvent.KEYCODE_MEDIA_SKIP_FORWARD,
                    KeyEvent.KEYCODE_MEDIA_STEP_FORWARD -> {
                        wrapper.seekToNextMediaItem()
                    }
                    KeyEvent.KEYCODE_MEDIA_PREVIOUS,
                    KeyEvent.KEYCODE_MEDIA_REWIND,
                    KeyEvent.KEYCODE_MEDIA_SKIP_BACKWARD,
                    KeyEvent.KEYCODE_MEDIA_STEP_BACKWARD -> {
                        wrapper.seekToPreviousMediaItem()
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY_PAUSE,
                    KeyEvent.KEYCODE_HEADSETHOOK -> {
                        if (wrapper.isPlaying) wrapper.pause() else wrapper.play()
                    }
                    KeyEvent.KEYCODE_MEDIA_PLAY -> {
                        wrapper.play()
                    }
                    KeyEvent.KEYCODE_MEDIA_PAUSE,
                    KeyEvent.KEYCODE_MEDIA_STOP -> {
                        wrapper.pause()
                    }
                }
            }
            return true
        }
    }

    private inner class AutoSteeringMediaPlayer(
        private val exo: ExoPlayer
    ) : ForwardingPlayer(exo) {

        private val listeners = CopyOnWriteArraySet<Player.Listener>()

        private val baseListener = object : Player.Listener {
            override fun onEvents(player: Player, events: Player.Events) {
                if (AutoWebMediaBridge.isWebActive) return
                listeners.forEach { it.onEvents(this@AutoSteeringMediaPlayer, events) }
            }

            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (isPlaying) {
                    AutoWebMediaBridge.pauseWebOnly()
                    AutoWebMediaBridge.markRadioActive()
                }
                if (AutoWebMediaBridge.isWebActive) return
                listeners.forEach { it.onIsPlayingChanged(isPlaying) }
            }

            override fun onPlayWhenReadyChanged(playWhenReady: Boolean, reason: Int) {
                if (AutoWebMediaBridge.isWebActive) return
                listeners.forEach { it.onPlayWhenReadyChanged(playWhenReady, reason) }
            }

            override fun onPlaybackStateChanged(playbackState: Int) {
                if (playbackState == Player.STATE_READY) {
                    audioEnhancer.apply(exo.audioSessionId, latestEqPreset)
                }
                if (AutoWebMediaBridge.isWebActive) return
                listeners.forEach { it.onPlaybackStateChanged(playbackState) }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (AutoWebMediaBridge.isWebActive) return
                listeners.forEach { it.onMediaItemTransition(mediaItem, reason) }
            }

            override fun onMediaMetadataChanged(mediaMetadata: MediaMetadata) {
                if (AutoWebMediaBridge.isWebActive) return
                listeners.forEach { it.onMediaMetadataChanged(mediaMetadata) }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                audioEnhancer.apply(audioSessionId, latestEqPreset)
            }

            override fun onAvailableCommandsChanged(availableCommands: Player.Commands) {
                if (AutoWebMediaBridge.isWebActive) return
                listeners.forEach { it.onAvailableCommandsChanged(getAvailableCommands()) }
            }

            override fun onPlayerError(error: PlaybackException) {
                if (AutoWebMediaBridge.isWebActive) return
                listeners.forEach { it.onPlayerError(error) }
            }
        }

        init {
            exo.addListener(baseListener)
        }

        fun detachBaseListener() {
            exo.removeListener(baseListener)
        }

        override fun addListener(listener: Player.Listener) {
            listeners.add(listener)
        }

        override fun removeListener(listener: Player.Listener) {
            listeners.remove(listener)
        }

        private fun shouldRouteToWeb(): Boolean =
            AutoWebMediaBridge.shouldRouteMediaButtons(exo.isPlaying)

        override fun getAvailableCommands(): Player.Commands {
            return super.getAvailableCommands().buildUpon()
                .addAll(
                    Player.COMMAND_PLAY_PAUSE,
                    Player.COMMAND_PREPARE,
                    Player.COMMAND_STOP,
                    Player.COMMAND_SEEK_TO_NEXT,
                    Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_PREVIOUS,
                    Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                    Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                    Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                    Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_SEEK_FORWARD,
                    Player.COMMAND_SEEK_BACK,
                    Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                    Player.COMMAND_GET_METADATA,
                    Player.COMMAND_GET_TIMELINE
                )
                .build()
        }

        override fun isCommandAvailable(command: Int): Boolean {
            return when (command) {
                Player.COMMAND_PLAY_PAUSE,
                Player.COMMAND_PREPARE,
                Player.COMMAND_STOP,
                Player.COMMAND_SEEK_TO_NEXT,
                Player.COMMAND_SEEK_TO_NEXT_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_PREVIOUS,
                Player.COMMAND_SEEK_TO_PREVIOUS_MEDIA_ITEM,
                Player.COMMAND_SEEK_TO_DEFAULT_POSITION,
                Player.COMMAND_SEEK_TO_MEDIA_ITEM,
                Player.COMMAND_SEEK_IN_CURRENT_MEDIA_ITEM,
                Player.COMMAND_SEEK_FORWARD,
                Player.COMMAND_SEEK_BACK,
                Player.COMMAND_GET_CURRENT_MEDIA_ITEM,
                Player.COMMAND_GET_METADATA,
                Player.COMMAND_GET_TIMELINE -> true
                else -> super.isCommandAvailable(command)
            }
        }

        override fun play() {
            if (AutoWebMediaBridge.isWebActive) {
                exo.pause()
                AutoWebMediaBridge.executeAction(WebMediaAction.PLAY)
            } else {
                AutoWebMediaBridge.pauseWebOnly()
                AutoWebMediaBridge.markRadioActive()
                if (exo.mediaItemCount == 0) {
                    val stations = loadStationsSync()
                    if (stations.isNotEmpty()) {
                        exo.setMediaItems(stations.map { it.toMediaItem() }, 0, 0L)
                        exo.prepare()
                    }
                }
                super.play()
            }
        }

        override fun pause() {
            if (AutoWebMediaBridge.isWebActive) {
                AutoWebMediaBridge.pauseWebOnly()
            } else {
                super.pause()
            }
        }

        override fun setPlayWhenReady(playWhenReady: Boolean) {
            if (AutoWebMediaBridge.isWebActive) {
                if (playWhenReady) {
                    exo.pause()
                    AutoWebMediaBridge.executeAction(WebMediaAction.PLAY)
                } else {
                    AutoWebMediaBridge.pauseWebOnly()
                }
            } else {
                if (playWhenReady) {
                    AutoWebMediaBridge.pauseWebOnly()
                    AutoWebMediaBridge.markRadioActive()
                }
                super.setPlayWhenReady(playWhenReady)
            }
        }

        override fun getPlayWhenReady(): Boolean {
            return if (AutoWebMediaBridge.isWebActive) {
                AutoWebMediaBridge.state.value.isPlaying
            } else {
                super.getPlayWhenReady()
            }
        }

        override fun isPlaying(): Boolean {
            return if (AutoWebMediaBridge.isWebActive) {
                AutoWebMediaBridge.state.value.isPlaying
            } else {
                super.isPlaying()
            }
        }

        override fun getPlaybackState(): Int {
            return if (AutoWebMediaBridge.isWebActive) {
                Player.STATE_READY
            } else {
                super.getPlaybackState()
            }
        }

        override fun hasNextMediaItem(): Boolean {
            return if (shouldRouteToWeb()) {
                true
            } else {
                super.hasNextMediaItem() || loadStationsSync().size > 1
            }
        }

        override fun hasPreviousMediaItem(): Boolean {
            return if (shouldRouteToWeb()) {
                true
            } else {
                super.hasPreviousMediaItem() || loadStationsSync().size > 1
            }
        }

        override fun seekToNext() {
            if (shouldRouteToWeb()) {
                AutoWebMediaBridge.executeAction(WebMediaAction.NEXT)
            } else {
                stepRadioQueue(+1)
            }
        }

        override fun seekToNextMediaItem() {
            if (shouldRouteToWeb()) {
                AutoWebMediaBridge.executeAction(WebMediaAction.NEXT)
            } else {
                stepRadioQueue(+1)
            }
        }

        override fun seekToPrevious() {
            if (shouldRouteToWeb()) {
                AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS)
            } else {
                stepRadioQueue(-1)
            }
        }

        override fun seekToPreviousMediaItem() {
            if (shouldRouteToWeb()) {
                AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS)
            } else {
                stepRadioQueue(-1)
            }
        }

        override fun seekForward() {
            if (shouldRouteToWeb()) {
                AutoWebMediaBridge.executeAction(WebMediaAction.NEXT)
            } else {
                stepRadioQueue(+1)
            }
        }

        override fun seekBack() {
            if (shouldRouteToWeb()) {
                AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS)
            } else {
                stepRadioQueue(-1)
            }
        }

        private fun stepRadioQueue(step: Int) {
            AutoWebMediaBridge.pauseWebOnly()
            AutoWebMediaBridge.markRadioActive()
            val stations = loadStationsSync()
            if (exo.mediaItemCount <= 1 && stations.size > 1) {
                val currentId = exo.currentMediaItem?.mediaId
                val curIdx = stations.indexOfFirst { it.id == currentId }.coerceAtLeast(0)
                val targetIdx = ((curIdx + step) % stations.size + stations.size) % stations.size
                exo.setMediaItems(stations.map { it.toMediaItem() }, targetIdx, 0L)
                exo.prepare()
                exo.play()
                return
            }
            if (step > 0) {
                exo.seekToNextMediaItem()
            } else {
                exo.seekToPreviousMediaItem()
            }
            if (!exo.playWhenReady) {
                exo.play()
            }
        }

        override fun getCurrentTimeline(): Timeline {
            return if (shouldRouteToWeb()) {
                buildWebVirtualTimeline(AutoWebMediaBridge.state.value)
            } else {
                super.getCurrentTimeline()
            }
        }

        override fun getMediaItemCount(): Int {
            return if (shouldRouteToWeb()) 3 else super.getMediaItemCount()
        }

        override fun getCurrentMediaItemIndex(): Int {
            return if (shouldRouteToWeb()) 1 else super.getCurrentMediaItemIndex()
        }

        override fun getNextMediaItemIndex(): Int {
            return if (shouldRouteToWeb()) 2 else super.getNextMediaItemIndex()
        }

        override fun getPreviousMediaItemIndex(): Int {
            return if (shouldRouteToWeb()) 0 else super.getPreviousMediaItemIndex()
        }

        override fun getMediaItemAt(index: Int): MediaItem {
            return if (shouldRouteToWeb()) {
                buildWebMediaItem(AutoWebMediaBridge.state.value)
            } else {
                super.getMediaItemAt(index)
            }
        }

        override fun seekToDefaultPosition(mediaItemIndex: Int) {
            if (shouldRouteToWeb()) {
                when {
                    mediaItemIndex > 1 -> AutoWebMediaBridge.executeAction(WebMediaAction.NEXT)
                    mediaItemIndex < 1 -> AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS)
                }
            } else {
                super.seekToDefaultPosition(mediaItemIndex)
            }
        }

        override fun seekTo(positionMs: Long) {
            if (shouldRouteToWeb()) {
                AutoWebMediaBridge.seekToMs(positionMs)
            } else {
                super.seekTo(positionMs)
            }
        }

        override fun seekTo(mediaItemIndex: Int, positionMs: Long) {
            if (shouldRouteToWeb()) {
                when {
                    mediaItemIndex > 1 -> AutoWebMediaBridge.executeAction(WebMediaAction.NEXT)
                    mediaItemIndex < 1 -> AutoWebMediaBridge.executeAction(WebMediaAction.PREVIOUS)
                    positionMs >= 0L -> AutoWebMediaBridge.seekToMs(positionMs)
                }
            } else {
                super.seekTo(mediaItemIndex, positionMs)
            }
        }

        override fun getMediaMetadata(): MediaMetadata {
            return if (shouldRouteToWeb()) {
                buildWebMediaMetadata(AutoWebMediaBridge.state.value)
            } else {
                super.getMediaMetadata()
            }
        }

        override fun getCurrentMediaItem(): MediaItem? {
            return if (shouldRouteToWeb()) {
                buildWebMediaItem(AutoWebMediaBridge.state.value)
            } else {
                super.getCurrentMediaItem()
            }
        }

        private fun buildWebVirtualTimeline(state: WebMediaState): Timeline {
            val currentItem = buildWebMediaItem(state)
            return object : Timeline() {
                override fun getWindowCount(): Int = 3

                override fun getWindow(
                    windowIndex: Int,
                    window: Window,
                    defaultPositionProjectionUs: Long
                ): Window {
                    val hasDuration = state.durationMs > 0L
                    val durUs = if (hasDuration) state.durationMs * 1000L else C.TIME_UNSET
                    val posUs = if (hasDuration) {
                        state.positionMs.coerceIn(0L, state.durationMs) * 1000L
                    } else {
                        0L
                    }
                    return window.set(
                        /* uid = */ "yoldostu_web_window_$windowIndex",
                        /* mediaItem = */ currentItem,
                        /* manifest = */ null,
                        /* presentationStartTimeMs = */ C.TIME_UNSET,
                        /* windowStartTimeMs = */ C.TIME_UNSET,
                        /* elapsedRealtimeEpochOffsetMs = */ C.TIME_UNSET,
                        /* isSeekable = */ hasDuration,
                        /* isDynamic = */ !hasDuration,
                        /* liveConfiguration = */ null,
                        /* defaultPositionUs = */ posUs,
                        /* durationUs = */ durUs,
                        /* firstPeriodIndex = */ windowIndex,
                        /* lastPeriodIndex = */ windowIndex,
                        /* positionInFirstPeriodUs = */ posUs
                    )
                }

                override fun getPeriodCount(): Int = 3

                override fun getPeriod(periodIndex: Int, period: Period, setIds: Boolean): Period {
                    val durUs = if (state.durationMs > 0L) state.durationMs * 1000L else C.TIME_UNSET
                    return period.set(
                        /* id = */ if (setIds) "yoldostu_web_period_$periodIndex" else null,
                        /* uid = */ if (setIds) "yoldostu_web_period_uid_$periodIndex" else null,
                        /* windowIndex = */ periodIndex,
                        /* durationUs = */ durUs,
                        /* positionInWindowUs = */ 0L
                    )
                }

                override fun getIndexOfPeriod(uid: Any): Int {
                    val text = uid as? String ?: return C.INDEX_UNSET
                    return when (text) {
                        "yoldostu_web_period_uid_0" -> 0
                        "yoldostu_web_period_uid_1" -> 1
                        "yoldostu_web_period_uid_2" -> 2
                        else -> C.INDEX_UNSET
                    }
                }

                override fun getUidOfPeriod(periodIndex: Int): Any = "yoldostu_web_period_uid_$periodIndex"
            }
        }

        fun notifyBridgeStateChanged(prev: WebMediaState, next: WebMediaState) {
            val switchedTarget = prev.target != next.target || (!prev.hasLoadedSession && next.hasLoadedSession && !exo.isPlaying)
            if (next.target == ActiveMediaTarget.WEB_BROWSER || (next.hasLoadedSession && !exo.isPlaying)) {
                val item = buildWebMediaItem(next)
                val metadata = buildWebMediaMetadata(next)
                val events = Player.Events(
                    FlagSet.Builder()
                        .addAll(
                            Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
                            Player.EVENT_TIMELINE_CHANGED,
                            Player.EVENT_PLAYBACK_STATE_CHANGED,
                            Player.EVENT_PLAY_WHEN_READY_CHANGED,
                            Player.EVENT_IS_PLAYING_CHANGED,
                            Player.EVENT_MEDIA_METADATA_CHANGED,
                            Player.EVENT_MEDIA_ITEM_TRANSITION
                        )
                        .build()
                )
                listeners.forEach { listener ->
                    if (switchedTarget) {
                        listener.onAvailableCommandsChanged(getAvailableCommands())
                        listener.onTimelineChanged(getCurrentTimeline(), Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED)
                        listener.onMediaItemTransition(item, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
                    }
                    listener.onMediaMetadataChanged(metadata)
                    listener.onPlaybackStateChanged(Player.STATE_READY)
                    listener.onPlayWhenReadyChanged(next.isPlaying, Player.PLAY_WHEN_READY_CHANGE_REASON_REMOTE)
                    listener.onIsPlayingChanged(next.isPlaying)
                    listener.onEvents(this, events)
                }
            } else if (switchedTarget) {
                val events = Player.Events(
                    FlagSet.Builder()
                        .addAll(
                            Player.EVENT_AVAILABLE_COMMANDS_CHANGED,
                            Player.EVENT_TIMELINE_CHANGED,
                            Player.EVENT_PLAYBACK_STATE_CHANGED,
                            Player.EVENT_PLAY_WHEN_READY_CHANGED,
                            Player.EVENT_IS_PLAYING_CHANGED,
                            Player.EVENT_MEDIA_METADATA_CHANGED,
                            Player.EVENT_MEDIA_ITEM_TRANSITION
                        )
                        .build()
                )
                listeners.forEach { listener ->
                    listener.onAvailableCommandsChanged(getAvailableCommands())
                    listener.onTimelineChanged(exo.currentTimeline, Player.TIMELINE_CHANGE_REASON_PLAYLIST_CHANGED)
                    listener.onMediaItemTransition(exo.currentMediaItem, Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED)
                    listener.onMediaMetadataChanged(exo.mediaMetadata)
                    listener.onPlaybackStateChanged(exo.playbackState)
                    listener.onPlayWhenReadyChanged(exo.playWhenReady, Player.PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
                    listener.onIsPlayingChanged(exo.isPlaying)
                    listener.onEvents(this, events)
                }
            }
        }

        private fun buildWebMediaMetadata(state: WebMediaState): MediaMetadata {
            val source = if (state.isMusic) "YouTube Music" else "YouTube"
            val builder = MediaMetadata.Builder()
                .setTitle(state.title.ifBlank { source })
                .setArtist(source)
                .setAlbumTitle("Yol Dostu • Tarayıcı")
                .setIsBrowsable(false)
                .setIsPlayable(true)
                .setMediaType(MediaMetadata.MEDIA_TYPE_MUSIC)
            if (state.artworkUrl.startsWith("http")) {
                runCatching { builder.setArtworkUri(Uri.parse(state.artworkUrl)) }
            }
            return builder.build()
        }

        private fun buildWebMediaItem(state: WebMediaState): MediaItem {
            return MediaItem.Builder()
                .setMediaId(if (state.isMusic) WEB_YT_MUSIC_MEDIA_ID else WEB_YOUTUBE_MEDIA_ID)
                .setMediaMetadata(buildWebMediaMetadata(state))
                .build()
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
            .apply {
                repeatMode = Player.REPEAT_MODE_ALL
            }
        player = exoPlayer

        val wrapper = AutoSteeringMediaPlayer(exoPlayer)
        steeringPlayer = wrapper

        val sessionIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).apply {
                flags = Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP
            },
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )

        mediaLibrarySession = MediaLibrarySession.Builder(this, wrapper, libraryCallback)
            .setSessionActivity(sessionIntent)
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
        serviceScope.launch {
            var previousState = AutoWebMediaBridge.state.value
            AutoWebMediaBridge.state.collect { newState ->
                if (newState != previousState) {
                    wrapper.notifyBridgeStateChanged(previousState, newState)
                    previousState = newState
                }
            }
        }
        serviceScope.launch {
            AutoWebMediaBridge.pauseRadioRequests.collect {
                if (exoPlayer.isPlaying || exoPlayer.playWhenReady) {
                    exoPlayer.pause()
                }
            }
        }
        serviceScope.launch {
            app.voiceAlertManager.duckingActive.collect { ducked ->
                exoPlayer.volume = if (ducked) 0.22f else 1f
                AutoWebMediaBridge.setAssistantDucked(ducked)
            }
        }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaLibrarySession? {
        return mediaLibrarySession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        val currentPlayer = mediaLibrarySession?.player
        val webPlaying = AutoWebMediaBridge.state.value.let {
            it.target == ActiveMediaTarget.WEB_BROWSER && it.isPlaying
        }
        if (!webPlaying && (currentPlayer == null || !currentPlayer.playWhenReady || currentPlayer.mediaItemCount == 0)) {
            stopSelf()
        }
    }

    override fun onDestroy() {
        serviceScope.cancel()
        audioEnhancer.release()
        steeringPlayer?.detachBaseListener()
        steeringPlayer = null
        mediaLibrarySession?.release()
        mediaLibrarySession = null
        player?.release()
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
        const val WEB_YT_MUSIC_MEDIA_ID = "yoldostu_web_yt_music"
        const val WEB_YOUTUBE_MEDIA_ID = "yoldostu_web_youtube"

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
            val subtitle = listOf(country, genre)
                .map { it.trim() }
                .filter { it.isNotBlank() }
                .distinct()
                .joinToString(" • ")
            val builder = MediaItem.Builder()
                .setMediaId(id)
                .setUri(streamUrl)
                .setMediaMetadata(
                    MediaMetadata.Builder()
                        .setTitle(name)
                        .setArtist(subtitle.ifBlank { category })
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
