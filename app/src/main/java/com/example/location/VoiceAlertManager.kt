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
    private val guidanceAudioAttributes = AudioAttributes.Builder()
        .setUsage(AudioAttributes.USAGE_ASSISTANCE_NAVIGATION_GUIDANCE)
        .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
        .build()

    private var audioFocusRequest: AudioFocusRequest? = null
    private val activeUtterances = AtomicInteger(0)
    private var hasAudioFocus: Boolean = false
    private var pendingSpeakRunnable: Runnable? = null
    private var pendingUnduckRunnable: Runnable? = null
    private var duckWatchdogRunnable: Runnable? = null
    @Volatile
    private var pendingUtteranceId: String? = null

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
    private var pendingWelcomeText: String? = null
    @Volatile
    private var pendingPriorityText: String? = null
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
    private val lastPhraseIndex = ConcurrentHashMap<String, Int>()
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
            val priority = pendingPriorityText
            val queuedWelcome = pendingWelcomeText
            pendingPriorityText = null
            if (!priority.isNullOrBlank()) {
                speak(priority, flush = true)
            } else if (isEnabled && !queuedWelcome.isNullOrBlank() && !hasSpokenSessionWelcome) {
                hasSpokenSessionWelcome = true
                pendingWelcomeText = null
                speak(queuedWelcome, flush = false)
            }
        }
    }

    private fun configureEngine(engine: TextToSpeech): VoiceTtsStatus {
        runCatching {
            engine.setAudioAttributes(guidanceAudioAttributes)
            engine.setSpeechRate(1.02f)
            engine.setPitch(1.0f)
            engine.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                override fun onStart(utteranceId: String?) {
                    _isSpeaking.value = true
                }

                override fun onDone(utteranceId: String?) {
                    onUtteranceFinished()
                }

                override fun onStop(utteranceId: String?, interrupted: Boolean) {
                    onUtteranceFinished()
                }

                @Deprecated("Deprecated in Java")
                override fun onError(utteranceId: String?) {
                    onUtteranceFinished(hadError = true)
                }

                override fun onError(utteranceId: String?, errorCode: Int) {
                    onUtteranceFinished(hadError = true)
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

    private fun onUtteranceFinished(hadError: Boolean = false) {
        val remaining = activeUtterances.decrementAndGet().coerceAtLeast(0)
        if (remaining == 0) {
            activeUtterances.set(0)
            _isSpeaking.value = false
            scheduleUnduckAndAbandonFocus(POST_SPEECH_HOLD_MS)
        }
        if (hadError && !isShutdown) {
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
        val timeoutMs = (textLength * 160L).coerceIn(8_000L, 28_000L)
        val r = Runnable {
            if (activeUtterances.get() > 0 || _isSpeaking.value || _duckingActive.value) {
                activeUtterances.set(0)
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
            if (activeUtterances.get() == 0 && pendingSpeakRunnable == null) {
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

    private fun pickUnique(bucket: String, phrases: List<String>): String {
        if (phrases.isEmpty()) return ""
        if (phrases.size == 1) return phrases[0]
        val prev = lastPhraseIndex[bucket] ?: -1
        var idx = Random.nextInt(phrases.size)
        if (idx == prev) idx = (idx + 1) % phrases.size
        lastPhraseIndex[bucket] = idx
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
            pickUnique(
                "speed",
                listOf(
                    "${prefix}dikkat! Hız limiti $limitKmh ama biz $currentKmh ile uçuşa geçiyoruz sanki. Biraz gazı bırakalım.",
                    "${prefix}radar görürse fotoğrafı pahalıya patlar! Limit $limitKmh, hızımız $currentKmh kilometre.",
                    "${prefix}sabır kaptan, yol kaçmıyor. Limit $limitKmh, şu an $currentKmh ile gidiyoruz.",
                    "${prefix}bütçeyi cezaya değil yakıta ayıralım. Limit $limitKmh, anlık hız $currentKmh kilometre."
                )
            )
        } else {
            if (name.isNotEmpty()) {
                "$name, dikkat! Hız limiti $limitKmh aşıldı. Anlık hız $currentKmh kilometre."
            } else {
                "Dikkat, hız limiti $limitKmh aşıldı. Anlık hız $currentKmh kilometre."
            }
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
                "yağmur" in lower || "ıslak" in lower -> "Sileceklerle dans vakti! "
                "kar" in lower || "buz" in lower -> "Penguenler bile kayıyor olabilir, dikkat! "
                "sis" in lower -> "Gözler dört açık olsun, görüş kısıtlı. "
                "rüzgar" in lower -> "Rüzgar direksiyonu yokluyor olabilir. "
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
                    "Android Auto bağlandı, yol kaydı başladı. Emniyet kemeri tamamsa sahne senin!",
                    "Rota kaydı devrede. Direksiyon sende, keyif bizde. İyi sürüşler!",
                    "Hazırız! Android Auto bağlandı, kilometreler yazılsın."
                )
            )
        } else {
            "Android Auto bağlandı, yol kaydı başlatıldı. İyi sürüşler."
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
                    "Yolculuk tamamlandı, park yerini aklıma yazdım. Anahtarı arabada unutma sakın!",
                    "Güvenle vardık! Park konumu kaydedildi, farları kontrol etmeyi unutma.",
                    "Görev tamam, arabanın yerini işaretledim. Görüşürüz!"
                )
            )
        } else {
            "Yolculuk tamamlandı, park yeriniz kaydedildi."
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
                    "$minutesDriven dakikadır direksiyondasın, araba bile senden az yoruldu! Kısa bir çay molası ne dersin?",
                    "Tam $minutesDriven dakika oldu. Bir kahve molası verip bacakları açma zamanı.",
                    "$minutesDriven dakikadır aralıksız yoldasın kaptan. Küçük bir mola hem keyfi hem dikkati tazeler."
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
        // Keep road banter charming & rare: at least 4 min global, 12 min per condition.
        if (now - lastAnyRoadMoodMillis < 240_000L) return
        val lastSame = lastConditionMillis[condition] ?: 0L
        if (now - lastSame < 720_000L) return
        // Avoid talking right after a speed alert.
        if (now - lastSpeedAlertMillis < 30_000L) return

        val name = callName()
        val prefix = if (name.isNotEmpty()) "$name, " else ""
        val phrases = when (condition) {
            RoadCondition.TRAFFIC_STOP_AND_GO -> listOf(
                "${prefix}dur-kalk trafiği tam sabır testi. Derin bir nefes al, sevdiğin radyoyu aç.",
                "${prefix}trafik biraz ağır ilerliyor. Yürüsek yakalardık ama burası daha konforlu!",
                "${prefix}bu hızda yakıt koklayarak gidiyoruz, sakin kalalım, elbette açılır."
            )
            RoadCondition.STEEP_CLIMB -> listOf(
                "${prefix}yokuş baya dikleşti, araba bugün bacak günü yapıyor gibi!",
                "${prefix}tırmanış başladı, vitesine güven, zirve bizimdir.",
                "${prefix}eğim yükseldi, hafiften dağ havasına doğru gidiyoruz."
            )
            RoadCondition.STEEP_DESCENT -> listOf(
                "${prefix}iniş başladı, frenler yorulmasın, motor freni candır.",
                "${prefix}yokuş aşağı akıyoruz ama kontrol her zamanki gibi bizde kalsın.",
                "${prefix}güzel bir iniş, takip mesafesini biraz açarsak mis gibi olur."
            )
            RoadCondition.SMOOTH_CRUISE -> listOf(
                "${prefix}tempon harika, tam uzun yol şarkısı havası!",
                "${prefix}işte ideal sürüş, hem yakıt dostu hem keyifli.",
                "${prefix}yol akıyor, tempo yerinde. Böyle devam kaptan!"
            )
            RoadCondition.NIGHT_DRIVE -> listOf(
                "${prefix}gece sürüşü modu aktif. Farlar açık, kahve hazırsa yola devam.",
                "${prefix}şehir uyuyor ama bizim yolumuz açık. Dikkatler zirvede olsun."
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
            "${prefix}trafik açılana kadar sabır katsayımızı yüksek tutuyoruz, müziği biraz açabiliriz!",
            "${prefix}radar görürse gülümse diyeceğim ama fotoğrafı pahalıya patlıyor, hızı koruyalım.",
            "${prefix}yokuş yukarı araba spor yapıyor, zirvede düz yol ödülümüz var.",
            "${prefix}tempon harika, tam çay molası sonrasındaki rahatlık havası!",
            "${prefix}yağmur çiseliyor, sileceklerle ritim tutabiliriz ama mesafeyi unutmayalım."
        )
        val msg = pickUnique("demo", demos)
        _lastRemark.value = msg
        if (isReady) {
            speak(msg, flush = true)
        } else {
            pendingPriorityText = msg
            ensureInitialized(force = true)
        }
        return msg
    }

    fun announceWelcomeBack(summary: String) {
        if (!isEnabled || summary.isBlank() || hasSpokenSessionWelcome) return
        if (isReady) {
            hasSpokenSessionWelcome = true
            pendingWelcomeText = null
            speak(summary, flush = false)
        } else {
            pendingWelcomeText = summary
            ensureInitialized()
        }
    }

    fun speakTestGreeting(summary: String) {
        if (summary.isBlank()) return
        _lastRemark.value = summary
        if (isReady) {
            speak(summary, flush = true)
        } else {
            pendingPriorityText = summary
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
            pendingPriorityText = cleaned
            ensureInitialized(force = true)
        }
    }

    fun stopSpeaking() {
        pendingSpeakRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSpeakRunnable = null
        cancelPendingUnduck()
        cancelWatchdog()
        runCatching { tts?.stop() }
        activeUtterances.set(0)
        _isSpeaking.value = false
        _duckingActive.value = false
        abandonAudioFocus()
    }

    private fun speak(text: String, flush: Boolean) {
        if (isShutdown || text.isBlank()) return
        val engine = tts
        if (!isReady || engine == null) {
            ensureInitialized()
            return
        }
        _lastRemark.value = text
        cancelPendingUnduck()
        val wasAlreadyDucked = _duckingActive.value
        _duckingActive.value = true
        requestAudioFocus()
        scheduleWatchdog(text.length)

        val speakNow = Runnable {
            pendingSpeakRunnable = null
            if (isShutdown) return@Runnable
            val liveEngine = tts ?: run {
                onUtteranceFinished(hadError = true)
                return@Runnable
            }
            if (flush) {
                activeUtterances.set(1)
            } else {
                activeUtterances.incrementAndGet()
            }
            val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            val utteranceId = "yoldostu_${utteranceCounter.incrementAndGet()}"
            pendingUtteranceId = utteranceId
            val result = runCatching {
                liveEngine.speak(text, mode, null, utteranceId)
            }.getOrDefault(TextToSpeech.ERROR)
            if (result == TextToSpeech.ERROR) {
                onUtteranceFinished(hadError = true)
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

    fun shutdown() {
        isShutdown = true
        pendingWelcomeText = null
        pendingPriorityText = null
        pendingSpeakRunnable?.let { mainHandler.removeCallbacks(it) }
        pendingSpeakRunnable = null
        cancelPendingUnduck()
        cancelWatchdog()
        activeUtterances.set(0)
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
        private const val INIT_RETRY_COOLDOWN_MS = 5_000L
        private const val PRE_SPEECH_DUCK_LEAD_MS = 180L
        private const val POST_SPEECH_HOLD_MS = 280L

        fun formatWelcomeGreeting(
            rawName: String,
            locationName: String? = null,
            temperatureC: Int? = null,
            conditionText: String? = null,
            witty: Boolean = true
        ): String {
            val name = rawName.trim()
            val hour = Calendar.getInstance().get(Calendar.HOUR_OF_DAY)
            val greetingWord = when (hour) {
                in 5..11 -> "Günaydın"
                in 12..17 -> "Hoş geldin"
                in 18..22 -> "İyi akşamlar"
                else -> "İyi geceler"
            }
            val salutation = if (name.isNotEmpty()) "$greetingWord $name." else "$greetingWord."
            if (locationName.isNullOrBlank() || temperatureC == null || conditionText.isNullOrBlank()) {
                return if (witty) {
                    "$salutation YolDostu hazır, emniyet kemerini taktıysan maceraya başlayalım!"
                } else {
                    "$salutation YolDostu yol asistanı hazır, iyi sürüşler."
                }
            }
            if (!witty) {
                return "$salutation $locationName $temperatureC derece, $conditionText. İyi sürüşler."
            }
            val lower = conditionText.lowercase(Locale.forLanguageTag("tr-TR"))
            val extra = when {
                "yağmur" in lower || "sağanak" in lower -> "Sileceklerle dans başlıyor, mesafeyi koruyalım."
                "kar" in lower -> "Dışarısı kartpostal gibi ama yollar kaygan olabilir, sakin gidelim."
                "sis" in lower -> "Sisli hava, farlar açık ve gözler dört açık olsun."
                temperatureC >= 32 -> "Baya sıcak, klima senden önce mesaiye başlamış gibi!"
                temperatureC <= 3 -> "Hava buz gibi, motor ısınsın biraz, sonra keyifle yollardayız."
                hour in 23..4 -> "Gece nöbeti başladı, kahve etkisindeyken dikkatli sürüşler."
                else -> "Yol açık, keyifli sürüşler!"
            }
            return "$salutation $locationName $temperatureC derece, $conditionText. $extra"
        }
    }
}
