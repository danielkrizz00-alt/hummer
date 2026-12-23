package com.example.myapplication.haptics

import androidx.compose.runtime.Immutable

enum class HapticMotorMode(
    val title: String,
    val subtitle: String
) {
    AUTO(
        title = "Auto",
        subtitle = "Selects HD LRA when supported, else standard motor"
    ),
    LRA_HD(
        title = "HD LRA",
        subtitle = "Crisp low-latency tone primitives & dynamic amplitude"
    ),
    STANDARD_FALLBACK(
        title = "Standard Motor",
        subtitle = "ERM-tuned pulses with wider spacing to prevent buzz"
    ),
    OFF(
        title = "Off",
        subtitle = "All media & platter haptics disabled"
    )
}

enum class BeatType {
    SUB_BASS_DROP,
    SNARE_MID,
    BRIGHT_TRANSIENT,
    WARM_GROOVE
}

@Immutable
data class AudioToneMetrics(
    val bassEnergy: Float = 0f,
    val midEnergy: Float = 0f,
    val highEnergy: Float = 0f,
    val punch: Float = 0f,
    val toneBrightness: Float = 0f,
    val beatType: BeatType = BeatType.WARM_GROOVE
)

@Immutable
data class HapticHardwareCapabilities(
    val hasVibrator: Boolean,
    val hasAmplitudeControl: Boolean,
    val supportsLraPrimitives: Boolean,
    val supportsThudPrimitive: Boolean,
    val supportsRampPrimitives: Boolean,
    val recommendedMode: HapticMotorMode,
    val summaryLabel: String,
    val supportsPredefinedEffects: Boolean = false
)

@Immutable
data class HapticSettings(
    val motorMode: HapticMotorMode = HapticMotorMode.AUTO,
    val mediaHapticsEnabled: Boolean = true,
    val uiPlatterHapticsEnabled: Boolean = true,
    val toneAdaptiveHapticsEnabled: Boolean = true,
    val intensity: Float = 0.72f,
    val sensitivity: Float = 0.55f
)

@Immutable
data class PreAnalysisStatus(
    val isAnalyzing: Boolean = false,
    val analyzedTrackCount: Int = 0,
    val totalTrackCount: Int = 0,
    val currentTrackTitle: String? = null,
    val cachedTrackCount: Int = 0,
    val cacheSizeBytes: Long = 0L
)
