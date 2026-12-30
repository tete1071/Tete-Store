package com.example.media

import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class ActiveMediaTarget {
    RADIO,
    WEB_BROWSER
}

enum class WebMediaAction {
    PLAY_PAUSE,
    PLAY,
    PAUSE,
    NEXT,
    PREVIOUS
}

data class WebMediaState(
    val target: ActiveMediaTarget = ActiveMediaTarget.RADIO,
    val isMusic: Boolean = true,
    val isPlaying: Boolean = false,
    val hasLoadedSession: Boolean = false,
    val title: String = "",
    val url: String = "",
    val artworkUrl: String = "",
    val positionMs: Long = 0L,
    val durationMs: Long = 0L
)

data class PollMediaDetails(
    val isPlaying: Boolean,
    val title: String,
    val positionMs: Long,
    val durationMs: Long,
    val artworkUrl: String = ""
)

/**
 * Shared state and steering-wheel command bridge between the persistent Android Auto
 * in-app YouTube / YT Music WebView and [AutoMediaLibraryService].
 */
object AutoWebMediaBridge {

    private val _state = MutableStateFlow(WebMediaState())
    val state: StateFlow<WebMediaState> = _state.asStateFlow()

    private val _pauseRadioRequests = MutableSharedFlow<Unit>(extraBufferCapacity = 1)
    val pauseRadioRequests: SharedFlow<Unit> = _pauseRadioRequests.asSharedFlow()

    @Volatile
    private var handlerOwnerToken: Any? = null

    @Volatile
    private var actionHandler: ((WebMediaAction) -> Unit)? = null

    @Volatile
    private var pauseOnlyHandler: (() -> Unit)? = null

    @Volatile
    private var duckHandler: ((Boolean) -> Unit)? = null

    @Volatile
    private var seekHandler: ((Long) -> Unit)? = null

    @Volatile
    var isAssistantDucked: Boolean = false
        private set

    @Volatile
    var isBrowserSlotVisible: Boolean = false

    val isWebActive: Boolean
        get() = _state.value.target == ActiveMediaTarget.WEB_BROWSER

    /**
     * Returns true when steering-wheel media buttons should control YT Music / YouTube.
     * Covers active playback AND paused/idle web sessions when radio isn't playing.
     */
    fun shouldRouteMediaButtons(exoIsPlaying: Boolean): Boolean {
        val s = _state.value
        return s.target == ActiveMediaTarget.WEB_BROWSER ||
            (s.hasLoadedSession && actionHandler != null && !exoIsPlaying)
    }

    fun registerHandlers(
        ownerToken: Any,
        onAction: (WebMediaAction) -> Unit,
        onPauseOnly: () -> Unit,
        onDuckChanged: ((Boolean) -> Unit)? = null,
        onSeek: ((Long) -> Unit)? = null
    ) {
        handlerOwnerToken = ownerToken
        actionHandler = onAction
        pauseOnlyHandler = onPauseOnly
        duckHandler = onDuckChanged
        seekHandler = onSeek
        if (isAssistantDucked) {
            onDuckChanged?.invoke(true)
        }
    }

    fun setAssistantDucked(ducked: Boolean) {
        isAssistantDucked = ducked
        duckHandler?.invoke(ducked)
    }

    fun clearHandlers(ownerToken: Any) {
        if (handlerOwnerToken === ownerToken) {
            handlerOwnerToken = null
            actionHandler = null
            pauseOnlyHandler = null
            duckHandler = null
            seekHandler = null
        }
    }

    fun markRadioActive() {
        _state.update { current ->
            if (current.target == ActiveMediaTarget.RADIO && !current.isPlaying) {
                current
            } else {
                current.copy(
                    target = ActiveMediaTarget.RADIO,
                    isPlaying = false
                )
            }
        }
    }

    fun requestPauseRadio() {
        _pauseRadioRequests.tryEmit(Unit)
    }

    fun updateWebStatus(
        isMusic: Boolean,
        isPlaying: Boolean,
        title: String,
        url: String,
        hasLoadedSession: Boolean = true,
        positionMs: Long = -1L,
        durationMs: Long = -1L,
        artworkUrl: String = ""
    ) {
        val prev = _state.value
        val cleanedTitle = title.trim()
        val cleanedArt = artworkUrl.trim().takeIf { it.startsWith("http") }.orEmpty()
        val becamePlaying = !prev.isPlaying && isPlaying
        val nextTarget = if (isPlaying) {
            ActiveMediaTarget.WEB_BROWSER
        } else {
            prev.target
        }

        if (becamePlaying) {
            _pauseRadioRequests.tryEmit(Unit)
        }

        val nextPos = if (positionMs >= 0L) positionMs else prev.positionMs
        val nextDur = if (durationMs >= 0L) durationMs else prev.durationMs

        val updated = prev.copy(
            target = nextTarget,
            isMusic = isMusic,
            isPlaying = isPlaying,
            hasLoadedSession = hasLoadedSession,
            title = if (cleanedTitle.isNotBlank()) cleanedTitle else prev.title,
            url = url.ifBlank { prev.url },
            artworkUrl = cleanedArt.ifBlank { prev.artworkUrl },
            positionMs = nextPos,
            durationMs = nextDur
        )
        if (updated != prev) {
            _state.value = updated
        }
    }

    fun seekToMs(positionMs: Long): Boolean {
        val safeMs = positionMs.coerceAtLeast(0L)
        val handler = seekHandler ?: return false
        _state.update { current ->
            val maxMs = if (current.durationMs > 0L) current.durationMs else safeMs
            current.copy(positionMs = safeMs.coerceAtMost(maxMs))
        }
        handler(safeMs)
        return true
    }

