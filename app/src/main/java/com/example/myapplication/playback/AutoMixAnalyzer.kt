package com.example.myapplication.playback

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import android.util.LruCache
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.nio.ByteOrder
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.roundToInt
import kotlin.math.sin
import kotlin.math.sqrt

data class TransitionConfig(
    val crossfadeDurationSec: Int = 0,
    val autoMixEnabled: Boolean = false
) {
    val isActive: Boolean
        get() = autoMixEnabled || crossfadeDurationSec > 0
}

data class TransitionStatus(
    val isMixing: Boolean = false,
    val label: String? = null,
    val progress: Float = 0f
)

data class TrackEdgeProfile(
    val introStartMs: Long,
    val outroTrimMs: Long,
    val introRms: Float,
    val outroRms: Float,
    val introBpm: Float?,
    val outroBpm: Float?
)

data class TransitionPlan(
    val triggerPositionMs: Long,
    val incomingStartMs: Long,
    val overlapMs: Long,
    val initialIncomingTempoRatio: Float = 1.0f,
    val useAutoMix: Boolean = false,
    val label: String
)

/**
 * Pure-Kotlin signal & curve math for Crossfade and Experimental AutoMix.
 */
object AutoMixMath {

    private const val SILENCE_RMS_THRESHOLD = 0.012f // ~ -38 dBFS
    private const val MAX_INTRO_SKIP_MS = 7_500L
    private const val MAX_OUTRO_TRIM_MS = 11_000L
    private const val MIN_TRACK_FOR_TRANSITION_MS = 6_000L

    /**
     * Equal-power cosine/sine crossfade gain pair `(outgoingGain, incomingGain)`.
     * Maintains constant perceived acoustic energy across the overlap without a mid-fade dip.
     */
    fun equalPowerGains(progress: Float): Pair<Float, Float> {
        val t = progress.coerceIn(0f, 1f)
        val angle = t * (PI / 2.0)
        val outGain = cos(angle).toFloat().coerceIn(0f, 1f)
        val inGain = sin(angle).toFloat().coerceIn(0f, 1f)
        return outGain to inGain
    }

    /**
     * Computes a deterministic standard Crossfade plan.
     */
    fun computeStandardCrossfadePlan(
        outgoingDurationMs: Long,
        crossfadeDurationSec: Int
    ): TransitionPlan? {
        if (crossfadeDurationSec <= 0 || outgoingDurationMs < MIN_TRACK_FOR_TRANSITION_MS) return null
        val requestedMs = crossfadeDurationSec.coerceIn(1, 12) * 1000L
        val maxSafeOverlap = (outgoingDurationMs * 40L / 100L).coerceAtLeast(1_500L)
        val overlapMs = requestedMs.coerceAtMost(maxSafeOverlap)
        val triggerMs = (outgoingDurationMs - overlapMs).coerceAtLeast(1_000L)
        return TransitionPlan(
            triggerPositionMs = triggerMs,
            incomingStartMs = 0L,
            overlapMs = overlapMs,
            initialIncomingTempoRatio = 1.0f,
            useAutoMix = false,
            label = "Crossfade · ${crossfadeDurationSec}s"
        )
    }

