package com.example.myapplication.playback

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.audio.AudioProcessor
import androidx.media3.common.audio.BaseAudioProcessor
import androidx.media3.common.util.UnstableApi
import com.example.myapplication.haptics.AudioToneMetrics
import com.example.myapplication.haptics.BeatType
import java.nio.ByteBuffer
import kotlin.math.PI
import kotlin.math.sqrt

/**
 * Shared 3-band spectral + transient classifier used by both real-time PCM processing
 * and offline MediaCodec track pre-analysis.
 *
 * Splits mono PCM into:
 * - Low / sub-bass (< 120 Hz): kick drums, 808s
 * - Mid (120 Hz – 1800 Hz): snare body, claps, bass guitar, vocals
 * - High (> 1800 Hz): hi-hats, cymbals, bright percussive transients
 */
class ThreeBandBeatToneAnalyzer {

    private var lowLpState: Float = 0f
    private var midLpState: Float = 0f
    private var lowAlpha: Float = 0.018f
    private var midAlpha: Float = 0.22f

    private var bassAvg: Float = 0.04f
    private var midAvg: Float = 0.04f
    private var highAvg: Float = 0.025f

    private var smoothedBass: Float = 0f
    private var smoothedMid: Float = 0f
    private var smoothedHigh: Float = 0f

    fun configure(sampleRateHz: Int) {
        val safeRate = sampleRateHz.coerceAtLeast(8_000).toDouble()
        val dt = 1.0 / safeRate
        val rcLow = 1.0 / (2.0 * PI * 120.0)
        val rcMid = 1.0 / (2.0 * PI * 1800.0)
        lowAlpha = (dt / (rcLow + dt)).toFloat().coerceIn(0.002f, 0.25f)
        midAlpha = (dt / (rcMid + dt)).toFloat().coerceIn(0.05f, 0.65f)
        reset()
    }

    fun reset() {
        lowLpState = 0f
        midLpState = 0f
        bassAvg = 0.04f
        midAvg = 0.04f
        highAvg = 0.025f
        smoothedBass = 0f
        smoothedMid = 0f
        smoothedHigh = 0f
    }

    fun flushStateOnly() {
        lowLpState = 0f
        midLpState = 0f
        smoothedBass = 0f
        smoothedMid = 0f
        smoothedHigh = 0f
    }

    fun analyzeMonoSamples(samples: FloatArray, count: Int): AudioToneMetrics? {
        if (count <= 0) return null

        var lowSumSq = 0.0
        var midSumSq = 0.0
        var highSumSq = 0.0

        for (i in 0 until count) {
            val mono = samples[i]
            lowLpState += lowAlpha * (mono - lowLpState)
            midLpState += midAlpha * (mono - midLpState)

            val low = lowLpState
            val mid = midLpState - lowLpState
            val high = mono - midLpState

            lowSumSq += (low * low).toDouble()
            midSumSq += (mid * mid).toDouble()
            highSumSq += (high * high).toDouble()
        }

        val bassRms = sqrt(lowSumSq / count).toFloat()
        val midRms = sqrt(midSumSq / count).toFloat()
        val highRms = sqrt(highSumSq / count).toFloat()

        // Adaptive per-band baselines so quiet jazz and brickwalled EDM both track beats musically
        bassAvg = bassAvg * 0.93f + bassRms * 0.07f
        midAvg = midAvg * 0.93f + midRms * 0.07f
        highAvg = highAvg * 0.93f + highRms * 0.07f

        val bassRatio = bassRms / bassAvg.coerceAtLeast(0.014f)
        val midRatio = midRms / midAvg.coerceAtLeast(0.014f)
        val highRatio = highRms / highAvg.coerceAtLeast(0.009f)

        val rawBass = (bassRms * 3.5f).coerceIn(0f, 1f)
        val rawMid = (midRms * 3.2f).coerceIn(0f, 1f)
        val rawHigh = (highRms * 4.4f).coerceIn(0f, 1f)

        smoothedBass = smoothedBass * 0.50f + rawBass * 0.50f
        smoothedMid = smoothedMid * 0.50f + rawMid * 0.50f
        smoothedHigh = smoothedHigh * 0.45f + rawHigh * 0.55f

        val totalEnergy = (smoothedBass + smoothedMid + smoothedHigh).coerceAtLeast(0.001f)
        val toneBrightness = ((smoothedMid * 0.45f + smoothedHigh * 1.15f) / totalEnergy).coerceIn(0f, 1f)

        val bassPunch = ((bassRatio - 1.08f) / 1.10f).coerceIn(0f, 1f)
        val midPunch = ((midRatio - 1.12f) / 1.15f).coerceIn(0f, 1f)
        val highPunch = ((highRatio - 1.16f) / 1.25f).coerceIn(0f, 1f)

        val beatType = when {
            bassPunch >= 0.28f && bassPunch >= midPunch * 0.85f -> BeatType.SUB_BASS_DROP
            midPunch >= 0.30f && midPunch >= highPunch * 0.9f -> BeatType.SNARE_MID
            highPunch >= 0.34f && toneBrightness >= 0.46f -> BeatType.BRIGHT_TRANSIENT
            smoothedBass > smoothedMid * 1.25f && smoothedBass > 0.35f -> BeatType.SUB_BASS_DROP
            else -> BeatType.WARM_GROOVE
        }

        val punch = maxOf(bassPunch, midPunch * 0.92f, highPunch * 0.82f).coerceIn(0f, 1f)

        return AudioToneMetrics(
            bassEnergy = smoothedBass,
            midEnergy = smoothedMid,
            highEnergy = smoothedHigh,
            punch = punch,
            toneBrightness = toneBrightness,
            beatType = beatType
        )
    }
}

