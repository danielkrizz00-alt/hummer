package com.example.myapplication.data

import android.graphics.Bitmap
import android.net.Uri
import androidx.compose.runtime.Immutable

@Immutable
enum class AudioQualityTier(val label: String, val shortLabel: String, val rank: Int) {
    LOW(label = "Low", shortLabel = "Low", rank = 1),
    MEDIUM(label = "Medium", shortLabel = "Med", rank = 2),
    HIGH(label = "High", shortLabel = "High", rank = 3),
    LOSSLESS(label = "Lossless", shortLabel = "Lossless", rank = 4),
    LOSSLESS_PLUS(label = "Lossless+", shortLabel = "Lossless+", rank = 5),
    STUDIO_MASTER(label = "Hi-Res Master", shortLabel = "Master", rank = 6);

    val isLosslessTier: Boolean
        get() = rank >= LOSSLESS.rank
}

@Immutable
data class AudioTrack(
    val id: String,
    val uriString: String,
    val title: String,
    val artist: String,
    val album: String,
    val durationMs: Long,
    val mimeType: String,
    val displayName: String,
    val isFlac: Boolean,
    val sampleRateHz: Int? = null,
    val bitDepth: Int? = null,
    val channels: Int? = null,
    val bitrateKbps: Int? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val albumArtUri: Uri? = null,
    val dateAddedSec: Long = 0L
) {
    val uri: Uri
        get() = Uri.parse(uriString)

    val isLosslessFormat: Boolean
        get() = isFlac ||
            mimeType.contains("wav", ignoreCase = true) ||
            mimeType.contains("alac", ignoreCase = true) ||
            mimeType.contains("aiff", ignoreCase = true) ||
            displayName.endsWith(".wav", ignoreCase = true) ||
            displayName.endsWith(".alac", ignoreCase = true) ||
            displayName.endsWith(".aiff", ignoreCase = true) ||
            displayName.endsWith(".aif", ignoreCase = true)

    /**
     * User-friendly audio quality classification:
     * - Lossy: Low (< 160 kbps), Medium (160–255 kbps), High (>= 256 kbps)
     * - Lossless 16-bit: Lossless
     * - Lossless 24-bit: Lossless+
     * - Ultra High-Quality Lossless (24-bit+ and >= 1820 kbps, or 24-bit >= 88.2 kHz): Hi-Res Master
     */
    val qualityTier: AudioQualityTier
        get() {
            val kbps = bitrateKbps ?: 0
            if (isLosslessFormat) {
                val depth = bitDepth ?: 16
                val sr = sampleRateHz ?: 0
                return when {
                    depth >= 24 && (kbps >= 1820 || (kbps == 0 && sr >= 88_200)) -> AudioQualityTier.STUDIO_MASTER
                    depth >= 24 -> AudioQualityTier.LOSSLESS_PLUS
                    else -> AudioQualityTier.LOSSLESS
                }
            }
            return when {
                kbps <= 0 -> AudioQualityTier.MEDIUM
                kbps < 160 -> AudioQualityTier.LOW
                kbps < 256 -> AudioQualityTier.MEDIUM
                else -> AudioQualityTier.HIGH
            }
        }

    /**
     * Technical codec/bit-depth/sample-rate/bitrate badge shown when Labs -> Technical Details is enabled.
     */
    val formatBadge: String
        get() {
            val codec = when {
                isFlac -> "FLAC"
                mimeType.contains("mpeg", ignoreCase = true) || displayName.endsWith(".mp3", true) -> "MP3"
                mimeType.contains("mp4", ignoreCase = true) || displayName.endsWith(".m4a", true) -> "AAC"
                mimeType.contains("wav", ignoreCase = true) || displayName.endsWith(".wav", true) -> "WAV"
                mimeType.contains("ogg", ignoreCase = true) || displayName.endsWith(".ogg", true) -> "OGG"
                mimeType.contains("opus", ignoreCase = true) || displayName.endsWith(".opus", true) -> "OPUS"
                else -> "AUDIO"
            }
            val depth = bitDepth?.let { "${it}-bit" }
            val rate = sampleRateHz?.let { hz ->
                val khz = hz / 1000.0
                if (hz % 1000 == 0) "${hz / 1000} kHz" else String.format(java.util.Locale.US, "%.1f kHz", khz)
            }
            val bitrate = bitrateKbps?.takeIf { it > 0 }?.let { "$it kbps" }
            return listOfNotNull(codec, depth, rate, bitrate).joinToString(" · ")
        }

    fun displayQualityBadge(showTechnicalDetails: Boolean): String {
        return if (showTechnicalDetails) formatBadge else qualityTier.label
    }
}