    /**
     * Computes an intelligent Experimental AutoMix transition plan using outro/intro silence edges,
     * RMS loudness dynamics, and estimated BPM compatibility (including half/double time).
     */
    fun computeAutoMixPlan(
        outgoingDurationMs: Long,
        incomingDurationMs: Long,
        outgoingProfile: TrackEdgeProfile?,
        incomingProfile: TrackEdgeProfile?,
        preferredCrossfadeSec: Int = 0
    ): TransitionPlan? {
        if (outgoingDurationMs < MIN_TRACK_FOR_TRANSITION_MS) return null

        // 1. Trim trailing dead silence on outgoing and leading dead silence on incoming
        val rawOutroEnd = outgoingProfile?.outroTrimMs?.takeIf { it in 2_000L..outgoingDurationMs }
            ?: outgoingDurationMs
        val effectiveOutroEnd = rawOutroEnd.coerceAtLeast(outgoingDurationMs - MAX_OUTRO_TRIM_MS)

        val rawIntroStart = incomingProfile?.introStartMs?.coerceIn(0L, MAX_INTRO_SKIP_MS) ?: 0L
        val incomingStartMs = if (incomingDurationMs > 0L) {
            rawIntroStart.coerceAtMost((incomingDurationMs * 15L / 100L).coerceAtMost(MAX_INTRO_SKIP_MS))
        } else {
            rawIntroStart
        }

        // 2. Check BPM compatibility (direct, half-time, or double-time within +/-8%)
        val outBpm = outgoingProfile?.outroBpm
        val inBpm = incomingProfile?.introBpm
        var tempoRatio = 1.0f
        var matchedBpmDisplay: Int? = null
        if (outBpm != null && inBpm != null && outBpm in 65f..185f && inBpm in 65f..185f) {
            val candidates = listOf(outBpm / inBpm, (outBpm * 2f) / inBpm, outBpm / (inBpm * 2f))
            val bestRatio = candidates.minByOrNull { abs(it - 1.0f) } ?: 1.0f
            if (abs(bestRatio - 1.0f) <= 0.08f) {
                tempoRatio = bestRatio.coerceIn(0.94f, 1.06f)
                matchedBpmDisplay = outBpm.roundToInt()
            }
        }

        // 3. Choose dynamic overlap duration based on energy + tempo compatibility + user hint
        val avgEnergy = when {
            outgoingProfile != null && incomingProfile != null ->
                (outgoingProfile.outroRms + incomingProfile.introRms) * 0.5f
            outgoingProfile != null -> outgoingProfile.outroRms
            incomingProfile != null -> incomingProfile.introRms
            else -> 0.12f
        }

        val dynamicOverlapMs = when {
            matchedBpmDisplay != null -> {
                // Beat-matched rhythmic blend (approx. 2-3 bars)
                val beatMs = (60_000f / (outBpm ?: 120f))
                (beatMs * 12f).toLong().coerceIn(4_500L, 7_500L)
            }
            avgEnergy < 0.085f -> 7_500L // Lush long blend for soft/ambient tracks
            avgEnergy > 0.22f -> 4_200L  // Tighter punchy blend for dense tracks
            else -> 5_500L
        }

        val blendedOverlapMs = if (preferredCrossfadeSec > 0) {
            val userMs = preferredCrossfadeSec.coerceIn(1, 12) * 1000L
            ((dynamicOverlapMs + userMs) / 2L).coerceIn(2_500L, 10_000L)
        } else {
            dynamicOverlapMs
        }

        val maxSafeOverlap = (effectiveOutroEnd * 40L / 100L).coerceAtLeast(1_500L)
        val overlapMs = blendedOverlapMs.coerceAtMost(maxSafeOverlap)
        val triggerMs = (effectiveOutroEnd - overlapMs).coerceAtLeast(1_000L)

        val label = when {
            matchedBpmDisplay != null -> "AutoMix · $matchedBpmDisplay BPM"
            avgEnergy < 0.085f -> "AutoMix · Lush Blend"
            else -> "AutoMix · Smart Blend"
        }

        return TransitionPlan(
            triggerPositionMs = triggerMs,
            incomingStartMs = incomingStartMs,
            overlapMs = overlapMs,
            initialIncomingTempoRatio = tempoRatio,
            useAutoMix = true,
            label = label
        )
    }

    /**
     * Finds the first audible timestamp in an intro energy envelope.
     */
    fun detectIntroAudibleStartMs(frameEnergies: FloatArray, frameDurationMs: Float): Long {
        if (frameEnergies.isEmpty()) return 0L
        val peak = frameEnergies.maxOrNull() ?: 0f
        if (peak <= 0.001f) return 0L
        val threshold = maxOf(SILENCE_RMS_THRESHOLD, peak * 0.09f)
        for (i in frameEnergies.indices) {
            if (frameEnergies[i] >= threshold) {
                // Keep 120ms pre-roll so transient attacks are never clipped
                return ((i * frameDurationMs).toLong() - 120L).coerceIn(0L, MAX_INTRO_SKIP_MS)
            }
        }
        return 0L
    }

    /**
     * Finds the last audible timestamp in an outro energy envelope (relative to [windowStartMs]).
     */
    fun detectOutroAudibleEndMs(
        frameEnergies: FloatArray,
        frameDurationMs: Float,
        windowStartMs: Long,
        totalDurationMs: Long
    ): Long {
        if (frameEnergies.isEmpty()) return totalDurationMs
        val peak = frameEnergies.maxOrNull() ?: 0f
        if (peak <= 0.001f) return totalDurationMs
        val threshold = maxOf(SILENCE_RMS_THRESHOLD, peak * 0.11f)
        for (i in frameEnergies.lastIndex downTo 0) {
            if (frameEnergies[i] >= threshold) {
                // Leave 350ms natural tail past last audible frame
                val endMs = windowStartMs + ((i + 1) * frameDurationMs).toLong() + 350L
                return endMs.coerceIn(windowStartMs, totalDurationMs)
            }
        }
        return totalDurationMs
    }

