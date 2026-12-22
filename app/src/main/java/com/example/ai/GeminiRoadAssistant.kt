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
    val wittyMode: Boolean
)

class GeminiRoadAssistant {

    private val systemPrompt = content {
        text(
            """
            Sen YolDostu uygulamasının Türkçe konuşan, samimi ve güvenli sürüş odaklı araç içi sesli asistanısın.
            Kurallar:
            - Daima doğal Türkçe konuş.
            - Yanıtların sesli okunmaya uygun, en fazla 1-2 kısa cümle olsun (yaklaşık 15-35 kelime).
            - Sürücünün dikkatini dağıtma; markdown, emoji, madde işareti veya yıldız (*) kullanma.
            - Esprili mod açıksa sıcak, hafif mizahi ve zekice yorumlar yap; kapalıysa net ve sakin bilgi ver.
            - Hız limiti aşılıyorsa önceliği her zaman nazikçe güvenliğe ver.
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
        parts.add("Mod: ${if (snapshot.wittyMode) "Esprili ve sıcak" else "Sade ve bilgilendirici"}")
        return parts.joinToString(" | ")
    }

    suspend fun streamReply(
        userPrompt: String,
        snapshot: DrivingContextSnapshot,
        onPartialText: (String) -> Unit
    ): String {
        val composedPrompt = """
            Anlık sürüş durumu: ${formatContext(snapshot)}
            İstek: $userPrompt
        """.trimIndent()

        return runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(composedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(accumulated.toString())
                }
            }
            accumulated.toString().trim()
        }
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
