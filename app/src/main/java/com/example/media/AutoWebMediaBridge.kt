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
        val navH = if (compact) "44px" else "52px"
        val playerH = if (compact) "52px" else "58px"
        val cardWidth = if (compact) "clamp(112px, 31vw, 152px)" else "clamp(138px, 22vw, 188px)"
        val shelfRowWidth = if (compact) "min(88vw, 340px)" else "min(86vw, 440px)"
        val musicCss = if (isMusic) {
            """
            #guide-wrapper, #guide, #mini-guide, #mini-guide-background,
            ytmusic-guide-renderer, tp-yt-app-drawer,
            ytmusic-mealbar-promo-renderer, ytmusic-promo-banner-renderer,
            ytmusic-upsell-dialog-renderer,
            ytmusic-nav-bar #left-content #guide-button,
            ytmusic-nav-bar ytmusic-cast-button,
            ytmusic-nav-bar #right-content ytmusic-settings-button,
            ytmusic-nav-bar #right-content .cast-button,
            ytmusic-nav-bar #right-content tp-yt-paper-icon-button[aria-label*="Cast" i],
            ytmusic-carousel-shelf-renderer .previous-items-button,
            ytmusic-carousel-shelf-renderer .next-items-button,
            ytmusic-chip-cloud-renderer .right-arrow,
            ytmusic-chip-cloud-renderer .left-arrow {
                display: none !important;
                width: 0 !important;
                max-width: 0 !important;
                visibility: hidden !important;
            }
            ${if (compact) """
            ytmusic-player-bar #right-controls .volume-slider,
            ytmusic-player-bar #right-controls ytmusic-cast-button,
            ytmusic-player-bar #right-controls .right-controls-buttons .expand-button,
            ytmusic-player-bar #right-controls .right-controls-buttons tp-yt-paper-icon-button.volume,
            ytmusic-player-bar .middle-controls-buttons,
            ytmusic-player-bar .time-info {
                display: none !important;
            }
            """ else ""}
            html, body, ytmusic-app, ytmusic-app-layout {
                --ytmusic-guide-width: 0px !important;
                --ytmusic-mini-guide-width: 0px !important;
                --ytmusic-scrollbar-width: 0px !important;
                --ytmusic-content-width: 100% !important;
                --ytmusic-nav-bar-height: $navH !important;
                --ytmusic-player-bar-height: $playerH !important;
                --ytmusic-player-page-content-gap: 10px !important;
                --ytmusic-player-page-horizontal-padding: 10px !important;
                --ytmusic-player-page-vertical-padding: 6px !important;
                --ytmusic-responsive-padding: 8px !important;
                padding-left: 0 !important;
                padding-right: 0 !important;
                margin-left: 0 !important;
                margin-right: 0 !important;
                width: 100% !important;
                max-width: 100vw !important;
                min-width: 0 !important;
                box-sizing: border-box !important;
                overflow-x: hidden !important;
            }
            ytmusic-app-layout > #content,
            ytmusic-app-layout[is-bauhaus-sidenav-enabled] > #content,
            ytmusic-app-layout[guide-persistent-and-visible] > #content {
                margin-left: 0 !important;
                padding-left: 0 !important;
            }
            ytmusic-nav-bar {
                position: fixed !important;
                top: 0 !important;
                left: 0 !important;
                right: 0 !important;
                height: $navH !important;
                width: 100% !important;
                max-width: 100vw !important;
                padding: 0 8px !important;
                display: flex !important;
                align-items: center !important;
                box-sizing: border-box !important;
                overflow: hidden !important;
                z-index: 120 !important;
            }
            ytmusic-nav-bar #left-content {
                flex: 0 0 auto !important;
                min-width: 0 !important;
                margin-right: 6px !important;
            }
            ytmusic-nav-bar #left-content .logo,
            ytmusic-nav-bar #left-content img {
                height: ${if (compact) "20px" else "24px"} !important;
                width: auto !important;
            }
            ytmusic-nav-bar #center-content {
                margin-left: 0 !important;
                margin-right: 4px !important;
                padding: 0 !important;
                min-width: 0 !important;
                max-width: 100% !important;
                flex: 1 1 auto !important;
                display: flex !important;
                align-items: center !important;
                overflow-x: auto !important;
                overflow-y: hidden !important;
                scrollbar-width: none !important;
            }
            ytmusic-nav-bar #center-content::-webkit-scrollbar {
                display: none !important;
            }
            ytmusic-pivot-bar-renderer {
                display: flex !important;
                flex-wrap: nowrap !important;
                gap: 4px !important;
                min-width: 0 !important;
            }
            ytmusic-pivot-bar-item-renderer {
                padding: 0 ${if (compact) "6px" else "10px"} !important;
                font-size: ${if (compact) "13px" else "14px"} !important;
                white-space: nowrap !important;
                flex: 0 0 auto !important;
            }
            ytmusic-search-box {
                min-width: 0 !important;
                max-width: ${if (compact) "160px" else "280px"} !important;
                width: auto !important;
                flex: 1 1 auto !important;
                margin: 0 !important;
            }
            ytmusic-nav-bar #right-content {
                flex: 0 0 auto !important;
                min-width: 0 !important;
                margin-left: 4px !important;
            }
            ytmusic-app-layout > #content,
            #browse-page,
            #search-page,
            ytmusic-browse-response,
            ytmusic-search-page,
            ytmusic-section-list-renderer,
            ytmusic-browse-response #contents,
            ytmusic-browse-response #header,
            ytmusic-search-page #contents {
                padding-left: ${if (compact) "6px" else "10px"} !important;
                padding-right: ${if (compact) "6px" else "10px"} !important;
                margin-left: 0 !important;
                margin-right: 0 !important;
                max-width: 100vw !important;
                width: 100% !important;
                min-width: 0 !important;
                box-sizing: border-box !important;
            }
            ytmusic-app-layout > #content {
                padding-top: $navH !important;
                padding-bottom: calc($playerH + 8px) !important;
            }
            ytmusic-carousel-shelf-renderer,
            ytmusic-carousel-renderer,
            ytmusic-shelf-renderer,
            ytmusic-grid-renderer,
            ytmusic-chip-cloud-renderer {
                margin: 8px 0 !important;
                padding: 0 !important;
                max-width: 100% !important;
                width: 100% !important;
                min-width: 0 !important;
                box-sizing: border-box !important;
            }
            ytmusic-chip-cloud-renderer #chips,
            ytmusic-carousel-renderer #items-wrapper {
                max-width: 100% !important;
                width: 100% !important;
                overflow-x: auto !important;
                overflow-y: hidden !important;
                -webkit-overflow-scrolling: touch !important;
                scrollbar-width: none !important;
            }
            ytmusic-chip-cloud-renderer #chips::-webkit-scrollbar,
            ytmusic-carousel-renderer #items-wrapper::-webkit-scrollbar {
                display: none !important;
            }
            ytmusic-carousel-shelf-basic-header-renderer {
                padding: 4px 0 6px 0 !important;
                margin: 0 !important;
                max-width: 100% !important;
            }
            ytmusic-carousel-shelf-basic-header-renderer h2,
            ytmusic-carousel-shelf-basic-header-renderer .title {
                font-size: ${if (compact) "16px" else "19px"} !important;
                line-height: 22px !important;
            }
            ytmusic-two-row-item-renderer {
                width: $cardWidth !important;
                min-width: $cardWidth !important;
                max-width: $cardWidth !important;
                flex: 0 0 auto !important;
            }
            ytmusic-two-row-item-renderer .title {
                font-size: ${if (compact) "13px" else "14px"} !important;
                line-height: 17px !important;
            }
            ytmusic-two-row-item-renderer .subtitle {
                font-size: ${if (compact) "11px" else "12px"} !important;
                line-height: 15px !important;
            }
            ytmusic-responsive-list-item-renderer,
            ytmusic-responsive-list-item-renderer.ytmusic-carousel {
                padding: 4px 6px !important;
                min-height: 48px !important;
                max-width: $shelfRowWidth !important;
                width: 100% !important;
                box-sizing: border-box !important;
            }
            ytmusic-player-bar {
                position: fixed !important;
                left: 0 !important;
                right: 0 !important;
                bottom: 0 !important;
                width: 100% !important;
                max-width: 100vw !important;
                height: $playerH !important;
                padding: 0 6px !important;
                box-sizing: border-box !important;
                z-index: 120 !important;
            }
            ytmusic-player-bar .middle-controls {
                min-width: 0 !important;
                flex: 1 1 auto !important;
                overflow: hidden !important;
            }
            ytmusic-player-bar .middle-controls .content-info-wrapper {
                cursor: default !important;
                min-width: 0 !important;
                max-width: 100% !important;
            }
            ytmusic-player-bar .left-controls {
                flex: 0 0 auto !important;
            }
            ytmusic-player-bar .right-controls {
                flex: 0 0 auto !important;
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
                width: 100% !important;
                max-width: 100% !important;
                overflow-x: hidden !important;
                background-color: #070B10 !important;
                margin: 0 !important;
                padding: 0 !important;
            }
            ::-webkit-scrollbar {
                width: 6px !important;
                height: 0px !important;
            }
            ::-webkit-scrollbar-thumb {
                background: rgba(56, 217, 255, 0.45) !important;
                border-radius: 99px !important;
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
                    var desiredMeta = 'width=device-width, initial-scale=1.0, maximum-scale=1.0, user-scalable=no';
                    var meta = document.querySelector('meta[name="viewport"]');
                    if (!meta && document.head) {
                        meta = document.createElement('meta');
                        meta.name = 'viewport';
                        document.head.appendChild(meta);
                    }
                    if (meta && meta.getAttribute('content') !== desiredMeta) {
                        meta.setAttribute('content', desiredMeta);
                    }
                    var id = 'yd-auto-fit-style';
                    var st = document.getElementById(id);
                    if (!st) {
                        st = document.createElement('style');
                        st.id = id;
                        (document.head || document.documentElement).appendChild(st);
                    }
                    var css = '$escapedCss';
                    if (st.textContent !== css) { st.textContent = css; }
                    if (document.documentElement) {
                        if (document.documentElement.style.zoom !== '1') {
                            document.documentElement.style.zoom = '1';
                        }
                        if (document.documentElement.style.overflowX !== 'hidden') {
                            document.documentElement.style.overflowX = 'hidden';
                        }
                    }
                    var vids = document.querySelectorAll('video');
                    for (var i = 0; i < vids.length; i++) {
                        if (!vids[i].hasAttribute('playsinline')) {
                            vids[i].setAttribute('playsinline', '');
                            vids[i].setAttribute('webkit-playsinline', '');
                        }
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
