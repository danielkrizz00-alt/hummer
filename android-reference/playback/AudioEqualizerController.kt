package com.example.myapplication.playback

import android.media.audiofx.BassBoost
import android.media.audiofx.Equalizer
import androidx.compose.runtime.Immutable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.roundToInt

@Immutable
data class EqBandState(
    val index: Int,
    val centerFreqHz: Int,
    val label: String,
    val levelMb: Int,
    val minLevelMb: Int,
    val maxLevelMb: Int
)

@Immutable
data class EqState(
    val isSupported: Boolean = true,
    val enabled: Boolean = false,
    val presetName: String = "Flat",
    val bands: List<EqBandState> = defaultBands(),
    val bassBoostStrength: Int = 0 // 0..1000
) {
    companion object {
        fun defaultBands(): List<EqBandState> = listOf(
            EqBandState(0, 60, "60 Hz", 0, -1500, 1500),
            EqBandState(1, 230, "230 Hz", 0, -1500, 1500),
            EqBandState(2, 910, "910 Hz", 0, -1500, 1500),
            EqBandState(3, 3600, "3.6 kHz", 0, -1500, 1500),
            EqBandState(4, 14000, "14 kHz", 0, -1500, 1500)
        )
    }
}

data class EqPreset(
    val name: String,
    /** Normalized -1.0f..1.0f curve across 5 bands (low -> high), scaled to device range. */
    val normalizedGains: List<Float>,
    val bassBoost: Int = 0
)

object EqPresets {
    val all: List<EqPreset> = listOf(
        EqPreset("Flat", listOf(0f, 0f, 0f, 0f, 0f), bassBoost = 0),
        EqPreset("Bass Boost", listOf(0.58f, 0.32f, 0.0f, 0.08f, 0.14f), bassBoost = 520),
        EqPreset("Vinyl Warm", listOf(0.32f, 0.24f, 0.08f, -0.06f, -0.14f), bassBoost = 260),
        EqPreset("Vocal Clarity", listOf(-0.14f, 0.06f, 0.36f, 0.28f, 0.12f), bassBoost = 0),
        EqPreset("Treble Sparkle", listOf(0.0f, 0.04f, 0.12f, 0.36f, 0.48f), bassBoost = 0),
        EqPreset("Studio V-Shape", listOf(0.42f, 0.14f, -0.14f, 0.18f, 0.40f), bassBoost = 320)
    )
}

/**
 * Hardware-backed Android Equalizer & BassBoost controller attached to ExoPlayer's audioSessionId.
 * Gracefully preserves user band settings even before playback creates an audio session or across
 * audio session transitions.
 */
class AudioEqualizerController {

    private val lock = Any()
    private var attachedSessionId: Int = 0
    private var equalizer: Equalizer? = null
    private var bassBoost: BassBoost? = null

    private val _state = MutableStateFlow(EqState())
    val state: StateFlow<EqState> = _state.asStateFlow()

    fun attachToAudioSession(audioSessionId: Int) {
        if (audioSessionId <= 0) return
        synchronized(lock) {
            if (attachedSessionId == audioSessionId && equalizer != null) return
            releaseLocked()
            attachedSessionId = audioSessionId

            try {
                val eq = Equalizer(0, audioSessionId)
                val range = eq.bandLevelRange
                val minMb = range[0].toInt()
                val maxMb = range[1].toInt()
                val bandCount = eq.numberOfBands.toInt().coerceAtLeast(1)

                val prev = _state.value
                val mappedBands = List(bandCount) { idx ->
                    val freqHz = (eq.getCenterFreq(idx.toShort()) / 1000).coerceAtLeast(20)
                    val prevLevel = prev.bands.getOrNull(idx)?.levelMb?.coerceIn(minMb, maxMb) ?: 0
                    EqBandState(
                        index = idx,
                        centerFreqHz = freqHz,
                        label = formatFreqHz(freqHz),
                        levelMb = prevLevel,
                        minLevelMb = minMb,
                        maxLevelMb = maxMb
                    )
                }

                equalizer = eq
                bassBoost = try {
                    BassBoost(0, audioSessionId)
                } catch (_: Exception) {
                    null
                }

                _state.value = prev.copy(
                    isSupported = true,
                    bands = mappedBands
                )
                applyStateToHardwareLocked(_state.value)
            } catch (_: Exception) {
                equalizer = null
                bassBoost = null
                _state.value = _state.value.copy(isSupported = false)
            }
        }
    }

