package com.example.location

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Calendar
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.atomic.AtomicInteger
import kotlin.random.Random

enum class RoadCondition {
    TRAFFIC_STOP_AND_GO,
    STEEP_CLIMB,
    STEEP_DESCENT,
    SMOOTH_CRUISE,
    NIGHT_DRIVE
}

enum class VoiceTtsStatus {
    INITIALIZING,
    READY_TR,
    READY_FALLBACK,
    UNAVAILABLE
}

class VoiceAlertManager(context: Context) {

    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private val audioManager = appContext.getSystemService(Context.AUDIO_SERVICE) as? AudioManager
    private val phraseHistoryPrefs = appContext.getSharedPreferences(PREFS_PHRASE_HISTORY, Context.MODE_PRIVATE)
    private val guidanceAudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var audioFocusRequest: AudioFocusRequest? = null
    // Track exact utterance IDs so a flushed/stopped previous utterance never cancels ducking for the new one.
    private val activeUtteranceIds = ConcurrentHashMap.newKeySet<String>()
    private var hasAudioFocus: Boolean = false
    private var pendingSpeakRunnable: Runnable? = null
    private var pendingUnduckRunnable: Runnable? = null
    private var duckWatchdogRunnable: Runnable? = null

    private val initLock = Any()
    @Volatile
    private var tts: TextToSpeech? = null
    @Volatile
    private var isInitializing: Boolean = false
    @Volatile
    private var isReady: Boolean = false
    @Volatile
    private var lastInitAttemptMillis: Long = 0L
    @Volatile
    private var isShutdown: Boolean = false

    @Volatile
    var isEnabled: Boolean = true
    @Volatile
    var isSpeedLimitAlertEnabled: Boolean = true
    @Volatile
    var isWittyModeEnabled: Boolean = true
    @Volatile
    var driverName: String = ""
    @Volatile
    var welcomeMessage: String = ""
    @Volatile
    private var pendingWelcomeParts: List<String>? = null
    @Volatile
    private var pendingPriorityParts: List<String>? = null
    @Volatile
    private var hasSpokenSessionWelcome: Boolean = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    /**
     * Turns true immediately before TTS begins (allowing Radio/TV/WebView to silence
     * with a short lead window) and stays true briefly after speech finishes so music
     * never overlaps the first or last syllable.
     */
    private val _duckingActive = MutableStateFlow(false)
    val duckingActive: StateFlow<Boolean> = _duckingActive.asStateFlow()

    private val _ttsStatus = MutableStateFlow(VoiceTtsStatus.INITIALIZING)
    val ttsStatus: StateFlow<VoiceTtsStatus> = _ttsStatus.asStateFlow()

    private val _lastRemark = MutableStateFlow<String?>(null)
    val lastRemark: StateFlow<String?> = _lastRemark.asStateFlow()

    private var lastSpeedAlertMillis: Long = 0L
    private var lastWeatherAlertMillis: Long = 0L
    private var lastTripAlertMillis: Long = 0L
    private var lastAnyRoadMoodMillis: Long = 0L
    private val lastConditionMillis = ConcurrentHashMap<RoadCondition, Long>()
    private val utteranceCounter = AtomicInteger(0)

    init {
        ensureInitialized(force = true)
    }

    private fun ensureInitialized(force: Boolean = false) {
        if (isShutdown) return
        val now = System.currentTimeMillis()
        synchronized(initLock) {
            if (isReady && tts != null) return
            if (isInitializing) return
            if (!force && now - lastInitAttemptMillis < INIT_RETRY_COOLDOWN_MS) return
            isInitializing = true
            lastInitAttemptMillis = now
            _ttsStatus.value = VoiceTtsStatus.INITIALIZING
        }

        mainHandler.post {
            if (isShutdown) {
                synchronized(initLock) { isInitializing = false }
                return@post
            }
            runCatching {
                runCatching { tts?.shutdown() }
                tts = TextToSpeech(appContext) { status ->
                    handleInitResult(status)
                }
            }.onFailure {
                synchronized(initLock) {
                    isInitializing = false
                    isReady = false
                }
                _ttsStatus.value = VoiceTtsStatus.UNAVAILABLE
            }
        }
    }