    fun resetSession() {
        isBrowserSlotVisible = false
        _state.value = WebMediaState()
    }

    fun executeAction(action: WebMediaAction): Boolean {
        val handler = actionHandler ?: return false
        when (action) {
            WebMediaAction.PLAY -> {
                _pauseRadioRequests.tryEmit(Unit)
                _state.update { it.copy(target = ActiveMediaTarget.WEB_BROWSER) }
            }
            WebMediaAction.PAUSE -> {
                _state.update { it.copy(isPlaying = false) }
            }
            WebMediaAction.PLAY_PAUSE -> {
                val willPlay = !_state.value.isPlaying
                if (willPlay) {
                    _pauseRadioRequests.tryEmit(Unit)
                    _state.update { it.copy(target = ActiveMediaTarget.WEB_BROWSER) }
                } else {
                    _state.update { it.copy(isPlaying = false) }
                }
            }
            WebMediaAction.NEXT, WebMediaAction.PREVIOUS -> {
                _state.update { it.copy(target = ActiveMediaTarget.WEB_BROWSER) }
            }
        }
        handler(action)
        return true
    }

    fun pauseWebOnly() {
        if (_state.value.isPlaying) {
            _state.update { it.copy(isPlaying = false) }
        }
        pauseOnlyHandler?.invoke()
    }

    fun stopAndHandOffToRadio() {
        pauseOnlyHandler?.invoke()
        _state.update {
            it.copy(
                target = ActiveMediaTarget.RADIO,
                isPlaying = false
            )
        }
    }
}

/**
 * Self-contained JavaScript snippets targeting YouTube Music, YouTube mobile/desktop web UIs,
 * and standard HTML5 <video>/<audio> elements.
 */
object AutoWebMediaJs {

    const val POLL_STATUS = """
        (function() {
            try {
                var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
                var activeEl = media.find(function(el) {
                    return !el.paused && !el.ended && el.readyState >= 2;
                });
                var playing = !!activeEl;
                var refEl = activeEl || media.find(function(el) {
                    return isFinite(el.duration) && el.duration > 1;
                }) || media[0] || null;
                var posSec = 0;
                var durSec = 0;
                if (refEl) {
                    if (isFinite(refEl.currentTime) && refEl.currentTime > 0) {
                        posSec = Math.floor(refEl.currentTime);
                    }
                    if (isFinite(refEl.duration) && refEl.duration > 0) {
                        durSec = Math.floor(refEl.duration);
                    }
                }
                var titleEl = document.querySelector(
                    'ytmusic-player-bar .title, ' +
                    '.slim-video-information-title, ' +
                    'h1.ytd-watch-metadata yt-formatted-string, ' +
                    'ytm-video-with-context-renderer .media-item-headline'
                );
                var title = (titleEl && titleEl.textContent) ? titleEl.textContent.trim() : '';
                if (!title) {
                    title = (document.title || '')
                        .replace(/\s*-\s*YouTube Music\s*$/i, '')
                        .replace(/\s*-\s*YouTube\s*$/i, '')
                        .trim();
                }
                var art = '';
                try {
                    if (navigator.mediaSession && navigator.mediaSession.metadata && navigator.mediaSession.metadata.artwork && navigator.mediaSession.metadata.artwork.length) {
                        var arts = navigator.mediaSession.metadata.artwork;
                        art = arts[arts.length - 1].src || arts[0].src || '';
                    }
                } catch (ae) {}
                if (!art) {
                    var artEl = document.querySelector('ytmusic-player-bar img.image, #song-image img, .ytp-cued-thumbnail-overlay-image');
                    if (artEl) {
                        art = artEl.src || '';
                        if (!art && artEl.style && artEl.style.backgroundImage) {
                            var bgMatch = artEl.style.backgroundImage.match(/url\(["']?([^"')]+)["']?\)/);
                            if (bgMatch && bgMatch[1]) art = bgMatch[1];
                        }
                    }
                }
                if (!art) {
                    var vidMatch = (window.location.search || '').match(/[?&]v=([a-zA-Z0-9_-]{11})/);
                    if (vidMatch && vidMatch[1]) {
                        art = 'https://i.ytimg.com/vi/' + vidMatch[1] + '/hqdefault.jpg';
                    }
                }
                art = String(art || '').replace(/\|/g, '');
                return (playing ? '1' : '0') + '|' + posSec + '|' + durSec + '|' + art + '|' + title;
            } catch (e) {
                return '0|0|0||';
            }
        })();
    """

    fun seekToSecJs(targetSec: Double): String {
        val safeSec = targetSec.coerceAtLeast(0.0)
        return """
            (function() {
                try {
                    var target = $safeSec;
                    var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
                    var el = media.find(function(m) { return isFinite(m.duration) && m.duration > 1; }) || media[0];
                    if (el) {
                        var clamped = isFinite(el.duration) && el.duration > 0 ? Math.min(Math.max(0, target), el.duration - 0.5) : Math.max(0, target);
                        el.currentTime = clamped;
                        return 'ok:' + Math.floor(clamped);
                    }
                    var slider = document.querySelector('ytmusic-player-bar #progress-bar, #progress-bar');
                    if (slider && typeof slider.max === 'number' && slider.max > 0) {
                        slider.value = Math.min(Math.max(0, target), slider.max);
                        slider.dispatchEvent(new Event('change', { bubbles: true, composed: true }));
                        return 'slider';
                    }
                } catch (e) {}
                return 'none';
            })();
        """.trimIndent()
    }

    const val PAUSE_ONLY = """
        (function() {
            try {
                var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
                media.forEach(function(el) {
                    if (!el.paused) { el.pause(); }
                });
            } catch (e) {}
        })();
    """

