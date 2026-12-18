package com.example.location

import android.content.Context
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale

class VoiceAlertManager(context: Context) {

    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady: Boolean = false
    @Volatile
    var isEnabled: Boolean = true
    @Volatile
    private var pendingWelcomeText: String? = null
    @Volatile
    private var hasSpokenSessionWelcome: Boolean = false

    private val _isSpeaking = MutableStateFlow(false)
    val isSpeaking: StateFlow<Boolean> = _isSpeaking.asStateFlow()

    private var lastSpeedAlertMillis: Long = 0L
    private var lastWeatherAlertMillis: Long = 0L
    private var lastTripAlertMillis: Long = 0L

    init {
        runCatching {
            tts = TextToSpeech(context.applicationContext) { status ->
                if (status == TextToSpeech.SUCCESS) {
                    val trLocale = Locale.forLanguageTag("tr-TR")
                    val res = tts?.setLanguage(trLocale)
                    isReady = res != TextToSpeech.LANG_MISSING_DATA &&
                        res != TextToSpeech.LANG_NOT_SUPPORTED
                    tts?.setSpeechRate(1.05f)
                    tts?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                        override fun onStart(utteranceId: String?) {
                            _isSpeaking.value = true
                        }

                        override fun onDone(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        @Deprecated("Deprecated in Java")
                        override fun onError(utteranceId: String?) {
                            _isSpeaking.value = false
                        }

                        override fun onError(utteranceId: String?, errorCode: Int) {
                            _isSpeaking.value = false
                        }
                    })

                    val queued = pendingWelcomeText
                    if (isReady && isEnabled && !queued.isNullOrBlank() && !hasSpokenSessionWelcome) {
                        hasSpokenSessionWelcome = true
                        pendingWelcomeText = null
                        speak(queued, flush = false)
                    }
                }
            }
        }
    }

    fun announceSpeedLimitExceeded(currentKmh: Int, limitKmh: Int) {
        if (!isEnabled || !isReady || limitKmh <= 0) return
        val now = System.currentTimeMillis()
        if (now - lastSpeedAlertMillis < 22_000L) return
        lastSpeedAlertMillis = now
        speak("Dikkat, hız limiti $limitKmh aşıldı. Anlık hız $currentKmh kilometre.", flush = false)
    }

    fun announceWeatherHazard(tip: String) {
        if (!isEnabled || !isReady || tip.isBlank()) return
        val now = System.currentTimeMillis()
        if (now - lastWeatherAlertMillis < 180_000L) return
        lastWeatherAlertMillis = now
        speak("Hava uyarısı: $tip", flush = false)
    }

    fun announceAutoTripStarted() {
        if (!isEnabled || !isReady) return
        val now = System.currentTimeMillis()
        if (now - lastTripAlertMillis < 30_000L) return
        lastTripAlertMillis = now
        speak("Android Auto bağlandı, yol kaydı başlatıldı. İyi sürüşler.", flush = false)
    }

    fun announceParkedCarSaved() {
        if (!isEnabled || !isReady) return
        val now = System.currentTimeMillis()
        if (now - lastTripAlertMillis < 10_000L) return
        lastTripAlertMillis = now
        speak("Yolculuk tamamlandı, park yeriniz kaydedildi.", flush = false)
    }

    fun announceBreakReminder(minutesDriven: Int) {
        if (!isEnabled || !isReady) return
        speak("Yaklaşık $minutesDriven dakikadır aralıksız araç kullanıyorsunuz. Kısa bir mola vermeniz önerilir.", flush = false)
    }

    fun announceWelcomeBack(summary: String) {
        if (!isEnabled || summary.isBlank() || hasSpokenSessionWelcome) return
        if (isReady) {
            hasSpokenSessionWelcome = true
            pendingWelcomeText = null
            speak(summary, flush = false)
        } else {
            pendingWelcomeText = summary
        }
    }

    fun stopSpeaking() {
        runCatching { tts?.stop() }
        _isSpeaking.value = false
    }

    private fun speak(text: String, flush: Boolean) {
        runCatching {
            val mode = if (flush) TextToSpeech.QUEUE_FLUSH else TextToSpeech.QUEUE_ADD
            tts?.speak(text, mode, null, "yoldostu_${System.currentTimeMillis()}")
        }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        pendingWelcomeText = null
        _isSpeaking.value = false
        tts = null
        isReady = false
    }
}
