package com.example.myapplication.haptics

import android.content.Context
import android.os.Build
import android.os.SystemClock
import android.os.VibrationAttributes
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlin.math.abs
import kotlin.math.roundToInt

/**
 * Tone- and beat-adaptive dual-profile haptic feedback engine:
 * - High-end Linear Resonant Actuator (LRA): differentiates sub-bass kicks, mid snares/vocals,
 *   bright hi-hat/percussive transients, and warm grooves using distinct API 30+/31+
 *   VibrationEffect.Composition primitives (THUD, LOW_TICK, CLICK, TICK, QUICK_RISE, QUICK_FALL)
 *   plus tone-scaled amplitudes and inter-primitive phrasing.
 * - Standard Motor Fallback (ERM / legacy): tailors pulse durations and spacing by beat type
 *   and tone warmth so higher-inertia motors still express rhythm cleanly without mud.
 */
class HapticEngine(context: Context) {

    private val vibrator: Vibrator? = resolveVibrator(context.applicationContext)
    val capabilities: HapticHardwareCapabilities = inspectCapabilities(vibrator)

    private val _settings = MutableStateFlow(HapticSettings())
    val settings: StateFlow<HapticSettings> = _settings.asStateFlow()

    @Volatile
    private var lastMediaBeatMs: Long = 0L

    @Volatile
    private var lastBeatType: BeatType = BeatType.WARM_GROOVE

    @Volatile
    private var lastDetentMs: Long = 0L

    @Volatile
    private var accumulatedScrubDegrees: Float = 0f

    fun updateSettings(transform: (HapticSettings) -> HapticSettings) {
        _settings.value = transform(_settings.value)
    }

    fun effectiveMode(current: HapticSettings = _settings.value): HapticMotorMode {
        if (!capabilities.hasVibrator) return HapticMotorMode.OFF
        return when (current.motorMode) {
            HapticMotorMode.AUTO -> capabilities.recommendedMode
            else -> current.motorMode
        }
    }

