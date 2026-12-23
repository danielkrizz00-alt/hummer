package com.example.myapplication.haptics

import android.content.Context
import android.media.MediaCodec
import android.media.MediaExtractor
import android.media.MediaFormat
import android.net.Uri
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.playback.ThreeBandBeatToneAnalyzer
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.nio.ByteOrder
import java.security.MessageDigest

data class PreAnalyzedHapticEvent(
    val timestampMs: Long,
    val metrics: AudioToneMetrics
)

data class TrackHapticTimeline(
    val trackId: String,
    val events: List<PreAnalyzedHapticEvent>
)

/**
 * Local disk cache for pre-analyzed per-track haptic timelines.
 * Users can opt out and wipe all stored vibration timelines at any time.
 */
class HapticTimelineCache(context: Context) {

    private val cacheDir = File(context.applicationContext.filesDir, "preanalyzed_haptics")

    private fun fileForTrack(trackId: String): File {
        val hash = sha256Hex(trackId)
        return File(cacheDir, "$hash.json")
    }

    fun hasTimeline(trackId: String): Boolean = fileForTrack(trackId).isFile

    fun saveTimeline(timeline: TrackHapticTimeline) {
        if (!cacheDir.exists()) {
            cacheDir.mkdirs()
        }
        val arr = JSONArray()
        for (ev in timeline.events) {
            val m = ev.metrics
            val row = JSONArray()
                .put(ev.timestampMs)
                .put(round3(m.bassEnergy))
                .put(round3(m.midEnergy))
                .put(round3(m.highEnergy))
                .put(round3(m.punch))
                .put(round3(m.toneBrightness))
                .put(m.beatType.ordinal)
            arr.put(row)
        }
        val root = JSONObject()
            .put("v", 1)
            .put("id", timeline.trackId)
            .put("events", arr)
        fileForTrack(timeline.trackId).writeText(root.toString())
    }

    fun loadTimeline(trackId: String): TrackHapticTimeline? {
        val file = fileForTrack(trackId)
        if (!file.isFile) return null
        return try {
            val root = JSONObject(file.readText())
            val arr = root.optJSONArray("events") ?: return null
            val beatTypes = BeatType.entries
            val events = ArrayList<PreAnalyzedHapticEvent>(arr.length())
            for (i in 0 until arr.length()) {
                val row = arr.optJSONArray(i) ?: continue
                if (row.length() < 7) continue
                val ts = row.optLong(0, -1L)
                if (ts < 0L) continue
                val beatIdx = row.optInt(6, 0).coerceIn(0, beatTypes.lastIndex)
                events.add(
                    PreAnalyzedHapticEvent(
                        timestampMs = ts,
                        metrics = AudioToneMetrics(
                            bassEnergy = row.optDouble(1, 0.0).toFloat(),
                            midEnergy = row.optDouble(2, 0.0).toFloat(),
                            highEnergy = row.optDouble(3, 0.0).toFloat(),
                            punch = row.optDouble(4, 0.0).toFloat(),
                            toneBrightness = row.optDouble(5, 0.0).toFloat(),
                            beatType = beatTypes[beatIdx]
                        )
                    )
                )
            }
            TrackHapticTimeline(trackId = trackId, events = events)
        } catch (_: Exception) {
            null
        }
    }

    fun getCacheStats(): Pair<Int, Long> {
        if (!cacheDir.exists()) return 0 to 0L
        val files = cacheDir.listFiles()?.filter { it.isFile && it.name.endsWith(".json") }.orEmpty()
        val totalBytes = files.sumOf { it.length() }
        return files.size to totalBytes
    }

    fun clearAll(): Boolean {
        if (!cacheDir.exists()) return true
        return cacheDir.listFiles()?.all { it.delete() } ?: true
    }

    private fun round3(value: Float): Double = kotlin.math.round(value * 1000.0) / 1000.0

    private fun sha256Hex(input: String): String {
        val digest = MessageDigest.getInstance("SHA-256").digest(input.toByteArray(Charsets.UTF_8))
        return buildString(digest.size * 2) {
            for (b in digest) {
                append(String.format("%02x", b))
            }
        }
    }
}

/**
 * Offline MediaExtractor + MediaCodec decoder that pre-analyzes audio tracks into
 * timestamped beat & tone haptic timelines to eliminate real-time DSP latency during playback.
 */
class TrackHapticPreAnalyzer(private val context: Context) {

    suspend fun analyzeTrack(track: AudioTrack): TrackHapticTimeline? = withContext(Dispatchers.IO) {
        analyzeUri(track.id, track.uri)
    }