enum class TrackSortOption(val label: String) {
    TITLE("Title"),
    ARTIST("Artist"),
    ALBUM("Album"),
    DURATION("Duration"),
    DATE_ADDED("Date Added"),
    FORMAT("Quality")
}

object TrackSorting {
    fun sort(
        tracks: List<AudioTrack>,
        option: TrackSortOption,
        ascending: Boolean
    ): List<AudioTrack> {
        val comparator: Comparator<AudioTrack> = when (option) {
            TrackSortOption.TITLE -> compareBy<AudioTrack> { it.title.lowercase() }
                .thenBy { it.artist.lowercase() }

            TrackSortOption.ARTIST -> compareBy<AudioTrack> { it.artist.lowercase() }
                .thenBy { it.album.lowercase() }
                .thenBy { it.title.lowercase() }

            TrackSortOption.ALBUM -> compareBy<AudioTrack> { it.album.lowercase() }
                .thenBy { effectiveAlbumOrderKey(it).first }
                .thenBy { effectiveAlbumOrderKey(it).second }
                .thenBy { it.displayName.lowercase() }
                .thenBy { it.title.lowercase() }

            TrackSortOption.DURATION -> compareBy<AudioTrack> { it.durationMs }
                .thenBy { it.title.lowercase() }

            TrackSortOption.DATE_ADDED -> compareBy<AudioTrack> { it.dateAddedSec }
                .thenBy { it.title.lowercase() }

            TrackSortOption.FORMAT -> compareByDescending<AudioTrack> { it.qualityTier.rank }
                .thenByDescending { it.bitDepth ?: 0 }
                .thenByDescending { it.bitrateKbps ?: 0 }
                .thenByDescending { it.sampleRateHz ?: 0 }
                .thenBy { it.title.lowercase() }
        }
        return if (ascending) {
            tracks.sortedWith(comparator)
        } else {
            tracks.sortedWith(comparator.reversed())
        }
    }

    private val DISC_AND_TRACK_FILENAME_REGEX = Regex("""^\s*(\d{1,2})\s*[-._]\s*(\d{1,3})\b""")
    private val LEADING_TRACK_FILENAME_REGEX = Regex("""^\s*(\d{1,3})\s*[-._\s)\]]+""")

    /**
     * Parses numeric metadata tags such as "3", "03/12", or "1 of 2".
     */
    fun parseTrackOrDiscTag(raw: String?): Int? {
        if (raw.isNullOrBlank()) return null
        val cleaned = raw.trim()
        val firstNumber = cleaned.substringBefore('/').substringBefore(' ').trim()
        return firstNumber.toIntOrNull()?.takeIf { it > 0 }
    }

    /**
     * Decodes Android MediaStore's `MediaStore.Audio.Media.TRACK` integer
     * (which encodes `discNumber * 1000 + trackNumber`, e.g. 1003 -> disc 1, track 3).
     */
    fun decodeMediaStoreTrackField(rawTrack: Int): Pair<Int?, Int?> {
        if (rawTrack <= 0) return null to null
        return if (rawTrack >= 1000) {
            val disc = rawTrack / 1000
            val track = (rawTrack % 1000).takeIf { it > 0 }
            disc to track
        } else {
            null to rawTrack
        }
    }