    const val DUCK_MUTE = """
        (function() {
            try {
                var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
                media.forEach(function(el) {
                    if (el.__ydDucked) return;
                    el.__ydPrevMuted = el.muted;
                    el.__ydPrevVol = typeof el.volume === 'number' ? el.volume : 1;
                    el.__ydDucked = true;
                    // Gentle ducking (22%) instead of abrupt hard mute
                    if (!el.muted) {
                        el.volume = Math.min(el.__ydPrevVol, 0.22);
                    }
                });
            } catch (e) {}
        })();
    """

    const val DUCK_RESTORE = """
        (function() {
            try {
                var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
                media.forEach(function(el) {
                    if (!el.__ydDucked) return;
                    el.__ydDucked = false;
                    if (typeof el.__ydPrevVol === 'number') { el.volume = el.__ydPrevVol; }
                    if (typeof el.__ydPrevMuted === 'boolean') { el.muted = el.__ydPrevMuted; }
                });
            } catch (e) {}
        })();
    """

    fun jsForDuck(ducked: Boolean): String = if (ducked) DUCK_MUTE else DUCK_RESTORE

    const val PLAY_ONLY = """
        (function() {
            try {
                var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
                var target = media.find(function(el) { return el.readyState >= 1; }) || media[0];
                if (target && target.paused) {
                    var p = target.play();
                    if (p && typeof p.catch === 'function') { p.catch(function(){}); }
                    return 'ok';
                }
                var btn = document.querySelector(
                    '#play-pause-button, ' +
                    'ytmusic-player-bar .play-pause-button, ' +
                    '.ytp-play-button, ' +
                    'button.player-control-play-pause-icon, ' +
                    'button[aria-label*="Play" i], ' +
                    'button[aria-label*="Oynat" i]'
                );
                if (btn) { btn.click(); return 'btn'; }
            } catch (e) {}
            return 'none';
        })();
    """

    const val PLAY_PAUSE = """
        (function() {
            try {
                var btn = document.querySelector(
                    '#play-pause-button, ' +
                    'ytmusic-player-bar .play-pause-button, ' +
                    '.ytp-play-button, ' +
                    'button.player-control-play-pause-icon'
                );
                if (btn) { btn.click(); return 'btn'; }
                var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
                var target = media.find(function(el) { return el.readyState >= 1; }) || media[0];
                if (target) {
                    if (target.paused) {
                        var p = target.play();
                        if (p && typeof p.catch === 'function') { p.catch(function(){}); }
                    } else {
                        target.pause();
                    }
                    return 'media';
                }
            } catch (e) {}
            return 'none';
        })();
    """

    private const val PLAYER_HELPERS_JS = """
        function ydGetPlayer() {
            var p = document.getElementById('movie_player');
            if (p && (typeof p.nextVideo === 'function' || typeof p.previousVideo === 'function')) return p;
            var ytm = document.querySelector('ytmusic-player');
            if (ytm && ytm.playerApi_ && (typeof ytm.playerApi_.nextVideo === 'function' || typeof ytm.playerApi_.previousVideo === 'function')) {
                return ytm.playerApi_;
            }
            var html5 = document.querySelector('.html5-video-player');
            if (html5 && (typeof html5.nextVideo === 'function' || typeof html5.previousVideo === 'function')) return html5;
            return null;
        }
        function ydGetMedia() {
            var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
            return media.find(function(el) { return !el.paused && !el.ended; }) ||
                   media.find(function(el) { return isFinite(el.duration) && el.duration > 1; }) ||
                   media[0] || null;
        }
        function ydTrackKey() {
            var vid = '';
            try {
                var p = ydGetPlayer();
                if (p && typeof p.getVideoData === 'function') {
                    var d = p.getVideoData();
                    if (d && d.video_id) vid = String(d.video_id);
                }
            } catch (e) {}
            var tEl = document.querySelector('ytmusic-player-bar .title, .slim-video-information-title, h1.ytd-watch-metadata yt-formatted-string');
            var title = (tEl && tEl.textContent) ? tEl.textContent.trim() : '';
            if (!title) title = (document.title || '').trim();
            return vid + '|' + (window.location.search || '') + '|' + title;
        }
        function ydIsEnabled(el) {
            if (!el) return false;
            if (el.disabled === true) return false;
            if (el.hasAttribute && el.hasAttribute('disabled')) return false;
            if (el.getAttribute && el.getAttribute('aria-disabled') === 'true') return false;
            if (el.hasAttribute && el.hasAttribute('hidden')) return false;
            return true;
        }
        function ydResolveClickable(el) {
            if (!el) return null;
            var tag = (el.tagName || '').toLowerCase();
            if (tag === 'button' || tag === 'a') return el;
            var inner = el.querySelector && el.querySelector('button, [role="button"], a');
            if (inner && ydIsEnabled(inner)) return inner;
            if (el.shadowRoot) {
                var sInner = el.shadowRoot.querySelector('button, [role="button"], a');
                if (sInner && ydIsEnabled(sInner)) return sInner;
            }
            return el;
        }
        function ydFindEnabledDeep(selector) {
            var queue = [document];
            var seen = [];
            while (queue.length > 0 && seen.length < 400) {
                var root = queue.shift();
                if (!root || seen.indexOf(root) !== -1) continue;
                seen.push(root);
                if (root.querySelectorAll) {
                    var list = [];
                    try { list = root.querySelectorAll(selector); } catch (e) {}
                    for (var i = 0; i < list.length; i++) {
                        if (ydIsEnabled(list[i])) return ydResolveClickable(list[i]);
                    }
                    var hosts = root.querySelectorAll('ytmusic-app, ytmusic-player-bar, ytmusic-player-page, yt-icon-button, tp-yt-paper-icon-button, ytm-app, ytm-watch');
                    for (var j = 0; j < hosts.length; j++) {
                        if (hosts[j].shadowRoot) queue.push(hosts[j].shadowRoot);
                    }
                }
            }
            return null;
        }
        function ydDispatchKey(key, code, keyCode, shiftKey) {
            var ev = new KeyboardEvent('keydown', {
                key: key,
                code: code,
                keyCode: keyCode,
                which: keyCode,
                shiftKey: !!shiftKey,
                bubbles: true,
                cancelable: true,
                composed: true
            });
            var appEl = document.querySelector('ytmusic-app');
            if (appEl) appEl.dispatchEvent(ev);
            document.dispatchEvent(ev);
            window.dispatchEvent(ev);
        }
        function ydIsYtm() {
            return (window.location.hostname || '').indexOf('music.youtube.com') !== -1;
        }
    """

