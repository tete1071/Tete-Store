package com.example.ai

import android.content.Context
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
import org.json.JSONArray
import java.util.Locale

private const val TAG = "GeminiRoadAssistant"
private const val PRIMARY_TIMEOUT_MS = 20_000L
private const val FALLBACK_TIMEOUT_MS = 25_000L
private const val GREETING_TIMEOUT_MS = 4_500L
private const val PREFS_AI_MEMORY = "yoldostu_ai_memory"
private const val KEY_RECENT_REPLIES = "recent_replies_json"
private const val MAX_PERSISTED_REPLIES = 18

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
    val activeMediaSummary: String? = null,
    val districtName: String? = null
)

class GeminiRoadAssistant(context: Context? = null) {

    private val memoryPrefs = context?.applicationContext
        ?.getSharedPreferences(PREFS_AI_MEMORY, Context.MODE_PRIVATE)

    private val recentTurns = ArrayDeque<Pair<String, String>>(6)
    private val recentReplies = ArrayDeque<String>(MAX_PERSISTED_REPLIES)

    init {
        loadRecentReplies()
    }

    private fun loadRecentReplies() {
        val raw = memoryPrefs?.getString(KEY_RECENT_REPLIES, null) ?: return
        runCatching {
            val arr = JSONArray(raw)
            synchronized(recentReplies) {
                recentReplies.clear()
                for (i in 0 until arr.length()) {
                    val item = arr.optString(i).trim()
                    if (item.isNotEmpty()) {
                        recentReplies.addLast(item)
                    }
                }
                while (recentReplies.size > MAX_PERSISTED_REPLIES) {
                    recentReplies.removeFirst()
                }
            }
        }
    }

    private fun recordReply(reply: String) {
        val clean = reply.trim().take(220)
        if (clean.isBlank()) return
        val snapshotList = synchronized(recentReplies) {
            if (recentReplies.lastOrNull().equals(clean, ignoreCase = true)) {
                return
            }
            if (recentReplies.size >= MAX_PERSISTED_REPLIES) {
                recentReplies.removeFirst()
            }
            recentReplies.addLast(clean)
            recentReplies.toList()
        }
        memoryPrefs?.edit()?.apply {
            val arr = JSONArray()
            snapshotList.forEach { arr.put(it) }
            putString(KEY_RECENT_REPLIES, arr.toString())
            apply()
        }
    }

    private fun buildAvoidListBlock(): String {
        val recent = synchronized(recentReplies) { recentReplies.toList().takeLast(10) }
        if (recent.isEmpty()) return ""
        return buildString {
            append("Aşağıdaki daha önce söylediğin cümleleri, kalıpları veya aynı giriş kelimelerini KESİNLİKLE tekrarlama:\n")
            recent.forEach { append("- ").append(it).append('\n') }
        }
    }

    private val systemPrompt = content {
        text(
            """
            Sen YolDostu araç içi sesli asistanısın. Canlı, zeki, yaratıcı ve akıcı Türkçe konuşursun.
            Kurallar:
            - Her yanıtında özgün ve taze ifadeler kullan; daha önce söylediğin kalıpları ve aynı giriş kelimelerini asla tekrarlama.
            - Esprili/yaratıcı mod açıksa Türkçeye yakışan sevimli, anlaşılır yeni bileşik kelimeler veya özgün benzetmeler de türet (örneğin yolkeyfi, asfaltdostu, rüzgardansı, kahvemolası havası, bulutneşesi gibi abartmadan doğal biçimde).
            - Sürücü genel bilgi, sohbet, hava durumu, öneri, yol/sürüş veya teknik soru sorduğunda önce doğrudan ve doğru cevabı ver; gerekirse anlık sürüş bağlamını doğal biçimde ekle.
            - Yanıtların araç içinde sesli okunmaya uygun, akıcı ve kısa olsun (en fazla 1-2 cümle, yaklaşık 15-38 kelime).
            - Canlı trafik yoğunluğu veya mekan açık/kapalı bilgisi gibi elinde olmayan bir veriyi asla uydurma.
            - Markdown, emoji, madde işareti, tırnak veya yıldız (*) kullanma.
            - Hız limiti belirgin şekilde aşılıyorsa güvenliği nazikçe hatırlat.
            """.trimIndent()
        )
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        temp: Float = 1.0f
    ): GenerativeModel =
        Firebase.ai.generativeModel(
            modelName = modelName,
            systemInstruction = systemPrompt,
            generationConfig = generationConfig {
                maxOutputTokens = 1024
                temperature = temp
                topP = 0.95f
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            }
        )