    /**
     * Fallback extractor for files without embedded track tags whose filenames start with
     * `01 - Song.flac`, `1-03 Track.mp3`, `02. Intro.flac`, etc.
     */
    fun parseFilenameTrackOrder(displayName: String): Pair<Int?, Int?> {
        val base = displayName.substringBeforeLast('.')
        DISC_AND_TRACK_FILENAME_REGEX.find(base)?.let { match ->
            val disc = match.groupValues[1].toIntOrNull()?.takeIf { it in 1..20 }
            val track = match.groupValues[2].toIntOrNull()?.takeIf { it in 1..999 }
            if (disc != null && track != null) {
                return disc to track
            }
        }
        LEADING_TRACK_FILENAME_REGEX.find(base)?.let { match ->
            val track = match.groupValues[1].toIntOrNull()?.takeIf { it in 1..999 }
            if (track != null) {
                return null to track
            }
        }
        return null to null
    }

    private fun effectiveAlbumOrderKey(track: AudioTrack): Pair<Int, Int> {
        val parsed = if (track.trackNumber == null) parseFilenameTrackOrder(track.displayName) else null
        val trackNum = track.trackNumber ?: parsed?.second
        val discNum = track.discNumber ?: parsed?.first
        return if (trackNum != null && trackNum > 0) {
            (discNum?.takeIf { it > 0 } ?: 1) to trackNum
        } else {
            // Place completely unnumbered tracks after numbered ones while keeping disc grouping if present
            (discNum?.takeIf { it > 0 } ?: Int.MAX_VALUE) to Int.MAX_VALUE
        }
    }

    /**
     * Sorts tracks belonging to an album in their original intended release order
     * (disc number -> track number -> natural filename fallback -> title).
     */
    fun sortAlbumTracks(tracks: List<AudioTrack>): List<AudioTrack> {
        return tracks.sortedWith(
            compareBy<AudioTrack> { effectiveAlbumOrderKey(it).first }
                .thenBy { effectiveAlbumOrderKey(it).second }
                .thenBy { it.displayName.lowercase() }
                .thenBy { it.title.lowercase() }
        )
    }

    fun filterByQuery(tracks: List<AudioTrack>, query: String): List<AudioTrack> {
        val trimmed = query.trim()
        if (trimmed.isEmpty()) return tracks
        return tracks.filter { track ->
            track.title.contains(trimmed, ignoreCase = true) ||
                track.artist.contains(trimmed, ignoreCase = true) ||
                track.album.contains(trimmed, ignoreCase = true) ||
                track.displayName.contains(trimmed, ignoreCase = true) ||
                track.formatBadge.contains(trimmed, ignoreCase = true) ||
                track.qualityTier.label.contains(trimmed, ignoreCase = true)
        }
    }
}

@Immutable
data class Playlist(
    val id: String,
    val name: String,
    val trackIds: List<String>,
    val createdAtMs: Long = System.currentTimeMillis()
)

@Immutable
data class LyricWord(
    val startMs: Long,
    val endMs: Long?,
    val text: String
)

@Immutable
data class LyricLine(
    val timestampMs: Long?,
    val text: String,
    val endTimestampMs: Long? = null,
    val words: List<LyricWord> = emptyList()
)

@Immutable
data class TrackLyrics(
    val lines: List<LyricLine>,
    val isSynced: Boolean,
    val sourceTag: String? = null
) {
    val hasWordSync: Boolean
        get() = lines.any { it.words.isNotEmpty() }
}

@Immutable
data class FlacTechnicalInfo(
    val sampleRateHz: Int,
    val bitDepth: Int,
    val channels: Int,
    val durationMs: Long,
    val bitrateKbps: Int? = null
)

data class FlacMetadataResult(
    val isFlacStream: Boolean = false,
    val title: String? = null,
    val artist: String? = null,
    val album: String? = null,
    val trackNumber: Int? = null,
    val discNumber: Int? = null,
    val technicalInfo: FlacTechnicalInfo? = null,
    val lyrics: TrackLyrics? = null,
    val artworkBitmap: Bitmap? = null,
    val bitrateKbps: Int? = null
)