    private const val NEXT_SELECTORS =
        "ytmusic-player-bar tp-yt-paper-icon-button.next-button, " +
            "ytmusic-player-bar yt-icon-button.next-button, " +
            "ytmusic-player-bar .next-button, " +
            ".next-button.ytmusic-player-bar, " +
            "tp-yt-paper-icon-button.next-button, " +
            "ytmusic-player-bar button[aria-label*=\"Sonraki\" i], " +
            "ytmusic-player-bar button[aria-label*=\"Next\" i], " +
            "ytmusic-player-bar button[aria-label*=\"İleri\" i], " +
            "ytmusic-player-bar tp-yt-paper-icon-button[title*=\"Sonraki\" i], " +
            "ytmusic-player-bar tp-yt-paper-icon-button[title*=\"Next\" i], " +
            "ytmusic-player-bar tp-yt-paper-icon-button[title*=\"İleri\" i], " +
            ".ytp-next-button, " +
            "button.player-control-next-button, " +
            "button[aria-label*=\"Sonraki şarkı\" i], " +
            "button[aria-label*=\"Sonraki video\" i], " +
            "button[aria-label*=\"Next song\" i], " +
            "button[aria-label*=\"Next video\" i], " +
            "button[aria-label*=\"Sonraki\" i], " +
            "button[aria-label*=\"Next\" i], " +
            "button[aria-label*=\"İleri\" i], " +
            "button[aria-label*=\"ileri\" i]"

    private const val PREV_SELECTORS =
        "ytmusic-player-bar tp-yt-paper-icon-button.previous-button, " +
            "ytmusic-player-bar yt-icon-button.previous-button, " +
            "ytmusic-player-bar .previous-button, " +
            ".previous-button.ytmusic-player-bar, " +
            "tp-yt-paper-icon-button.previous-button, " +
            "ytmusic-player-bar button[aria-label*=\"Önceki\" i], " +
            "ytmusic-player-bar button[aria-label*=\"Previous\" i], " +
            "ytmusic-player-bar button[aria-label*=\"Geri\" i], " +
            "ytmusic-player-bar tp-yt-paper-icon-button[title*=\"Önceki\" i], " +
            "ytmusic-player-bar tp-yt-paper-icon-button[title*=\"Previous\" i], " +
            "ytmusic-player-bar tp-yt-paper-icon-button[title*=\"Geri\" i], " +
            ".ytp-prev-button, " +
            "button.player-control-previous-button, " +
            "button[aria-label*=\"Önceki şarkı\" i], " +
            "button[aria-label*=\"Önceki video\" i], " +
            "button[aria-label*=\"Previous song\" i], " +
            "button[aria-label*=\"Previous video\" i], " +
            "button[aria-label*=\"Önceki\" i], " +
            "button[aria-label*=\"önceki\" i], " +
            "button[aria-label*=\"Previous\" i], " +
            "button[aria-label*=\"Geri\" i]"

    const val NEXT = """
        (function() {
            try {
                $PLAYER_HELPERS_JS
                var target = ydGetMedia();
                window.__ydSkipBefore = {
                    key: ydTrackKey(),
                    t: (target && isFinite(target.currentTime)) ? target.currentTime : 0
                };
                var btn = ydFindEnabledDeep('$NEXT_SELECTORS');
                if (btn) {
                    btn.click();
                    return 'btn';
                }
                var player = ydGetPlayer();
                if (player && typeof player.nextVideo === 'function') {
                    player.nextVideo();
                    return 'api';
                }
                if (ydIsYtm()) {
                    ydDispatchKey('j', 'KeyJ', 74, false);
                }
                ydDispatchKey('N', 'KeyN', 78, true);
                if (target && isFinite(target.duration) && target.duration > 5) {
                    target.currentTime = Math.max(0, target.duration - 0.3);
                    return 'seek';
                }
                return 'key';
            } catch (e) {}
            return 'none';
        })();
    """

    const val PREVIOUS = """
        (function() {
            try {
                $PLAYER_HELPERS_JS
                var target = ydGetMedia();
                window.__ydSkipBefore = {
                    key: ydTrackKey(),
                    t: (target && isFinite(target.currentTime)) ? target.currentTime : 0
                };
                var btn = ydFindEnabledDeep('$PREV_SELECTORS');
                if (btn) {
                    // Jump to 0s right before clicking so single tap in car cockpit skips to previous track
                    if (target && isFinite(target.currentTime) && target.currentTime > 1) {
                        try { target.currentTime = 0; } catch (ce) {}
                    }
                    btn.click();
                    return 'btn';
                }
                var player = ydGetPlayer();
                if (player && typeof player.previousVideo === 'function') {
                    player.previousVideo();
                    return 'api';
                }
                if (ydIsYtm()) {
                    ydDispatchKey('k', 'KeyK', 75, false);
                }
                ydDispatchKey('P', 'KeyP', 80, true);
                if (target) { target.currentTime = 0; return 'restart_fallback'; }
                return 'key';
            } catch (e) {}
            return 'none';
        })();
    """

