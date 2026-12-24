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
    val url: String = ""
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
    var isBrowserSlotVisible: Boolean = false

    val isWebActive: Boolean
        get() = _state.value.target == ActiveMediaTarget.WEB_BROWSER

    fun registerHandlers(
        ownerToken: Any,
        onAction: (WebMediaAction) -> Unit,
        onPauseOnly: () -> Unit
    ) {
        handlerOwnerToken = ownerToken
        actionHandler = onAction
        pauseOnlyHandler = onPauseOnly
    }

    fun clearHandlers(ownerToken: Any) {
        if (handlerOwnerToken === ownerToken) {
            handlerOwnerToken = null
            actionHandler = null
            pauseOnlyHandler = null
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
        hasLoadedSession: Boolean = true
    ) {
        val prev = _state.value
        val cleanedTitle = title.trim()
        val becamePlaying = !prev.isPlaying && isPlaying
        val nextTarget = if (isPlaying) {
            ActiveMediaTarget.WEB_BROWSER
        } else {
            prev.target
        }

        if (becamePlaying) {
            _pauseRadioRequests.tryEmit(Unit)
        }

        val updated = prev.copy(
            target = nextTarget,
            isMusic = isMusic,
            isPlaying = isPlaying,
            hasLoadedSession = hasLoadedSession,
            title = if (cleanedTitle.isNotBlank()) cleanedTitle else prev.title,
            url = url.ifBlank { prev.url }
        )
        if (updated != prev) {
            _state.value = updated
        }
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
                _state.update { it.copy(target = ActiveMediaTarget.WEB_BROWSER, isPlaying = true) }
            }
            WebMediaAction.PAUSE -> {
                _state.update { it.copy(isPlaying = false) }
            }
            WebMediaAction.PLAY_PAUSE -> {
                val willPlay = !_state.value.isPlaying
                if (willPlay) {
                    _pauseRadioRequests.tryEmit(Unit)
                    _state.update { it.copy(target = ActiveMediaTarget.WEB_BROWSER, isPlaying = true) }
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
                var playing = media.some(function(el) {
                    return !el.paused && !el.ended && el.readyState >= 2;
                });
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
                return (playing ? '1' : '0') + '|' + title;
            } catch (e) {
                return '0|';
            }
        })();
    """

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

    const val NEXT = """
        (function() {
            try {
                function dispatchShiftKey(key, code, keyCode) {
                    var ev = new KeyboardEvent('keydown', {
                        key: key,
                        code: code,
                        keyCode: keyCode,
                        which: keyCode,
                        shiftKey: true,
                        bubbles: true,
                        cancelable: true
                    });
                    document.dispatchEvent(ev);
                    if (document.activeElement) document.activeElement.dispatchEvent(ev);
                }
                function findDeep(selector) {
                    var found = document.querySelector(selector);
                    if (found) return found;
                    var all = document.querySelectorAll('*');
                    for (var i = 0; i < all.length; i++) {
                        if (all[i].shadowRoot) {
                            var inner = all[i].shadowRoot.querySelector(selector);
                            if (inner) return inner;
                        }
                    }
                    return null;
                }
                var selector =
                    'ytmusic-player-bar .next-button, ' +
                    '.next-button.ytmusic-player-bar, ' +
                    'tp-yt-paper-icon-button.next-button, ' +
                    'ytmusic-player-bar button[aria-label*="Next" i], ' +
                    'ytmusic-player-bar button[aria-label*="Sonraki" i], ' +
                    'ytmusic-player-bar tp-yt-paper-icon-button[title*="Next" i], ' +
                    'ytmusic-player-bar tp-yt-paper-icon-button[title*="Sonraki" i], ' +
                    '.ytp-next-button, ' +
                    'button.player-control-next-button, ' +
                    'button[aria-label*="Next song" i], ' +
                    'button[aria-label*="Next video" i], ' +
                    'button[aria-label*="Sonraki şarkı" i], ' +
                    'button[aria-label*="Sonraki video" i], ' +
                    'button[aria-label*="Next" i], ' +
                    'button[aria-label*="Sonraki" i], ' +
                    'button[aria-label*="İleri" i], ' +
                    'a.next-button';
                var btn = findDeep(selector);
                if (btn && !btn.disabled && btn.getAttribute('aria-disabled') !== 'true') {
                    btn.click();
                    return 'btn';
                }
                // Try Shift+N shortcut used by YouTube & YouTube Music web apps
                dispatchShiftKey('N', 'KeyN', 78);
                var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
                var target = media.find(function(el) { return !el.paused; }) || media[0];
                if (target && isFinite(target.duration) && target.duration > 1) {
                    target.currentTime = Math.max(0, target.duration - 0.3);
                    return 'seek';
                }
            } catch (e) {}
            return 'none';
        })();
    """

    const val PREVIOUS = """
        (function() {
            try {
                function dispatchShiftKey(key, code, keyCode) {
                    var ev = new KeyboardEvent('keydown', {
                        key: key,
                        code: code,
                        keyCode: keyCode,
                        which: keyCode,
                        shiftKey: true,
                        bubbles: true,
                        cancelable: true
                    });
                    document.dispatchEvent(ev);
                    if (document.activeElement) document.activeElement.dispatchEvent(ev);
                }
                function findDeep(selector) {
                    var found = document.querySelector(selector);
                    if (found) return found;
                    var all = document.querySelectorAll('*');
                    for (var i = 0; i < all.length; i++) {
                        if (all[i].shadowRoot) {
                            var inner = all[i].shadowRoot.querySelector(selector);
                            if (inner) return inner;
                        }
                    }
                    return null;
                }
                var media = Array.prototype.slice.call(document.querySelectorAll('video, audio'));
                var target = media.find(function(el) { return !el.paused; }) || media[0];
                if (target && target.currentTime > 4) {
                    target.currentTime = 0;
                    return 'restart';
                }
                var selector =
                    'ytmusic-player-bar .previous-button, ' +
                    '.previous-button.ytmusic-player-bar, ' +
                    'tp-yt-paper-icon-button.previous-button, ' +
                    'ytmusic-player-bar button[aria-label*="Previous" i], ' +
                    'ytmusic-player-bar button[aria-label*="Önceki" i], ' +
                    'ytmusic-player-bar tp-yt-paper-icon-button[title*="Previous" i], ' +
                    'ytmusic-player-bar tp-yt-paper-icon-button[title*="Önceki" i], ' +
                    '.ytp-prev-button, ' +
                    'button.player-control-previous-button, ' +
                    'button[aria-label*="Previous song" i], ' +
                    'button[aria-label*="Previous video" i], ' +
                    'button[aria-label*="Önceki şarkı" i], ' +
                    'button[aria-label*="Önceki video" i], ' +
                    'button[aria-label*="Previous" i], ' +
                    'button[aria-label*="Önceki" i], ' +
                    'button[aria-label*="Geri" i], ' +
                    'a.previous-button';
                var btn = findDeep(selector);
                if (btn && !btn.disabled && btn.getAttribute('aria-disabled') !== 'true') {
                    btn.click();
                    return 'btn';
                }
                dispatchShiftKey('P', 'KeyP', 80);
                if (target) { target.currentTime = 0; return 'restart_fallback'; }
            } catch (e) {}
            return 'none';
        })();
    """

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

    fun jsForAction(action: WebMediaAction): String = when (action) {
        WebMediaAction.PLAY_PAUSE -> PLAY_PAUSE
        WebMediaAction.PLAY -> PLAY_ONLY
        WebMediaAction.PAUSE -> PAUSE_ONLY
        WebMediaAction.NEXT -> NEXT
        WebMediaAction.PREVIOUS -> PREVIOUS
    }

    /**
     * Parses raw JS evaluateJavascript return string (e.g. "\"1|Song Name\"") into (isPlaying, title).
     */
    fun parsePollResult(rawResult: String?): Pair<Boolean, String>? {
        if (rawResult.isNullOrBlank() || rawResult == "null") return null
        val unquoted = rawResult
            .removeSurrounding("\"")
            .replace("\\\"", "\"")
            .replace("\\n", " ")
            .replace("\\u003C", "<")
            .replace("\\u003E", ">")
            .replace("\\/", "/")
            .replace("\\\\", "\\")
        val sep = unquoted.indexOf('|')
        if (sep < 0) return null
        val playing = unquoted.substring(0, sep) == "1"
        val title = unquoted.substring(sep + 1).trim()
        return playing to title
    }
}
