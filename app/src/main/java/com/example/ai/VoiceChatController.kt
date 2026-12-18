package com.example.ai

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

sealed interface VoiceListenState {
    data object Idle : VoiceListenState
    data class Listening(val partialText: String = "") : VoiceListenState
    data class Error(val message: String) : VoiceListenState
}

class VoiceChatController(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null

    private val _listenState = MutableStateFlow<VoiceListenState>(VoiceListenState.Idle)
    val listenState: StateFlow<VoiceListenState> = _listenState.asStateFlow()

    fun isAvailable(): Boolean = runCatching {
        SpeechRecognizer.isRecognitionAvailable(context)
    }.getOrDefault(false)

    fun startListening(onFinalResult: (String) -> Unit) {
        if (!isAvailable()) {
            _listenState.value = VoiceListenState.Error(
                "Bu cihazda ses tanıma servisi bulunamadı. Yazarak sohbet edebilirsiniz."
            )
            return
        }

        stopListening()

        runCatching {
            val recognizer = SpeechRecognizer.createSpeechRecognizer(context)
            recognizer.setRecognitionListener(object : RecognitionListener {
                override fun onReadyForSpeech(params: Bundle?) {
                    _listenState.value = VoiceListenState.Listening("")
                }

                override fun onBeginningOfSpeech() = Unit
                override fun onRmsChanged(rmsdB: Float) = Unit
                override fun onBufferReceived(buffer: ByteArray?) = Unit

                override fun onEndOfSpeech() {
                    // Wait for onResults or onError
                }

                override fun onError(error: Int) {
                    val msg = when (error) {
                        SpeechRecognizer.ERROR_AUDIO -> "Ses kaydı alınamadı."
                        SpeechRecognizer.ERROR_NO_MATCH -> "Söylediğiniz anlaşılamadı, tekrar deneyin."
                        SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Ses algılanmadı."
                        SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT ->
                            "Ses tanıma için internet bağlantısı gerekiyor."
                        SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS ->
                            "Mikrofon izni verilmedi."
                        else -> "Ses tanıma başlatılamadı (kod $error)."
                    }
                    _listenState.value = VoiceListenState.Error(msg)
                    destroyRecognizer()
                }

                override fun onResults(results: Bundle?) {
                    val matches = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                    val spoken = matches?.firstOrNull()?.trim().orEmpty()
                    _listenState.value = VoiceListenState.Idle
                    destroyRecognizer()
                    if (spoken.isNotEmpty()) {
                        onFinalResult(spoken)
                    } else {
                        _listenState.value = VoiceListenState.Error("Söylediğiniz anlaşılamadı.")
                    }
                }

                override fun onPartialResults(partialResults: Bundle?) {
                    val partial = partialResults
                        ?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                        ?.firstOrNull()
                        .orEmpty()
                    if (partial.isNotBlank()) {
                        _listenState.value = VoiceListenState.Listening(partial)
                    }
                }

                override fun onEvent(eventType: Int, params: Bundle?) = Unit
            })

            val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                putExtra(
                    RecognizerIntent.EXTRA_LANGUAGE_MODEL,
                    RecognizerIntent.LANGUAGE_MODEL_FREE_FORM
                )
                putExtra(RecognizerIntent.EXTRA_LANGUAGE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_LANGUAGE_PREFERENCE, "tr-TR")
                putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
            }
            speechRecognizer = recognizer
            _listenState.value = VoiceListenState.Listening("")
            recognizer.startListening(intent)
        }.onFailure { err ->
            _listenState.value = VoiceListenState.Error(
                err.localizedMessage ?: "Mikrofon dinleme başlatılamadı."
            )
            destroyRecognizer()
        }
    }

    fun stopListening() {
        runCatching { speechRecognizer?.stopListening() }
        destroyRecognizer()
        if (_listenState.value is VoiceListenState.Listening) {
            _listenState.value = VoiceListenState.Idle
        }
    }

    fun clearError() {
        if (_listenState.value is VoiceListenState.Error) {
            _listenState.value = VoiceListenState.Idle
        }
    }

    fun destroyRecognizer() {
        runCatching { speechRecognizer?.destroy() }
        speechRecognizer = null
    }
}