    fun verifyOrFallbackSkipJs(isNext: Boolean): String = """
        (function() {
            try {
                $PLAYER_HELPERS_JS
                var before = window.__ydSkipBefore;
                var target = ydGetMedia();
                var curKey = ydTrackKey();
                var curT = (target && isFinite(target.currentTime)) ? target.currentTime : 0;
                var changed = ${if (isNext) "(curKey !== before.key || curT + 2 < before.t)" else "(curKey !== before.key)"};
                if (before && changed) {
                    return 'changed';
                }
                var player = ydGetPlayer();
                if (${if (isNext) "true" else "false"}) {
                    if (player && typeof player.nextVideo === 'function') {
                        player.nextVideo();
                        return 'fallback_api';
                    }
                    if (ydIsYtm()) { ydDispatchKey('j', 'KeyJ', 74, false); }
                    ydDispatchKey('N', 'KeyN', 78, true);
                    if (target && isFinite(target.duration) && target.duration > 5) {
                        target.currentTime = Math.max(0, target.duration - 0.3);
                        return 'fallback_seek';
                    }
                } else {
                    if (player && typeof player.previousVideo === 'function') {
                        player.previousVideo();
                        return 'fallback_api';
                    }
                    if (ydIsYtm()) { ydDispatchKey('k', 'KeyK', 75, false); }
                    ydDispatchKey('P', 'KeyP', 80, true);
                    if (target) { target.currentTime = 0; return 'fallback_restart'; }
                }
                return 'fallback_key';
            } catch (e) {}
            return 'err';
        })();
    """.trimIndent()

    const val AUTO_PLAY_FIRST_SEARCH_RESULT = """
        (function() {
            try {
                // YouTube Music: click first playable song/top result play button or row
                var ytmPlay = document.querySelector(
                    'ytmusic-card-shelf-renderer ytmusic-play-button-renderer, ' +
                    'ytmusic-responsive-list-item-renderer ytmusic-play-button-renderer, ' +
                    'ytmusic-responsive-list-item-renderer a.yt-simple-endpoint[href*="watch"]'
                );
                if (ytmPlay) { ytmPlay.click(); return 'ytm'; }
                // Mobile / Desktop YouTube: click first video watch link
                var ytVideo = document.querySelector(
                    'ytm-video-with-context-renderer a.media-item-thumbnail-container, ' +
                    'ytm-video-with-context-renderer a[href*="/watch"], ' +
                    'ytd-video-renderer a#thumbnail, ' +
                    'a[href*="/watch?v="]'
                );
                if (ytVideo) { ytVideo.click(); return 'yt'; }
            } catch (e) {}
            return 'none';
        })();
    """

    /**
     * Scrolls the active document AND any inner scrollable SPA container (critical for
     * YouTube Music desktop Polymer layout and m.youtube.com feeds).
     */
    fun scrollByJs(deltaY: Int): String = """
        (function() {
            var d = $deltaY;
            try {
                window.scrollBy(0, d);
                if (document.scrollingElement) {
                    document.scrollingElement.scrollTop += d;
                }
                if (document.documentElement) {
                    document.documentElement.scrollTop += d;
                }
                if (document.body) {
                    document.body.scrollTop += d;
                }
                var selectors = [
                    'ytmusic-app-layout #content',
                    'ytmusic-app-layout',
                    'ytmusic-browse-response',
                    'ytmusic-search-page',
                    'ytm-app',
                    'main',
                    '#content'
                ];
                for (var i = 0; i < selectors.length; i++) {
                    var el = document.querySelector(selectors[i]);
                    if (el && el.scrollHeight > el.clientHeight + 20) {
                        var before = el.scrollTop;
                        el.scrollTop += d;
                        if (el.scrollTop !== before) return 'sel:' + selectors[i];
                    }
                }
                // Fallback: find the largest visible vertically scrollable element
                var best = null;
                var bestArea = 0;
                var all = document.querySelectorAll('div, section, main, article');
                for (var j = 0; j < all.length; j++) {
                    var node = all[j];
                    if (node.scrollHeight <= node.clientHeight + 40) continue;
                    var st = window.getComputedStyle(node);
                    var ov = st.overflowY;
                    if (ov === 'auto' || ov === 'scroll' || ov === 'overlay') {
                        var r = node.getBoundingClientRect();
                        var area = r.width * r.height;
                        if (area > bestArea && r.height > 120) {
                            best = node;
                            bestArea = area;
                        }
                    }
                }
                if (best) {
                    best.scrollTop += d;
                    return 'best';
                }
            } catch (e) {}
            return 'win';
        })();
    """

    const val CLOSE_PLAYER_PAGE = """
        (function() {
            try {
                var layout = document.querySelector('ytmusic-app-layout');
                var isOpen = layout && (layout.hasAttribute('player-page-open') || layout.hasAttribute('player-page-open_'));
                if (!isOpen) return 'closed';
                var btn = document.querySelector(
                    'ytmusic-player-bar .toggle-player-page-button, ' +
                    'tp-yt-paper-icon-button.toggle-player-page-button, ' +
                    'ytmusic-player-bar button[aria-label*="Close player" i], ' +
                    'ytmusic-player-bar button[aria-label*="Oynatıcıyı kapat" i]'
                );
                if (btn) { btn.click(); return 'btn'; }
                var page = document.querySelector('ytmusic-player-page');
                if (page && typeof page.closePlayerPage === 'function') {
                    page.closePlayerPage();
                    return 'fn';
                }
                if (layout) {
                    layout.removeAttribute('player-page-open');
                    layout.removeAttribute('player-page-open_');
                    return 'attr';
                }
            } catch (e) {}
            return 'none';
        })();
    """

