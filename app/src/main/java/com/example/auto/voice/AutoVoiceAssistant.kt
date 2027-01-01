package com.example.auto.voice

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.util.Log
import androidx.core.content.ContextCompat
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

enum class AutoVoiceStatus {
    IDLE,
    LISTENING,
    PROCESSING,
    SUCCESS,
    ERROR,
    PERMISSION_REQUIRED
}

data class AutoVoiceUiState(
    val isVisible: Boolean = false,
    val status: AutoVoiceStatus = AutoVoiceStatus.IDLE,
    val transcript: String = "",
    val feedbackText: String = "",
    val rmsDb: Float = 0f
)

/**
 * Push-to-talk Turkish speech recognition engine backed by Android's built-in SpeechRecognizer.
 * Designed for maximum stability inside vehicles: no continuous background wake-word drain,
 * clean main-thread lifecycle management, and automatic audio handoff callbacks.
 */
class AutoVoiceAssistant(
    context: Context,
    private val onTranscriptReady: (String) -> String?,
    private val onRestoreAudioIfNeeded: () -> Unit,
    private val onPrepareAudioForListening: () -> Unit
) {
    private val appContext = context.applicationContext
    private val mainHandler = Handler(Looper.getMainLooper())
    private var recognizer: SpeechRecognizer? = null
    private var autoDismissRunnable: Runnable? = null
    private var busyRetryAttempted: Boolean = false
    private var retryRunnable: Runnable? = null
    private var activeSessionId: Long = 0L
    private var lastStartTapMs: Long = 0L

    private val _state = MutableStateFlow(AutoVoiceUiState())
    val state: StateFlow<AutoVoiceUiState> = _state.asStateFlow()

    fun hasRecordAudioPermission(): Boolean {
        return ContextCompat.checkSelfPermission(
            appContext,
            Manifest.permission.RECORD_AUDIO
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun startListening() {
        mainHandler.post {
            val now = System.currentTimeMillis()
            if (_state.value.status == AutoVoiceStatus.LISTENING && now - lastStartTapMs < 900L) {
                return@post
            }
            lastStartTapMs = now
            cancelPendingDismiss()
            if (!hasRecordAudioPermission()) {
                _state.value = AutoVoiceUiState(
                    isVisible = true,
                    status = AutoVoiceStatus.PERMISSION_REQUIRED,
                    feedbackText = "Sesli komut için telefon uygulamasından mikrofon iznini onaylayın."
                )
                scheduleAutoDismiss(4200L)
                return@post
            }

            if (!SpeechRecognizer.isRecognitionAvailable(appContext)) {
                _state.value = AutoVoiceUiState(
                    isVisible = true,
                    status = AutoVoiceStatus.ERROR,
                    feedbackText = "Bu cihazda konuşma tanıma servisi kullanılamıyor."
                )
                scheduleAutoDismiss(3200L)
                return@post
            }

            busyRetryAttempted = false
            cancelPendingRetry()
            onPrepareAudioForListening()
            val sessionId = ++activeSessionId
            destroyRecognizerLocked()

            val sr = runCatching { SpeechRecognizer.createSpeechRecognizer(appContext) }
                .onFailure { err -> Log.w("AutoVoiceAssistant", "createSpeechRecognizer failed", err) }
                .getOrNull()
            if (sr == null) {
                onRestoreAudioIfNeeded()
                _state.value = AutoVoiceUiState(
                    isVisible = true,
                    status = AutoVoiceStatus.ERROR,
                    feedbackText = "Mikrofon başlatılamadı."
                )
                scheduleAutoDismiss(2800L)
                return@post
            }

            recognizer = sr
            sr.setRecognitionListener(createSessionListener(sessionId))

            _state.value = AutoVoiceUiState(
                isVisible = true,
                status = AutoVoiceStatus.LISTENING,
                transcript = "",
                feedbackText = "Dinliyorum... Komutunuzu söyleyin."
            )

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 3)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_COMPLETE_SILENCE_LENGTH_MILLIS, 1800L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_POSSIBLY_COMPLETE_SILENCE_LENGTH_MILLIS, 1400L)
                putExtra(RecognizerIntent.EXTRA_SPEECH_INPUT_MINIMUM_LENGTH_MILLIS, 1200L)
            }

            val started = runCatching { sr.startListening(intent); true }.getOrDefault(false)
            if (!started) {
                destroyRecognizerLocked()
                onRestoreAudioIfNeeded()
                _state.value = AutoVoiceUiState(
                    isVisible = true,
                    status = AutoVoiceStatus.ERROR,
                    feedbackText = "Ses tanıma başlatılamadı."
                )
                scheduleAutoDismiss(2600L)
            }
        }
    }

    fun cancelAndDismiss() {
        mainHandler.post {
            activeSessionId++
            cancelPendingDismiss()
            val wasListening = _state.value.status == AutoVoiceStatus.LISTENING
            destroyRecognizerLocked()
            if (wasListening) {
                onRestoreAudioIfNeeded()
            }
            _state.value = AutoVoiceUiState()
        }
    }

    fun showProcessing(transcript: String, message: String = "Düşünüyorum...") {
        mainHandler.post {
            cancelPendingDismiss()
            _state.value = AutoVoiceUiState(
                isVisible = true,
                status = AutoVoiceStatus.PROCESSING,
                transcript = transcript,
                feedbackText = message
            )
        }
    }

    fun updateStreamingFeedback(transcript: String, text: String) {
        mainHandler.post {
            cancelPendingDismiss()
            _state.value = AutoVoiceUiState(
                isVisible = true,
                status = AutoVoiceStatus.PROCESSING,
                transcript = transcript,
                feedbackText = text
            )
        }
    }

    fun showFinalFeedback(
        transcript: String,
        text: String,
        isError: Boolean = false,
        dismissAfterMs: Long = if (isError) 4500L else 6200L
    ) {
        mainHandler.post {
            cancelPendingDismiss()
            _state.value = AutoVoiceUiState(
                isVisible = true,
                status = if (isError) AutoVoiceStatus.ERROR else AutoVoiceStatus.SUCCESS,
                transcript = transcript,
                feedbackText = text
            )
            scheduleAutoDismiss(dismissAfterMs)
        }
    }

    fun release() {
        mainHandler.post {
            activeSessionId++
            cancelPendingDismiss()
            destroyRecognizerLocked()
            _state.value = AutoVoiceUiState()
        }
    }

    private fun destroyRecognizerLocked() {
        recognizer?.let { sr ->
            runCatching { sr.cancel() }
            runCatching { sr.destroy() }
        }
        recognizer = null
    }

    private fun cancelPendingRetry() {
        retryRunnable?.let { mainHandler.removeCallbacks(it) }
        retryRunnable = null
    }

    private fun cancelPendingDismiss() {
        cancelPendingRetry()
        autoDismissRunnable?.let { mainHandler.removeCallbacks(it) }
        autoDismissRunnable = null
    }

    private fun scheduleAutoDismiss(delayMs: Long) {
        cancelPendingDismiss()
        val runnable = Runnable {
            _state.value = AutoVoiceUiState()
        }
        autoDismissRunnable = runnable
        mainHandler.postDelayed(runnable, delayMs)
    }

    private fun createSessionListener(sessionId: Long): RecognitionListener = object : RecognitionListener {
        private fun isCurrentSession(): Boolean = sessionId == activeSessionId

        override fun onReadyForSpeech(params: Bundle?) {
            if (!isCurrentSession()) return
            _state.update {
                it.copy(
                    isVisible = true,
                    status = AutoVoiceStatus.LISTENING,
                    feedbackText = "Dinliyorum... Komut verin ya da soru sorun."
                )
            }
        }

        override fun onBeginningOfSpeech() = Unit

        override fun onRmsChanged(rmsdB: Float) {
            if (!isCurrentSession()) return
            _state.update { it.copy(rmsDb = rmsdB.coerceIn(0f, 12f)) }
        }

        override fun onBufferReceived(buffer: ByteArray?) = Unit

        override fun onEndOfSpeech() {
            if (!isCurrentSession()) return
            _state.update {
                it.copy(
                    status = AutoVoiceStatus.PROCESSING,
                    feedbackText = "Komut işleniyor..."
                )
            }
        }

        override fun onError(error: Int) {
            if (!isCurrentSession()) return
            destroyRecognizerLocked()
            if (error == SpeechRecognizer.ERROR_RECOGNIZER_BUSY && !busyRetryAttempted) {
                busyRetryAttempted = true
                Log.w("AutoVoiceAssistant", "SpeechRecognizer busy; retrying once in 450ms")
                val r = Runnable {
                    retryRunnable = null
                    startListening()
                }
                retryRunnable = r
                mainHandler.postDelayed(r, 450L)
                return
            }
            Log.w("AutoVoiceAssistant", "SpeechRecognizer error code=$error")
            onRestoreAudioIfNeeded()
            val message = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Ses kaydı alınamadı."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                    "Ağ bağlantısı yavaş, tekrar deneyin."
                SpeechRecognizer.ERROR_NO_MATCH, SpeechRecognizer.ERROR_SPEECH_TIMEOUT ->
                    "Ses algılanamadı. Tekrar deneyin."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                    "Mikrofon izni gerekli."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY ->
                    "Ses servisi meşgul, biraz sonra deneyin."
                else -> "Komut anlaşılamadı."
            }
            _state.value = AutoVoiceUiState(
                isVisible = true,
                status = if (error == SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS) {
                    AutoVoiceStatus.PERMISSION_REQUIRED
                } else {
                    AutoVoiceStatus.ERROR
                },
                feedbackText = message
            )
            scheduleAutoDismiss(2600L)
        }

        override fun onResults(results: Bundle?) {
            if (!isCurrentSession()) return
            destroyRecognizerLocked()
            val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION).orEmpty()
            val best = matches.firstOrNull { it.isNotBlank() }.orEmpty()
            if (best.isBlank()) {
                onRestoreAudioIfNeeded()
                _state.value = AutoVoiceUiState(
                    isVisible = true,
                    status = AutoVoiceStatus.ERROR,
                    feedbackText = "Söylediğiniz anlaşılamadı."
                )
                scheduleAutoDismiss(2400L)
                return
            }
            val feedback = onTranscriptReady(best)
            if (feedback != null) {
                _state.value = AutoVoiceUiState(
                    isVisible = true,
                    status = AutoVoiceStatus.SUCCESS,
                    transcript = best,
                    feedbackText = feedback
                )
                scheduleAutoDismiss(2600L)
            } else {
                // Async AI reply is running; keep overlay visible in PROCESSING mode
                cancelPendingDismiss()
                _state.value = AutoVoiceUiState(
                    isVisible = true,
                    status = AutoVoiceStatus.PROCESSING,
                    transcript = best,
                    feedbackText = "Düşünüyorum..."
                )
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            if (!isCurrentSession()) return
            val partial = partialResults
                ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull { it.isNotBlank() }
                .orEmpty()
            if (partial.isNotBlank()) {
                _state.update { it.copy(transcript = partial) }
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) = Unit
    }
}
