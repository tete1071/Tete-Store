package com.example.ai

import android.util.Log
import com.example.data.poi.PoiUiState
import com.example.data.weather.WeatherUiState
import com.example.location.TelemetryState
import com.example.location.VoiceAlertManager
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import java.util.UUID
import kotlin.math.roundToInt

data class AiChatMessage(
    val id: String = UUID.randomUUID().toString(),
    val isUser: Boolean,
    val text: String,
    val commandBadge: String? = null,
    val timestampMillis: Long = System.currentTimeMillis()
)

sealed interface AiUiState {
    data object Idle : AiUiState
    data object Loading : AiUiState
    data class Error(val message: String) : AiUiState
}

class AiAssistantStateHolder(
    private val repository: DrivingAiAssistantRepository,
    val voiceController: VoiceChatController,
    private val voiceAlertManager: VoiceAlertManager
) {
    private val _messages = MutableStateFlow<List<AiChatMessage>>(emptyList())
    val messages: StateFlow<List<AiChatMessage>> = _messages.asStateFlow()

    private val _uiState = MutableStateFlow<AiUiState>(AiUiState.Idle)
    val uiState: StateFlow<AiUiState> = _uiState.asStateFlow()

    private val _autoSpeakReplies = MutableStateFlow(true)
    val autoSpeakReplies: StateFlow<Boolean> = _autoSpeakReplies.asStateFlow()

    private val _handsFreeMode = MutableStateFlow(false)
    val handsFreeMode: StateFlow<Boolean> = _handsFreeMode.asStateFlow()

    val voiceListenState: StateFlow<VoiceListenState> = voiceController.listenState
    val isSpeaking: StateFlow<Boolean> = voiceAlertManager.isSpeaking

    fun toggleAutoSpeak() {
        val next = !_autoSpeakReplies.value
        _autoSpeakReplies.value = next
        if (!next) {
            voiceAlertManager.stopSpeaking()
        }
    }

    fun toggleHandsFreeMode() {
        val next = !_handsFreeMode.value
        _handsFreeMode.value = next
        if (next && !_autoSpeakReplies.value) {
            _autoSpeakReplies.value = true
        }
    }

    fun setHandsFreeMode(enabled: Boolean) {
        _handsFreeMode.value = enabled
        if (enabled && !_autoSpeakReplies.value) {
            _autoSpeakReplies.value = true
        }
    }

    fun stopSpeaking() {
        voiceAlertManager.stopSpeaking()
    }

    fun clearConversation() {
        repository.clearHistory()
        _messages.value = emptyList()
        _uiState.value = AiUiState.Idle
        voiceController.clearError()
        voiceAlertManager.stopSpeaking()
    }

    fun dismissError() {
        if (_uiState.value is AiUiState.Error) {
            _uiState.value = AiUiState.Idle
        }
        voiceController.clearError()
    }

    suspend fun submitPrompt(
        rawPrompt: String,
        telemetry: TelemetryState,
        weatherState: WeatherUiState,
        poiState: PoiUiState,
        activeRadioName: String?,
        isRadioPlaying: Boolean,
        availableRadioNames: List<String>,
        executeAction: suspend (AssistantAction, String?) -> String?
    ) {
        val prompt = rawPrompt.trim()
        if (prompt.isEmpty() || _uiState.value is AiUiState.Loading) return

        voiceAlertManager.stopSpeaking()
        _messages.update { it + AiChatMessage(isUser = true, text = prompt) }
        _uiState.value = AiUiState.Loading

        val snapshot = buildSnapshot(
            telemetry = telemetry,
            weatherState = weatherState,
            poiState = poiState,
            activeRadioName = activeRadioName,
            isRadioPlaying = isRadioPlaying,
            availableRadioNames = availableRadioNames
        )

        try {
            val result = repository.sendMessage(prompt, snapshot)
            val badge = if (result.action != AssistantAction.NONE) {
                executeAction(result.action, result.actionParam)
            } else {
                null
            }
            _messages.update {
                it + AiChatMessage(
                    isUser = false,
                    text = result.replyText,
                    commandBadge = badge
                )
            }
            _uiState.value = AiUiState.Idle
            if (_autoSpeakReplies.value && result.replyText.isNotBlank()) {
                voiceAlertManager.speakAssistantReply(result.replyText)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "AI assistant request timed out", e)
            _uiState.value = AiUiState.Error(
                "Yanıt zaman aşımına uğradı. İnternet bağlantınızı kontrol edip tekrar deneyin."
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "AI assistant request failed", e)
            val rawMessage = e.localizedMessage.orEmpty()
            val friendly = when {
                rawMessage.contains("Default FirebaseApp is not initialized", ignoreCase = true) ->
                    "Firebase bu kurulu APK'da başlatılamadı. Güncel sürümü yeniden derleyip yükleyin."
                rawMessage.isNotBlank() -> rawMessage
                else -> "Asistana ulaşılamadı. Bağlantınızı kontrol edin."
            }
            _uiState.value = AiUiState.Error(friendly)
        }
    }

    private fun buildSnapshot(
        telemetry: TelemetryState,
        weatherState: WeatherUiState,
        poiState: PoiUiState,
        activeRadioName: String?,
        isRadioPlaying: Boolean,
        availableRadioNames: List<String>
    ): DrivingContextSnapshot {
        val weatherSummary = when (weatherState) {
            WeatherUiState.Loading -> "Yükleniyor"
            is WeatherUiState.Error -> weatherState.cached?.let {
                "${it.locationName}: ${it.temperatureC}°C, ${it.conditionText}"
            } ?: "Alınamadı"
            is WeatherUiState.Success -> {
                val info = weatherState.info
                "${info.locationName}: ${info.temperatureC}°C, ${info.conditionText}, rüzgar ${info.windSpeedKmh} km/s. ${info.drivingAdvice}"
            }
        }

        val distanceKm = telemetry.distanceMeters / 1000.0
        val distanceLabel = if (telemetry.distanceMeters < 1000.0) {
            "${telemetry.distanceMeters.roundToInt()} metre"
        } else {
            String.format("%.2f km", distanceKm)
        }

        val nearbyPoiSummary = (poiState as? PoiUiState.Success)?.items
            ?.take(6)
            ?.joinToString("; ") { "${it.name} (${it.category.label}, ${it.distanceMeters.roundToInt()} m)" }
            .orEmpty()

        return DrivingContextSnapshot(
            currentSpeedKmh = telemetry.currentSpeedKmh.roundToInt(),
            avgSpeedKmh = telemetry.avgSpeedKmh.roundToInt(),
            distanceLabel = distanceLabel,
            isTracking = telemetry.isTracking,
            weatherSummary = weatherSummary,
            activeRadioName = activeRadioName,
            isRadioPlaying = isRadioPlaying,
            availableRadioNames = availableRadioNames,
            nearbyPoiSummary = nearbyPoiSummary
        )
    }

    companion object {
        private const val TAG = "AiAssistantState"
    }
}