    /**
     * Injects idempotent CSS, dynamic zoom scaling, and YouTube Music player-page guards so
     * YouTube & YouTube Music fit cleanly edge-to-edge inside the Android Auto side panel
     * without horizontal clipping, oversized desktop sidebars, or full-screen song takeovers.
     */
    fun fitToPanelJs(isMusic: Boolean, zoom: Float = 1.0f, compact: Boolean = false): String {
        val navH = if (compact) "48px" else "56px"
        val playerH = if (compact) "56px" else "64px"
        val musicCss = if (isMusic) {
            """
            ytmusic-mealbar-promo-renderer,
            ytmusic-promo-banner-renderer,
            ytmusic-upsell-dialog-renderer,
            ytmusic-nav-bar ytmusic-cast-button,
            ytmusic-nav-bar #right-content .cast-button,
            ytmusic-nav-bar #right-content tp-yt-paper-icon-button[aria-label*="Cast" i] {
                display: none !important;
            }
            ytmusic-app, ytmusic-app-layout {
                --ytmusic-guide-width: 0px !important;
                --ytmusic-mini-guide-width: 0px !important;
            }
            ytmusic-nav-bar {
                background: #030303 !important;
            }
            ytmusic-app-layout,
            ytmusic-app-layout > #content,
            #browse-page,
            ytmusic-browse-response {
                max-height: none !important;
                height: auto !important;
                overflow-y: visible !important;
            }
            ytmusic-player-bar .middle-controls {
                min-width: 0 !important;
                overflow: hidden !important;
            }
            /* Keep player page strictly inside the frame below top nav & above player bar */
            ytmusic-player-page {
                position: fixed !important;
                top: $navH !important;
                bottom: $playerH !important;
                left: 0 !important;
                right: 0 !important;
                width: 100% !important;
                height: auto !important;
                max-height: none !important;
                padding: 8px 10px !important;
                margin: 0 !important;
                overflow-y: auto !important;
                overflow-x: hidden !important;
                z-index: 90 !important;
                box-sizing: border-box !important;
            }
            ytmusic-player-page .content.ytmusic-player-page {
                display: flex !important;
                flex-direction: row !important;
                gap: 10px !important;
                padding: 0 !important;
                margin: 0 !important;
                width: 100% !important;
                min-height: 0 !important;
                align-items: stretch !important;
            }
            ytmusic-player-page .main-panel {
                flex: 0 0 40% !important;
                max-width: 40% !important;
                min-width: 0 !important;
                padding: 0 !important;
                margin: 0 !important;
                display: flex !important;
                align-items: center !important;
                justify-content: center !important;
            }
            ytmusic-player-page #player,
            ytmusic-player-page ytmusic-player {
                width: 100% !important;
                max-width: 100% !important;
                aspect-ratio: 16 / 9 !important;
            }
            ytmusic-player-page #song-image,
            ytmusic-player-page .song-media-controls {
                max-width: 100% !important;
                max-height: 100% !important;
            }
            ytmusic-player-page .side-panel {
                flex: 1 1 60% !important;
                max-width: 60% !important;
                min-width: 0 !important;
                margin: 0 !important;
                padding: 0 !important;
                overflow-y: auto !important;
            }
            ytmusic-player video,
            #movie_player video {
                visibility: visible !important;
                opacity: 1 !important;
                object-fit: contain !important;
                background: #000 !important;
            }
            """
        } else {
            """
            ytm-mealbar-promo-renderer, ytm-promoted-sparkles-web-renderer,
            ytm-statement-banner-renderer, ytm-companion-ad-renderer,
            .open-in-app-banner, ytm-smart-banner-renderer {
                display: none !important;
            }
            ytm-pivot-bar-renderer {
                height: ${if (compact) "40px" else "46px"} !important;
            }
            ytm-mobile-topbar-renderer {
                height: ${if (compact) "42px" else "48px"} !important;
            }
            .player-container, .html5-video-player, video {
                visibility: visible !important;
                opacity: 1 !important;
                max-width: 100% !important;
            }
            """
        }
        val escapedCss = (
            """
            html, body {
                background-color: #030303 !important;
                margin: 0 !important;
                padding: 0 !important;
            }
            """ + musicCss
            ).replace("\n", " ").replace("'", "\\'")
        val musicGuardJs = if (isMusic) {
            """
            if (!window.__ydYtmPlayerGuardBound) {
                window.__ydYtmPlayerGuardBound = true;
                document.addEventListener('click', function(e) {
                    try {
                        var t = e.target;
                        if (!t || !t.closest) return;
                        var navTap = t.closest('ytmusic-nav-bar ytmusic-pivot-bar-item-renderer, ytmusic-nav-bar #left-content a, ytmusic-nav-bar .home-button');
                        if (navTap) {
                            var layout = document.querySelector('ytmusic-app-layout');
                            var isOpen = layout && (layout.hasAttribute('player-page-open') || layout.hasAttribute('player-page-open_'));
                            if (isOpen) {
                                var closeBtn = document.querySelector('ytmusic-player-bar .toggle-player-page-button, tp-yt-paper-icon-button.toggle-player-page-button');
                                if (closeBtn) { closeBtn.click(); }
                                else {
                                    layout.removeAttribute('player-page-open');
                                    layout.removeAttribute('player-page-open_');
                                }
                            }
                            return;
                        }
                        var bar = t.closest('ytmusic-player-bar');
                        if (!bar) return;
                        var isControl = t.closest(
                            '.left-controls, .right-controls, .toggle-player-page-button, ' +
                            'button, tp-yt-paper-icon-button, tp-yt-paper-slider, #progress-bar, ' +
                            'ytmusic-like-button-renderer, ytmusic-menu-renderer'
                        );
                        if (!isControl) {
                            e.stopPropagation();
                            e.preventDefault();
                        }
                    } catch (err) {}
                }, true);
            }
            """
        } else {
            ""
        }
        return """
            (function() {
                try {
                    var id = 'yd-auto-fit-style';
                    var st = document.getElementById(id);
                    var created = false;
                    if (!st) {
                        st = document.createElement('style');
                        st.id = id;
                        (document.head || document.documentElement).appendChild(st);
                        created = true;
                    }
                    var css = '$escapedCss';
                    var changed = created || st.textContent !== css;
                    if (changed) { st.textContent = css; }
                    if (document.documentElement) {
                        if (document.documentElement.style.zoom) {
                            document.documentElement.style.zoom = '';
                        }
                        if (document.documentElement.style.overflowX) {
                            document.documentElement.style.overflowX = '';
                        }
                    }
                    if (document.body && document.body.style.overflowX) {
                        document.body.style.overflowX = '';
                    }
                    var vids = document.querySelectorAll('video');
                    for (var i = 0; i < vids.length; i++) {
                        if (!vids[i].hasAttribute('playsinline')) {
                            vids[i].setAttribute('playsinline', '');
                            vids[i].setAttribute('webkit-playsinline', '');
                        }
                    }
                    if (changed) {
                        window.dispatchEvent(new Event('resize'));
                    }
                    $musicGuardJs
                } catch (e) {}
            })();
        """.trimIndent()
    }