    fun restoreSaved(
        enabled: Boolean,
        presetName: String,
        bandLevelsMb: List<Int>,
        bassBoostStrength: Int
    ) {
        synchronized(lock) {
            val current = _state.value
            val updatedBands = current.bands.mapIndexed { idx, band ->
                val saved = bandLevelsMb.getOrNull(idx) ?: band.levelMb
                band.copy(levelMb = saved.coerceIn(band.minLevelMb, band.maxLevelMb))
            }
            val next = current.copy(
                enabled = enabled,
                presetName = presetName,
                bands = updatedBands,
                bassBoostStrength = bassBoostStrength.coerceIn(0, 1000)
            )
            _state.value = next
            applyStateToHardwareLocked(next)
        }
    }

    fun setEnabled(enabled: Boolean) {
        synchronized(lock) {
            val next = _state.value.copy(enabled = enabled)
            _state.value = next
            applyStateToHardwareLocked(next)
        }
    }

    fun setBandLevel(bandIndex: Int, levelMb: Int) {
        synchronized(lock) {
            val current = _state.value
            val updatedBands = current.bands.map { band ->
                if (band.index == bandIndex) {
                    band.copy(levelMb = levelMb.coerceIn(band.minLevelMb, band.maxLevelMb))
                } else {
                    band
                }
            }
            val next = current.copy(
                enabled = true,
                presetName = "Custom",
                bands = updatedBands
            )
            _state.value = next
            applyStateToHardwareLocked(next)
        }
    }

    fun setBassBoost(strength: Int) {
        synchronized(lock) {
            val clamped = strength.coerceIn(0, 1000)
            val next = _state.value.copy(
                enabled = true,
                presetName = "Custom",
                bassBoostStrength = clamped
            )
            _state.value = next
            applyStateToHardwareLocked(next)
        }
    }

    fun applyPreset(preset: EqPreset) {
        synchronized(lock) {
            val current = _state.value
            val updatedBands = current.bands.mapIndexed { idx, band ->
                val t = if (current.bands.size <= 1) 0f else idx.toFloat() / (current.bands.size - 1).toFloat()
                val presetIdx = (t * (preset.normalizedGains.size - 1)).roundToInt()
                    .coerceIn(0, preset.normalizedGains.lastIndex)
                val norm = preset.normalizedGains[presetIdx]
                val maxSwing = minOf(kotlin.math.abs(band.minLevelMb), kotlin.math.abs(band.maxLevelMb))
                    .coerceAtMost(1200)
                val targetMb = (norm * maxSwing).roundToInt().coerceIn(band.minLevelMb, band.maxLevelMb)
                band.copy(levelMb = targetMb)
            }
            val next = current.copy(
                enabled = true,
                presetName = preset.name,
                bands = updatedBands,
                bassBoostStrength = preset.bassBoost.coerceIn(0, 1000)
            )
            _state.value = next
            applyStateToHardwareLocked(next)
        }
    }

    fun resetFlat() {
        applyPreset(EqPresets.all.first())
    }

    fun release() {
        synchronized(lock) {
            releaseLocked()
        }
    }

    private fun applyStateToHardwareLocked(state: EqState) {
        val eq = equalizer
        if (eq != null) {
            try {
                eq.enabled = state.enabled
                state.bands.forEach { band ->
                    if (band.index < eq.numberOfBands) {
                        eq.setBandLevel(band.index.toShort(), band.levelMb.toShort())
                    }
                }
            } catch (_: Exception) {
                // Ignore transient AudioEffect binder errors
            }
        }
        val bb = bassBoost
        if (bb != null) {
            try {
                bb.enabled = state.enabled && state.bassBoostStrength > 0
                if (bb.strengthSupported) {
                    bb.setStrength(state.bassBoostStrength.toShort())
                }
            } catch (_: Exception) {
            }
        }
    }

    private fun releaseLocked() {
        try {
            equalizer?.release()
        } catch (_: Exception) {
        }
        try {
            bassBoost?.release()
        } catch (_: Exception) {
        }
        equalizer = null
        bassBoost = null
        attachedSessionId = 0
    }

    private fun formatFreqHz(hz: Int): String {
        return if (hz >= 1000) {
            val khz = hz / 1000f
            if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format(java.util.Locale.US, "%.1f kHz", khz)
        } else {
            "$hz Hz"
        }
    }
}