    private val primaryModel by lazy {
        // gemini-4-hydrogen requires LOW (rejects MINIMAL with HTTP 400).
        createModel(modelName = "gemini-4-hydrogen", level = ThinkingLevel.LOW, temp = 1.0f)
    }

    private val fallbackModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL, temp = 1.0f)
    }

    private val fastGreetingModel by lazy {
        createModel(modelName = "gemini-3.5-flash-lite", level = ThinkingLevel.MINIMAL, temp = 1.15f)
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

    private fun cleanOutput(raw: String): String {
        return raw
            .replace("*", "")
            .replace("`", "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }

    private fun formatContext(snapshot: DrivingContextSnapshot): String {
        val parts = mutableListOf<String>()
        if (snapshot.driverName.isNotBlank()) parts.add("Sürücü: ${snapshot.driverName.trim()}")
        if (!snapshot.carModel.isNullOrBlank()) parts.add("Araç: ${snapshot.carModel.trim()}")
        if (!snapshot.districtName.isNullOrBlank()) parts.add("İlçe: ${snapshot.districtName.trim()}")
        parts.add("Anlık hız: ${snapshot.speedKmh} km/s")
        if (snapshot.speedLimitKmh > 0) parts.add("Hız limiti: ${snapshot.speedLimitKmh} km/s")
        if (snapshot.avgSpeedKmh > 0) parts.add("Ortalama hız: ${snapshot.avgSpeedKmh} km/s")
        if (snapshot.distanceKm > 0.1) {
            parts.add("Mesafe: ${String.format(Locale.US, "%.1f", snapshot.distanceKm)} km")
        }
        if (snapshot.elapsedMinutes > 0) parts.add("Süre: ${snapshot.elapsedMinutes} dk")
        snapshot.slopePercent?.let {
            parts.add("Yol eğimi: %${String.format(Locale.US, "%.1f", it)}")
        }
        if (!snapshot.weatherSummary.isNullOrBlank()) {
            parts.add("Hava: ${snapshot.weatherSummary}")
        }
        if (!snapshot.activeMediaSummary.isNullOrBlank()) {
            parts.add("Çalan medya: ${snapshot.activeMediaSummary}")
        }
        parts.add(
            "Mod: ${
                if (snapshot.wittyMode) {
                    "Sıcak, yaratıcı, hafif esprili ve yeni kelimeler türeten"
                } else {
                    "Sade, doğal, tekrarsız ve bilgilendirici"
                }
            }"
        )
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
        val avoidBlock = buildAvoidListBlock()
        val composedPrompt = buildString {
            append("Anlık sürüş durumu: ").append(formatContext(snapshot)).append('\n')
            if (historyBlock.isNotEmpty()) append(historyBlock)
            if (avoidBlock.isNotEmpty()) append(avoidBlock)
            append("Çeşitlilik kodu: ").append(System.currentTimeMillis() % 9973).append('\n')
            append("Sürücünün yeni sorusu/isteği: ").append(userPrompt)
        }

        val finalReply = runWithFallback { model ->
            val accumulated = StringBuilder()
            model.generateContentStream(composedPrompt).collect { chunk ->
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onPartialText(cleanOutput(accumulated.toString()))
                }
            }
            cleanOutput(accumulated.toString())
        }

        if (finalReply.isNotBlank()) {
            synchronized(recentTurns) {
                if (recentTurns.size >= 6) recentTurns.removeFirst()
                recentTurns.addLast(userPrompt.trim().take(180) to finalReply.take(260))
            }
            recordReply(finalReply)
        }
        return finalReply
    }

    /**
     * Generates a fresh, non-repeating Turkish startup greeting naming the current district
     * ("ilçe") and live weather, inventing new playful phrasing every time the car starts.
     * Uses fast gemini-3.5-flash-lite with a tight timeout so startup speech feels instant.
     */
    suspend fun generateStartupGreeting(
        driverName: String,
        districtName: String,
        temperatureC: Int,
        conditionText: String,
        wittyMode: Boolean,
        includeSalutation: Boolean = false
    ): String? {
        val cleanDistrict = districtName.trim()
        if (cleanDistrict.isEmpty()) return null
        val hour = java.util.Calendar.getInstance().get(java.util.Calendar.HOUR_OF_DAY)
        val timeSlot = when (hour) {
            in 5..11 -> "sabah"
            in 12..17 -> "öğle/ikindi"
            in 18..22 -> "akşam"
            else -> "gece"
        }
        val avoidBlock = buildAvoidListBlock()
        val prompt = buildString {
            append("Araç yeni çalıştı. ")
            append("Zaman: ").append(timeSlot).append(". ")
            append("Bulunulan ilçe: ").append(cleanDistrict).append(". ")
            append("Hava: ").append(temperatureC).append(" derece, ").append(conditionText).append(". ")
            if (includeSalutation && driverName.isNotBlank()) {
                append("Hitap: ").append(driverName.trim()).append(". ")
            } else {
                append("Hitabı söyleme çünkü hitap ayrıca okundu; doğrudan karşılama ve hava cümlesini kur. ")
            }
            if (wittyMode) {
                append("Tek seferde akıcı 1-2 kısa cümle yaz. İlçe adını ve dereceyle hava durumunu mutlaka geçir. ")
                append("Her zamanki klişe 'iyi sürüşler / hoş geldiniz' kalıplarının dışına çık; taze, yaratıcı bir ifade ve Türkçeye yakışan sevimli yeni bir bileşik kelime de türet.")
            } else {
                append("Tek seferde akıcı 1-2 kısa ve doğal cümle yaz. İlçe adını, dereceyi ve hava durumunu mutlaka geçir. Özgün ve tekrarsız olsun.")
            }
            append("\nÇeşitlilik anahtarı: ").append(System.nanoTime() % 100000).append('\n')
            if (avoidBlock.isNotEmpty()) append(avoidBlock)
        }
        return try {
            val result = withTimeout(GREETING_TIMEOUT_MS) {
                val resp = fastGreetingModel.generateContent(prompt)
                cleanOutput(resp.text.orEmpty())
            }
            if (result.isNotBlank()) {
                recordReply(result)
                result
            } else {
                null
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.w(TAG, "Startup AI greeting unavailable, will use local creative generator", e)
            null
        }
    }

    suspend fun streamRoadRemark(
        snapshot: DrivingContextSnapshot,
        onPartialText: (String) -> Unit
    ): String {
        val prompt = if (snapshot.wittyMode) {
            "Bu sürüş durumuna göre tamamen taze, önceki sözlerinden farklı, özgün kelimeler veya yeni bileşik bir ifade içeren samimi ve hafif esprili tek bir kısa yorum söyle."
        } else {
            "Bu sürüş durumuna göre kısa, net, tekrarsız ve güvenli sürüş odaklı tek bir yorum söyle."
        }
        return streamReply(prompt, snapshot, onPartialText)
    }

    suspend fun streamBriefing(
        snapshot: DrivingContextSnapshot,
        onPartialText: (String) -> Unit
    ): String {
        return streamReply(
            userPrompt = "Bulunulan ilçe, mevcut hız, mesafe, süre, eğim ve hava durumunu özgün ve taze ifadelerle birleştirip kısa bir sesli sürüş brifingi ver.",
            snapshot = snapshot,
            onPartialText = onPartialText
        )
    }

    /**
     * Explains real OBD-II Mode 03 Diagnostic Trouble Codes (DTCs) in plain Turkish
     * with immediate driving safety guidance (whether to stop or proceed to service).
     */
    suspend fun explainDtcCodes(
        codes: List<String>,
        snapshot: DrivingContextSnapshot,
        coolantTempC: Int? = null,
        batteryVoltage: Float? = null,
        onPartialText: (String) -> Unit
    ): String {
        val cleanCodes = codes.map { it.trim().uppercase(Locale.US) }.filter { it.isNotBlank() }.distinct()
        require(cleanCodes.isNotEmpty()) { "No DTC codes provided" }
        val extra = buildString {
            coolantTempC?.let { append(" Motor suyu sıcaklığı: ${it}°C.") }
            batteryVoltage?.let { append(" Akü voltajı: ${String.format(Locale.US, "%.1f", it)}V.") }
        }
        val prompt = buildString {
            append("Araçtan okunan gerçek OBD-II arıza kodları: ")
            append(cleanCodes.joinToString(", "))
            append('.')
            append(extra)
            append(" Bu kodların sürücünün anlayacağı sade Türkçe ile ne anlama geldiğini, ")
            append("yola devam etmenin güvenli olup olmadığını ve ne yapılması gerektiğini en fazla 2-3 kısa cümleyle sesli okunmaya uygun biçimde açıkla. ")
            append("Kodları uydurma, emoji ve madde işareti kullanma.")
        }
        return streamReply(
            userPrompt = prompt,
            snapshot = snapshot,
            onPartialText = onPartialText
        )
    }
}
