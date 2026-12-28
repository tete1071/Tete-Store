package com.example.ai

import android.util.Log
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout

private const val TAG = "GeminiRoadAssistant"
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
    "deadline exceeded",
)

sealed interface GeminiAssistantUiState {
    data object Idle : GeminiAssistantUiState
    data object Loading : GeminiAssistantUiState
    data class Streaming(val text: String) : GeminiAssistantUiState
    data class Success(val text: String) : GeminiAssistantUiState
    data class Error(
        val message: String,
        val debugToken: String? = null
    ) : GeminiAssistantUiState
}

data class DrivingContextSnapshot(
    val driverName: String,
    val speedKmh: Int,
    val speedLimitKmh: Int,
    val avgSpeedKmh: Int,
    val distanceKm: Double,
    val elapsedMinutes: Int,
    val slopePercent: Float?,
    val weatherSummary: String?,
    val carModel: String?,
    val wittyMode: Boolean,
    val activeMediaSummary: String? = null
)

class GeminiRoadAssistant {

    private val recentTurns = ArrayDeque<Pair<String, String>>(4)

    private val systemPrompt = content {
        text(
            """
            Sen YolDostu araç içi asistanısın. Tıpkı Gemini gibi mantıklı, doğru, güncel mantıkla düşünen ve doğrudan soruya odaklanan Türkçe bir sesli asistansın.
            Kurallar:
            - Daima doğal, akıcı ve mantıklı Türkçe yanıt ver. Asla konu dışı veya alakasız cevap üretme.
            - Yanıtların araç içinde sesli okunmaya uygun, net ve kısa olsun (en fazla 1-2 cümle, yaklaşık 15-40 kelime).
            - Sürücü genel bilgi, sohbet, hava durumu, öneri, yol/sürüş veya teknik soru sorduğunda önce doğrudan sorunun cevabını ver; gerekirse verilen anlık sürüş bağlamını doğal biçimde kullan.
            - Canlı trafik yoğunluğu veya gerçek zamanlı mekan açık/kapalı bilgisi gibi elinde olmayan bir veriyi asla uydurma; dürüstçe belirt.
            - Markdown, emoji, madde işareti, tırnak veya yıldız (*) kullanma.
            - Hız limiti belirgin şekilde aşılıyorsa güvenliği nazikçe hatırlat.
            """.trimIndent()
        )
    }

    private fun createModel(modelName: String, level: ThinkingLevel): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires LOW (rejects MINIMAL with HTTP 400).
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL)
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

    private suspend fun <T> runWithFallback(
        block: suspend (GenerativeModel) -> T
    ): T {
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

    private fun formatContext(snapshot: DrivingContextSnapshot): String {
        val parts = mutableListOf<String>()
        if (snapshot.driverName.isNotBlank()) parts.add("Sürücü: ${snapshot.driverName.trim()}")
        if (!snapshot.carModel.isNullOrBlank()) parts.add("Araç: ${snapshot.carModel.trim()}")
        parts.add("Anlık hız: ${snapshot.speedKmh} km/s")
        if (snapshot.speedLimitKmh > 0) parts.add("Hız limiti: ${snapshot.speedLimitKmh} km/s")
        if (snapshot.avgSpeedKmh > 0) parts.add("Ortalama hız: ${snapshot.avgSpeedKmh} km/s")
        if (snapshot.distanceKm > 0.1) {
            parts.add("Mesafe: ${String.format(java.util.Locale.US, "%.1f", snapshot.distanceKm)} km")
        }
        if (snapshot.elapsedMinutes > 0) parts.add("Süre: ${snapshot.elapsedMinutes} dk")
        snapshot.slopePercent?.let {
            parts.add("Yol eğimi: %${String.format(java.util.Locale.US, "%.1f", it)}")
        }
        if (!snapshot.weatherSummary.isNullOrBlank()) {
            parts.add("Hava: ${snapshot.weatherSummary}")
        }
        if (!snapshot.activeMediaSummary.isNullOrBlank()) {
            parts.add("Çalan medya: ${snapshot.activeMediaSummary}")
        }
        parts.add("Mod: ${if (snapshot.wittyMode) "Sıcak ve hafif esprili" else "Sade ve bilgilendirici"}")
        return parts.joinToString(" | ")
    }

    suspend fun streamReply(
        userPrompt: String,
        snapshot: DrivingContextSnapshot,
        onPartialText: (String) -> Unit
    ): String {
        val historyBlock = synchronized(recentTurns) {
            if (recentTurns.isEmpty()) {
                ""
            } else {
                buildString {
                    append("Önceki konuşma özeti:\n")
                    for ((q, a) in recentTurns) {
                        append("Sürücü: ").append(q).append('\n')
                        append("Asistan: ").append(a).append('\n')
                    }
                }
            }
        }
        val composedPrompt = buildString {
            append("Anlık sürüş durumu: ").append(formatContext(snapshot)).append('\n')
            if (historyBlock.isNotEmpty()) append(historyBlock)
            append("Sürücünün yeni sorusu/isteği: ").append(userPrompt)
        }

        val finalReply = runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(composedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString().replace("*", "").trim())
                }
            }
            accumulated.toString().replace("*", "").trim()
        }

        if (finalReply.isNotBlank()) {
            synchronized(recentTurns) {
                if (recentTurns.size >= 4) recentTurns.removeFirst()
                recentTurns.addLast(userPrompt.trim().take(180) to finalReply.take(260))
            }
        }
        return finalReply
    }

    suspend fun streamRoadRemark(
        snapshot: DrivingContextSnapshot,
        onPartialText: (String) -> Unit
    ): String {
        val prompt = if (snapshot.wittyMode) {
            "Bu sürüş durumuna göre taze, tekrara düşmeyen, samimi ve hafif esprili tek bir kısa yorum söyle."
        } else {
            "Bu sürüş durumuna göre kısa, net ve güvenli sürüş odaklı tek bir özet söyle."
        }
        return streamReply(prompt, snapshot, onPartialText)
    }

    suspend fun streamBriefing(
        snapshot: DrivingContextSnapshot,
        onPartialText: (String) -> Unit
    ): String {
        return streamReply(
            userPrompt = "Mevcut hız, mesafe, süre, eğim ve hava durumunu birleştirip kısa bir sesli sürüş brifingi ver.",
            snapshot = snapshot,
            onPartialText = onPartialText
        )
    }
}
