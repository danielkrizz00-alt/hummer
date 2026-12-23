package com.example.myapplication.playback

import android.content.Context
import com.example.myapplication.haptics.AudioToneMetrics
import com.example.myapplication.haptics.HapticEngine
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Shared process-scoped bridge between PlaybackService, HapticEngine, pre-analyzed timelines,
 * Crossfade/AutoMix settings, and Compose UI visuals.
 */
object PlaybackBridge {

    @Volatile
    private var engine: HapticEngine? = null

    val equalizerController: AudioEqualizerController = AudioEqualizerController()

    /**
     * When true, the currently playing track is driven by a pre-analyzed haptic timeline
     * with lookahead compensation, so the live PCM AudioProcessor updates visual pulses
     * only and skips duplicate on-the-fly vibrations.
     */
    @Volatile
    var preAnalyzedActiveForCurrentTrack: Boolean = false

    /**
     * When true (e.g., Sleep Timer -> End of Current Track), automatic Crossfade / AutoMix
     * transitions are temporarily suppressed so playback pauses cleanly at track end.
     */
    @Volatile
    var suppressAutoTransition: Boolean = false

    private val _audioPulse = MutableStateFlow(0f)
    val audioPulse: StateFlow<Float> = _audioPulse.asStateFlow()

    private val _toneMetrics = MutableStateFlow(AudioToneMetrics())
    val toneMetrics: StateFlow<AudioToneMetrics> = _toneMetrics.asStateFlow()

    private val _transitionConfig = MutableStateFlow(TransitionConfig())
    val transitionConfig: StateFlow<TransitionConfig> = _transitionConfig.asStateFlow()

    private val _transitionStatus = MutableStateFlow(TransitionStatus())
    val transitionStatus: StateFlow<TransitionStatus> = _transitionStatus.asStateFlow()

    fun getHapticEngine(context: Context): HapticEngine {
        return engine ?: synchronized(this) {
            engine ?: HapticEngine(context.applicationContext).also { engine = it }
        }
    }

    fun updateTransitionConfig(crossfadeDurationSec: Int, autoMixEnabled: Boolean) {
        _transitionConfig.value = TransitionConfig(
            crossfadeDurationSec = crossfadeDurationSec.coerceIn(0, 12),
            autoMixEnabled = autoMixEnabled
        )
    }

    fun updateTransitionStatus(status: TransitionStatus) {
        _transitionStatus.value = status
    }

    fun onAudioSessionIdChanged(audioSessionId: Int) {
        equalizerController.attachToAudioSession(audioSessionId)
    }

    fun onPcmMetrics(context: Context, metrics: AudioToneMetrics) {
        _audioPulse.value = maxOf(metrics.bassEnergy, metrics.midEnergy * 0.72f)
        _toneMetrics.value = metrics
        if (!preAnalyzedActiveForCurrentTrack &&
            (metrics.bassEnergy > 0.05f || metrics.midEnergy > 0.05f || metrics.punch > 0.05f)
        ) {
            getHapticEngine(context).onAudioBeat(metrics)
        }
    }

    fun onPreAnalyzedEvent(context: Context, metrics: AudioToneMetrics) {
        _audioPulse.value = maxOf(metrics.bassEnergy, metrics.midEnergy * 0.75f)
        _toneMetrics.value = metrics
        getHapticEngine(context).onAudioBeat(metrics, bypassCooldown = false)
    }

    fun resetPulse() {
        _audioPulse.value = 0f
        _toneMetrics.value = AudioToneMetrics()
    }
}