    private fun handleInitResult(status: Int) {
        if (isShutdown) {
            synchronized(initLock) {
                isInitializing = false
                isReady = false
            }
            runCatching { tts?.shutdown() }
            tts = null
            return
        }

        val engine = tts
        if (status != TextToSpeech.SUCCESS || engine == null) {
            synchronized(initLock) {
                isInitializing = false
                isReady = false
            }
            _ttsStatus.value = VoiceTtsStatus.UNAVAILABLE
            return
        }

        val readyStatus = configureEngine(engine)
        synchronized(initLock) {
            isInitializing = false
            isReady = readyStatus != VoiceTtsStatus.UNAVAILABLE
        }
        _ttsStatus.value = readyStatus

        if (readyStatus != VoiceTtsStatus.UNAVAILABLE) {
            val priority = pendingPriorityParts
            val queuedWelcome = pendingWelcomeParts
            pendingPriorityParts = null
            if (!priority.isNullOrEmpty()) {
                speakParts(priority, flush = true)
            } else if (isEnabled && !queuedWelcome.isNullOrEmpty() && !hasSpokenSessionWelcome) {
                hasSpokenSessionWelcome = true
                pendingWelcomeParts = null
                speakParts(queuedWelcome, flush = false)
            }
        }
    }

    private fun configureEngine(engine: TextToSpeech): VoiceTtsStatus {
        runCatching {
            engine.setAudioAttributes(guidanceAudioAttributes)
            engine.setSpeechRate(1.03f)
            engine.setPitch(1.0f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    if (utteranceId != null && utteranceId in activeUtteranceIds) {
                        _isSpeaking.value = true
                    }
                }

                override fun onDone(utteranceId: String?) {
                    onUtteranceFinished(utteranceId, hadError = false)
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    onUtteranceFinished(utteranceId, hadError = false)
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    onUtteranceFinished(utteranceId, hadError = true)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    onUtteranceFinished(utteranceId, hadError = true)
                }
            })
        }

        val trLocale = Locale.forLanguageTag("tr-TR")
        val trResult = runCatching { engine.setLanguage(trLocale) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        if (trResult != TextToSpeech.LANG_MISSING_DATA &&
            trResult != TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            return VoiceTtsStatus.READY_TR
        }

        val fallbackLocale = Locale.getDefault()
        val fallbackResult = runCatching { engine.setLanguage(fallbackLocale) }
            .getOrDefault(TextToSpeech.LANG_NOT_SUPPORTED)
        return if (fallbackResult != TextToSpeech.LANG_MISSING_DATA &&
            fallbackResult != TextToSpeech.LANG_NOT_SUPPORTED
        ) {
            VoiceTtsStatus.READY_FALLBACK
        } else {
            VoiceTtsStatus.UNAVAILABLE
        }
    }

    private fun onUtteranceFinished(utteranceId: String?, hadError: Boolean = false) {
        if (utteranceId != null) {
            val removed = activeUtteranceIds.remove(utteranceId)
            if (!removed) {
                // Stale callback from a flushed/previous utterance; ignore so new speech stays ducked.
                return
            }
        }
        if (activeUtteranceIds.isEmpty()) {
            _isSpeaking.value = false
            scheduleUnduckAndAbandonFocus(POST_SPEECH_HOLD_MS)
        }
        if (hadError && !isShutdown && activeUtteranceIds.isEmpty()) {
            synchronized(initLock) {
                isReady = false
            }
            ensureInitialized(force = false)
        }
    }

    private fun cancelPendingUnduck() {
        pendingUnduckRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingUnduckRunnable = null
    }

    private fun cancelWatchdog() {
        duckWatchdogRunnable?.let { mainHandler.removeCallbacks(it) }
        duckWatchdogRunnable = null
    }

    private fun scheduleWatchdog(textLength: Int) {
        cancelWatchdog()
        val timeoutMs = (textLength * 180L).coerceIn(9_000L, 32_000L)
        val r = Runnable {
            if (activeUtteranceIds.isNotEmpty() || _isSpeaking.value || _duckingActive.value) {
                activeUtteranceIds.clear()
                _isSpeaking.value = false
                _duckingActive.value = false
                abandonAudioFocus()
            }
        }
        duckWatchdogRunnable = r
        mainHandler.postDelayed(r, timeoutMs)
    }

    private fun scheduleUnduckAndAbandonFocus(delayMs: Long) {
        cancelPendingUnduck()
        cancelWatchdog()
        val r = Runnable {
            if (activeUtteranceIds.isEmpty() && pendingSpeakRunnable == null) {
                _duckingActive.value = false
                abandonAudioFocus()
            }
        }
        pendingUnduckRunnable = r
        mainHandler.postDelayed(r, delayMs)
    }

    private fun requestAudioFocus() {
        val manager = audioManager ?: return
        if (hasAudioFocus) return
        val granted = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                val request = audioFocusRequest ?: AudioFocusRequest.Builder(
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                )
                    .setAudioAttributes(guidanceAudioAttributes)
                    .setWillPauseWhenDucked(true)
                    .setAcceptsDelayedFocusGain(false)
                    .build()
                    .also { audioFocusRequest = it }
                manager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            } else {
                @Suppress("DEPRECATION")
                manager.requestAudioFocus(
                    null,
                    AudioManager.STREAM_MUSIC,
                    AudioManager.AUDIOFOCUS_GAIN_TRANSIENT
                ) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
            }
        }.getOrDefault(false)
        hasAudioFocus = granted
    }

    private fun abandonAudioFocus() {
        val manager = audioManager ?: return
        if (!hasAudioFocus) return
        hasAudioFocus = false
        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                audioFocusRequest?.let { manager.abandonAudioFocusRequest(it) }
            } else {
                @Suppress("DEPRECATION")
                manager.abandonAudioFocus(null)
            }
        }
    }

    /**
     * Picks an item that hasn't been used in the last several selections (persisted across app
     * restarts) so the assistant stops repeating itself even when offline.
     */
    private fun pickUnique(bucket: String, phrases: List<String>): String {
        if (phrases.isEmpty()) return ""
        if (phrases.size == 1) return phrases[0]
        val historyKey = "hist_$bucket"
        val raw = phraseHistoryPrefs.getString(historyKey, "").orEmpty()
        val recent = raw.split(',').mapNotNull { it.toIntOrNull() }.toMutableList()
        val maxWindow = (phrases.size - 1).coerceAtMost(8)
        val candidates = phrases.indices.filter { it !in recent.takeLast(maxWindow) }
        val idx = if (candidates.isNotEmpty()) {
            candidates[Random.nextInt(candidates.size)]
        } else {
            val prev = recent.lastOrNull() ?: -1
            val next = Random.nextInt(phrases.size)
            if (next == prev) (next + 1) % phrases.size else next
        }
        recent.add(idx)
        val trimmed = recent.takeLast(maxWindow.coerceAtLeast(1))
        phraseHistoryPrefs.edit().putString(historyKey, trimmed.joinToString(",")).apply()
        return phrases[idx]
    }

    private fun callName(defaultText: String = ""): String {
        val name = driverName.trim()
        return if (name.isNotEmpty()) name else defaultText
    }

    fun announceSpeedLimitExceeded(currentKmh: Int, limitKmh: Int) {
        if (!isEnabled || !isSpeedLimitAlertEnabled || limitKmh <= 0) return
        if (!isReady) {
            ensureInitialized()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastSpeedAlertMillis < 24_000L) return
        lastSpeedAlertMillis = now
        val name = callName()
        val prefix = if (name.isNotEmpty()) "$name, " else ""
        val msg = if (isWittyModeEnabled) {
            val flair = pickUnique(
                "speed_flair",
                listOf("gazpedalı-mola", "radar-hassasiyeti", "sakinmod", "asfaltdostu", "tempo-dengesi")
            )
            pickUnique(
                "speed",
                listOf(
                    "${prefix}hız ibresi $currentKmh diyor ama bu yolun sınırı $limitKmh. Biraz $flair zamanı!",
                    "${prefix}radar merceğine gülümsemeyelim, limit $limitKmh, hızımız $currentKmh kilometre.",
                    "${prefix}yol hiçbir yere kaçmıyor, sınır $limitKmh iken $currentKmh biraz hızlı oldu.",
                    "${prefix}yakıtı ve bütçeyi dost tutalım: limit $limitKmh, anlık hız $currentKmh kilometre.",
                    "${prefix}küçük bir nefes bırakıp $limitKmh çizgisine dönelim, şu an $currentKmh ile süzülüyoruz.",
                    "${prefix}direksiyonda keyif yüksek ama sınır $limitKmh; $currentKmh hızdan biraz inelim."
                )
            )
        } else {
            pickUnique(
                "speed_calm",
                listOf(
                    "${prefix}hız limiti $limitKmh aşıldı. Anlık hız $currentKmh kilometre.",
                    "${prefix}lütfen hızı azaltın. Bu bölgede sınır $limitKmh, hızınız $currentKmh.",
                    "${prefix}limit $limitKmh kilometre; şu an $currentKmh ile ilerliyorsunuz."
                )
            )
        }
        speak(msg, flush = false)
    }

    fun announceWeatherHazard(tip: String) {
        if (!isEnabled || tip.isBlank()) return
        if (!isReady) {
            ensureInitialized()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastWeatherAlertMillis < 180_000L) return
        lastWeatherAlertMillis = now
        val msg = if (isWittyModeEnabled) {
            val lower = tip.lowercase(Locale.forLanguageTag("tr-TR"))
            val quip = when {
                "yağmur" in lower || "ıslak" in lower -> pickUnique(
                    "wx_rain",
                    listOf("Silecekler ritim tutuyor! ", "Yağmurdansı başladı! ", "Islak asfalt modu açıldı! ")
                )
                "kar" in lower || "buz" in lower -> pickUnique(
                    "wx_snow",
                    listOf("Buzpist havası var, yumuşak gaz! ", "Kışmasalı güzel ama yol kaygan! ")
                )
                "sis" in lower -> pickUnique(
                    "wx_fog",
                    listOf("Sis perdesi kalın, gözler dört açık! ", "Bulutinişi gibi hava, mesafeyi açalım! ")
                )
                "rüzgar" in lower -> pickUnique(
                    "wx_wind",
                    listOf("Rüzgar direksiyonu yokluyor! ", "Yan esinti güçlü, eller sağlam! ")
                )
                else -> ""
            }
            "${quip}Hava notu: $tip"
        } else {
            "Hava uyarısı: $tip"
        }
        speak(msg, flush = false)
    }

    fun announceAutoTripStarted() {
        if (!isEnabled) return
        if (!isReady) {
            ensureInitialized()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastTripAlertMillis < 30_000L) return
        lastTripAlertMillis = now
        val msg = if (isWittyModeEnabled) {
            pickUnique(
                "trip_start",
                listOf(
                    "Yol kaydı devrede, yeni bir kilometrehikayesi başlıyor.",
                    "Kemerler tamamsa asfaltdostu modumuz açık, rota bizden sorulur.",
                    "Sürüş günlüğü açıldı, keyifkatsayısı yüksek olsun.",
                    "Motor ritmi hazır, direksiyon senin sahnen!",
                    "Rota izi çizilmeye başladı, pürüzsüz bir yolculuk dilerim."
                )
            )
        } else {
            pickUnique(
                "trip_start_calm",
                listOf(
                    "Android Auto bağlandı, yol kaydı başlatıldı.",
                    "Yeni sürüş kaydı açıldı. Güvenli yolculuklar."
                )
            )
        }
        speak(msg, flush = false)
    }

    fun announceParkedCarSaved() {
        if (!isEnabled) return
        if (!isReady) {
            ensureInitialized()
            return
        }
        val now = System.currentTimeMillis()
        if (now - lastTripAlertMillis < 10_000L) return
        lastTripAlertMillis = now
        val msg = if (isWittyModeEnabled) {
            pickUnique(
                "parked",
                listOf(
                    "Park noktası hafızama kazındı, anahtarı içeride unutma sakın.",
                    "Güvenle ulaştık! Konum işaretli, farlara bir göz atalım.",
                    "Parkmodu tamam, aracın yerini bulmak dönüşte çok kolay olacak.",
                    "Yolculuk noktalandı, arabayı benim deftere not aldım."
                )
            )
        } else {
            pickUnique(
                "parked_calm",
                listOf(
                    "Yolculuk tamamlandı, park yeriniz kaydedildi.",
                    "Park konumu başarıyla saklandı."
                )
            )
        }
        speak(msg, flush = false)
    }

    fun announceBreakReminder(minutesDriven: Int) {
        if (!isEnabled) return
        if (!isReady) {
            ensureInitialized()
            return
        }
        val msg = if (isWittyModeEnabled) {
            pickUnique(
                "break",
                listOf(
                    "$minutesDriven dakikadır aralıksız akıyoruz. Bir çaymolası hem zihni hem yolu tazeler.",
                    "Tam $minutesDriven dakika oldu, arabadan önce senin bacakların esnemeyi hak etti.",
                    "$minutesDriven dakikalık odak harika, kısa bir kahvedurağı fena olmaz.",
                    "Kilometreler birikti: $minutesDriven dakika! Beş dakikalık nefesmolası enerjiyi ikiye katlar."
                )
            )
        } else {
            "Yaklaşık $minutesDriven dakikadır aralıksız araç kullanıyorsunuz. Kısa bir mola vermeniz önerilir."
        }
        speak(msg, flush = false)
    }

    fun maybeAnnounceRoadCondition(condition: RoadCondition) {
        if (!isEnabled || !isWittyModeEnabled) return
        if (!isReady) {
            ensureInitialized()
            return
        }
        val now = System.currentTimeMillis()
        // Keep road banter charming & rare: at least 5 min global, 15 min per condition.
        if (now - lastAnyRoadMoodMillis < 300_000L) return
        val lastSame = lastConditionMillis[condition] ?: 0L
        if (now - lastSame < 900_000L) return
        if (now - lastSpeedAlertMillis < 35_000L) return

        val name = callName()
        val prefix = if (name.isNotEmpty()) "$name, " else ""
        val phrases = when (condition) {
            RoadCondition.TRAFFIC_STOP_AND_GO -> listOf(
                "${prefix}dur-kalk ritmi başladı, sabırkasını güçlendirme zamanı. Sevdiğin bir parça açalım mı?",
                "${prefix}trafik ağır akıyor, yakıttan tasarruf rekoruna doğru ilerliyoruz.",
                "${prefix}bu hızda manzaraizleme modundayız, derin bir nefes al, birazdan açılır.",
                "${prefix}şehir bugün biraz kalabalık, müziksesiyle trafiği yumuşatalım."
            )
            RoadCondition.STEEP_CLIMB -> listOf(
                "${prefix}yokuş dikleşti, araba bugün bacak çalışıyor gibi!",
                "${prefix}güzel bir tırmanış, zirvehavası yaklaşıyor.",
                "${prefix}eğim arttı, motorun nefesi güçlü, ağırbaşlı çıkıyoruz.",
                "${prefix}rampadostu bir vitesle yukarısı bizim."
            )
            RoadCondition.STEEP_DESCENT -> listOf(
                "${prefix}iniş başlıyor, motor freniyle frenlere hafif bir tatil verelim.",
                "${prefix}yokuş aşağı ipek gibi süzülüyoruz, mesafe güvencemiz olsun.",
                "${prefix}manzaralı bir iniş, kontrol hep sakin ellerde."
            )
            RoadCondition.SMOOTH_CRUISE -> listOf(
                "${prefix}yol akıyor, tam uzunyol-şarkısı atmosferi!",
                "${prefix}sürüşritmin şahane, hem ekonomik hem pürüzsüz.",
                "${prefix}asfaltdostu bir tempo tutturdun, böyle devam!",
                "${prefix}akışferahlığı diye buna denir, keyifle süzülüyoruz."
            )
            RoadCondition.NIGHT_DRIVE -> listOf(
                "${prefix}gecesessizliği başladı, farlar parlak, dikkatler keskin olsun.",
                "${prefix}şehir dinleniyor ama yolumuz açık; sıcak bir melodiyle eşlik edelim.",
                "${prefix}yıldızrotası aktif, görüş netse huzurla devam."
            )
        }
        val msg = pickUnique("mood_${condition.name}", phrases)
        if (msg.isNotBlank()) {
            lastAnyRoadMoodMillis = now
            lastConditionMillis[condition] = now
            speak(msg, flush = false)
        }
    }

    fun speakRandomWittyDemo(): String {
        val name = callName()
        val prefix = if (name.isNotEmpty()) "$name, " else ""
        val demos = listOf(
            "${prefix}bugün asfaltdostu modumuz açık, yeni yolkeyfi seni bekliyor!",
            "${prefix}trafik sıkışırsa sabırkatsayımızı yükseltir, ritmimizi müziğe bırakırız.",
            "${prefix}rampa çıkarken araba spor yapıyor, inişte rüzgardansı başlıyor.",
            "${prefix}tempon tam çaymolası sonrası ferahlığında, mis gibi gidiyoruz.",
            "${prefix}hava ne olursa olsun sürüşmodu bizim elimizde; kemerler tamamsa sahne açık.",
            "${prefix}km-avcısı ruhumuz devrede, her dönüşte yeni bir manzara!"
        )
        val msg = pickUnique("demo", demos)
        _lastRemark.value = msg
        if (isReady) {
            speak(msg, flush = true)
        } else {
            pendingPriorityParts = listOf(msg)
            ensureInitialized(force = true)
        }
        return msg
    }

    fun announceWelcomeBack(summary: String) {
        if (summary.isBlank()) return
        announceWelcomeParts(listOf(summary), forceForAutoConnect = false)
    }

    fun announceWelcomeParts(parts: List<String>, forceForAutoConnect: Boolean = false) {
        val cleanParts = parts.map { it.trim() }.filter { it.isNotEmpty() }
        if (!isEnabled || cleanParts.isEmpty()) return
        if (!forceForAutoConnect && hasSpokenSessionWelcome) return
        if (forceForAutoConnect) {
            hasSpokenSessionWelcome = false
        }
        if (isReady) {
            hasSpokenSessionWelcome = true
            pendingWelcomeParts = null
            speakParts(cleanParts, flush = forceForAutoConnect)
        } else {
            pendingWelcomeParts = cleanParts
            ensureInitialized(force = forceForAutoConnect)
        }
    }

    fun speakTestGreeting(summary: String) {
        if (summary.isBlank()) return
        speakTestGreetingParts(listOf(summary))
    }

    fun speakTestGreetingParts(parts: List<String>) {
        val cleanParts = parts.map { it.trim() }.filter { it.isNotEmpty() }
        if (cleanParts.isEmpty()) return
        _lastRemark.value = cleanParts.joinToString(" ")
        if (isReady) {
            speakParts(cleanParts, flush = true)
        } else {
            pendingPriorityParts = cleanParts
            ensureInitialized(force = true)
        }
    }

    fun speakExternalRemark(text: String, flush: Boolean = true) {
        val cleaned = text.trim()
        if (!isEnabled || cleaned.isBlank()) return
        _lastRemark.value = cleaned
        if (isReady) {
            speak(cleaned, flush = flush)
        } else {
            pendingPriorityParts = listOf(cleaned)
            ensureInitialized(force = true)
        }
    }

    fun stopSpeaking() {
        pendingSpeakRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSpeakRunnable = null
        cancelPendingUnduck()
        cancelWatchdog()
        activeUtteranceIds.clear()
        runCatching { tts?.stop() }
        _isSpeaking.value = false
        _duckingActive.value = false
        abandonAudioFocus()
    }

    private fun speak(text: String, flush: Boolean) {
        speakParts(listOf(text), flush = flush, pauseMs = 0L)
    }

    private fun speakParts(parts: List<String>, flush: Boolean, pauseMs: Long = WELCOME_PAUSE_MS) {
        val cleanParts = parts.map { it.trim() }.filter { it.isNotEmpty() }
        if (isShutdown || cleanParts.isEmpty()) return
        val engine = tts
        if (!isReady || engine == null) {
            ensureInitialized()
            return
        }
        val combinedText = cleanParts.joinToString(" ")
        _lastRemark.value = combinedText
        cancelPendingUnduck()
        val wasAlreadyDucked = _duckingActive.value
        _duckingActive.value = true
        requestAudioFocus()
        scheduleWatchdog(combinedText.length + (cleanParts.size - 1) * 6)

        val speakNow = Runnable {
            pendingSpeakRunnable = null
            if (isShutdown) return@Runnable
            val liveEngine = tts ?: run {
                activeUtteranceIds.clear()
                _isSpeaking.value = false
                scheduleUnduckAndAbandonFocus(POST_SPEECH_HOLD_MS)
                synchronized(initLock) { isReady = false }
                ensureInitialized(force = false)
                return@Runnable
            }
            if (flush) {
                activeUtteranceIds.clear()
            }
            var enqueuedAny = false
            cleanParts.forEachIndexed { idx, part ->
                val mode = if (idx == 0 && flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
                val utteranceId = "yoldostu_${utteranceCounter.incrementAndGet()}"
                activeUtteranceIds.add(utteranceId)
                val res = runCatching {
                    liveEngine.speak(part, mode, null, utteranceId)
                }.getOrDefault(TextToSpeech.ERROR)
                if (res == TextToSpeech.ERROR) {
                    activeUtteranceIds.remove(utteranceId)
                } else {
                    enqueuedAny = true
                }
                if (pauseMs > 0L && idx < cleanParts.lastIndex) {
                    val silenceId = "yoldostu_pause_${utteranceCounter.incrementAndGet()}"
                    activeUtteranceIds.add(silenceId)
                    val silenceRes = runCatching {
                        liveEngine.playSilentUtterance(pauseMs, TextToSpeech.QUEUE_ADD, silenceId)
                    }.getOrDefault(TextToSpeech.ERROR)
                    if (silenceRes == TextToSpeech.ERROR) {
                        activeUtteranceIds.remove(silenceId)
                    }
                }
            }
            if (!enqueuedAny) {
                _isSpeaking.value = false
                scheduleUnduckAndAbandonFocus(POST_SPEECH_HOLD_MS)
                synchronized(initLock) { isReady = false }
                ensureInitialized(force = false)
            }
        }

        if (flush) {
            pendingSpeakRunnable?.let { mainHandler.removeCallbacks(it) }
            pendingSpeakRunnable = null
            if (wasAlreadyDucked) {
                runCatching { engine.stop() }
            }
        }

        if (wasAlreadyDucked) {
            mainHandler.post(speakNow)
        } else {
            pendingSpeakRunnable = speakNow
            mainHandler.postDelayed(speakNow, PRE_SPEECH_DUCK_LEAD_MS)
        }
    }

    /**
     * Builds a fresh, varied local welcome body using current district name, weather, time of day,
     * and newly blended Turkish words so startup greetings never feel repetitive even offline.
     */
    fun buildDynamicWelcomeParts(
        rawName: String,
        rawCustomMessage: String = "",
        locationName: String? = null,
        temperatureC: Int? = null,
        conditionText: String? = null,
        witty: Boolean = true
    ): List<String> {
        val name = rawName.trim()
        val custom = rawCustomMessage.trim()
        val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
        val greetingWord = when (hour) {
            in 5..11 -> pickUnique("greet_am", listOf("Günaydın", "Mutlu sabahlar", "Taze bir sabah", "Güzel bir gün"))
            in 12..17 -> pickUnique("greet_pm", listOf("Hoş geldin", "Merhaba", "Güzel öğleden sonralar", "Tekrar merhaba"))
            in 18..22 -> pickUnique("greet_ev", listOf("İyi akşamlar", "Keyifli akşamlar", "Hoş akşamlar"))
            else -> pickUnique("greet_nt", listOf("İyi geceler", "Huzurlu geceler", "Gece mesaisi selamı"))
        }

        if (custom.isNotEmpty()) {
            val hitapPart = if (name.isNotEmpty()) ensureSentenceEnding(name) else ""
            val msgPart = ensureSentenceEnding(custom)
            val districtWeather = formatDistrictWeatherSentence(locationName, temperatureC, conditionText, witty, hour)
            return listOfNotNull(
                hitapPart.takeIf { it.isNotEmpty() },
                msgPart.takeIf { it.isNotEmpty() },
                districtWeather.takeIf { it.isNotEmpty() }
            )
        }

        val salutation = if (name.isNotEmpty()) "$greetingWord $name." else "$greetingWord."
        val body = formatDistrictWeatherSentence(locationName, temperatureC, conditionText, witty, hour)
            .ifEmpty {
                if (witty) {
                    pickUnique(
                        "welcome_nowx",
                        listOf(
                            "Yolkeyfi modumuz açık, kemerler tamamsa başlıyoruz!",
                            "Asfaltdostu asistan hazır, yeni kilometreler bizi bekler.",
                            "Kontak tamam, sürüşneşesi yüksek olsun!",
                            "Bugün direksiyon senin sahnen, rotamız ferah olsun."
                        )
                    )
                } else {
                    pickUnique(
                        "welcome_nowx_calm",
                        listOf(
                            "YolDostu asistan hazır, güvenli yolculuklar.",
                            "Sistem hazır, iyi sürüşler dilerim."
                        )
                    )
                }
            }
        return listOf(salutation, body)
    }

    private fun formatDistrictWeatherSentence(
        locationName: String?,
        temperatureC: Int?,
        conditionText: String?,
        witty: Boolean,
        hour: Int
    ): String {
        if (locationName.isNullOrBlank() || temperatureC == null || conditionText.isNullOrBlank()) {
            return ""
        }
        val district = locationName.trim()
        val weatherLead = pickUnique(
            "wx_lead",
            listOf(
                "Şu an $district bölgesindeyiz, hava $temperatureC derece ve $conditionText.",
                "$district tarafında $temperatureC derecelik $conditionText bir hava var.",
                "Konumumuz $district; dışarısı $temperatureC derece, $conditionText.",
                "$district semalarında $conditionText hava hakim, sıcaklık $temperatureC derece.",
                "Bulunduğumuz ilçe $district, termometre $temperatureC derece ve hava $conditionText."
            )
        )
        if (!witty) {
            return "$weatherLead ${
                pickUnique("wx_close_calm", listOf("Güvenli sürüşler.", "İyi yolculuklar dilerim.", "Yolunuz açık olsun."))
            }"
        }
        val lower = conditionText.lowercase(Locale.forLanguageTag("tr-TR"))
        val coinedWord = pickUnique(
            "coined_word",
            listOf("yolkeyfi", "asfaltferahlığı", "sürüşritmi", "manzara-neşesi", "rüzgardostu", "rotakeyfi", "tempo-dengesi")
        )
        val closing = when {
            "yağmur" in lower || "sağanak" in lower -> pickUnique(
                "wx_end_rain",
                listOf(
                    "Silecekler yağmurdansı yapıyor, takip mesafesini bol tutalım.",
                    "Islak asfaltta sakin tempo ve bol $coinedWord bizimle olsun.",
                    "Damlalar cama vururken yumuşak frenlerle süzülelim."
                )
            )
            "kar" in lower -> pickUnique(
                "wx_end_snow",
                listOf(
                    "Kışmasalı gibi ama zemin kaygan olabilir, ipek gibi gaz kullanalım.",
                    "Karışığı eşliğinde dingin ve güvenli bir sürüş olsun."
                )
            )
            "sis" in lower -> pickUnique(
                "wx_end_fog",
                listOf(
                    "Sis perdesi var; kısa farlar açık, dikkatler zirvede olsun.",
                    "Görüş düşük ama sakin bir $coinedWord ile rahatça ilerleriz."
                )
            )
            temperatureC >= 30 -> pickUnique(
                "wx_end_hot",
                listOf(
                    "Güneşmesaisi yoğun, klima ferahlığı eşliğinde keyifle gidelim.",
                    "Sıcak dalgasına karşı su molasını ihmal etme, $coinedWord seninle."
                )
            )
            temperatureC <= 4 -> pickUnique(
                "wx_end_cold",
                listOf(
                    "Ayazserinliği var, motor yumuşakça ısınsın sonra yollardayız.",
                    "Soğukhava temposunda nazik hareketlerle yola koyulalım."
                )
            )
            hour in 23..4 -> pickUnique(
                "wx_end_night",
                listOf(
                    "Gecesessizliği bizim, kahve-uyanıklığıyla dikkatli sürüşler.",
                    "Yıldızrotasında farlar parlak, keyfin yerinde olsun."
                )
            )
            else -> pickUnique(
                "wx_end_clear",
                listOf(
                    "Tam bir $coinedWord havası, önümüz ferah olsun!",
                    "Dışarısı güzel görünüyor, ritmimizi keyifle kuralım.",
                    "Bugünün $coinedWord enerjisi yüksek, yola çıkabiliriz!"
                )
            )
        }
        return "$weatherLead $closing"
    }

    fun shutdown() {
        isShutdown = true
        pendingWelcomeParts = null
        pendingPriorityParts = null
        pendingSpeakRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSpeakRunnable = null
        cancelPendingUnduck()
        cancelWatchdog()
        activeUtteranceIds.clear()
        _isSpeaking.value = false
        _duckingActive.value = false
        abandonAudioFocus()
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        synchronized(initLock) {
            tts = null
            isReady = false
            isInitializing = false
        }
    }

    companion object {
        private const val PREFS_PHRASE_HISTORY = "yoldostu_voice_history"
        private const val INIT_RETRY_COOLDOWN_MS = 5_000L
        private const val PRE_SPEECH_DUCK_LEAD_MS = 180L
        private const val POST_SPEECH_HOLD_MS = 280L
        const val WELCOME_PAUSE_MS = 450L

        val WELCOME_MESSAGE_PRESETS: List<String> = listOf(
            "Hoş geldiniz, iyi sürüşler.",
            "Aracınız hazır, güvenli yolculuklar.",
            "Keyifli ve sakin sürüşler dilerim.",
            "Yeni rota, yeni macera! Hazırsan yola çıkalım.",
            "Emniyet kemerini unutma, yolumuz açık olsun!"
        )

        private fun ensureSentenceEnding(text: String): String {
            val trimmed = text.trim()
            if (trimmed.isEmpty()) return ""
            return if (trimmed.endsWith(".") || trimmed.endsWith("!") || trimmed.endsWith("?")) {
                trimmed
            } else {
                "$trimmed."
            }
        }

        /**
         * Returns separate [salutationPart (Hitap), messagePart (Karşılama mesajı)] so TTS speaks
         * the driver's salutation and welcome message distinctly with a natural pause between them.
         */
        fun buildWelcomeParts(
            rawName: String,
            rawCustomMessage: String = "",
            locationName: String? = null,
            temperatureC: Int? = null,
            conditionText: String? = null,
            witty: Boolean = true
        ): List<String> {
            val name = rawName.trim()
            val custom = rawCustomMessage.trim()
            if (custom.isNotEmpty()) {
                val hitapPart = if (name.isNotEmpty()) ensureSentenceEnding(name) else ""
                val msgPart = ensureSentenceEnding(custom)
                return listOf(hitapPart, msgPart).filter { it.isNotEmpty() }
            }

            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val greetingWord = when (hour) {
                in 5..11 -> "Günaydın"
                in 12..17 -> "Hoş geldin"
                in 18..22 -> "İyi akşamlar"
                else -> "İyi geceler"
            }
            val salutation = if (name.isNotEmpty()) "$greetingWord $name." else "$greetingWord."
            val body = if (locationName.isNullOrBlank() || temperatureC == null || conditionText.isNullOrBlank()) {
                if (witty) {
                    "Yolkeyfi hazır, emniyet kemerini taktıysan yola çıkalım!"
                } else {
                    "YolDostu yol asistanı hazır, iyi sürüşler."
                }
            } else if (!witty) {
                "$locationName $temperatureC derece, $conditionText. İyi sürüşler."
            } else {
                val lower = conditionText.lowercase(Locale.forLanguageTag("tr-TR"))
                val extra = when {
                    "yağmur" in lower || "sağanak" in lower -> "Silecekler yağmurdansı yapıyor, mesafeyi koruyalım."
                    "kar" in lower -> "Dışarısı kışmasalı gibi ama yollar kaygan olabilir, sakin gidelim."
                    "sis" in lower -> "Sisli hava, farlar açık ve gözler dört açık olsun."
                    temperatureC >= 32 -> "Baya sıcak, klima senden önce mesaiye başlamış gibi!"
                    temperatureC <= 3 -> "Ayazserinliği var, motor ısınsın biraz, sonra keyifle yollardayız."
                    hour in 23..4 -> "Gece nöbeti başladı, kahve etkisindeyken dikkatli sürüşler."
                    else -> "Asfaltferahlığı yerinde, keyifli sürüşler!"
                }
                "$locationName $temperatureC derece, $conditionText. $extra"
            }
            return listOf(salutation, body)
        }

        fun formatWelcomeGreeting(
            rawName: String,
            locationName: String? = null,
            temperatureC: Int? = null,
            conditionText: String? = null,
            witty: Boolean = true,
            rawCustomMessage: String = ""
        ): String = buildWelcomeParts(
            rawName = rawName,
            rawCustomMessage = rawCustomMessage,
            locationName = locationName,
            temperatureC = temperatureC,
            conditionText = conditionText,
            witty = witty
        ).joinToString(" ")
    }
}
