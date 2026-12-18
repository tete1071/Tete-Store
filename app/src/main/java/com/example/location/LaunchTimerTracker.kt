package com.example.location

import android.os.SystemClock
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

enum class LaunchTimerPhase(val label: String) {
    IDLE("HAZIR DEĞİL"),
    ARMED("KALKIŞ BEKLENİYOR"),
    RUNNING("ÖLÇÜLÜYOR"),
    FINISHED("TAMAMLANDI")
}

data class LaunchTimerState(
    val phase: LaunchTimerPhase = LaunchTimerPhase.IDLE,
    val elapsedSec: Float = 0f,
    val split0To60Sec: Float? = null,
    val lastResultSec: Float? = null,
    val bestResultSec: Float? = null
)

class LaunchTimerTracker(
    private val scope: CoroutineScope,
    private val onNewBest: (Float) -> Unit
) {
    private val _state = MutableStateFlow(LaunchTimerState())
    val state: StateFlow<LaunchTimerState> = _state.asStateFlow()

    private var startElapsedRealtimeMs: Long = 0L
    private var tickJob: Job? = null

    fun syncBest(bestSec: Float?) {
        _state.update { current ->
            val merged = when {
                bestSec == null -> current.bestResultSec
                current.bestResultSec == null -> bestSec
                else -> minOf(current.bestResultSec, bestSec)
            }
            current.copy(bestResultSec = merged)
        }
    }

    fun arm(currentSpeedKmh: Float) {
        tickJob?.cancel()
        tickJob = null
        val phase = LaunchTimerPhase.ARMED
        _state.update {
            it.copy(
                phase = phase,
                elapsedSec = 0f,
                split0To60Sec = null
            )
        }
        // If already moving slowly right as user presses arm, stay armed until standstill or re-launch.
        if (currentSpeedKmh > 12f) {
            return
        }
    }

    fun reset() {
        tickJob?.cancel()
        tickJob = null
        _state.update {
            it.copy(
                phase = LaunchTimerPhase.IDLE,
                elapsedSec = 0f,
                split0To60Sec = null
            )
        }
    }

    fun onSpeedSample(speedKmh: Float) {
        val current = _state.value
        when (current.phase) {
            LaunchTimerPhase.ARMED -> {
                if (speedKmh >= LAUNCH_START_KMH && speedKmh < TARGET_KMH) {
                    startElapsedRealtimeMs = SystemClock.elapsedRealtime()
                    _state.update {
                        it.copy(
                            phase = LaunchTimerPhase.RUNNING,
                            elapsedSec = 0f,
                            split0To60Sec = null
                        )
                    }
                    startTickLoop()
                }
            }
            LaunchTimerPhase.RUNNING -> {
                val elapsed = ((SystemClock.elapsedRealtime() - startElapsedRealtimeMs) / 1000f)
                    .coerceAtLeast(0f)
                val updatedSplit = if (current.split0To60Sec == null && speedKmh >= SPLIT_KMH) {
                    elapsed
                } else {
                    current.split0To60Sec
                }

                if (speedKmh >= TARGET_KMH) {
                    tickJob?.cancel()
                    tickJob = null
                    val finalTime = elapsed.coerceAtLeast(0.5f)
                    val isNewBest = current.bestResultSec == null || finalTime < current.bestResultSec
                    _state.update {
                        it.copy(
                            phase = LaunchTimerPhase.FINISHED,
                            elapsedSec = finalTime,
                            split0To60Sec = updatedSplit,
                            lastResultSec = finalTime,
                            bestResultSec = if (isNewBest) finalTime else it.bestResultSec
                        )
                    }
                    if (isNewBest) {
                        onNewBest(finalTime)
                    }
                } else {
                    _state.update {
                        it.copy(
                            elapsedSec = elapsed,
                            split0To60Sec = updatedSplit
                        )
                    }
                }
            }
            LaunchTimerPhase.IDLE, LaunchTimerPhase.FINISHED -> Unit
        }
    }

    private fun startTickLoop() {
        tickJob?.cancel()
        tickJob = scope.launch {
            while (isActive && _state.value.phase == LaunchTimerPhase.RUNNING) {
                val elapsed = ((SystemClock.elapsedRealtime() - startElapsedRealtimeMs) / 1000f)
                    .coerceAtLeast(0f)
                _state.update {
                    if (it.phase == LaunchTimerPhase.RUNNING) it.copy(elapsedSec = elapsed) else it
                }
                delay(50L)
            }
        }
    }

    companion object {
        private const val LAUNCH_START_KMH = 3.5f
        private const val SPLIT_KMH = 60f
        private const val TARGET_KMH = 100f
    }
}
