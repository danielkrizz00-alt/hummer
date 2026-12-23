package com.example.myapplication.data

import android.content.Context
import android.net.Uri
import org.json.JSONArray
import org.json.JSONObject

data class SavedLibraryConfig(
    val hasCompletedSetup: Boolean = false,
    val musicFolderUri: Uri? = null,
    val musicFolderName: String? = null,
    val scanSubfolders: Boolean = true,
    val sortOption: TrackSortOption = TrackSortOption.TITLE,
    val sortAscending: Boolean = true,
    val hideCompatibilityWarningPermanently: Boolean = false,
    val preAnalyzeHapticsEnabled: Boolean = false,
    val betterVisualsEnabled: Boolean = false,
    val showTechnicalDetails: Boolean = false,
    val lastSeenVersionCode: Int = 0,
    val showVinylPlatter: Boolean = false,
    val eqEnabled: Boolean = false,
    val eqPresetName: String = "Flat",
    val eqBandLevelsMb: List<Int> = emptyList(),
    val eqBassBoostStrength: Int = 0,
    val crossfadeDurationSec: Int = 0,
    val autoMixEnabled: Boolean = false
)

data class LastPlayedState(
    val trackId: String? = null,
    val trackUri: String? = null,
    val positionMs: Long = 0L,
    val trackSnapshot: AudioTrack? = null
)

class LibraryPreferences(context: Context) {

    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadConfig(): SavedLibraryConfig {
        val folderUriString = prefs.getString(KEY_FOLDER_URI, null)
        val sortName = prefs.getString(KEY_SORT_OPTION, TrackSortOption.TITLE.name)
        val sortOption = TrackSortOption.entries.firstOrNull { it.name == sortName }
            ?: TrackSortOption.TITLE
        val eqBandLevels = prefs.getString(KEY_EQ_BAND_LEVELS, null)
            ?.split(',')
            ?.mapNotNull { it.trim().toIntOrNull() }
            ?: emptyList()

        val lastSeenVersionCode = prefs.getInt(KEY_LAST_SEEN_VERSION_CODE, 0)
        // Intuition Update (v1.3.0 / versionCode 4): make Track Artwork view the default
        val hasMigratedArtworkDefault = prefs.getBoolean(KEY_MIGRATED_ARTWORK_DEFAULT_V4, false)
        val showVinylPlatter = if (!hasMigratedArtworkDefault && lastSeenVersionCode in 1..3) {
            prefs.edit()
                .putBoolean(KEY_SHOW_VINYL_PLATTER, false)
                .putBoolean(KEY_MIGRATED_ARTWORK_DEFAULT_V4, true)
                .apply()
            false
        } else {
            prefs.getBoolean(KEY_SHOW_VINYL_PLATTER, false)
        }

        return SavedLibraryConfig(
            hasCompletedSetup = prefs.getBoolean(KEY_SETUP_COMPLETED, false),
            musicFolderUri = folderUriString?.let { Uri.parse(it) },
            musicFolderName = prefs.getString(KEY_FOLDER_NAME, null),
            scanSubfolders = prefs.getBoolean(KEY_SCAN_SUBFOLDERS, true),
            sortOption = sortOption,
            sortAscending = prefs.getBoolean(KEY_SORT_ASCENDING, true),
            hideCompatibilityWarningPermanently = prefs.getBoolean(KEY_HIDE_COMPAT_WARNING, false),
            preAnalyzeHapticsEnabled = prefs.getBoolean(KEY_PREANALYZE_HAPTICS, false),
            betterVisualsEnabled = prefs.getBoolean(KEY_BETTER_VISUALS, false),
            showTechnicalDetails = prefs.getBoolean(KEY_SHOW_TECHNICAL_DETAILS, false),
            lastSeenVersionCode = lastSeenVersionCode,
            showVinylPlatter = showVinylPlatter,
            eqEnabled = prefs.getBoolean(KEY_EQ_ENABLED, false),
            eqPresetName = prefs.getString(KEY_EQ_PRESET_NAME, "Flat") ?: "Flat",
            eqBandLevelsMb = eqBandLevels,
            eqBassBoostStrength = prefs.getInt(KEY_EQ_BASS_BOOST, 0),
            crossfadeDurationSec = prefs.getInt(KEY_CROSSFADE_SEC, 0).coerceIn(0, 12),
            autoMixEnabled = prefs.getBoolean(KEY_AUTOMIX_ENABLED, false)
        )
    }

