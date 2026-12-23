package com.example.myapplication.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject
import java.io.File

data class CachedLibraryIndex(
    val sourceKey: String,
    val indexedAtMs: Long,
    val tracks: List<AudioTrack>,
    val needsMetadataRefresh: Boolean = false
)

/**
 * Persistent on-disk catalog of indexed [AudioTrack] metadata.
 * Allows instant library startup without re-scanning every file from scratch,
 * while background incremental scans detect additions, deletions, and modifications.
 */
class LibraryIndexCache(context: Context) {

    private val indexFile = File(context.applicationContext.filesDir, INDEX_FILE_NAME)
    private val tempFile = File(context.applicationContext.filesDir, "$INDEX_FILE_NAME.tmp")

    @Synchronized
    fun load(expectedSourceKey: String): CachedLibraryIndex? {
        if (!indexFile.exists()) return null
        return try {
            val raw = indexFile.readText(Charsets.UTF_8)
            if (raw.isBlank()) return null
            val root = JSONObject(raw)
            val version = root.optInt("version", 0)
            if (version !in 1..SCHEMA_VERSION) return null
            val storedKey = root.optString("sourceKey", "")
            if (storedKey != expectedSourceKey) return null
            val indexedAtMs = root.optLong("indexedAtMs", 0L)
            val tracksArray = root.optJSONArray("tracks") ?: return null
            val tracks = buildList(tracksArray.length()) {
                for (i in 0 until tracksArray.length()) {
                    val obj = tracksArray.optJSONObject(i) ?: continue
                    deserializeTrack(obj)?.let(::add)
                }
            }
            CachedLibraryIndex(
                sourceKey = storedKey,
                indexedAtMs = indexedAtMs,
                tracks = tracks,
                needsMetadataRefresh = version < SCHEMA_VERSION
            )
        } catch (_: Exception) {
            null
        }
    }

    @Synchronized
    fun save(
        sourceKey: String,
        tracks: List<AudioTrack>,
        indexedAtMs: Long = System.currentTimeMillis()
    ) {
        try {
            val tracksArray = JSONArray()
            for (track in tracks) {
                tracksArray.put(serializeTrack(track))
            }
            val root = JSONObject()
                .put("version", SCHEMA_VERSION)
                .put("sourceKey", sourceKey)
                .put("indexedAtMs", indexedAtMs)
                .put("tracks", tracksArray)

            tempFile.writeText(root.toString(), Charsets.UTF_8)
            if (indexFile.exists() && !indexFile.delete()) {
                // Fall back to direct overwrite if atomic rename target cannot be deleted
                indexFile.writeText(root.toString(), Charsets.UTF_8)
                tempFile.delete()
            } else if (!tempFile.renameTo(indexFile)) {
                indexFile.writeText(root.toString(), Charsets.UTF_8)
                tempFile.delete()
            }
        } catch (_: Exception) {
            try {
                tempFile.delete()
            } catch (_: Exception) {
            }
        }
    }

    @Synchronized
    fun clear() {
        try {
            indexFile.delete()
            tempFile.delete()
        } catch (_: Exception) {
        }
    }

    companion object {
        private const val INDEX_FILE_NAME = "hummer_library_index_v1.json"
        private const val SCHEMA_VERSION = 2

        fun sourceKeyFor(folderUri: Uri?, scanSubfolders: Boolean): String {
            return if (folderUri != null) {
                "saf:${folderUri}|sub=$scanSubfolders"
            } else {
                "mediastore"
            }
        }

        fun serializeTrack(track: AudioTrack): JSONObject {
            return JSONObject().apply {
                put("id", track.id)
                put("uriString", track.uriString)
                put("title", track.title)
                put("artist", track.artist)
                put("album", track.album)
                put("durationMs", track.durationMs)
                put("mimeType", track.mimeType)
                put("displayName", track.displayName)
                put("isFlac", track.isFlac)
                track.sampleRateHz?.let { put("sampleRateHz", it) }
                track.bitDepth?.let { put("bitDepth", it) }
                track.channels?.let { put("channels", it) }
                track.bitrateKbps?.let { put("bitrateKbps", it) }
                track.trackNumber?.let { put("trackNumber", it) }
                track.discNumber?.let { put("discNumber", it) }
                track.albumArtUri?.let { put("albumArtUri", it.toString()) }
                put("dateAddedSec", track.dateAddedSec)
            }
        }

        fun deserializeTrack(obj: JSONObject): AudioTrack? {
            val id = obj.optString("id")
            val uriString = obj.optString("uriString")
            if (id.isBlank() || uriString.isBlank()) return null

            val title = obj.optString("title").ifBlank { "Unknown Track" }
            val artist = obj.optString("artist").ifBlank { "Unknown Artist" }
            val album = obj.optString("album").ifBlank { "Local Library" }
            val durationMs = obj.optLong("durationMs", 0L).coerceAtLeast(0L)
            val mimeType = obj.optString("mimeType", "audio/*")
            val displayName = obj.optString("displayName").ifBlank { title }
            val isFlac = obj.optBoolean("isFlac", false)
            val sampleRateHz = if (obj.has("sampleRateHz") && !obj.isNull("sampleRateHz")) {
                obj.optInt("sampleRateHz").takeIf { it > 0 }
            } else null
            val bitDepth = if (obj.has("bitDepth") && !obj.isNull("bitDepth")) {
                obj.optInt("bitDepth").takeIf { it > 0 }
            } else null
            val channels = if (obj.has("channels") && !obj.isNull("channels")) {
                obj.optInt("channels").takeIf { it > 0 }
            } else null
            val bitrateKbps = if (obj.has("bitrateKbps") && !obj.isNull("bitrateKbps")) {
                obj.optInt("bitrateKbps").takeIf { it > 0 }
            } else null
            val trackNumber = if (obj.has("trackNumber") && !obj.isNull("trackNumber")) {
                obj.optInt("trackNumber").takeIf { it > 0 }
            } else null
            val discNumber = if (obj.has("discNumber") && !obj.isNull("discNumber")) {
                obj.optInt("discNumber").takeIf { it > 0 }
            } else null
            val albumArtUri = obj.optString("albumArtUri", "").takeIf { it.isNotBlank() }?.let {
                try {
                    Uri.parse(it)
                } catch (_: Exception) {
                    null
                }
            }
            val dateAddedSec = obj.optLong("dateAddedSec", 0L)

            return AudioTrack(
                id = id,
                uriString = uriString,
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs,
                mimeType = mimeType,
                displayName = displayName,
                isFlac = isFlac,
                sampleRateHz = sampleRateHz,
                bitDepth = bitDepth,
                channels = channels,
                bitrateKbps = bitrateKbps,
                trackNumber = trackNumber,
                discNumber = discNumber,
                albumArtUri = albumArtUri,
                dateAddedSec = dateAddedSec
            )
        }
    }
}
