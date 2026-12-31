package com.vibespot.music.player

import android.media.audiofx.BassBoost
import android.media.audiofx.LoudnessEnhancer
import android.media.audiofx.PresetReverb
import com.vibespot.music.data.model.AudioFxSettings

class DspEffectsManager {
    private var currentSessionId: Int = 0
    private var bassBoost: BassBoost? = null
    private var loudness: LoudnessEnhancer? = null
    private var reverb: PresetReverb? = null
    private var lastSettings: AudioFxSettings = AudioFxSettings.ORIGINAL

    fun attachToSession(audioSessionId: Int) {
        if (audioSessionId == 0 || audioSessionId == currentSessionId) return
        release()
        currentSessionId = audioSessionId
        try {
            bassBoost = BassBoost(0, audioSessionId)
        } catch (_: Throwable) {
            bassBoost = null
        }
        try {
            loudness = LoudnessEnhancer(audioSessionId)
        } catch (_: Throwable) {
            loudness = null
        }
        try {
            reverb = PresetReverb(0, audioSessionId)
        } catch (_: Throwable) {
            reverb = null
        }
        apply(lastSettings)
    }

    fun apply(settings: AudioFxSettings) {
        lastSettings = settings
        try {
            bassBoost?.let { bb ->
                val strength = settings.bassBoost.coerceIn(0, 1000).toShort()
                bb.enabled = strength > 0
                if (strength > 0 && bb.strengthSupported) {
                    bb.setStrength(strength)
                }
            }
        } catch (_: Throwable) {
        }

        try {
            loudness?.let { le ->
                val gain = settings.loudnessMb.coerceIn(0, 1500)
                le.enabled = gain > 0
                if (gain > 0) {
                    le.setTargetGain(gain)
                }
            }
        } catch (_: Throwable) {
        }

        try {
            reverb?.let { rv ->
                val preset = when (settings.reverbPreset) {
                    1 -> PresetReverb.PRESET_SMALLROOM
                    2 -> PresetReverb.PRESET_MEDIUMROOM
                    3 -> PresetReverb.PRESET_LARGEHALL
                    4 -> PresetReverb.PRESET_PLATE
                    else -> PresetReverb.PRESET_NONE
                }
                rv.enabled = preset != PresetReverb.PRESET_NONE
                rv.preset = preset
            }
        } catch (_: Throwable) {
        }
    }

    fun release() {
        runCatching { bassBoost?.release() }
        runCatching { loudness?.release() }
        runCatching { reverb?.release() }
        bassBoost = null
        loudness = null
        reverb = null
        currentSessionId = 0
    }
}