    fun saveConfig(config: SavedLibraryConfig) {
        prefs.edit()
            .putBoolean(KEY_SETUP_COMPLETED, config.hasCompletedSetup)
            .putString(KEY_FOLDER_URI, config.musicFolderUri?.toString())
            .putString(KEY_FOLDER_NAME, config.musicFolderName)
            .putBoolean(KEY_SCAN_SUBFOLDERS, config.scanSubfolders)
            .putString(KEY_SORT_OPTION, config.sortOption.name)
            .putBoolean(KEY_SORT_ASCENDING, config.sortAscending)
            .putBoolean(KEY_HIDE_COMPAT_WARNING, config.hideCompatibilityWarningPermanently)
            .putBoolean(KEY_PREANALYZE_HAPTICS, config.preAnalyzeHapticsEnabled)
            .putBoolean(KEY_BETTER_VISUALS, config.betterVisualsEnabled)
            .putBoolean(KEY_SHOW_TECHNICAL_DETAILS, config.showTechnicalDetails)
            .putInt(KEY_LAST_SEEN_VERSION_CODE, config.lastSeenVersionCode)
            .putBoolean(KEY_SHOW_VINYL_PLATTER, config.showVinylPlatter)
            .putBoolean(KEY_MIGRATED_ARTWORK_DEFAULT_V4, true)
            .putBoolean(KEY_EQ_ENABLED, config.eqEnabled)
            .putString(KEY_EQ_PRESET_NAME, config.eqPresetName)
            .putString(KEY_EQ_BAND_LEVELS, config.eqBandLevelsMb.joinToString(","))
            .putInt(KEY_EQ_BASS_BOOST, config.eqBassBoostStrength)
            .putInt(KEY_CROSSFADE_SEC, config.crossfadeDurationSec.coerceIn(0, 12))
            .putBoolean(KEY_AUTOMIX_ENABLED, config.autoMixEnabled)
            .apply()
    }

