package com.example.data.media

import android.media.audiofx.LoudnessEnhancer
import android.util.Log

private const val TAG = "AudioSessionBoostHelper"
private const val DEFAULT_TARGET_GAIN_MB = 900

/**
 * Safely attaches Android's hardware [LoudnessEnhancer] (+9.0 dB / +900 mB default speaker boost)
 * to an ExoPlayer [audioSessionId] so voice previews and voiceovers cut through phone speakers
 * loudly and clearly without clipping, while degrading gracefully if an emulator or device
 * lacks AudioEffect HAL support.
 */
class AudioSessionBoostHelper {
    private var enhancer: LoudnessEnhancer? = null
    private var attachedSessionId: Int = 0

    fun attach(audioSessionId: Int, targetGainMb: Int = DEFAULT_TARGET_GAIN_MB) {
        if (audioSessionId <= 0) return
        val clampedGainMb = targetGainMb.coerceIn(0, 1500)

        if (attachedSessionId == audioSessionId && enhancer != null) {
            runCatching {
                enhancer?.setTargetGain(clampedGainMb)
                enhancer?.enabled = true
            }.onFailure { err ->
                Log.w(TAG, "Failed updating LoudnessEnhancer gain: ${err.message}")
            }
            return
        }

        release()
        runCatching {
            val instance = LoudnessEnhancer(audioSessionId).apply {
                setTargetGain(clampedGainMb)
                enabled = true
            }
            enhancer = instance
            attachedSessionId = audioSessionId
        }.onFailure { err ->
            Log.w(TAG, "LoudnessEnhancer unavailable for session $audioSessionId: ${err.message}")
            enhancer = null
            attachedSessionId = 0
        }
    }

    fun release() {
        runCatching {
            enhancer?.enabled = false
            enhancer?.release()
        }
        enhancer = null
        attachedSessionId = 0
    }
}