/**
 * Bit-perfect passthrough Media3 AudioProcessor that taps decoded PCM samples
 * (16-bit, 24-bit, 32-bit, and float — ideal for lossless FLAC) to extract real-time
 * multi-band beat energy, tone brightness, and beat class for synchronized haptic feedback.
 */
@OptIn(UnstableApi::class)
class MediaHapticAudioProcessor(
    private val onAudioMetrics: (AudioToneMetrics) -> Unit
) : BaseAudioProcessor() {

    private val analyzer = ThreeBandBeatToneAnalyzer()
    private var monoScratch = FloatArray(4096)

    override fun onConfigure(inputAudioFormat: AudioProcessor.AudioFormat): AudioProcessor.AudioFormat {
        val supported = inputAudioFormat.encoding == C.ENCODING_PCM_16BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_FLOAT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_24BIT ||
            inputAudioFormat.encoding == C.ENCODING_PCM_32BIT

        if (!supported || inputAudioFormat.sampleRate <= 0 || inputAudioFormat.channelCount <= 0) {
            return AudioProcessor.AudioFormat.NOT_SET
        }

        analyzer.configure(inputAudioFormat.sampleRate)
        return inputAudioFormat
    }

    override fun queueInput(inputBuffer: ByteBuffer) {
        val remaining = inputBuffer.remaining()
        if (remaining <= 0) return

        analyzeBuffer(inputBuffer.asReadOnlyBuffer())

        // Bit-perfect passthrough to output buffer
        val out = replaceOutputBuffer(remaining)
        out.put(inputBuffer)
        out.flip()
    }

    override fun onFlush(streamMetadata: AudioProcessor.StreamMetadata) {
        analyzer.flushStateOnly()
        onAudioMetrics(AudioToneMetrics())
    }

    override fun onReset() {
        analyzer.reset()
        onAudioMetrics(AudioToneMetrics())
    }

    private fun ensureScratchCapacity(needed: Int) {
        if (monoScratch.size < needed) {
            monoScratch = FloatArray(needed.coerceAtLeast(monoScratch.size * 2))
        }
    }

    private fun analyzeBuffer(buf: ByteBuffer) {
        val channels = inputAudioFormat.channelCount.coerceAtLeast(1)
        val encoding = inputAudioFormat.encoding
        buf.order(java.nio.ByteOrder.LITTLE_ENDIAN)

        var frameCount = 0

        when (encoding) {
            C.ENCODING_PCM_16BIT -> {
                val frameBytes = channels * 2
                val totalFrames = buf.remaining() / frameBytes
                if (totalFrames <= 0) return
                ensureScratchCapacity(totalFrames)
                while (buf.remaining() >= frameBytes) {
                    var mono = 0f
                    repeat(channels) { mono += buf.short.toFloat() / 32768f }
                    monoScratch[frameCount++] = mono / channels
                }
            }

            C.ENCODING_PCM_FLOAT -> {
                val frameBytes = channels * 4
                val totalFrames = buf.remaining() / frameBytes
                if (totalFrames <= 0) return
                ensureScratchCapacity(totalFrames)
                while (buf.remaining() >= frameBytes) {
                    var mono = 0f
                    repeat(channels) { mono += buf.float }
                    monoScratch[frameCount++] = mono / channels
                }
            }

            C.ENCODING_PCM_24BIT -> {
                val frameBytes = channels * 3
                val totalFrames = buf.remaining() / frameBytes
                if (totalFrames <= 0) return
                ensureScratchCapacity(totalFrames)
                while (buf.remaining() >= frameBytes) {
                    var mono = 0f
                    repeat(channels) {
                        val b0 = buf.get().toInt() and 0xFF
                        val b1 = buf.get().toInt() and 0xFF
                        val b2 = buf.get().toInt()
                        val sample = (b2 shl 16) or (b1 shl 8) or b0
                        mono += sample.toFloat() / 8388608f
                    }
                    monoScratch[frameCount++] = mono / channels
                }
            }

            C.ENCODING_PCM_32BIT -> {
                val frameBytes = channels * 4
                val totalFrames = buf.remaining() / frameBytes
                if (totalFrames <= 0) return
                ensureScratchCapacity(totalFrames)
                while (buf.remaining() >= frameBytes) {
                    var mono = 0f
                    repeat(channels) { mono += buf.int.toFloat() / 2147483648f }
                    monoScratch[frameCount++] = mono / channels
                }
            }
        }

        val metrics = analyzer.analyzeMonoSamples(monoScratch, frameCount) ?: return
        onAudioMetrics(metrics)
    }
}