    /**
     * Lightweight onset-flux autocorrelation tempo estimator in the 70..170 BPM range.
     */
    fun estimateBpmFromEnergyEnvelope(
        frameEnergies: FloatArray,
        frameDurationMs: Float
    ): Float? {
        if (frameEnergies.size < 40 || frameDurationMs <= 0f) return null

        // Positive first-order energy difference (onset flux)
        val flux = FloatArray(frameEnergies.size - 1) { i ->
            (frameEnergies[i + 1] - frameEnergies[i]).coerceAtLeast(0f)
        }
        val meanFlux = flux.average().toFloat()
        if (meanFlux < 0.003f) return null
        for (i in flux.indices) {
            flux[i] = (flux[i] - meanFlux * 0.6f).coerceAtLeast(0f)
        }

        val minLag = ((60_000f / 170f) / frameDurationMs).roundToInt().coerceAtLeast(4)
        val maxLag = ((60_000f / 70f) / frameDurationMs).roundToInt().coerceAtMost(flux.size / 2)
        if (minLag >= maxLag) return null

        var bestLag = -1
        var bestScore = 0f
        var avgScore = 0f
        var lagCount = 0

        for (lag in minLag..maxLag) {
            var sum = 0f
            val limit = flux.size - lag
            for (i in 0 until limit) {
                sum += flux[i] * flux[i + lag]
            }
            val normalized = sum / limit.coerceAtLeast(1)
            avgScore += normalized
            lagCount++
            if (normalized > bestScore) {
                bestScore = normalized
                bestLag = lag
            }
        }

        val meanScore = if (lagCount > 0) avgScore / lagCount else 0f
        // Require clear rhythmic periodicity above noise floor
        if (bestLag <= 0 || bestScore <= 0f || bestScore < meanScore * 1.45f) return null

        return (60_000f / (bestLag * frameDurationMs)).coerceIn(70f, 170f)
    }
}

/**
 * Fast, cached intro/outro PCM edge analyzer for Experimental AutoMix.
 * Only decodes the first ~10s and last ~14s of a track on Dispatchers.IO.
 */
class AutoMixAnalyzer(private val context: Context) {

    private val profileCache = LruCache<String, TrackEdgeProfile>(64)

    fun getCachedProfile(trackId: String): TrackEdgeProfile? = synchronized(profileCache) {
        profileCache.get(trackId)
    }

    suspend fun analyzeEdges(
        trackId: String,
        uri: Uri,
        durationMs: Long
    ): TrackEdgeProfile? = withContext(Dispatchers.IO) {
        if (durationMs < 6_000L) return@withContext null
        synchronized(profileCache) {
            profileCache.get(trackId)?.let { return@withContext it }
        }

        val introWindowMs = minOf(10_000L, durationMs / 2L)
        val outroWindowMs = minOf(14_000L, durationMs / 2L)
        val outroStartMs = (durationMs - outroWindowMs).coerceAtLeast(0L)

        val introFrames = decodeWindowEnergyFrames(uri, startMs = 0L, windowDurationMs = introWindowMs)
        val outroFrames = decodeWindowEnergyFrames(uri, startMs = outroStartMs, windowDurationMs = outroWindowMs)
        if (introFrames.isEmpty() && outroFrames.isEmpty()) return@withContext null

        val introStartMs = AutoMixMath.detectIntroAudibleStartMs(introFrames, FRAME_DURATION_MS)
        val outroTrimMs = AutoMixMath.detectOutroAudibleEndMs(
            frameEnergies = outroFrames,
            frameDurationMs = FRAME_DURATION_MS,
            windowStartMs = outroStartMs,
            totalDurationMs = durationMs
        )
        val introRms = if (introFrames.isNotEmpty()) introFrames.average().toFloat() else 0.12f
        val outroRms = if (outroFrames.isNotEmpty()) outroFrames.average().toFloat() else 0.12f
        val introBpm = AutoMixMath.estimateBpmFromEnergyEnvelope(introFrames, FRAME_DURATION_MS)
        val outroBpm = AutoMixMath.estimateBpmFromEnergyEnvelope(outroFrames, FRAME_DURATION_MS)

        TrackEdgeProfile(
            introStartMs = introStartMs,
            outroTrimMs = outroTrimMs,
            introRms = introRms,
            outroRms = outroRms,
            introBpm = introBpm,
            outroBpm = outroBpm
        ).also { profile ->
            synchronized(profileCache) {
                profileCache.put(trackId, profile)
            }
        }
    }

