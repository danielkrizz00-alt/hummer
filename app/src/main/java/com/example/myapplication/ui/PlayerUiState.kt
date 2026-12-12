package com.example.myapplication.ui

import android.graphics.Bitmap
import android.net.Uri
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.DevicePerformanceReport
import com.example.myapplication.data.Playlist
import com.example.myapplication.data.TrackLyrics
import com.example.myapplication.data.TrackSortOption
import com.example.myapplication.haptics.PreAnalysisStatus

data class PlayerUiState(
    val hasCompletedSetup: Boolean = false,
    val musicFolderUri: Uri? = null,
    val musicFolderName: String? = null,
    val scanSubfolders: Boolean = true,
    val tracks: List<AudioTrack> = emptyList(),
    val playlists: List<Playlist> = emptyList(),
    val likedTrackIds: List<String> = emptyList(),
    val coupledSongs: Map<String, String> = emptyMap(),
    val sortOption: TrackSortOption = TrackSortOption.TITLE,
    val sortAscending: Boolean = true,
    val searchQuery: String = "",
    val shuffleEnabled: Boolean = false,
    val currentTrack: AudioTrack? = null,
    val trackChangeDirection: Int = 1, // +1 next/forward, -1 previous/backward
    val artwork: Bitmap? = null,
    val lyrics: TrackLyrics? = null,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val durationMs: Long = 0L,
    val speed: Float = 1.0f,
    // Immersion Update 1: Motor inertia defaults to OFF
    val motorInertiaEnabled: Boolean = false,
    // Intuition Update: Track Artwork view is the default
    val showVinylPlatter: Boolean = false,
    val showLyrics: Boolean = false,
    val isLyricsFullScreen: Boolean = false,
    val hasAudioPermission: Boolean = false,
    val isScanning: Boolean = false,
    // Sleep timer
    val sleepTimerRemainingMs: Long? = null,
    val sleepTimerEndOfTrack: Boolean = false,
    // Active playback queue
    val queueTracks: List<AudioTrack> = emptyList(),
    val currentQueueIndex: Int = 0,
    // Transient user feedback
    val snackbarMessage: String? = null,
    // First-launch hardware check
    val deviceReport: DevicePerformanceReport? = null,
    val showCompatibilityWarning: Boolean = false,
    val hideCompatibilityWarningPermanently: Boolean = false,
    // Playback transitions (Crossfade & Labs Experimental AutoMix)
    val crossfadeDurationSec: Int = 0,
    val autoMixEnabled: Boolean = false,
    // Labs settings
    val preAnalyzeHapticsEnabled: Boolean = false,
    val preAnalysisStatus: PreAnalysisStatus = PreAnalysisStatus(),
    val isCurrentTrackPreAnalyzed: Boolean = false,
    val betterVisualsEnabled: Boolean = false,
    val showTechnicalDetails: Boolean = false,
    // Version changelog shown once on every app update
    val showChangelogDialog: Boolean = false,
    val lastSeenVersionCode: Int = 0
)
