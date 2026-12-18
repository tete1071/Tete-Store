package com.example.ai

import android.content.Context
import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.FirebaseApp
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import org.json.JSONObject

enum class AssistantAction {
    NONE,
    PLAY_RADIO,
    PAUSE_RADIO,
    NEXT_RADIO,
    PREV_RADIO,
    START_TRIP,
    STOP_TRIP,
    DROP_PIN,
    OPEN_WEATHER,
    OPEN_RADIO,
    OPEN_TV,
    OPEN_YOUTUBE,
    OPEN_YT_MUSIC,
    OPEN_POIS,
    OPEN_GARAGE,
    OPEN_HUD,
    OPEN_EMERGENCY,
    SAVE_PARKED_CAR
}

data class AssistantTurnResult(
    val replyText: String,
    val action: AssistantAction,
    val actionParam: String?
)

data class DrivingContextSnapshot(
    val currentSpeedKmh: Int,
    val avgSpeedKmh: Int,
    val distanceLabel: String,
    val isTracking: Boolean,
    val weatherSummary: String,
    val activeRadioName: String?,
    val isRadioPlaying: Boolean,
    val availableRadioNames: List<String>,
    val nearbyPoiSummary: String
)

class DrivingAiAssistantRepository(
    private val appContext: Context? = null
) {

    private val assistantSchema = Schema.obj(
        properties = mapOf(
            "replyText" to Schema.string(
                description = "Sürücüye Türkçe, samimi, akıcı ve sesli okumaya uygun net cevap."
            ),
            "action" to Schema.enumeration(
                values = AssistantAction.entries.map { it.name },
                description = "Sürücü bir uygulama komutu istediyse ilgili aksiyon, sadece sohbet veya bilgi sorusuysa NONE."
            ),
            "actionParam" to Schema.string(
                description = "PLAY_RADIO için istasyon adı (ör. Kral FM, TRT FM), DROP_PIN için etiket (ör. Mola, Radar), diğer durumlarda boş veya null.",
                nullable = true
            )
        ),
        optionalProperties = listOf("actionParam")
    )

    private val systemPromptContent: Content by lazy {
        content {
            text(
                """
                Sen YolDostu uygulamasının Türkçe akıllı araç asistanı ve yol arkadaşısın.
                Görevin hem sürücüyle doğal, samimi, zeki ve güvenli bir şekilde sohbet etmek hem de istediğinde uygulama içi komutları çalıştırmaktır.
                Kurallar:
                - Yanıtların daima Türkçe olsun; araç içinde sesli okunacağı için gereksiz uzun listeler, markdown işaretleri veya emojiler kullanma, 1-3 cümlelik akıcı konuşma dili kullan (kullanıcı detaylı sohbet/hikaye/bilgi isterse biraz daha anlatabilirsin).
                - Kullanıcı hız, mesafe, hava durumu, çalan radyo veya yakınındaki benzinlik/hastane hakkında soru sorarsa sana verilen [SÜRÜŞ BAĞLAMI] verilerini kullanarak doğru cevap ver ve action=NONE bırak.
                - Kullanıcı radyo açmanı veya belirli bir istasyon çalmanı isterse action=PLAY_RADIO ve actionParam içine en yakın istasyon adını yaz.
                - Durdur/sustur derse PAUSE_RADIO, sonraki radyo derse NEXT_RADIO, önceki derse PREV_RADIO seç.
                - Yol kaydını başlat derse START_TRIP, bitir/durdur derse STOP_TRIP seç.
                - İğne bırak / mola işaretle / radar işaretle derse DROP_PIN ve actionParam içine kısa etiket (ör. Mola veya Radar) yaz.
                - Hava/radyo/canlı tv/youtube/yt music/yakın istasyonlar/garaj/hud/acil 112 ekranını aç derse ilgili OPEN_* aksiyonunu seç.
                - Park yerini kaydet derse SAVE_PARKED_CAR seç.
                - Normal sohbetlerde (şaka, tarih, gezi önerisi, uzun yolda sohbet, müzik tavsiyesi vb.) mutlaka action=NONE döndür.
                """.trimIndent()
            )
        }
    }

    private fun ensureFirebaseInitialized() {
        val ctx = appContext ?: return
        if (FirebaseApp.getApps(ctx).isEmpty()) {
            val initialized = FirebaseApp.initializeApp(ctx)
            if (initialized == null && FirebaseApp.getApps(ctx).isEmpty()) {
                val resId = ctx.resources.getIdentifier("google_app_id", "string", ctx.packageName)
                Log.e(TAG, "FirebaseApp initialization returned null (google_app_id resId=$resId)")
                throw IllegalStateException(FIREBASE_MISSING_CONFIG_MESSAGE)
            }
        }
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel {
        ensureFirebaseInitialized()
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                responseMimeType = "application/json"
                responseSchema = assistantSchema
                maxOutputTokens = 4096
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            systemInstruction = systemPromptContent
        )
    }

    private val primaryModel by lazy {
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
    }

    private val historyMutex = Mutex()
    private val history = mutableListOf<Content>()

    fun clearHistory() {
        history.clear()
    }

    suspend fun sendMessage(
        userText: String,
        contextSnapshot: DrivingContextSnapshot
    ): AssistantTurnResult = historyMutex.withLock {
        val trimmed = userText.trim()
        require(trimmed.isNotEmpty()) { "Boş mesaj gönderilemez." }

        val promptWithContext = buildString {
            append("[SÜRÜŞ BAĞLAMI]\n")
            append("Anlık Hız: ${contextSnapshot.currentSpeedKmh} km/s, ")
            append("Ortalama Hız: ${contextSnapshot.avgSpeedKmh} km/s, ")
            append("Mesafe: ${contextSnapshot.distanceLabel}, ")
            append("Yol Kaydı: ${if (contextSnapshot.isTracking) "Aktif" else "Kapalı"}\n")
            append("Hava Durumu: ${contextSnapshot.weatherSummary}\n")
            append("Radyo: ${contextSnapshot.activeRadioName ?: "Yok"} (${if (contextSnapshot.isRadioPlaying) "Çalıyor" else "Duraklatıldı"})\n")
            if (contextSnapshot.availableRadioNames.isNotEmpty()) {
                append("Mevcut Radyolardan Örnekler: ${contextSnapshot.availableRadioNames.take(15).joinToString(", ")}\n")
            }
            if (contextSnapshot.nearbyPoiSummary.isNotBlank()) {
                append("Yakın Noktalar: ${contextSnapshot.nearbyPoiSummary}\n")
            }
            append("[KULLANICI]\n")
            append(trimmed)
        }

        val snapshotHistory = history.toList()
        val rawJson = runWithFallback { model ->
            val chat = model.startChat(history = snapshotHistory)
            val buffer = StringBuilder()
            chat.sendMessageStream(promptWithContext).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    buffer.append(delta)
                }
            }
            buffer.toString()
        }

        if (rawJson.isBlank()) {
            throw IllegalStateException("Asistan boş yanıt döndürdü.")
        }

        val json = JSONObject(rawJson)
        val replyText = json.getString("replyText").trim()
        val actionStr = json.optString("action", AssistantAction.NONE.name)
        val action = AssistantAction.entries.firstOrNull { it.name == actionStr } ?: AssistantAction.NONE
        val param = json.optString("actionParam", "").trim().takeIf {
            it.isNotEmpty() && !it.equals("null", ignoreCase = true)
        }

        history.add(content("user") { text(trimmed) })
        history.add(content("model") { text(replyText) })
        if (history.size > 24) {
            history.subList(0, history.size - 24).clear()
        }

        AssistantTurnResult(
            replyText = replyText,
            action = action,
            actionParam = param
        )
    }

    private suspend fun <T> runWithFallback(block: suspend (GenerativeModel) -> T): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primaryModel) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallbackModel) }
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    companion object {
        private const val TAG = "DrivingAiRepo"
        private const val FIREBASE_MISSING_CONFIG_MESSAGE =
            "Firebase yapılandırması bu kurulu APK'da eksik görünüyor. Güncel sürümü yeniden derleyip yükleyin."
        private const val PRIMARY_TIMEOUT_MS = 25_000L
        private const val FALLBACK_TIMEOUT_MS = 35_000L

        private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
        private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
        private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
            "unavailable",
            "overloaded",
            "high demand",
            "resource exhausted",
            "resource_exhausted",
            "quota",
            "rate limit",
            "too many requests",
            "deadline exceeded"
        )
    }
}