    private suspend fun analyzeUri(trackId: String, uri: Uri): TrackHapticTimeline? {
        val extractor = MediaExtractor()
        var codec: MediaCodec? = null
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
            if (audioTrackIndex < 0 || inputFormat == null) return null

            extractor.selectTrack(audioTrackIndex)
            val mime = inputFormat.getString(MediaFormat.KEY_MIME) ?: return null
            codec = MediaCodec.createDecoderByType(mime)
            codec.configure(inputFormat, null, null, 0)
            codec.start()

            val analyzer = ThreeBandBeatToneAnalyzer()
            var sampleRate = inputFormat.getInteger(MediaFormat.KEY_SAMPLE_RATE)
            var channels = inputFormat.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
            analyzer.configure(sampleRate)

            val events = mutableListOf<PreAnalyzedHapticEvent>()
            val bufferInfo = MediaCodec.BufferInfo()
            var sawInputEos = false
            var sawOutputEos = false
            var lastRecordedEventMs = -1000L
            var scratch = FloatArray(4096)

            while (!sawOutputEos) {
                currentCoroutineContext().ensureActive()

                if (!sawInputEos) {
                    val inIndex = codec.dequeueInputBuffer(10_000L)
                    if (inIndex >= 0) {
                        val inBuf = codec.getInputBuffer(inIndex)
                        if (inBuf != null) {
                            val sampleSize = extractor.readSampleData(inBuf, 0)
                            if (sampleSize < 0) {
                                codec.queueInputBuffer(
                                    inIndex,
                                    0,
                                    0,
                                    0L,
                                    MediaCodec.BUFFER_FLAG_END_OF_STREAM
                                )
                                sawInputEos = true
                            } else {
                                val ptsUs = extractor.sampleTime.coerceAtLeast(0L)
                                codec.queueInputBuffer(inIndex, 0, sampleSize, ptsUs, 0)
                                extractor.advance()
                            }
                        }
                    }
                }

                val outIndex = codec.dequeueOutputBuffer(bufferInfo, 10_000L)
                when {
                    outIndex == MediaCodec.INFO_OUTPUT_FORMAT_CHANGED -> {
                        val outFmt = codec.outputFormat
                        if (outFmt.containsKey(MediaFormat.KEY_SAMPLE_RATE)) {
                            sampleRate = outFmt.getInteger(MediaFormat.KEY_SAMPLE_RATE)
                        }
                        if (outFmt.containsKey(MediaFormat.KEY_CHANNEL_COUNT)) {
                            channels = outFmt.getInteger(MediaFormat.KEY_CHANNEL_COUNT).coerceAtLeast(1)
                        }
                        analyzer.configure(sampleRate)
                    }

                    outIndex >= 0 -> {
                        val outBuf = codec.getOutputBuffer(outIndex)
                        if (outBuf != null && bufferInfo.size > 0) {
                            outBuf.position(bufferInfo.offset)
                            outBuf.limit(bufferInfo.offset + bufferInfo.size)
                            val ro = outBuf.slice().order(ByteOrder.LITTLE_ENDIAN)

                            val frameBytes = channels * 2
                            val frames = ro.remaining() / frameBytes
                            if (frames > 0) {
                                if (scratch.size < frames) {
                                    scratch = FloatArray(frames.coerceAtLeast(scratch.size * 2))
                                }
                                var count = 0
                                while (ro.remaining() >= frameBytes) {
                                    var mono = 0f
                                    repeat(channels) { mono += ro.short.toFloat() / 32768f }
                                    scratch[count++] = mono / channels
                                }
                                val metrics = analyzer.analyzeMonoSamples(scratch, count)
                                val timestampMs = (bufferInfo.presentationTimeUs / 1000L).coerceAtLeast(0L)
                                if (metrics != null &&
                                    timestampMs - lastRecordedEventMs >= 85L &&
                                    (metrics.bassEnergy >= 0.24f || metrics.midEnergy >= 0.28f || metrics.punch >= 0.26f)
                                ) {
                                    events.add(PreAnalyzedHapticEvent(timestampMs = timestampMs, metrics = metrics))
                                    lastRecordedEventMs = timestampMs
                                }
                            }
                        }
                        codec.releaseOutputBuffer(outIndex, false)
                        if ((bufferInfo.flags and MediaCodec.BUFFER_FLAG_END_OF_STREAM) != 0) {
                            sawOutputEos = true
                        }
                    }
                }
            }

            return TrackHapticTimeline(trackId = trackId, events = events)
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Exception) {
            return null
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
    }
}
