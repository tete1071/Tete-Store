package com.example.location

import android.content.Context
import android.speech.tts.TextToSpeech
import java.util.Locale

class VoiceAlertManager(context: Context) {

    private var tts: TextToSpeech? = null
    @Volatile
    private var isReady: Boolean = false
    @Volatile
    var isEnabled: Boolean = true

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
                }
            }
        }
    }

    fun announceSpeedLimitExceeded(currentKmh: Int, limitKmh: Int) {
        if (!isEnabled || !isReady || limitKmh <= 0) return
        val now = System.currentTimeMillis()
        if (now - lastSpeedAlertMillis < 22_000L) return
        lastSpeedAlertMillis = now
        speak("Dikkat, hız limiti $limitKmh aşıldı. Anlık hız $currentKmh kilometre.")
    }

    fun announceWeatherHazard(tip: String) {
        if (!isEnabled || !isReady || tip.isBlank()) return
        val now = System.currentTimeMillis()
        if (now - lastWeatherAlertMillis < 180_000L) return
        lastWeatherAlertMillis = now
        speak("Hava uyarısı: $tip")
    }

    fun announceAutoTripStarted() {
        if (!isEnabled || !isReady) return
        val now = System.currentTimeMillis()
        if (now - lastTripAlertMillis < 30_000L) return
        lastTripAlertMillis = now
        speak("Android Auto bağlandı, yol kaydı başlatıldı. İyi sürüşler.")
    }

    fun announceParkedCarSaved() {
        if (!isEnabled || !isReady) return
        val now = System.currentTimeMillis()
        if (now - lastTripAlertMillis < 10_000L) return
        lastTripAlertMillis = now
        speak("Yolculuk tamamlandı, park yeriniz kaydedildi.")
    }

    fun announceBreakReminder(minutesDriven: Int) {
        if (!isEnabled || !isReady) return
        speak("Yaklaşık $minutesDriven dakikadır aralıksız araç kullanıyorsunuz. Kısa bir mola vermeniz önerilir.")
    }

    fun announceWelcomeBack(summary: String) {
        if (!isEnabled || !isReady || summary.isBlank()) return
        speak(summary)
    }

    private fun speak(text: String) {
        runCatching {
            tts?.speak(text, TextToSpeech.QUEUE_ADD, null, "yoldostu_${System.currentTimeMillis()}")
        }
    }

    fun shutdown() {
        runCatching {
            tts?.stop()
            tts?.shutdown()
        }
        tts = null
        isReady = false
    }
}