    private fun decodeWindowEnergyFrames(
        uri: Uri,
        startMs: Long,
        windowDurationMs: Long
    ): FloatArray {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
        val energies = ArrayList<Float>(256)

        try {
            extractor.setDataSource(context, uri, null)
            var audioTrackIndex = -1
            var inputFormat: MediaFormat? = null
            for (i in 0 until extractor.trackCount) {
                val fmt = extractor.getTrackFormat(i)
                val mime = fmt.getString(MediaFormat.KEY_MIME) ?: continue
                if (mime.startsWith("audio/")) {
                    audioTrackIndex = i
                    inputFormat = fmt
                    break
                }
            }
            if (audioTrackIndex < 0 || inputFormat == null) return FloatArray(0)

            extractor.selectTrack(audioTrackIndex)
            if (startMs > 0L) {
                extractor.seekTo(startMs * 1000L, MediaExtractor.SEEK_TO_CLOSEST_SYNC)
            }

            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return FloatArray(0)
            var sampleRate = if (inputFormat.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            } else {
                44_100
            }
            var channelCount = if (inputFormat.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT)
            } else {
                2
            }

            codec = MediaCodec.createDecoderByType(mime).apply {
                configure(inputFormat, null, null, 0)
                start()
            }

            val endUs = (startMs + windowDurationMs) * 1000L
            val bufferInfo = MediaCodec.BufferInfo()
            var inputDone = false
            var outputDone = false
            var safetySteps = 0

            var sumSq = 0.0
            var sampleCountInFrame = 0
            var samplesPerFrame = ((sampleRate * FRAME_DURATION_MS) / 1000f).roundToInt().coerceAtLeast(256)

            while (!outputDone && safetySteps < 2400) {
                safetySteps++

                if (!inputDone) {
                    val inIdx = codec.dequeueInputBuffer(4_000L)
                    if (inIdx >= 0) {
                        val inputBuf = codec.getInputBuffer(inIdx)
                        val sampleSize = if (inputBuf != null) extractor.readSampleData(inputBuf, 0) else -1
                        val sampleTimeUs = extractor.sampleTime
                        if (sampleSize < 0 || (sampleTimeUs > endUs && energies.size > 16)) {
                            codec.queueInputBuffer(inIdx, 0, 0, 0L, MediaCodec.BUFFER_FLAG_END_OF_STREAM)
                            inputDone = true
                        } else {
                            codec.queueInputBuffer(inIdx, 0, sampleSize, sampleTimeUs.coerceAtLeast(0L), 0)
                            extractor.advance()
                        }
                    }
                }

                val outIdx = codec.dequeueOutputBuffer(bufferInfo, 4_000L)
                when {
                    outIdx == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE).coerceAtLeast(8_000)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channelCount = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        samplesPerFrame = ((sampleRate * FRAME_DURATION_MS) / 1000f).roundToInt().coerceAtLeast(256)
                    }

                    outIdx >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIdx)
                        if (outBuf != null && bufferInfo.size > 0 && bufferInfo.presentationTimeUs >= startMs * 1000L - 100_000L) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val shortBuf = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN).asShortBuffer()
                            val totalShorts = shortBuf.remaining()
                            val stride = channelCount.coerceAtLeast(1)
                            var idx = 0
                            while (idx < totalShorts) {
                                var mono = 0f
                                for (ch in 0 until stride) {
                                    if (idx + ch < totalShorts) {
                                        mono += shortBuf.get(idx + ch) / 32768f
                                    }
                                }
                                mono /= stride
                                sumSq += (mono * mono).toDouble()
                                sampleCountInFrame++
                                if (sampleCountInFrame >= samplesPerFrame) {
                                    energies.add(sqrt(sumSq / sampleCountInFrame).toFloat())
                                    sumSq = 0.0
                                    sampleCountInFrame = 0
                                }
                                idx += stride
                            }
                        }
                        codec.releaseOutputBuffer(outIdx, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            outputDone = true
                        }
                    }
                }
            }

            if (sampleCountInFrame > samplesPerFrame / 3) {
                energies.add(sqrt(sumSq / sampleCountInFrame).toFloat())
            }
        } catch (_: Exception) {
            return FloatArray(0)
        } finally {
            try {
                codec?.stop()
            } catch (_: Exception) {
            }
            try {
                codec?.release()
            } catch (_: Exception) {
            }
            try {
                extractor.release()
            } catch (_: Exception) {
            }
        }

        return energies.toFloatArray()
    }

    companion object {
        const val FRAME_DURATION_MS = 50f
    }
}
