package com.example.myapplication.playback

import android.content.Context
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.SeekParameters
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.launch

/**
 * Dual-deck Crossfade & Experimental AutoMix orchestrator attached to [PlaybackService].
 *
 * Keeps [mainPlayer] as the single authoritative MediaSession player while using a secondary
 * non-focus-stealing [shadowPlayer] to seamlessly fade out the outgoing track's tail with an
 * equal-power gain curve as [mainPlayer] transitions into and fades in the upcoming track.
 */
@OptIn(UnstableApi::class)
class CrossfadeAutoMixEngine(
    private val context: Context,
    private val mainPlayer: ExoPlayer,
    private val audioAttributes: AudioAttributes
) {

    private val handler = Handler(Looper.getMainLooper())
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private val analyzer = AutoMixAnalyzer(context.applicationContext)

    private var shadowPlayer: ExoPlayer? = null
    private var preparedShadowTrackId: String? = null
    private var preparedShadowStartMs: Long = -1L

    private var analysisJob: Job? = null
    private var analyzedPairKey: String? = null
    private var cachedAutoMixPlan: TransitionPlan? = null

    private var isTransitionRunning: Boolean = false
    private var isInitiatingTransition: Boolean = false
    private var transitionStartRealtimeMs: Long = 0L
    private var activePlan: TransitionPlan? = null
    private var targetUserSpeed: Float = 1.0f
    private var targetUserPitch: Float = 1.0f
    private var released: Boolean = false

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            if (!isPlaying && !isInitiatingTransition) {
                cancelActiveTransition(restorePlaybackParams = true)
            }
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (!isInitiatingTransition) {
                cancelActiveTransition(restorePlaybackParams = true)
                resetPreparedState()
            }
        }

        override fun onPositionDiscontinuity(
            oldPosition: Player.PositionInfo,
            newPosition: Player.PositionInfo,
            reason: Int
        ) {
            if (!isInitiatingTransition && reason == Player.DISCONTINUITY_REASON_SEEK) {
                cancelActiveTransition(restorePlaybackParams = true)
                resetPreparedState()
            }
        }
    }

    private val monitorRunnable = object : Runnable {
        override fun run() {
            if (released) return
            val nextDelayMs = tick()
            handler.postDelayed(this, nextDelayMs)
        }
    }

    init {
        mainPlayer.addListener(playerListener)
        handler.postDelayed(monitorRunnable, IDLE_POLL_MS)
    }

    fun release() {
        released = true
        handler.removeCallbacks(monitorRunnable)
        mainPlayer.removeListener(playerListener)
        analysisJob?.cancel()
        scope.cancel()
        stopAndReleaseShadowPlayer()
        PlaybackBridge.updateTransitionStatus(TransitionStatus())
    }

    private fun tick(): Long {
        val config = PlaybackBridge.transitionConfig.value

        if (isTransitionRunning) {
            return stepActiveTransition()
        }

        if (!config.isActive || PlaybackBridge.suppressAutoTransition || !mainPlayer.isPlaying) {
            if (mainPlayer.volume < 0.999f) {
                mainPlayer.volume = 1f
            }
            return IDLE_POLL_MS
        }

        val currentItem = mainPlayer.currentMediaItem ?: return IDLE_POLL_MS
        val durationMs = mainPlayer.duration
        if (durationMs <= 6_000L || durationMs == C.TIME_UNSET) return IDLE_POLL_MS

        val nextIndex = mainPlayer.nextMediaItemIndex
        if (nextIndex == C.INDEX_UNSET || nextIndex < 0 || nextIndex >= mainPlayer.mediaItemCount) {
            return IDLE_POLL_MS
        }
        val nextItem = mainPlayer.getMediaItemAt(nextIndex)
        val positionMs = mainPlayer.currentPosition.coerceAtLeast(0L)
        val remainingMs = durationMs - positionMs

        // Kick off background AutoMix edge analysis once we enter the final ~25s (or second half)
        val pairKey = "${currentItem.mediaId}->${nextItem.mediaId}|${config.crossfadeDurationSec}|${config.autoMixEnabled}"
        if (config.autoMixEnabled && pairKey != analyzedPairKey && remainingMs <= maxOf(25_000L, durationMs / 2L)) {
            startBackgroundAutoMixAnalysis(
                pairKey = pairKey,
                outgoingItem = currentItem,
                outgoingDurationMs = durationMs,
                incomingItem = nextItem,
                preferredCrossfadeSec = config.crossfadeDurationSec
            )
        }

        val plan = resolveActivePlan(
            pairKey = pairKey,
            config = config,
            outgoingDurationMs = durationMs
        ) ?: return IDLE_POLL_MS

        val msUntilTrigger = plan.triggerPositionMs - positionMs

        // Pre-buffer the shadow outgoing deck ~2.5s before trigger so handoff is sample-tight
        if (msUntilTrigger in 150L..2_800L) {
            ensureShadowPrepared(currentItem, plan.triggerPositionMs)
        }

        if (msUntilTrigger <= 0L) {
            beginTransition(
                outgoingItem = currentItem,
                nextIndex = nextIndex,
                currentPositionMs = positionMs,
                plan = plan
            )
            return ACTIVE_TICK_MS
        }

        return if (msUntilTrigger < 3_500L) 40L else IDLE_POLL_MS
    }

    private fun resolveActivePlan(
        pairKey: String,
        config: TransitionConfig,
        outgoingDurationMs: Long
    ): TransitionPlan? {
        if (config.autoMixEnabled) {
            if (analyzedPairKey == pairKey && cachedAutoMixPlan != null) {
                return cachedAutoMixPlan
            }
            // Fallback smooth AutoMix blend if analyzer hasn't finished yet
            return AutoMixMath.computeAutoMixPlan(
                outgoingDurationMs = outgoingDurationMs,
                incomingDurationMs = 0L,
                outgoingProfile = null,
                incomingProfile = null,
                preferredCrossfadeSec = config.crossfadeDurationSec
            )
        }
        return AutoMixMath.computeStandardCrossfadePlan(
            outgoingDurationMs = outgoingDurationMs,
            crossfadeDurationSec = config.crossfadeDurationSec
        )
    }

    private fun startBackgroundAutoMixAnalysis(
        pairKey: String,
        outgoingItem: MediaItem,
        outgoingDurationMs: Long,
        incomingItem: MediaItem,
        preferredCrossfadeSec: Int
    ) {
        analyzedPairKey = pairKey
        cachedAutoMixPlan = null
        analysisJob?.cancel()

        val outUri = outgoingItem.localConfiguration?.uri ?: outgoingItem.requestMetadata.mediaUri ?: return
        val inUri = incomingItem.localConfiguration?.uri ?: incomingItem.requestMetadata.mediaUri ?: return

        analysisJob = scope.launch {
            val outProfile = analyzer.analyzeEdges(outgoingItem.mediaId, outUri, outgoingDurationMs)
            // Estimate incoming duration conservatively if Media3 doesn't have it yet
            val inProfile = analyzer.analyzeEdges(incomingItem.mediaId, inUri, 180_000L)
            if (analyzedPairKey == pairKey) {
                cachedAutoMixPlan = AutoMixMath.computeAutoMixPlan(
                    outgoingDurationMs = outgoingDurationMs,
                    incomingDurationMs = 0L,
                    outgoingProfile = outProfile,
                    incomingProfile = inProfile,
                    preferredCrossfadeSec = preferredCrossfadeSec
                )
            }
        }
    }

    private fun getOrCreateShadowPlayer(): ExoPlayer {
        shadowPlayer?.let { return it }
        return ExoPlayer.Builder(context)
            // CRITICAL: handleAudioFocus = false so both decks mix cleanly through AudioFlinger
            .setAudioAttributes(audioAttributes, false)
            .build()
            .apply {
                setSeekParameters(SeekParameters.EXACT)
                volume = 0f
                shadowPlayer = this
            }
    }

    private fun ensureShadowPrepared(outgoingItem: MediaItem, targetPositionMs: Long) {
        if (preparedShadowTrackId == outgoingItem.mediaId &&
            kotlin.math.abs(preparedShadowStartMs - targetPositionMs) <= 250L
        ) {
            return
        }
        try {
            val shadow = getOrCreateShadowPlayer()
            shadow.playWhenReady = false
            shadow.volume = 0f
            shadow.setMediaItem(outgoingItem, targetPositionMs.coerceAtLeast(0L))
            shadow.playbackParameters = mainPlayer.playbackParameters
            shadow.prepare()
            preparedShadowTrackId = outgoingItem.mediaId
            preparedShadowStartMs = targetPositionMs
        } catch (_: Exception) {
            resetPreparedState()
        }
    }

    private fun beginTransition(
        outgoingItem: MediaItem,
        nextIndex: Int,
        currentPositionMs: Long,
        plan: TransitionPlan
    ) {
        isInitiatingTransition = true
        try {
            val params = mainPlayer.playbackParameters
            targetUserSpeed = params.speed
            targetUserPitch = params.pitch

            val shadow = getOrCreateShadowPlayer()
            shadow.playbackParameters = params
            if (preparedShadowTrackId != outgoingItem.mediaId) {
                shadow.setMediaItem(outgoingItem, currentPositionMs)
                shadow.prepare()
            } else {
                // Fine-sync if drift exceeded 80ms
                if (kotlin.math.abs(shadow.currentPosition - currentPositionMs) > 80L) {
                    shadow.seekTo(currentPositionMs)
                }
            }
            shadow.volume = 1f
            shadow.playWhenReady = true

            // Advance mainPlayer to the incoming track at volume 0 and apply subtle AutoMix tempo match
            mainPlayer.volume = 0f
            if (plan.useAutoMix && plan.initialIncomingTempoRatio != 1.0f) {
                val startSpeed = (targetUserSpeed * plan.initialIncomingTempoRatio).coerceIn(0.5f, 2.0f)
                // Keep pitch unchanged during subtle tempo-matched AutoMix blend
                mainPlayer.playbackParameters = PlaybackParameters(startSpeed, targetUserPitch)
            }
            mainPlayer.seekTo(nextIndex, plan.incomingStartMs)
            mainPlayer.playWhenReady = true

            activePlan = plan
            transitionStartRealtimeMs = SystemClock.elapsedRealtime()
            isTransitionRunning = true
            preparedShadowTrackId = null
            preparedShadowStartMs = -1L
            analyzedPairKey = null
            cachedAutoMixPlan = null

            PlaybackBridge.updateTransitionStatus(
                TransitionStatus(isMixing = true, label = plan.label, progress = 0f)
            )
        } catch (_: Exception) {
            cancelActiveTransition(restorePlaybackParams = true)
        } finally {
            isInitiatingTransition = false
        }
    }

    private fun stepActiveTransition(): Long {
        val plan = activePlan
        val shadow = shadowPlayer
        if (plan == null || shadow == null) {
            cancelActiveTransition(restorePlaybackParams = true)
            return IDLE_POLL_MS
        }

        val elapsedMs = SystemClock.elapsedRealtime() - transitionStartRealtimeMs
        val progress = (elapsedMs.toFloat() / plan.overlapMs.coerceAtLeast(500L).toFloat()).coerceIn(0f, 1f)
        val (outGain, inGain) = AutoMixMath.equalPowerGains(progress)

        shadow.volume = outGain
        mainPlayer.volume = inGain

        // Smoothly ease incoming track tempo back to user's target speed over the transition
        if (plan.useAutoMix && plan.initialIncomingTempoRatio != 1.0f) {
            val blendedRatio = plan.initialIncomingTempoRatio + (1.0f - plan.initialIncomingTempoRatio) * progress
            val currentSpeed = (targetUserSpeed * blendedRatio).coerceIn(0.5f, 2.0f)
            mainPlayer.playbackParameters = PlaybackParameters(currentSpeed, targetUserPitch)
        }

        PlaybackBridge.updateTransitionStatus(
            TransitionStatus(isMixing = true, label = plan.label, progress = progress)
        )

        if (progress >= 1f || shadow.playbackState == Player.STATE_ENDED) {
            completeActiveTransition()
            return IDLE_POLL_MS
        }

        return ACTIVE_TICK_MS
    }

    private fun completeActiveTransition() {
        isTransitionRunning = false
        activePlan = null
        mainPlayer.volume = 1f
        if (mainPlayer.playbackParameters.speed != targetUserSpeed ||
            mainPlayer.playbackParameters.pitch != targetUserPitch
        ) {
            mainPlayer.playbackParameters = PlaybackParameters(targetUserSpeed, targetUserPitch)
        }
        try {
            shadowPlayer?.apply {
                volume = 0f
                playWhenReady = false
                stop()
                clearMediaItems()
            }
        } catch (_: Exception) {
        }
        PlaybackBridge.updateTransitionStatus(TransitionStatus())
    }

    private fun cancelActiveTransition(restorePlaybackParams: Boolean) {
        val wasRunning = isTransitionRunning
        isTransitionRunning = false
        activePlan = null
        if (mainPlayer.volume < 0.999f) {
            mainPlayer.volume = 1f
        }
        if (wasRunning && restorePlaybackParams) {
            mainPlayer.playbackParameters = PlaybackParameters(targetUserSpeed, targetUserPitch)
        }
        try {
            shadowPlayer?.apply {
                volume = 0f
                playWhenReady = false
                stop()
                clearMediaItems()
            }
        } catch (_: Exception) {
        }
        if (wasRunning) {
            PlaybackBridge.updateTransitionStatus(TransitionStatus())
        }
    }

    private fun resetPreparedState() {
        preparedShadowTrackId = null
        preparedShadowStartMs = -1L
        analyzedPairKey = null
        cachedAutoMixPlan = null
        analysisJob?.cancel()
    }

    private fun stopAndReleaseShadowPlayer() {
        try {
            shadowPlayer?.apply {
                volume = 0f
                stop()
                release()
            }
        } catch (_: Exception) {
        }
        shadowPlayer = null
    }

    companion object {
        private const val IDLE_POLL_MS = 120L
        private const val ACTIVE_TICK_MS = 25L
    }
}
