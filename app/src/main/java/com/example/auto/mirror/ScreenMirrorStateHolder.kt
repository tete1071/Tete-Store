package com.example.auto.mirror

import androidx.compose.ui.graphics.ImageBitmap
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

data class MirrorState(
    val isMirroring: Boolean = false,
    val isScreenLocked: Boolean = false,
    val latestFrame: ImageBitmap? = null,
    val frameSequence: Long = 0L,
    val captureWidth: Int = 0,
    val captureHeight: Int = 0,
    val activeAppLabel: String? = null,
    val errorMessage: String? = null
)

class ScreenMirrorStateHolder {
    private val _state = MutableStateFlow(MirrorState())
    val state: StateFlow<MirrorState> = _state.asStateFlow()

    fun setMirroringStarted(width: Int, height: Int) {
        _state.update {
            it.copy(
                isMirroring = true,
                isScreenLocked = false,
                captureWidth = width,
                captureHeight = height,
                errorMessage = null
            )
        }
    }

    fun updateFrame(frame: ImageBitmap, width: Int, height: Int) {
        _state.update {
            it.copy(
                isMirroring = true,
                latestFrame = frame,
                frameSequence = it.frameSequence + 1L,
                captureWidth = width,
                captureHeight = height,
                errorMessage = null
            )
        }
    }

    fun setScreenLocked(locked: Boolean) {
        _state.update { it.copy(isScreenLocked = locked) }
    }

    fun setActiveAppLabel(label: String?) {
        _state.update { it.copy(activeAppLabel = label) }
    }

    fun setMirrorError(message: String) {
        _state.update {
            it.copy(
                isMirroring = false,
                isScreenLocked = false,
                errorMessage = message
            )
        }
    }

    fun setMirroringStopped() {
        _state.update {
            it.copy(
                isMirroring = false,
                isScreenLocked = false,
                latestFrame = null
            )
        }
    }
}
