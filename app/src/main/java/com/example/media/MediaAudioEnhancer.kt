package com.example.media

import android.media.audiofx.Equalizer
import com.example.data.local.EqualizerPreset

class MediaAudioEnhancer {

    private var equalizer: Equalizer? = null
    private var boundSessionId: Int = 0

    fun apply(audioSessionId: Int, preset: EqualizerPreset) {
        if (audioSessionId <= 0) return
        runCatching {
            if (equalizer == null || boundSessionId != audioSessionId) {
                release()
                equalizer = Equalizer(0, audioSessionId).apply {
                    enabled = true
                }
                boundSessionId = audioSessionId
            }

            val eq = equalizer ?: return
            eq.enabled = true
            val bands = eq.numberOfBands.toInt()
            val minLevel = eq.bandLevelRange[0].toInt()
            val maxLevel = eq.bandLevelRange[1].toInt()

            for (i in 0 until bands) {
                val centerFreqHz = eq.getCenterFreq(i.toShort()) / 1000
                val targetGainMb = when (preset) {
                    EqualizerPreset.NORMAL -> 0
                    EqualizerPreset.VOICE -> when {
                        centerFreqHz < 300 -> -300
                        centerFreqHz in 800..3600 -> 420
                        else -> 120
                    }
                    EqualizerPreset.BASS_BOOST -> when {
                        centerFreqHz <= 250 -> 580
                        centerFreqHz in 251..700 -> 200
                        centerFreqHz >= 4000 -> 180
                        else -> 0
                    }
                    EqualizerPreset.NIGHT -> when {
                        centerFreqHz < 250 -> -220
                        centerFreqHz in 700..2500 -> 160
                        else -> -160
                    }
                }
                eq.setBandLevel(i.toShort(), targetGainMb.coerceIn(minLevel, maxLevel).toShort())
            }
        }
    }

    fun release() {
        runCatching { equalizer?.release() }
        equalizer = null
        boundSessionId = 0
    }
}