    const val INPUT_TRACKER_BIND = """
        (function() {
            try {
                if (window.__ydInputTrackerBound) return 'already';
                window.__ydInputTrackerBound = true;
                var ignoredTypes = {
                    'button': 1, 'checkbox': 1, 'color': 1, 'file': 1,
                    'hidden': 1, 'image': 1, 'radio': 1, 'range': 1,
                    'reset': 1, 'submit': 1
                };
                function findEditable(target, path) {
                    var candidates = [];
                    if (path && path.length) {
                        for (var i = 0; i < path.length; i++) candidates.push(path[i]);
                    }
                    var cur = target;
                    while (cur) {
                        candidates.push(cur);
                        cur = cur.parentNode || cur.host || null;
                    }
                    for (var j = 0; j < candidates.length; j++) {
                        var el = candidates[j];
                        if (!el || el.nodeType !== 1) continue;
                        var tag = (el.tagName || '').toLowerCase();
                        if (tag === 'input') {
                            var tp = (el.getAttribute('type') || 'text').toLowerCase();
                            if (!ignoredTypes[tp] && !el.disabled && !el.readOnly) return el;
                        } else if (tag === 'textarea') {
                            if (!el.disabled && !el.readOnly) return el;
                        } else if (el.isContentEditable) {
                            return el;
                        }
                    }
                    return null;
                }
                function notifyEditable(el) {
                    if (!el) return;
                    window.__ydActiveInput = el;
                    var tag = (el.tagName || '').toLowerCase();
                    var tp = tag === 'input' ? (el.getAttribute('type') || 'text').toLowerCase() : (tag === 'textarea' ? 'textarea' : 'text');
                    var val = el.isContentEditable ? (el.innerText || '') : (el.value || '');
                    var ph = el.getAttribute('placeholder') || el.getAttribute('aria-label') || '';
                    if (window.YolDostuKeyboard && typeof window.YolDostuKeyboard.onInputFocused === 'function') {
                        window.YolDostuKeyboard.onInputFocused(String(val), String(tp), String(ph));
                    }
                }
                document.addEventListener('focusin', function(e) {
                    var path = typeof e.composedPath === 'function' ? e.composedPath() : null;
                    var el = findEditable(e.target, path);
                    if (el) notifyEditable(el);
                }, true);
                document.addEventListener('click', function(e) {
                    var path = typeof e.composedPath === 'function' ? e.composedPath() : null;
                    var el = findEditable(e.target, path);
                    if (el) {
                        notifyEditable(el);
                        return;
                    }
                    var t = e.target;
                    if (t && t.closest) {
                        var searchTrigger = t.closest(
                            'ytmusic-search-box, button[aria-label*="Search" i], button[aria-label*="Ara" i], ' +
                            '.topbar-menu-button-avatar-button, .icon-button.topbar-menu-button-avatar-button'
                        );
                        if (searchTrigger) {
                            setTimeout(function() {
                                var active = document.activeElement;
                                if (active && active.shadowRoot && active.shadowRoot.activeElement) {
                                    active = active.shadowRoot.activeElement;
                                }
                                var found = findEditable(active, null) ||
                                    document.querySelector('ytmusic-search-box input, input[name="search_query"], input[type="search"]');
                                if (found) notifyEditable(found);
                            }, 160);
                        }
                    }
                }, true);
                return 'bound';
            } catch (err) {
                return 'err';
            }
        })();
    """

    const val BLUR_ACTIVE_INPUT = """
        (function() {
            try {
                if (window.__ydActiveInput && typeof window.__ydActiveInput.blur === 'function') {
                    window.__ydActiveInput.blur();
                }
                if (document.activeElement && typeof document.activeElement.blur === 'function') {
                    document.activeElement.blur();
                }
            } catch (err) {}
        })();
    """