    /**
     * Triggered from real-time PCM analysis or pre-analyzed track timelines.
     * Adapts vibration pattern, primitive texture, and amplitude to both the beat class
     * and the tonal brightness of the audio frame.
     */
    fun onAudioBeat(metrics: AudioToneMetrics, bypassCooldown: Boolean = false) {
        val current = _settings.value
        if (!current.mediaHapticsEnabled) return
        val mode = effectiveMode(current)
        if (mode == HapticMotorMode.OFF) return

        val now = SystemClock.elapsedRealtime()
        val intensity = current.intensity.coerceIn(0.1f, 1f)
        val sensitivity = current.sensitivity.coerceIn(0f, 1f)
        val toneAdaptive = current.toneAdaptiveHapticsEnabled

        val effectiveBeatType = if (toneAdaptive) metrics.beatType else BeatType.SUB_BASS_DROP
        val primaryEnergy = when (effectiveBeatType) {
            BeatType.SUB_BASS_DROP -> metrics.bassEnergy
            BeatType.SNARE_MID -> (metrics.midEnergy * 0.72f + metrics.bassEnergy * 0.28f)
            BeatType.BRIGHT_TRANSIENT -> (metrics.highEnergy * 0.75f + metrics.midEnergy * 0.25f)
            BeatType.WARM_GROOVE -> (metrics.bassEnergy * 0.55f + metrics.midEnergy * 0.45f)
        }

        when (mode) {
            HapticMotorMode.LRA_HD -> {
                val baseCooldown = when (effectiveBeatType) {
                    BeatType.SUB_BASS_DROP -> 135L
                    BeatType.SNARE_MID -> 115L
                    BeatType.BRIGHT_TRANSIENT -> 88L
                    BeatType.WARM_GROOVE -> 165L
                }
                val minCooldownMs = (baseCooldown - (sensitivity * 42L)).toLong().coerceAtLeast(62L)
                // Allow a stronger bass/snare hit to interrupt a lighter hi-hat cooldown slightly sooner
                val priorityOverride = effectiveBeatType == BeatType.SUB_BASS_DROP &&
                    lastBeatType == BeatType.BRIGHT_TRANSIENT &&
                    (now - lastMediaBeatMs) >= 55L

                if (!bypassCooldown && !priorityOverride && (now - lastMediaBeatMs < minCooldownMs)) return

                val energyThreshold = when (effectiveBeatType) {
                    BeatType.SUB_BASS_DROP -> 0.36f - (sensitivity * 0.20f)
                    BeatType.SNARE_MID -> 0.38f - (sensitivity * 0.20f)
                    BeatType.BRIGHT_TRANSIENT -> 0.44f - (sensitivity * 0.22f)
                    BeatType.WARM_GROOVE -> 0.46f - (sensitivity * 0.18f)
                }
                if (!bypassCooldown && primaryEnergy < energyThreshold && metrics.punch < energyThreshold + 0.10f) return

                lastMediaBeatMs = now
                lastBeatType = effectiveBeatType

                val rawStrength = (primaryEnergy * 0.62f + metrics.punch * 0.38f) * intensity
                val strength = rawStrength.coerceIn(0.14f, 1f)
                fireToneAdaptiveLraPulse(
                    strength = strength,
                    toneBrightness = metrics.toneBrightness.coerceIn(0f, 1f),
                    beatType = effectiveBeatType,
                    punch = metrics.punch.coerceIn(0f, 1f)
                )
            }

            HapticMotorMode.STANDARD_FALLBACK -> {
                val baseCooldown = when (effectiveBeatType) {
                    BeatType.SUB_BASS_DROP -> 290L
                    BeatType.SNARE_MID -> 260L
                    BeatType.BRIGHT_TRANSIENT -> 240L
                    BeatType.WARM_GROOVE -> 340L
                }
                val minCooldownMs = (baseCooldown - (sensitivity * 80L)).toLong().coerceAtLeast(160L)
                if (!bypassCooldown && (now - lastMediaBeatMs < minCooldownMs)) return

                val energyThreshold = 0.54f - (sensitivity * 0.22f)
                if (!bypassCooldown && primaryEnergy < energyThreshold) return

                lastMediaBeatMs = now
                lastBeatType = effectiveBeatType

                // Map beat class & tone brightness into distinct ERM pulse weights
                val durationMs = when (effectiveBeatType) {
                    BeatType.SUB_BASS_DROP -> (42f + primaryEnergy * intensity * 30f).roundToInt().toLong().coerceIn(40L, 74L)
                    BeatType.SNARE_MID -> (30f + primaryEnergy * intensity * 18f).roundToInt().toLong().coerceIn(28L, 48L)
                    BeatType.BRIGHT_TRANSIENT -> (18f + primaryEnergy * intensity * 12f).roundToInt().toLong().coerceIn(18L, 30L)
                    BeatType.WARM_GROOVE -> (36f + (1f - metrics.toneBrightness) * 16f * intensity).roundToInt().toLong().coerceIn(32L, 54L)
                }
                fireStandardOneShot(durationMs = durationMs, isMedia = true)
            }

            HapticMotorMode.AUTO, HapticMotorMode.OFF -> Unit
        }
    }

    /**
     * Backwards-compatible overload for simple bass/punch metrics.
     */
    fun onAudioBeat(bassEnergy: Float, punch: Float) {
        onAudioBeat(
            AudioToneMetrics(
                bassEnergy = bassEnergy,
                midEnergy = bassEnergy * 0.45f,
                highEnergy = punch * 0.25f,
                punch = punch,
                toneBrightness = (punch * 0.35f).coerceIn(0f, 1f),
                beatType = if (bassEnergy >= 0.4f) BeatType.SUB_BASS_DROP else BeatType.WARM_GROOVE
            )
        )
    }