    fun loadPlaylists(): List<Playlist> {
        val raw = prefs.getString(KEY_PLAYLISTS_JSON, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                for (i in 0 until array.length()) {
                    val obj = array.optJSONObject(i) ?: continue
                    val id = obj.optString("id")
                    val name = obj.optString("name")
                    if (id.isBlank() || name.isBlank()) continue
                    val createdAt = obj.optLong("createdAtMs", System.currentTimeMillis())
                    val idsJson = obj.optJSONArray("trackIds")
                    val trackIds = buildList {
                        if (idsJson != null) {
                            for (j in 0 until idsJson.length()) {
                                val trackId = idsJson.optString(j)
                                if (trackId.isNotBlank()) add(trackId)
                            }
                        }
                    }
                    add(Playlist(id = id, name = name, trackIds = trackIds, createdAtMs = createdAt))
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun savePlaylists(playlists: List<Playlist>) {
        val array = JSONArray()
        for (playlist in playlists) {
            val idsArray = JSONArray()
            playlist.trackIds.forEach { idsArray.put(it) }
            val obj = JSONObject()
                .put("id", playlist.id)
                .put("name", playlist.name)
                .put("createdAtMs", playlist.createdAtMs)
                .put("trackIds", idsArray)
            array.put(obj)
        }
        prefs.edit().putString(KEY_PLAYLISTS_JSON, array.toString()).apply()
    }

    fun loadLikedTrackIds(): List<String> {
        val raw = prefs.getString(KEY_LIKED_TRACK_IDS_JSON, null) ?: return emptyList()
        return try {
            val array = JSONArray(raw)
            buildList(array.length()) {
                val seen = hashSetOf<String>()
                for (i in 0 until array.length()) {
                    val id = array.optString(i)
                    if (id.isNotBlank() && seen.add(id)) add(id)
                }
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    fun saveLikedTrackIds(trackIds: List<String>) {
        val array = JSONArray()
        trackIds.distinct().forEach { array.put(it) }
        prefs.edit().putString(KEY_LIKED_TRACK_IDS_JSON, array.toString()).apply()
    }

    fun loadCoupledSongs(): Map<String, String> {
        val raw = prefs.getString(KEY_COUPLED_SONGS_JSON, null) ?: return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = linkedMapOf<String, String>()
            val keys = obj.keys()
            while (keys.hasNext()) {
                val sourceId = keys.next()
                val nextId = obj.optString(sourceId)
                if (sourceId.isNotBlank() && nextId.isNotBlank() && sourceId != nextId) {
                    result[sourceId] = nextId
                }
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    fun saveCoupledSongs(couplings: Map<String, String>) {
        val obj = JSONObject()
        for ((sourceId, nextId) in couplings) {
            if (sourceId.isNotBlank() && nextId.isNotBlank() && sourceId != nextId) {
                obj.put(sourceId, nextId)
            }
        }
        prefs.edit().putString(KEY_COUPLED_SONGS_JSON, obj.toString()).apply()
    }

    fun loadLastPlayed(): LastPlayedState {
        val snapshotJson = prefs.getString(KEY_LAST_TRACK_JSON, null)
        val snapshot = snapshotJson?.let { raw ->
            try {
                LibraryIndexCache.deserializeTrack(JSONObject(raw))
            } catch (_: Exception) {
                null
            }
        }
        val trackId = prefs.getString(KEY_LAST_TRACK_ID, null) ?: snapshot?.id
        val trackUri = prefs.getString(KEY_LAST_TRACK_URI, null) ?: snapshot?.uriString
        return LastPlayedState(
            trackId = trackId,
            trackUri = trackUri,
            positionMs = prefs.getLong(KEY_LAST_TRACK_POS_MS, 0L).coerceAtLeast(0L),
            trackSnapshot = snapshot
        )
    }

    fun saveLastPlayed(
        track: AudioTrack,
        positionMs: Long,
        commitImmediately: Boolean = false
    ) {
        saveLastPlayed(
            trackId = track.id,
            trackUri = track.uriString,
            positionMs = positionMs,
            trackSnapshot = track,
            commitImmediately = commitImmediately
        )
    }

    fun saveLastPlayed(
        trackId: String?,
        trackUri: String?,
        positionMs: Long,
        trackSnapshot: AudioTrack? = null,
        commitImmediately: Boolean = false
    ) {
        val effectiveId = trackId?.takeIf { it.isNotBlank() } ?: trackSnapshot?.id
        val existingId = prefs.getString(KEY_LAST_TRACK_ID, null)
        val existingUri = prefs.getString(KEY_LAST_TRACK_URI, null)
        val effectiveUri = trackUri?.takeIf { it.isNotBlank() }
            ?: trackSnapshot?.uriString?.takeIf { it.isNotBlank() }
            ?: if (effectiveId != null && effectiveId == existingId) existingUri else null

        if (effectiveId.isNullOrBlank() && effectiveUri.isNullOrBlank()) return

        val editor = prefs.edit()
            .putString(KEY_LAST_TRACK_ID, effectiveId)
            .putString(KEY_LAST_TRACK_URI, effectiveUri)
            .putLong(KEY_LAST_TRACK_POS_MS, positionMs.coerceAtLeast(0L))

        when {
            trackSnapshot != null -> {
                editor.putString(KEY_LAST_TRACK_JSON, LibraryIndexCache.serializeTrack(trackSnapshot).toString())
            }
            effectiveId != null && effectiveId != existingId -> {
                editor.remove(KEY_LAST_TRACK_JSON)
            }
        }

        if (commitImmediately) {
            editor.commit()
        } else {
            editor.apply()
        }
    }

    companion object {
        private const val PREFS_NAME = "hummer_library_prefs"
        private const val KEY_SETUP_COMPLETED = "setup_completed"
        private const val KEY_FOLDER_URI = "music_folder_uri"
        private const val KEY_FOLDER_NAME = "music_folder_name"
        private const val KEY_SCAN_SUBFOLDERS = "scan_subfolders"
        private const val KEY_SORT_OPTION = "sort_option"
        private const val KEY_SORT_ASCENDING = "sort_ascending"
        private const val KEY_PLAYLISTS_JSON = "playlists_json"
        private const val KEY_HIDE_COMPAT_WARNING = "hide_compat_warning_permanently"
        private const val KEY_PREANALYZE_HAPTICS = "preanalyze_haptics_enabled"
        private const val KEY_BETTER_VISUALS = "better_visuals_enabled"
        private const val KEY_SHOW_TECHNICAL_DETAILS = "show_technical_details"
        private const val KEY_LAST_SEEN_VERSION_CODE = "last_seen_version_code"
        private const val KEY_SHOW_VINYL_PLATTER = "show_vinyl_platter"
        private const val KEY_MIGRATED_ARTWORK_DEFAULT_V4 = "migrated_artwork_default_v4"
        private const val KEY_EQ_ENABLED = "eq_enabled"
        private const val KEY_EQ_PRESET_NAME = "eq_preset_name"
        private const val KEY_EQ_BAND_LEVELS = "eq_band_levels_mb"
        private const val KEY_EQ_BASS_BOOST = "eq_bass_boost_strength"
        private const val KEY_CROSSFADE_SEC = "crossfade_duration_sec"
        private const val KEY_AUTOMIX_ENABLED = "experimental_automix_enabled"
        private const val KEY_LAST_TRACK_ID = "last_played_track_id"
        private const val KEY_LAST_TRACK_URI = "last_played_track_uri"
        private const val KEY_LAST_TRACK_POS_MS = "last_played_position_ms"
        private const val KEY_LAST_TRACK_JSON = "last_played_track_json"
        private const val KEY_LIKED_TRACK_IDS_JSON = "liked_track_ids_json"
        private const val KEY_COUPLED_SONGS_JSON = "coupled_songs_json"
    }
}