    fun setInputValueJs(value: String, submit: Boolean): String {
        val quoted = org.json.JSONObject.quote(value)
        val submitFlag = if (submit) "true" else "false"
        return """
            (function() {
                try {
                    var val = $quoted;
                    var doSubmit = $submitFlag;
                    var el = window.__ydActiveInput;
                    if (!el || !document.contains(el)) {
                        el = document.activeElement;
                        if (el && el.shadowRoot && el.shadowRoot.activeElement) {
                            el = el.shadowRoot.activeElement;
                        }
                    }
                    var tag = el ? (el.tagName || '').toLowerCase() : '';
                    var isEditable = el && (tag === 'input' || tag === 'textarea' || el.isContentEditable);
                    if (!isEditable) {
                        el = document.querySelector(
                            'ytmusic-search-box input, input[name="search_query"], input[type="search"], ' +
                            'input[type="email"], input[type="password"], input[type="text"], textarea'
                        );
                    }
                    if (!el) return 'none';
                    window.__ydActiveInput = el;
                    tag = (el.tagName || '').toLowerCase();
                    if (el.isContentEditable) {
                        el.focus();
                        el.innerText = val;
                    } else {
                        var proto = tag === 'textarea' ? window.HTMLTextAreaElement.prototype : window.HTMLInputElement.prototype;
                        var setter = Object.getOwnPropertyDescriptor(proto, 'value');
                        if (setter && setter.set) {
                            setter.set.call(el, val);
                        } else {
                            el.value = val;
                        }
                    }
                    el.dispatchEvent(new Event('input', { bubbles: true, composed: true }));
                    el.dispatchEvent(new Event('change', { bubbles: true, composed: true }));
                    if (doSubmit) {
                        var down = new KeyboardEvent('keydown', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true, composed: true });
                        var press = new KeyboardEvent('keypress', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true, composed: true });
                        var up = new KeyboardEvent('keyup', { key: 'Enter', code: 'Enter', keyCode: 13, which: 13, bubbles: true, cancelable: true, composed: true });
                        el.dispatchEvent(down);
                        el.dispatchEvent(press);
                        el.dispatchEvent(up);
                        var form = el.form || (el.closest ? el.closest('form') : null);
                        if (form) {
                            if (typeof form.requestSubmit === 'function') {
                                form.requestSubmit();
                            } else if (typeof form.submit === 'function') {
                                form.submit();
                            }
                        } else {
                            var searchBtn = document.querySelector(
                                'ytmusic-search-box tp-yt-paper-icon-button.search-icon, ' +
                                'button.searchbox-search-button, #search-icon-legacy, ' +
                                'button[type="submit"], button[aria-label*="Search" i], button[aria-label*="Ara" i]'
                            );
                            if (searchBtn) searchBtn.click();
                        }
                    }
                    return 'ok';
                } catch (err) {
                    return 'err';
                }
            })();
        """.trimIndent()
    }

    fun jsForAction(action: WebMediaAction): String = when (action) {
        WebMediaAction.PLAY_PAUSE -> PLAY_PAUSE
        WebMediaAction.PLAY -> PLAY_ONLY
        WebMediaAction.PAUSE -> PAUSE_ONLY
        WebMediaAction.NEXT -> NEXT
        WebMediaAction.PREVIOUS -> PREVIOUS
    }

    /**
     * Parses raw JS evaluateJavascript return string:
     * - Extended 5-part format: "\"1|180|342|https://...|Song Name\""
     * - Legacy 4-part format: "\"1|180|342|Song Name\""
     * - Legacy 2-part format: "\"1|Song Name\""
     */
    fun parsePollDetails(rawResult: String?): PollMediaDetails? {
        if (rawResult.isNullOrBlank() || rawResult == "null") return null
        val unquoted = rawResult
            .removeSurrounding("\"")
            .replace("\\\"", "\"")
            .replace("\\n", " ")
            .replace("\\u003C", "<")
            .replace("\\u003E", ">")
            .replace("\\/", "/")
            .replace("\\\\", "\\")
        val sep1 = unquoted.indexOf('|')
        if (sep1 < 0) return null
        val playing = unquoted.substring(0, sep1) == "1"
        val rest = unquoted.substring(sep1 + 1)
        val sep2 = rest.indexOf('|')
        val sep3 = if (sep2 >= 0) rest.indexOf('|', sep2 + 1) else -1
        if (sep2 >= 0 && sep3 >= 0) {
            val posSec = rest.substring(0, sep2).toLongOrNull()
            val durSec = rest.substring(sep2 + 1, sep3).toLongOrNull()
            if (posSec != null && durSec != null) {
                val afterDur = rest.substring(sep3 + 1)
                val sep4 = afterDur.indexOf('|')
                val (artUrl, title) = if (sep4 >= 0) {
                    val candidateArt = afterDur.substring(0, sep4).trim()
                    if (candidateArt.isEmpty() || candidateArt.startsWith("http")) {
                        candidateArt to afterDur.substring(sep4 + 1).trim()
                    } else {
                        "" to afterDur.trim()
                    }
                } else {
                    "" to afterDur.trim()
                }
                return PollMediaDetails(
                    isPlaying = playing,
                    title = title,
                    positionMs = posSec.coerceAtLeast(0L) * 1000L,
                    durationMs = durSec.coerceAtLeast(0L) * 1000L,
                    artworkUrl = artUrl
                )
            }
        }
        return PollMediaDetails(
            isPlaying = playing,
            title = rest.trim(),
            positionMs = -1L,
            durationMs = -1L
        )
    }

    /**
     * Parses raw JS evaluateJavascript return string into (isPlaying, title).
     */
    fun parsePollResult(rawResult: String?): Pair<Boolean, String>? {
        val details = parsePollDetails(rawResult) ?: return null
        return details.isPlaying to details.title
    }
}