    /**
     * Crisp rotational micro-detent while scrubbing the vinyl platter.
     */
    fun onPlatterScrubDelta(deltaDegrees: Float) {
        val current = _settings.value
        if (!current.uiPlatterHapticsEnabled) return
        val mode = effectiveMode(current)
        if (mode == HapticMotorMode.OFF) return

        accumulatedScrubDegrees += deltaDegrees
        val stepDegrees = if (mode == HapticMotorMode.LRA_HD) 9f else 28f
        if (abs(accumulatedScrubDegrees) < stepDegrees) return

        val now = SystemClock.elapsedRealtime()
        val minIntervalMs = if (mode == HapticMotorMode.LRA_HD) 24L else 85L
        if (now - lastDetentMs < minIntervalMs) return

        accumulatedScrubDegrees = 0f
        lastDetentMs = now
        val intensity = current.intensity.coerceIn(0.15f, 1f)

        if (mode == HapticMotorMode.LRA_HD) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && capabilities.supportsLraPrimitives) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (0.34f * intensity).coerceIn(0.12f, 0.85f))
                    .compose()
                vibrateWithAttributes(effect, isMedia = false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && capabilities.supportsPredefinedEffects) {
                vibrateWithAttributes(
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK),
                    isMedia = false
                )
            } else {
                fireAmplitudeOneShot(durationMs = 8L, amplitudeScale = 0.35f * intensity, isMedia = false)
            }
        } else {
            fireStandardOneShot(durationMs = 18L, isMedia = false)
        }
    }

    fun resetScrubAccumulator() {
        accumulatedScrubDegrees = 0f
    }

    /**
     * Tactile notch when speed fader hits exact 1.00x (Quartz Lock / 0.00 st).
     */
    fun playQuartzLockSnap() {
        val current = _settings.value
        if (!current.uiPlatterHapticsEnabled) return
        val mode = effectiveMode(current)
        if (mode == HapticMotorMode.OFF) return

        val intensity = current.intensity.coerceIn(0.2f, 1f)
        if (mode == HapticMotorMode.LRA_HD) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && capabilities.supportsLraPrimitives) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.72f * intensity).coerceIn(0.25f, 1f))
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (0.35f * intensity).coerceIn(0.15f, 0.7f), 14)
                    .compose()
                vibrateWithAttributes(effect, isMedia = false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && capabilities.supportsPredefinedEffects) {
                vibrateWithAttributes(
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK),
                    isMedia = false
                )
            } else {
                fireAmplitudeOneShot(durationMs = 14L, amplitudeScale = 0.75f * intensity, isMedia = false)
            }
        } else {
            fireStandardOneShot(durationMs = 28L, isMedia = false)
        }
    }

    fun playVinylMotorRamp(spinningUp: Boolean) {
        val current = _settings.value
        if (!current.uiPlatterHapticsEnabled) return
        val mode = effectiveMode(current)
        if (mode == HapticMotorMode.OFF) return

        val intensity = current.intensity.coerceIn(0.2f, 1f)
        if (mode == HapticMotorMode.LRA_HD) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && capabilities.supportsRampPrimitives) {
                val primitive = if (spinningUp) {
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE
                } else {
                    VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
                }
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(primitive, (0.58f * intensity).coerceIn(0.2f, 0.95f))
                    .compose()
                vibrateWithAttributes(effect, isMedia = false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && capabilities.supportsThudPrimitive) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, (0.55f * intensity).coerceIn(0.2f, 0.9f))
                    .compose()
                vibrateWithAttributes(effect, isMedia = false)
            } else {
                fireAmplitudeOneShot(durationMs = 18L, amplitudeScale = 0.55f * intensity, isMedia = false)
            }
        } else {
            fireStandardOneShot(durationMs = if (spinningUp) 38L else 30L, isMedia = false)
        }
    }

    fun playTransportTap() {
        val current = _settings.value
        if (!current.uiPlatterHapticsEnabled) return
        val mode = effectiveMode(current)
        if (mode == HapticMotorMode.OFF) return

        val intensity = current.intensity.coerceIn(0.2f, 1f)
        if (mode == HapticMotorMode.LRA_HD) {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && capabilities.supportsLraPrimitives) {
                val effect = VibrationEffect.startComposition()
                    .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (0.6f * intensity).coerceIn(0.2f, 0.95f))
                    .compose()
                vibrateWithAttributes(effect, isMedia = false)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && capabilities.supportsPredefinedEffects) {
                vibrateWithAttributes(
                    VibrationEffect.createPredefined(VibrationEffect.EFFECT_CLICK),
                    isMedia = false
                )
            } else {
                fireAmplitudeOneShot(durationMs = 12L, amplitudeScale = 0.6f * intensity, isMedia = false)
            }
        } else {
            fireStandardOneShot(durationMs = 24L, isMedia = false)
        }
    }

    /**
     * Plays a multi-tone preview pattern (deep kick -> mid snare -> crisp hi-hat).
     */
    fun playTestPulse() {
        val current = _settings.value
        val mode = effectiveMode(current)
        if (mode == HapticMotorMode.OFF) return
        val intensity = current.intensity.coerceIn(0.25f, 1f)

        when (mode) {
            HapticMotorMode.LRA_HD -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && capabilities.supportsThudPrimitive) {
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, intensity)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_LOW_TICK, (intensity * 0.78f).coerceIn(0.2f, 1f), 95)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (intensity * 0.65f).coerceIn(0.2f, 1f), 75)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (intensity * 0.45f).coerceIn(0.15f, 0.85f), 55)
                        .compose()
                    vibrateWithAttributes(effect, isMedia = true)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && capabilities.supportsLraPrimitives) {
                    val lowPrimitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                        VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                    } else {
                        VibrationEffect.Composition.PRIMITIVE_CLICK
                    }
                    val effect = VibrationEffect.startComposition()
                        .addPrimitive(lowPrimitive, intensity)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, (intensity * 0.72f).coerceIn(0.2f, 1f), 90)
                        .addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, (intensity * 0.48f).coerceIn(0.15f, 0.8f), 65)
                        .compose()
                    vibrateWithAttributes(effect, isMedia = true)
                } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && capabilities.hasAmplitudeControl) {
                    val kickAmp = (intensity * 255f).roundToInt().coerceIn(70, 255)
                    val snareAmp = (intensity * 205f).roundToInt().coerceIn(55, 255)
                    val hatAmp = (intensity * 135f).roundToInt().coerceIn(40, 220)
                    val timings = longArrayOf(0L, 26L, 85L, 14L, 70L, 8L)
                    val amplitudes = intArrayOf(0, kickAmp, 0, snareAmp, 0, hatAmp)
                    vibrateWithAttributes(
                        VibrationEffect.createWaveform(timings, amplitudes, -1),
                        isMedia = true
                    )
                } else {
                    fireAmplitudeOneShot(durationMs = 18L, amplitudeScale = intensity, isMedia = true)
                }
            }

            HapticMotorMode.STANDARD_FALLBACK -> {
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                    val timings = longArrayOf(0L, 52L, 110L, 34L, 95L, 22L)
                    val effect = VibrationEffect.createWaveform(timings, -1)
                    vibrateWithAttributes(effect, isMedia = true)
                } else {
                    fireStandardOneShot(durationMs = 52L, isMedia = true)
                }
            }

            HapticMotorMode.AUTO, HapticMotorMode.OFF -> Unit
        }
    }

    private fun fireToneAdaptiveLraPulse(
        strength: Float,
        toneBrightness: Float,
        beatType: BeatType,
        punch: Float
    ) {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R && capabilities.supportsLraPrimitives) {
            val lowPrimitive = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                VibrationEffect.Composition.PRIMITIVE_LOW_TICK
            } else {
                VibrationEffect.Composition.PRIMITIVE_CLICK
            }
            val comp = VibrationEffect.startComposition()
            when (beatType) {
                BeatType.SUB_BASS_DROP -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && capabilities.supportsThudPrimitive) {
                        comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_THUD, strength)
                        if (punch > 0.62f && capabilities.supportsRampPrimitives && toneBrightness < 0.35f) {
                            // Deep sub drop tail
                            comp.addPrimitive(
                                VibrationEffect.Composition.PRIMITIVE_QUICK_FALL,
                                (strength * 0.68f).coerceIn(0.15f, 0.9f),
                                6
                            )
                        } else if (toneBrightness >= 0.45f) {
                            // Punchy bright kick beater click
                            comp.addPrimitive(
                                lowPrimitive,
                                (strength * 0.64f).coerceIn(0.15f, 0.9f),
                                8
                            )
                        }
                    } else {
                        comp.addPrimitive(lowPrimitive, strength)
                    }
                }

                BeatType.SNARE_MID -> {
                    // Snare / mid-tone snap: body + crisp crack scaled by tone brightness
                    val bodyScale = (strength * (0.85f - toneBrightness * 0.2f)).coerceIn(0.18f, 1f)
                    val crackScale = (strength * (0.55f + toneBrightness * 0.42f)).coerceIn(0.18f, 1f)
                    comp.addPrimitive(lowPrimitive, bodyScale)
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_CLICK, crackScale, 9)
                }

                BeatType.BRIGHT_TRANSIENT -> {
                    // Hi-hat / bright metallic pluck: crisp, feather-light micro tick
                    val tickScale = (strength * (0.45f + toneBrightness * 0.40f)).coerceIn(0.14f, 0.85f)
                    comp.addPrimitive(VibrationEffect.Composition.PRIMITIVE_TICK, tickScale)
                }

                BeatType.WARM_GROOVE -> {
                    // Sustained melodic / warm bass swell
                    if (capabilities.supportsRampPrimitives) {
                        comp.addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                            (strength * 0.72f).coerceIn(0.16f, 0.88f)
                        )
                    } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S && capabilities.supportsThudPrimitive) {
                        comp.addPrimitive(
                            VibrationEffect.Composition.PRIMITIVE_THUD,
                            (strength * 0.65f).coerceIn(0.16f, 0.82f)
                        )
                    } else {
                        comp.addPrimitive(
                            lowPrimitive,
                            (strength * 0.60f).coerceIn(0.16f, 0.80f)
                        )
                    }
                }
            }
            vibrateWithAttributes(comp.compose(), isMedia = true)
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && capabilities.hasAmplitudeControl) {
            // Tone- & beat-adaptive amplitude waveforms for LRA motors without Composition primitives
            // (e.g., Xiaomi / HyperOS X-axis LRA exposing AMPLITUDE_CONTROL + predefined effects)
            when (beatType) {
                BeatType.SUB_BASS_DROP -> {
                    val peakAmp = (strength * 255f).roundToInt().coerceIn(60, 255)
                    val tailAmp = (peakAmp * 0.45f).roundToInt().coerceIn(28, 180)
                    val bodyMs = (16f + (1f - toneBrightness) * 12f).roundToInt().toLong()
                    val tailMs = if (punch > 0.55f) 14L else 8L
                    vibrateWithAttributes(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, bodyMs, tailMs),
                            intArrayOf(0, peakAmp, tailAmp),
                            -1
                        ),
                        isMedia = true
                    )
                }

                BeatType.SNARE_MID -> {
                    val bodyAmp = (strength * (0.82f - toneBrightness * 0.15f) * 255f).roundToInt().coerceIn(48, 255)
                    val crackAmp = (strength * (0.65f + toneBrightness * 0.35f) * 255f).roundToInt().coerceIn(55, 255)
                    vibrateWithAttributes(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 9L, 8L, 7L),
                            intArrayOf(0, bodyAmp, 0, crackAmp),
                            -1
                        ),
                        isMedia = true
                    )
                }

                BeatType.BRIGHT_TRANSIENT -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q && capabilities.supportsPredefinedEffects && strength < 0.72f) {
                        vibrateWithAttributes(
                            VibrationEffect.createPredefined(VibrationEffect.EFFECT_TICK),
                            isMedia = true
                        )
                    } else {
                        fireAmplitudeOneShot(
                            durationMs = 7L,
                            amplitudeScale = (strength * (0.55f + toneBrightness * 0.30f)).coerceIn(0.18f, 0.85f),
                            isMedia = true
                        )
                    }
                }

                BeatType.WARM_GROOVE -> {
                    val midAmp = (strength * 155f).roundToInt().coerceIn(36, 210)
                    val peakAmp = (strength * 215f).roundToInt().coerceIn(48, 240)
                    vibrateWithAttributes(
                        VibrationEffect.createWaveform(
                            longArrayOf(0L, 12L, 14L),
                            intArrayOf(0, midAmp, peakAmp),
                            -1
                        ),
                        isMedia = true
                    )
                }
            }
        } else {
            // Fallback for devices without amplitude control
            val durationMs = when (beatType) {
                BeatType.SUB_BASS_DROP -> (16f + (1f - toneBrightness) * 10f).roundToInt().toLong()
                BeatType.SNARE_MID -> 12L
                BeatType.BRIGHT_TRANSIENT -> 7L
                BeatType.WARM_GROOVE -> 18L
            }
            val scaledAmp = when (beatType) {
                BeatType.BRIGHT_TRANSIENT -> (strength * 0.68f).coerceIn(0.16f, 0.85f)
                else -> strength
            }
            fireAmplitudeOneShot(durationMs = durationMs, amplitudeScale = scaledAmp, isMedia = true)
        }
    }

    private fun fireAmplitudeOneShot(durationMs: Long, amplitudeScale: Float, isMedia: Boolean) {
        val vib = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val amplitude = if (capabilities.hasAmplitudeControl) {
                (amplitudeScale.coerceIn(0.15f, 1f) * 255f).roundToInt().coerceIn(36, 255)
            } else {
                VibrationEffect.DEFAULT_AMPLITUDE
            }
            vibrateWithAttributes(VibrationEffect.createOneShot(durationMs, amplitude), isMedia)
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(durationMs)
        }
    }

    private fun fireStandardOneShot(durationMs: Long, isMedia: Boolean) {
        val vib = vibrator ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            vibrateWithAttributes(
                VibrationEffect.createOneShot(durationMs, VibrationEffect.DEFAULT_AMPLITUDE),
                isMedia
            )
        } else {
            @Suppress("DEPRECATION")
            vib.vibrate(durationMs)
        }
    }

    private fun vibrateWithAttributes(effect: VibrationEffect, isMedia: Boolean) {
        val vib = vibrator ?: return
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                val usage = if (isMedia) {
                    VibrationAttributes.USAGE_MEDIA
                } else {
                    VibrationAttributes.USAGE_TOUCH
                }
                val attrs = VibrationAttributes.Builder()
                    .setUsage(usage)
                    .build()
                vib.vibrate(effect, attrs)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                vib.vibrate(effect)
            }
        } catch (_: Exception) {
            // Gracefully ignore OEM vibrator driver exceptions
        }
    }

    private fun resolveVibrator(context: Context): Vibrator? {
        return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            val manager = context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager
            manager?.defaultVibrator
        } else {
            @Suppress("DEPRECATION")
            context.getSystemService(Context.VIBRATOR_SERVICE) as? Vibrator
        }
    }

    private fun inspectCapabilities(vib: Vibrator?): HapticHardwareCapabilities {
        if (vib == null || !vib.hasVibrator()) {
            return HapticHardwareCapabilities(
                hasVibrator = false,
                hasAmplitudeControl = false,
                supportsLraPrimitives = false,
                supportsThudPrimitive = false,
                supportsRampPrimitives = false,
                recommendedMode = HapticMotorMode.OFF,
                summaryLabel = "No vibration motor detected",
                supportsPredefinedEffects = false
            )
        }

        val hasAmplitude = Build.VERSION.SDK_INT >= Build.VERSION_CODES.O && vib.hasAmplitudeControl()

        val supportsCorePrimitives = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                vib.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_TICK,
                    VibrationEffect.Composition.PRIMITIVE_LOW_TICK
                )
            } catch (_: Exception) {
                false
            }
        } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                vib.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_CLICK,
                    VibrationEffect.Composition.PRIMITIVE_TICK
                )
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }

        val supportsThud = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            try {
                vib.areAllPrimitivesSupported(VibrationEffect.Composition.PRIMITIVE_THUD)
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }

        val supportsRamps = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                vib.areAllPrimitivesSupported(
                    VibrationEffect.Composition.PRIMITIVE_QUICK_RISE,
                    VibrationEffect.Composition.PRIMITIVE_QUICK_FALL
                )
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }

        val supportsPredefinedEffects = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
            try {
                vib.areAllEffectsSupported(
                    VibrationEffect.EFFECT_CLICK,
                    VibrationEffect.EFFECT_TICK,
                    VibrationEffect.EFFECT_HEAVY_CLICK
                ) == Vibrator.VIBRATION_EFFECT_SUPPORT_YES
            } catch (_: Exception) {
                false
            }
        } else {
            false
        }

        val recommended = when {
            supportsCorePrimitives || supportsThud || supportsPredefinedEffects || hasAmplitude -> HapticMotorMode.LRA_HD
            else -> HapticMotorMode.STANDARD_FALLBACK
        }

        val summary = when {
            supportsCorePrimitives && supportsThud -> "HD LRA Motor · Full Tone Primitives & Amplitude"
            supportsCorePrimitives -> "HD LRA Motor · Core Primitives"
            hasAmplitude && supportsPredefinedEffects -> "HD LRA Motor · Hardware Effects & Amplitude"
            supportsPredefinedEffects -> "HD LRA Motor · Hardware Predefined Effects"
            hasAmplitude -> "Amplitude-Capable LRA Motor · Waveform Profile"
            else -> "Standard ERM Motor · Fallback Profile"
        }

        return HapticHardwareCapabilities(
            hasVibrator = true,
            hasAmplitudeControl = hasAmplitude,
            supportsLraPrimitives = supportsCorePrimitives,
            supportsThudPrimitive = supportsThud,
            supportsRampPrimitives = supportsRamps,
            recommendedMode = recommended,
            summaryLabel = summary,
            supportsPredefinedEffects = supportsPredefinedEffects
        )
    }
}
