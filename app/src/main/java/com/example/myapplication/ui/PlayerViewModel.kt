package com.example.myapplication.ui

import android.app.Application
import android.content.ComponentName
import android.content.Intent
import android.database.ContentObserver
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.MediaStore
import androidx.core.content.ContextCompat
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.example.myapplication.BuildConfig
import com.example.myapplication.data.AppChangelog
import com.example.myapplication.data.AppReleaseNotes
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.DeviceCapabilityChecker
import com.example.myapplication.data.LastPlayedState
import com.example.myapplication.data.LibraryIndexCache
import com.example.myapplication.data.LibraryPreferences
import com.example.myapplication.data.LocalMediaRepository
import com.example.myapplication.data.Playlist
import com.example.myapplication.data.SavedLibraryConfig
import com.example.myapplication.data.TrackSortOption
import com.example.myapplication.data.TrackSorting
import com.example.myapplication.haptics.AudioToneMetrics
import com.example.myapplication.haptics.HapticEngine
import com.example.myapplication.haptics.HapticHardwareCapabilities
import com.example.myapplication.haptics.HapticMotorMode
import com.example.myapplication.haptics.HapticSettings
import com.example.myapplication.haptics.HapticTimelineCache
import com.example.myapplication.haptics.PreAnalysisStatus
import com.example.myapplication.haptics.TrackHapticPreAnalyzer
import com.example.myapplication.haptics.TrackHapticTimeline
import com.example.myapplication.playback.CoupledSongsEngine
import com.example.myapplication.playback.CouplingValidation
import com.example.myapplication.playback.EqPreset
import com.example.myapplication.playback.EqState
import com.example.myapplication.playback.PlaybackBridge
import com.example.myapplication.playback.PlaybackService
import com.example.myapplication.playback.TransitionStatus
import com.example.myapplication.playback.VinylPitchMath
import com.google.common.util.concurrent.ListenableFuture
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.UUID

class PlayerViewModel(application: Application) : AndroidViewModel(application) {

    private val appContext = application.applicationContext
    private val repository = LocalMediaRepository(appContext)
    private val preferences = LibraryPreferences(appContext)
    private val libraryIndexCache = LibraryIndexCache(appContext)
    private val hapticCache = HapticTimelineCache(appContext)
    private val hapticPreAnalyzer = TrackHapticPreAnalyzer(appContext)
    val hapticEngine: HapticEngine = PlaybackBridge.getHapticEngine(appContext)

    private val initialConfig = preferences.loadConfig()
    private val initialPlaylists = preferences.loadPlaylists()
    private val initialLikedTrackIds = preferences.loadLikedTrackIds()
    private val initialCoupledSongs = CoupledSongsEngine.sanitizeCouplings(preferences.loadCoupledSongs())
    private val initialLastPlayed = preferences.loadLastPlayed()
    private val initialDeviceReport = DeviceCapabilityChecker.inspect(appContext, hapticEngine.capabilities)
    private val initialCacheStats = hapticCache.getCacheStats()
    val currentReleaseNotes: AppReleaseNotes = AppChangelog.releaseFor(
        versionCode = BuildConfig.VERSION_CODE,
        versionName = BuildConfig.VERSION_NAME
    )

    private val _uiState = MutableStateFlow(
        PlayerUiState(
            hasCompletedSetup = initialConfig.hasCompletedSetup,
            musicFolderUri = initialConfig.musicFolderUri,
            musicFolderName = initialConfig.musicFolderName,
            scanSubfolders = initialConfig.scanSubfolders,
            sortOption = initialConfig.sortOption,
            sortAscending = initialConfig.sortAscending,
            playlists = initialPlaylists,
            likedTrackIds = initialLikedTrackIds,
            coupledSongs = initialCoupledSongs,
            showVinylPlatter = initialConfig.showVinylPlatter,
            deviceReport = initialDeviceReport,
            hideCompatibilityWarningPermanently = initialConfig.hideCompatibilityWarningPermanently,
            showCompatibilityWarning = !initialDeviceReport.meetsAllCriteria &&
                !initialConfig.hideCompatibilityWarningPermanently,
            preAnalyzeHapticsEnabled = initialConfig.preAnalyzeHapticsEnabled,
            preAnalysisStatus = PreAnalysisStatus(
                cachedTrackCount = initialCacheStats.first,
                cacheSizeBytes = initialCacheStats.second
            ),
            crossfadeDurationSec = initialConfig.crossfadeDurationSec,
            autoMixEnabled = initialConfig.autoMixEnabled,
            betterVisualsEnabled = initialConfig.betterVisualsEnabled,
            showTechnicalDetails = initialConfig.showTechnicalDetails,
            showChangelogDialog = BuildConfig.VERSION_CODE > initialConfig.lastSeenVersionCode,
            lastSeenVersionCode = initialConfig.lastSeenVersionCode
        )
    )
    val uiState: StateFlow<PlayerUiState> = _uiState.asStateFlow()

    val audioPulse: StateFlow<Float> = PlaybackBridge.audioPulse
    val toneMetrics: StateFlow<AudioToneMetrics> = PlaybackBridge.toneMetrics
    val eqState: StateFlow<EqState> = PlaybackBridge.equalizerController.state
    val transitionStatus: StateFlow<TransitionStatus> = PlaybackBridge.transitionStatus
    val hapticSettings: StateFlow<HapticSettings> = hapticEngine.settings
    val hapticCapabilities: HapticHardwareCapabilities = hapticEngine.capabilities

    private var controllerFuture: ListenableFuture<MediaController>? = null
    private var controller: MediaController? = null

    private var scanJob: Job? = null
    private var autoRefreshDebounceJob: Job? = null
    private var metadataJob: Job? = null
    private var inertiaJob: Job? = null
    private var preAnalysisJob: Job? = null
    private var timelineLoadJob: Job? = null
    private var sleepTimerJob: Job? = null
    private var wasPlayingBeforeScrub: Boolean = false
    private var wasPlayingBeforeBrake: Boolean = false
    private var lastLoadedTrackId: String? = null
    private var pendingTrack: AudioTrack? = null
    private var pendingQueue: List<AudioTrack>? = null
    private var pendingPositionMs: Long = 0L
    private var pendingAutoPlay: Boolean = false
    private var unshuffledQueue: List<AudioTrack> = emptyList()
    private var hasBootstrappedLibrary: Boolean = false
    private var lastAutoIndexAtMs: Long = 0L
    private var mediaStoreObserverRegistered: Boolean = false

    private val mediaStoreObserver = object : ContentObserver(Handler(Looper.getMainLooper())) {
        override fun onChange(selfChange: Boolean) {
            val state = _uiState.value
            if (!state.hasCompletedSetup || state.musicFolderUri != null || !state.hasAudioPermission) return
            autoRefreshDebounceJob?.cancel()
            autoRefreshDebounceJob = viewModelScope.launch {
                delay(2_500L)
                if (scanJob?.isActive != true) {
                    scanLibrary(showProgress = false)
                }
            }
        }
    }

    @Volatile
    private var activeTimeline: TrackHapticTimeline? = null

    @Volatile
    private var nextTimelineEventIndex: Int = 0

    @Volatile
    private var lastTimelinePosMs: Long = -1L

    private val playerListener = object : Player.Listener {
        override fun onIsPlayingChanged(isPlaying: Boolean) {
            _uiState.update { it.copy(isPlaying = isPlaying) }
            if (!isPlaying) {
                savePlaybackSnapshot()
            }
        }

        override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
            // Hummer manages coupled-safe shuffle order directly inside the queue rather than ExoPlayer's internal shuffle.
        }

        override fun onPlaybackStateChanged(playbackState: Int) {
            if (playbackState == Player.STATE_ENDED && _uiState.value.sleepTimerEndOfTrack) {
                PlaybackBridge.suppressAutoTransition = false
                _uiState.update {
                    it.copy(
                        sleepTimerEndOfTrack = false,
                        snackbarMessage = "Sleep timer paused after track"
                    )
                }
            }
            syncProgressFromController()
        }

        override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
            if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && _uiState.value.sleepTimerEndOfTrack) {
                PlaybackBridge.suppressAutoTransition = false
                controller?.pause()
                _uiState.update {
                    it.copy(
                        sleepTimerEndOfTrack = false,
                        snackbarMessage = "Sleep timer paused after track"
                    )
                }
            }
            val mediaId = mediaItem?.mediaId
            if (mediaId != null) {
                val matched = _uiState.value.tracks.firstOrNull { it.id == mediaId }
                    ?: _uiState.value.queueTracks.firstOrNull { it.id == mediaId }
                if (matched != null && matched.id != lastLoadedTrackId) {
                    loadTrackMetadataAndLyrics(matched, initialPositionMs = 0L)
                    preferences.saveLastPlayed(matched, positionMs = 0L)
                }
            }
            syncQueueFromController()
            syncProgressFromController()
        }
    }

    init {
        PlaybackBridge.equalizerController.restoreSaved(
            enabled = initialConfig.eqEnabled,
            presetName = initialConfig.eqPresetName,
            bandLevelsMb = initialConfig.eqBandLevelsMb,
            bassBoostStrength = initialConfig.eqBassBoostStrength
        )
        PlaybackBridge.updateTransitionConfig(
            crossfadeDurationSec = initialConfig.crossfadeDurationSec,
            autoMixEnabled = initialConfig.autoMixEnabled
        )
        PlaybackBridge.suppressAutoTransition = false

        // Immediately surface the last played track snapshot so cold launch never flashes "No Track Selected"
        if (initialConfig.hasCompletedSetup && initialLastPlayed.trackSnapshot != null) {
            val snap = initialLastPlayed.trackSnapshot
            val safePos = sanitizeInitialPosition(snap, initialLastPlayed.positionMs)
            pendingTrack = snap
            pendingQueue = listOf(snap)
            pendingPositionMs = safePos
            pendingAutoPlay = false
            _uiState.update {
                it.copy(
                    queueTracks = listOf(snap),
                    currentQueueIndex = 0
                )
            }
            loadTrackMetadataAndLyrics(snap, initialPositionMs = safePos)
        }

        connectController()
        startPositionAndHapticTicker()
        if (initialConfig.hasCompletedSetup) {
            updateMediaStoreObserverRegistration()
            bootstrapLibraryFromCache()
        }
    }

    private fun bootstrapLibraryFromCache() {
        viewModelScope.launch {
            val state = _uiState.value
            val sourceKey = LibraryIndexCache.sourceKeyFor(state.musicFolderUri, state.scanSubfolders)
            val cached = withContext(Dispatchers.IO) {
                libraryIndexCache.load(sourceKey)
            }
            hasBootstrappedLibrary = true

            if (cached != null && cached.tracks.isNotEmpty()) {
                val sortedCached = TrackSorting.sort(
                    tracks = cached.tracks.distinctBy { it.id },
                    option = _uiState.value.sortOption,
                    ascending = _uiState.value.sortAscending
                )
                _uiState.update { it.copy(tracks = sortedCached, isScanning = false) }
                restoreLastPlayedFromTracks(sortedCached, allowExternalResolve = false)

                // Silently refresh in background (incremental diff, or full metadata refresh on schema upgrade)
                if (state.musicFolderUri != null || state.hasAudioPermission) {
                    scanLibrary(
                        showProgress = false,
                        forceRefreshMetadata = cached.needsMetadataRefresh
                    )
                }
            } else if (state.musicFolderUri != null || state.hasAudioPermission) {
                scanLibrary(showProgress = true)
            }
        }
    }

    fun onAppForegrounded() {
        val state = _uiState.value
        if (!state.hasCompletedSetup || !hasBootstrappedLibrary) return
        if (state.musicFolderUri == null && !state.hasAudioPermission) return
        if (scanJob?.isActive == true) return
        val now = System.currentTimeMillis()
        if (now - lastAutoIndexAtMs >= AUTO_REINDEX_MIN_INTERVAL_MS) {
            scanLibrary(showProgress = false)
        }
    }

    private fun updateMediaStoreObserverRegistration() {
        val shouldRegister = _uiState.value.hasCompletedSetup && _uiState.value.musicFolderUri == null
        if (shouldRegister && !mediaStoreObserverRegistered) {
            try {
                appContext.contentResolver.registerContentObserver(
                    MediaStore.Audio.Media.EXTERNAL_CONTENT_URI,
                    true,
                    mediaStoreObserver
                )
                mediaStoreObserverRegistered = true
            } catch (_: Exception) {
            }
        } else if (!shouldRegister && mediaStoreObserverRegistered) {
            try {
                appContext.contentResolver.unregisterContentObserver(mediaStoreObserver)
            } catch (_: Exception) {
            }
            mediaStoreObserverRegistered = false
        }
    }

    private fun connectController() {
        val sessionToken = SessionToken(appContext, ComponentName(appContext, PlaybackService::class.java))
        val future = MediaController.Builder(appContext, sessionToken).buildAsync()
        controllerFuture = future
        future.addListener(
            {
                try {
                    val mediaController = future.get()
                    controller = mediaController
                    mediaController.addListener(playerListener)
                    mediaController.shuffleModeEnabled = false
                    applySpeedAndLinkedPitch(_uiState.value.speed)

                    val hasLiveSession = mediaController.currentMediaItem != null &&
                        mediaController.playbackState != Player.STATE_IDLE

                    if (hasLiveSession) {
                        // Service is actively holding a prepared/playing session
                        pendingTrack = null
                        pendingQueue = null
                        syncQueueFromController()
                        val activeId = mediaController.currentMediaItem?.mediaId
                        val activePos = mediaController.currentPosition.coerceAtLeast(0L)
                        val activeTrack = _uiState.value.tracks.firstOrNull { it.id == activeId }
                            ?: _uiState.value.currentTrack?.takeIf { it.id == activeId }
                            ?: _uiState.value.queueTracks.firstOrNull { it.id == activeId }
                        if (activeTrack != null && activeTrack.id != lastLoadedTrackId) {
                            loadTrackMetadataAndLyrics(activeTrack, initialPositionMs = activePos)
                        }
                        syncProgressFromController()
                    } else if (pendingTrack != null) {
                        val trackToRestore = pendingTrack!!
                        val queueToRestore = pendingQueue.orEmpty().ifEmpty {
                            _uiState.value.tracks.ifEmpty { listOf(trackToRestore) }
                        }
                        val posToRestore = pendingPositionMs
                        val autoPlayToRestore = pendingAutoPlay
                        pendingTrack = null
                        pendingQueue = null
                        selectTrack(
                            track = trackToRestore,
                            queue = queueToRestore,
                            autoPlay = autoPlayToRestore,
                            initialPositionMs = posToRestore
                        )
                    } else {
                        val existingTrack = _uiState.value.currentTrack
                        if (existingTrack != null) {
                            val queue = _uiState.value.tracks.ifEmpty {
                                _uiState.value.queueTracks.ifEmpty { listOf(existingTrack) }
                            }
                            selectTrack(
                                track = existingTrack,
                                queue = queue,
                                autoPlay = false,
                                initialPositionMs = _uiState.value.positionMs
                            )
                        } else {
                            syncQueueFromController()
                            syncProgressFromController()
                        }
                    }
                } catch (_: Exception) {
                    // Service connection failed or cancelled
                }
            },
            ContextCompat.getMainExecutor(appContext)
        )
    }

    private fun startPositionAndHapticTicker() {
        viewModelScope.launch {
            var uiTickCounter = 0
            while (isActive) {
                val ctrl = controller
                val isPlaying = ctrl?.isPlaying == true
                if (ctrl != null && (isPlaying || _uiState.value.isPlaying)) {
                    val posMs = ctrl.currentPosition.coerceAtLeast(0L)
                    if (isPlaying) {
                        dispatchPreAnalyzedHapticsIfDue(posMs)
                    }
                    // Faster 40ms cadence when lyrics are on screen for smooth word magnification & 3-dot pauses
                    val stateSnap = _uiState.value
                    val uiDivisor = if (stateSnap.showLyrics || stateSnap.isLyricsFullScreen) 2 else 4
                    if (uiTickCounter % uiDivisor == 0) {
                        val duration = ctrl.duration.takeIf { it > 0L }
                            ?: stateSnap.currentTrack?.durationMs
                            ?: 0L
                        _uiState.update {
                            it.copy(
                                positionMs = posMs,
                                durationMs = duration
                            )
                        }
                    }
                    // Periodically snapshot playback position (~every 2s) so force-closing preserves progress
                    if (isPlaying && uiTickCounter % 100 == 0) {
                        stateSnap.currentTrack?.let { current ->
                            preferences.saveLastPlayed(current, positionMs = posMs)
                        }
                    }
                    uiTickCounter++
                    delay(20L)
                } else {
                    delay(100L)
                }
            }
        }
    }

    fun savePlaybackSnapshot(commitImmediately: Boolean = false) {
        val track = _uiState.value.currentTrack ?: return
        val ctrl = controller
        val ctrlPos = if (ctrl != null && ctrl.playbackState != Player.STATE_IDLE) {
            ctrl.currentPosition.coerceAtLeast(0L)
        } else {
            _uiState.value.positionMs
        }
        val posMs = if (ctrlPos == 0L && _uiState.value.positionMs > 0L && ctrl?.isPlaying != true) {
            _uiState.value.positionMs
        } else {
            ctrlPos
        }
        preferences.saveLastPlayed(
            track = track,
            positionMs = posMs,
            commitImmediately = commitImmediately
        )
    }

    private fun dispatchPreAnalyzedHapticsIfDue(positionMs: Long) {
        val timeline = activeTimeline
        if (!_uiState.value.preAnalyzeHapticsEnabled || timeline == null || timeline.events.isEmpty()) {
            PlaybackBridge.preAnalyzedActiveForCurrentTrack = false
            return
        }
        PlaybackBridge.preAnalyzedActiveForCurrentTrack = true

        // 24ms lookahead compensates for LRA/ERM motor wake-up latency
        val lookaheadMs = positionMs + 24L
        if (lastTimelinePosMs < 0L || positionMs < lastTimelinePosMs - 150L || positionMs > lastTimelinePosMs + 600L) {
            nextTimelineEventIndex = findFirstEventIndexAtOrAfter(timeline, positionMs)
        }
        lastTimelinePosMs = positionMs

        val events = timeline.events
        var firedEvent: AudioToneMetrics? = null
        while (nextTimelineEventIndex < events.size && events[nextTimelineEventIndex].timestampMs <= lookaheadMs) {
            val ev = events[nextTimelineEventIndex]
            nextTimelineEventIndex++
            // Ignore stale events further than 120ms behind playhead
            if (positionMs - ev.timestampMs <= 120L) {
                firedEvent = ev.metrics
            }
        }
        if (firedEvent != null) {
            PlaybackBridge.onPreAnalyzedEvent(appContext, firedEvent)
        }
    }

    private fun findFirstEventIndexAtOrAfter(timeline: TrackHapticTimeline, positionMs: Long): Int {
        val events = timeline.events
        var low = 0
        var high = events.size
        while (low < high) {
            val mid = (low + high) ushr 1
            if (events[mid].timestampMs < positionMs) {
                low = mid + 1
            } else {
                high = mid
            }
        }
        return low
    }

    // --- Equalizer & Bass Boost ---

    fun setEqEnabled(enabled: Boolean) {
        hapticEngine.playTransportTap()
        PlaybackBridge.equalizerController.setEnabled(enabled)
        persistCurrentConfig()
    }

    fun selectEqPreset(preset: EqPreset) {
        hapticEngine.playTransportTap()
        PlaybackBridge.equalizerController.applyPreset(preset)
        persistCurrentConfig()
    }

    fun setEqBandLevel(bandIndex: Int, levelMb: Int) {
        PlaybackBridge.equalizerController.setBandLevel(bandIndex, levelMb)
        persistCurrentConfig()
    }

    fun setEqBassBoost(strength: Int) {
        PlaybackBridge.equalizerController.setBassBoost(strength)
        persistCurrentConfig()
    }

    fun resetEqFlat() {
        hapticEngine.playTransportTap()
        PlaybackBridge.equalizerController.resetFlat()
        persistCurrentConfig()
    }

    // --- Sleep Timer ---

    fun setSleepTimerMinutes(minutes: Int) {
        val clamped = minutes.coerceIn(1, 240)
        hapticEngine.playTransportTap()
        sleepTimerJob?.cancel()
        PlaybackBridge.suppressAutoTransition = false
        val endTimeMs = System.currentTimeMillis() + clamped * 60_000L
        _uiState.update {
            it.copy(
                sleepTimerRemainingMs = clamped * 60_000L,
                sleepTimerEndOfTrack = false,
                snackbarMessage = "Sleep timer set for $clamped min"
            )
        }
        sleepTimerJob = viewModelScope.launch {
            while (isActive) {
                val remaining = (endTimeMs - System.currentTimeMillis()).coerceAtLeast(0L)
                _uiState.update { it.copy(sleepTimerRemainingMs = remaining) }
                if (remaining <= 0L) {
                    val ctrl = controller
                    if (ctrl != null && ctrl.isPlaying) {
                        if (_uiState.value.motorInertiaEnabled) {
                            spinDownAndPause(ctrl)
                        } else {
                            ctrl.pause()
                        }
                    }
                    _uiState.update {
                        it.copy(
                            sleepTimerRemainingMs = null,
                            sleepTimerEndOfTrack = false,
                            snackbarMessage = "Sleep timer paused playback"
                        )
                    }
                    break
                }
                delay(1_000L)
            }
        }
    }

    fun setSleepTimerEndOfTrack() {
        hapticEngine.playTransportTap()
        sleepTimerJob?.cancel()
        PlaybackBridge.suppressAutoTransition = true
        _uiState.update {
            it.copy(
                sleepTimerRemainingMs = null,
                sleepTimerEndOfTrack = true,
                snackbarMessage = "Will pause at end of current track"
            )
        }
    }

    fun cancelSleepTimer() {
        hapticEngine.playTransportTap()
        sleepTimerJob?.cancel()
        PlaybackBridge.suppressAutoTransition = false
        _uiState.update {
            it.copy(
                sleepTimerRemainingMs = null,
                sleepTimerEndOfTrack = false,
                snackbarMessage = "Sleep timer cancelled"
            )
        }
    }

    // --- Crossfade & Experimental AutoMix (Labs) ---

    fun setCrossfadeDurationSec(seconds: Int) {
        val clamped = seconds.coerceIn(0, 12)
        if (_uiState.value.crossfadeDurationSec == clamped) return
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(crossfadeDurationSec = clamped) }
        PlaybackBridge.updateTransitionConfig(
            crossfadeDurationSec = clamped,
            autoMixEnabled = _uiState.value.autoMixEnabled
        )
        persistCurrentConfig()
    }

    fun setAutoMixEnabled(enabled: Boolean) {
        hapticEngine.playTransportTap()
        _uiState.update {
            it.copy(
                autoMixEnabled = enabled,
                snackbarMessage = if (enabled) {
                    "Experimental AutoMix enabled"
                } else {
                    "Experimental AutoMix disabled"
                }
            )
        }
        PlaybackBridge.updateTransitionConfig(
            crossfadeDurationSec = _uiState.value.crossfadeDurationSec,
            autoMixEnabled = enabled
        )
        persistCurrentConfig()
    }

    // --- Up Next Queue Management ---

    fun playNextInQueue(track: AudioTrack) {
        hapticEngine.playTransportTap()
        val ctrl = controller
        val stateSnap = _uiState.value
        val chain = listOf(track) + CoupledSongsEngine.resolveCoupledSuffix(
            trackId = track.id,
            couplings = stateSnap.coupledSongs,
            allTracksById = buildTrackLookup(stateSnap)
        )
        if (ctrl == null || ctrl.mediaItemCount == 0 || stateSnap.currentTrack == null) {
            selectTrack(track, queue = chain, autoPlay = true)
            _uiState.update { it.copy(snackbarMessage = "Playing ${track.title}") }
            return
        }
        val insertIndex = (ctrl.currentMediaItemIndex + 1).coerceIn(0, ctrl.mediaItemCount)
        ctrl.addMediaItems(insertIndex, chain.map { buildMediaItem(it) })
        syncQueueFromController()
        val msg = if (chain.size > 1) {
            "Playing next: ${track.title} + ${chain.size - 1} coupled"
        } else {
            "Playing next: ${track.title}"
        }
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun addToQueueEnd(track: AudioTrack) {
        hapticEngine.playTransportTap()
        val ctrl = controller
        val stateSnap = _uiState.value
        val chain = listOf(track) + CoupledSongsEngine.resolveCoupledSuffix(
            trackId = track.id,
            couplings = stateSnap.coupledSongs,
            allTracksById = buildTrackLookup(stateSnap)
        )
        if (ctrl == null || ctrl.mediaItemCount == 0 || stateSnap.currentTrack == null) {
            selectTrack(track, queue = chain, autoPlay = true)
            _uiState.update { it.copy(snackbarMessage = "Playing ${track.title}") }
            return
        }
        ctrl.addMediaItems(chain.map { buildMediaItem(it) })
        syncQueueFromController()
        val msg = if (chain.size > 1) {
            "Added to queue: ${track.title} + ${chain.size - 1} coupled"
        } else {
            "Added to queue: ${track.title}"
        }
        _uiState.update { it.copy(snackbarMessage = msg) }
    }

    fun jumpToQueueIndex(index: Int) {
        val ctrl = controller ?: return
        if (index !in 0 until ctrl.mediaItemCount) return
        hapticEngine.playTransportTap()
        val direction = if (index >= ctrl.currentMediaItemIndex) 1 else -1
        _uiState.update { it.copy(trackChangeDirection = direction) }
        ctrl.seekToDefaultPosition(index)
        ctrl.play()
        syncQueueFromController()
    }

    fun removeFromQueueAt(index: Int) {
        val ctrl = controller ?: return
        if (index !in 0 until ctrl.mediaItemCount) return
        if (index == ctrl.currentMediaItemIndex) return
        hapticEngine.playTransportTap()
        ctrl.removeMediaItem(index)
        syncQueueFromController()
    }

    fun clearUpcomingQueue() {
        val ctrl = controller ?: return
        val start = ctrl.currentMediaItemIndex + 1
        if (start >= ctrl.mediaItemCount) return
        hapticEngine.playTransportTap()
        ctrl.removeMediaItems(start, ctrl.mediaItemCount)
        syncQueueFromController()
        _uiState.update { it.copy(snackbarMessage = "Cleared upcoming queue") }
    }

    fun clearSnackbarMessage() {
        _uiState.update { it.copy(snackbarMessage = null) }
    }

    // --- Platter / Artwork Mode & Full-Screen Lyrics ---

    fun setShowVinylPlatter(enabled: Boolean) {
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(showVinylPlatter = enabled) }
        persistCurrentConfig()
    }

    fun setLyricsFullScreen(fullScreen: Boolean) {
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(isLyricsFullScreen = fullScreen) }
    }

    // --- Device Compatibility Warning ---

    fun dismissCompatibilityWarning(hidePermanently: Boolean) {
        _uiState.update {
            it.copy(
                showCompatibilityWarning = false,
                hideCompatibilityWarningPermanently = it.hideCompatibilityWarningPermanently || hidePermanently
            )
        }
        if (hidePermanently) {
            persistCurrentConfig()
        }
    }

    // --- Version Changelog ---

    fun openChangelog() {
        _uiState.update { it.copy(showChangelogDialog = true) }
    }

    fun dismissChangelog() {
        _uiState.update {
            it.copy(
                showChangelogDialog = false,
                lastSeenVersionCode = maxOf(it.lastSeenVersionCode, BuildConfig.VERSION_CODE)
            )
        }
        persistCurrentConfig()
    }

    fun resetCompatibilityWarning() {
        _uiState.update {
            it.copy(
                hideCompatibilityWarningPermanently = false,
                showCompatibilityWarning = it.deviceReport?.meetsAllCriteria == false
            )
        }
        persistCurrentConfig()
    }

    // --- Developer Options & Track Pre-Analysis ---

    fun setBetterVisualsEnabled(enabled: Boolean) {
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(betterVisualsEnabled = enabled) }
        persistCurrentConfig()
    }

    fun setShowTechnicalDetails(enabled: Boolean) {
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(showTechnicalDetails = enabled) }
        persistCurrentConfig()
    }

    fun enablePreAnalysis() {
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(preAnalyzeHapticsEnabled = true) }
        persistCurrentConfig()
        _uiState.value.currentTrack?.let { loadPreAnalyzedTimelineForTrack(it.id) }
        runPreAnalysisForLibrary()
    }

    fun optOutPreAnalysis() {
        hapticEngine.playTransportTap()
        preAnalysisJob?.cancel()
        PlaybackBridge.preAnalyzedActiveForCurrentTrack = false
        activeTimeline = null
        _uiState.update {
            it.copy(
                preAnalyzeHapticsEnabled = false,
                isCurrentTrackPreAnalyzed = false,
                preAnalysisStatus = it.preAnalysisStatus.copy(
                    isAnalyzing = false,
                    currentTrackTitle = null
                )
            )
        }
        persistCurrentConfig()
    }

    fun runPreAnalysisForLibrary() {
        if (!_uiState.value.preAnalyzeHapticsEnabled) return
        val libraryTracks = _uiState.value.tracks
        if (libraryTracks.isEmpty()) return

        preAnalysisJob?.cancel()
        preAnalysisJob = viewModelScope.launch {
            val pending = withContext(Dispatchers.IO) {
                libraryTracks.filterNot { hapticCache.hasTimeline(it.id) }
            }
            if (pending.isEmpty()) {
                refreshCacheStats()
                _uiState.value.currentTrack?.let { loadPreAnalyzedTimelineForTrack(it.id) }
                return@launch
            }

            _uiState.update {
                it.copy(
                    preAnalysisStatus = it.preAnalysisStatus.copy(
                        isAnalyzing = true,
                        analyzedTrackCount = 0,
                        totalTrackCount = pending.size,
                        currentTrackTitle = pending.firstOrNull()?.title
                    )
                )
            }

            var completed = 0
            for (track in pending) {
                if (!isActive || !_uiState.value.preAnalyzeHapticsEnabled) break
                _uiState.update {
                    it.copy(
                        preAnalysisStatus = it.preAnalysisStatus.copy(
                            analyzedTrackCount = completed,
                            currentTrackTitle = track.title
                        )
                    )
                }

                val timeline = hapticPreAnalyzer.analyzeTrack(track)
                if (timeline != null) {
                    withContext(Dispatchers.IO) {
                        hapticCache.saveTimeline(timeline)
                    }
                    if (_uiState.value.currentTrack?.id == track.id && _uiState.value.preAnalyzeHapticsEnabled) {
                        activeTimeline = timeline
                        lastTimelinePosMs = -1L
                        PlaybackBridge.preAnalyzedActiveForCurrentTrack = true
                        _uiState.update { it.copy(isCurrentTrackPreAnalyzed = true) }
                    }
                }
                completed++
                refreshCacheStats(isAnalyzing = true, analyzedCount = completed, totalCount = pending.size, currentTitle = track.title)
            }

            refreshCacheStats(isAnalyzing = false, analyzedCount = completed, totalCount = pending.size, currentTitle = null)
        }
    }

    fun cancelPreAnalysis() {
        preAnalysisJob?.cancel()
        viewModelScope.launch {
            refreshCacheStats(isAnalyzing = false)
        }
    }

    fun deletePreAnalyzedData() {
        hapticEngine.playTransportTap()
        preAnalysisJob?.cancel()
        PlaybackBridge.preAnalyzedActiveForCurrentTrack = false
        activeTimeline = null

        viewModelScope.launch {
            withContext(Dispatchers.IO) {
                hapticCache.clearAll()
            }
            _uiState.update {
                it.copy(
                    preAnalyzeHapticsEnabled = false,
                    isCurrentTrackPreAnalyzed = false,
                    preAnalysisStatus = PreAnalysisStatus(
                        isAnalyzing = false,
                        analyzedTrackCount = 0,
                        totalTrackCount = 0,
                        currentTrackTitle = null,
                        cachedTrackCount = 0,
                        cacheSizeBytes = 0L
                    )
                )
            }
            persistCurrentConfig()
        }
    }

    private suspend fun refreshCacheStats(
        isAnalyzing: Boolean = _uiState.value.preAnalysisStatus.isAnalyzing,
        analyzedCount: Int = _uiState.value.preAnalysisStatus.analyzedTrackCount,
        totalCount: Int = _uiState.value.preAnalysisStatus.totalTrackCount,
        currentTitle: String? = _uiState.value.preAnalysisStatus.currentTrackTitle
    ) {
        val stats = withContext(Dispatchers.IO) { hapticCache.getCacheStats() }
        _uiState.update {
            it.copy(
                preAnalysisStatus = PreAnalysisStatus(
                    isAnalyzing = isAnalyzing,
                    analyzedTrackCount = analyzedCount,
                    totalTrackCount = totalCount,
                    currentTrackTitle = currentTitle,
                    cachedTrackCount = stats.first,
                    cacheSizeBytes = stats.second
                )
            )
        }
    }

    private fun loadPreAnalyzedTimelineForTrack(trackId: String) {
        timelineLoadJob?.cancel()
        activeTimeline = null
        lastTimelinePosMs = -1L
        PlaybackBridge.preAnalyzedActiveForCurrentTrack = false
        _uiState.update { it.copy(isCurrentTrackPreAnalyzed = false) }

        if (!_uiState.value.preAnalyzeHapticsEnabled) return

        timelineLoadJob = viewModelScope.launch {
            val loaded = withContext(Dispatchers.IO) { hapticCache.loadTimeline(trackId) }
            if (_uiState.value.currentTrack?.id == trackId && _uiState.value.preAnalyzeHapticsEnabled) {
                activeTimeline = loaded
                lastTimelinePosMs = -1L
                val hasMap = loaded != null && loaded.events.isNotEmpty()
                PlaybackBridge.preAnalyzedActiveForCurrentTrack = hasMap
                _uiState.update { it.copy(isCurrentTrackPreAnalyzed = hasMap) }
            }
        }
    }

    // --- First-Run Setup & Folder Configuration ---

    fun onMusicFolderSelected(treeUri: Uri) {
        val resolver = getApplication<Application>().contentResolver
        try {
            resolver.takePersistableUriPermission(
                treeUri,
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Best effort persist; current session still has access
        }

        val folderName = repository.resolveFolderDisplayName(treeUri)
        _uiState.update {
            it.copy(
                musicFolderUri = treeUri,
                musicFolderName = folderName
            )
        }
        persistCurrentConfig()
        updateMediaStoreObserverRegistration()

        if (_uiState.value.hasCompletedSetup) {
            scanLibrary(showProgress = true)
        }
    }

    fun setScanSubfolders(enabled: Boolean) {
        if (_uiState.value.scanSubfolders == enabled) return
        _uiState.update { it.copy(scanSubfolders = enabled) }
        persistCurrentConfig()

        if (_uiState.value.hasCompletedSetup && _uiState.value.musicFolderUri != null) {
            scanLibrary(showProgress = true)
        }
    }

    fun completeSetupWithFolder() {
        _uiState.update { it.copy(hasCompletedSetup = true) }
        persistCurrentConfig()
        updateMediaStoreObserverRegistration()
        scanLibrary(showProgress = true)
    }

    fun completeSetupWithEntireDevice() {
        _uiState.update {
            it.copy(
                hasCompletedSetup = true,
                musicFolderUri = null,
                musicFolderName = null
            )
        }
        persistCurrentConfig()
        updateMediaStoreObserverRegistration()
        if (_uiState.value.hasAudioPermission) {
            scanLibrary(showProgress = true)
        }
    }

    fun useEntireDeviceLibrary() {
        _uiState.update {
            it.copy(
                musicFolderUri = null,
                musicFolderName = null
            )
        }
        persistCurrentConfig()
        updateMediaStoreObserverRegistration()
        scanLibrary(showProgress = true)
    }

    fun onPermissionStatusChanged(granted: Boolean) {
        val prev = _uiState.value.hasAudioPermission
        _uiState.update { it.copy(hasAudioPermission = granted) }
        val state = _uiState.value
        if (granted && state.hasCompletedSetup && state.musicFolderUri == null) {
            updateMediaStoreObserverRegistration()
            if (state.tracks.isEmpty()) {
                // Only show progress indicator if we don't already have a cached library
                if (hasBootstrappedLibrary) {
                    scanLibrary(showProgress = true)
                }
            } else if (!prev && lastAutoIndexAtMs == 0L && scanJob?.isActive != true) {
                // Permission just synced on startup while cached index is already visible: refresh silently
                scanLibrary(showProgress = false)
            }
        }
    }

    fun scanLibrary(
        showProgress: Boolean = true,
        forceRefreshMetadata: Boolean = false
    ) {
        scanJob?.cancel()
        scanJob = viewModelScope.launch {
            val stateBefore = _uiState.value
            val shouldShowSpinner = showProgress || stateBefore.tracks.isEmpty()
            if (shouldShowSpinner) {
                _uiState.update { it.copy(isScanning = true) }
            }
            val folderUri = stateBefore.musicFolderUri
            val scanSubfolders = stateBefore.scanSubfolders
            val sourceKey = LibraryIndexCache.sourceKeyFor(folderUri, scanSubfolders)
            val existingById = stateBefore.tracks.associateBy { it.id }

            val scanned = if (folderUri != null) {
                repository.scanDocumentTree(
                    treeUri = folderUri,
                    includeSubfolders = scanSubfolders,
                    existingById = existingById,
                    forceRefreshMetadata = forceRefreshMetadata
                )
            } else {
                repository.scanLocalAudio(existingById = existingById)
            }

            val deduped = scanned.distinctBy { it.id }
            val sorted = TrackSorting.sort(
                tracks = deduped,
                option = _uiState.value.sortOption,
                ascending = _uiState.value.sortAscending
            )

            lastAutoIndexAtMs = System.currentTimeMillis()
            withContext(Dispatchers.IO) {
                libraryIndexCache.save(sourceKey = sourceKey, tracks = sorted, indexedAtMs = lastAutoIndexAtMs)
            }

            _uiState.update { current ->
                val tracksChanged = current.tracks != sorted
                current.copy(
                    tracks = if (tracksChanged) sorted else current.tracks,
                    isScanning = false
                )
            }

            val ctrl = controller
            val hasLiveSession = ctrl != null &&
                ctrl.currentMediaItem != null &&
                ctrl.playbackState != Player.STATE_IDLE
            val liveMediaId = if (hasLiveSession) ctrl.currentMediaItem?.mediaId else null

            if (liveMediaId != null) {
                val liveMatched = sorted.firstOrNull { it.id == liveMediaId }
                if (liveMatched != null && liveMatched.id != lastLoadedTrackId) {
                    loadTrackMetadataAndLyrics(
                        liveMatched,
                        initialPositionMs = ctrl?.currentPosition?.coerceAtLeast(0L) ?: 0L
                    )
                }
            } else {
                restoreLastPlayedFromTracks(sorted, allowExternalResolve = true)
            }

            if (_uiState.value.preAnalyzeHapticsEnabled && sorted.isNotEmpty()) {
                runPreAnalysisForLibrary()
            }
        }
    }

    private suspend fun restoreLastPlayedFromTracks(
        sorted: List<AudioTrack>,
        allowExternalResolve: Boolean
    ) {
        val state = _uiState.value
        val saved = preferences.loadLastPlayed()

        // If a single-track snapshot was restored early in init, upgrade its queue to the full library
        // without interrupting playback or flickering artwork/lyrics.
        if (state.currentTrack != null) {
            if (sorted.size > 1 && state.queueTracks.size <= 1 && !state.isPlaying) {
                val matched = findSavedTrackMatch(sorted, saved)
                    ?: sorted.firstOrNull { it.id == state.currentTrack.id }
                if (matched != null) {
                    selectTrack(
                        track = matched,
                        queue = sorted,
                        autoPlay = false,
                        initialPositionMs = state.positionMs
                    )
                }
            }
            return
        }

        val savedMatch = findSavedTrackMatch(sorted, saved)
        if (savedMatch != null) {
            selectTrack(
                track = savedMatch,
                queue = sorted,
                autoPlay = false,
                initialPositionMs = saved.positionMs
            )
            return
        }

        val snapshot = saved.trackSnapshot
        if (snapshot != null) {
            val merged = (listOf(snapshot) + sorted).distinctBy { it.id }
            _uiState.update { it.copy(tracks = merged) }
            selectTrack(
                track = snapshot,
                queue = merged,
                autoPlay = false,
                initialPositionMs = saved.positionMs
            )
            return
        }

        val savedUri = saved.trackUri
        if (allowExternalResolve && !savedUri.isNullOrBlank()) {
            val restoredExternal = try {
                repository.resolvePickedUris(listOf(Uri.parse(savedUri))).firstOrNull()
            } catch (_: Exception) {
                null
            }
            if (restoredExternal != null) {
                val mergedWithRestored = (listOf(restoredExternal) + sorted).distinctBy { it.id }
                _uiState.update { it.copy(tracks = mergedWithRestored) }
                selectTrack(
                    track = restoredExternal,
                    queue = mergedWithRestored,
                    autoPlay = false,
                    initialPositionMs = saved.positionMs
                )
                return
            }
        }

        if (sorted.isNotEmpty()) {
            selectTrack(sorted.first(), queue = sorted, autoPlay = false)
        }
    }

    private fun findSavedTrackMatch(
        tracks: List<AudioTrack>,
        saved: LastPlayedState
    ): AudioTrack? {
        if (tracks.isEmpty()) return null
        val savedId = saved.trackId?.takeIf { it.isNotBlank() }
        val savedUri = saved.trackUri?.takeIf { it.isNotBlank() }
        val decodedSavedUri = savedUri?.let { Uri.decode(it) }
        val snap = saved.trackSnapshot

        return tracks.firstOrNull { savedId != null && it.id == savedId }
            ?: tracks.firstOrNull { savedUri != null && it.uriString == savedUri }
            ?: tracks.firstOrNull { decodedSavedUri != null && Uri.decode(it.uriString) == decodedSavedUri }
            ?: snap?.let { s ->
                tracks.firstOrNull {
                    it.displayName.equals(s.displayName, ignoreCase = true) &&
                        (s.durationMs <= 0L || kotlin.math.abs(it.durationMs - s.durationMs) <= 1_500L)
                }
            }
            ?: snap?.let { s ->
                tracks.firstOrNull {
                    it.title.equals(s.title, ignoreCase = true) &&
                        it.artist.equals(s.artist, ignoreCase = true)
                }
            }
    }

    private fun sanitizeInitialPosition(track: AudioTrack, initialPositionMs: Long): Long {
        return if (track.durationMs > 4_000L && initialPositionMs >= track.durationMs - 2_000L) {
            0L
        } else {
            initialPositionMs.coerceAtLeast(0L)
        }
    }

    fun importPickedUris(uris: List<Uri>) {
        if (uris.isEmpty()) return
        val resolver = getApplication<Application>().contentResolver
        uris.forEach { uri ->
            try {
                resolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            } catch (_: SecurityException) {
            }
        }

        viewModelScope.launch {
            val resolved = repository.resolvePickedUris(uris)
            if (resolved.isEmpty()) return@launch

            val merged = (resolved + _uiState.value.tracks).distinctBy { it.id }
            val sorted = TrackSorting.sort(
                tracks = merged,
                option = _uiState.value.sortOption,
                ascending = _uiState.value.sortAscending
            )
            _uiState.update { it.copy(tracks = sorted) }
            val state = _uiState.value
            val sourceKey = LibraryIndexCache.sourceKeyFor(state.musicFolderUri, state.scanSubfolders)
            withContext(Dispatchers.IO) {
                libraryIndexCache.save(sourceKey = sourceKey, tracks = sorted)
            }
            selectTrack(resolved.first(), queue = sorted, autoPlay = true)
        }
    }

    // --- Sorting, Search & Shuffle ---

    fun setSortOption(option: TrackSortOption) {
        hapticEngine.playTransportTap()
        val current = _uiState.value
        val newAscending = if (current.sortOption == option) {
            !current.sortAscending
        } else {
            option != TrackSortOption.DATE_ADDED && option != TrackSortOption.FORMAT
        }
        val sorted = TrackSorting.sort(current.tracks, option, newAscending)
        _uiState.update {
            it.copy(
                sortOption = option,
                sortAscending = newAscending,
                tracks = sorted
            )
        }
        persistCurrentConfig()
    }

    fun toggleSortDirection() {
        hapticEngine.playTransportTap()
        val current = _uiState.value
        val nextAsc = !current.sortAscending
        val sorted = TrackSorting.sort(current.tracks, current.sortOption, nextAsc)
        _uiState.update {
            it.copy(
                sortAscending = nextAsc,
                tracks = sorted
            )
        }
        persistCurrentConfig()
    }

    fun setSearchQuery(query: String) {
        _uiState.update { it.copy(searchQuery = query) }
    }

    fun toggleShuffleMode() {
        hapticEngine.playTransportTap()
        val stateSnap = _uiState.value
        val next = !stateSnap.shuffleEnabled
        _uiState.update { it.copy(shuffleEnabled = next) }

        val ctrl = controller ?: return
        ctrl.shuffleModeEnabled = false
        val currentTrack = stateSnap.currentTrack ?: return
        val source = unshuffledQueue.ifEmpty { stateSnap.queueTracks.ifEmpty { stateSnap.tracks } }
        val newUpcoming = CoupledSongsEngine.buildUpcomingForShuffleToggle(
            currentTrack = currentTrack,
            unshuffledSource = source,
            shuffleEnabled = next,
            couplings = stateSnap.coupledSongs,
            allTracksById = buildTrackLookup(stateSnap)
        )
        replaceUpcomingInController(ctrl, newUpcoming)
    }

    fun shufflePlay(tracks: List<AudioTrack>) {
        if (tracks.isEmpty()) return
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(shuffleEnabled = true) }
        controller?.shuffleModeEnabled = false
        val randomTrack = tracks.random()
        selectTrack(randomTrack, queue = tracks, autoPlay = true)
    }

    // --- Liked Songs & Coupled Songs ---

    fun toggleLikeTrack(trackId: String) {
        if (trackId.isBlank()) return
        hapticEngine.playTransportTap()
        val current = _uiState.value.likedTrackIds
        val updated = if (trackId in current) {
            current.filterNot { it == trackId }
        } else {
            listOf(trackId) + current
        }
        _uiState.update { it.copy(likedTrackIds = updated) }
        preferences.saveLikedTrackIds(updated)
    }

    fun setCoupledSong(sourceTrackId: String, nextTrackId: String): Boolean {
        val stateSnap = _uiState.value
        val validation = CoupledSongsEngine.validateCoupling(
            sourceTrackId = sourceTrackId,
            nextTrackId = nextTrackId,
            existingCouplings = stateSnap.coupledSongs
        )
        if (validation is CouplingValidation.Invalid) {
            _uiState.update { it.copy(snackbarMessage = validation.reason) }
            return false
        }

        hapticEngine.playTransportTap()
        val updated = LinkedHashMap(stateSnap.coupledSongs).apply {
            put(sourceTrackId, nextTrackId)
        }
        val lookup = buildTrackLookup(stateSnap)
        val sourceTitle = lookup[sourceTrackId]?.title ?: "Song"
        val nextTitle = lookup[nextTrackId]?.title ?: "Next song"

        _uiState.update {
            it.copy(
                coupledSongs = updated,
                snackbarMessage = "Coupled: $nextTitle will always follow $sourceTitle"
            )
        }
        preferences.saveCoupledSongs(updated)
        reconcileActiveQueueWithCouplings(updated)
        return true
    }

    fun removeCoupledSong(sourceTrackId: String) {
        val stateSnap = _uiState.value
        if (sourceTrackId !in stateSnap.coupledSongs) return
        hapticEngine.playTransportTap()
        val updated = LinkedHashMap(stateSnap.coupledSongs).apply {
            remove(sourceTrackId)
        }
        val sourceTitle = buildTrackLookup(stateSnap)[sourceTrackId]?.title ?: "Song"
        _uiState.update {
            it.copy(
                coupledSongs = updated,
                snackbarMessage = "Uncoupled $sourceTitle"
            )
        }
        preferences.saveCoupledSongs(updated)
        reconcileActiveQueueWithCouplings(updated)
    }

    private fun buildTrackLookup(stateSnap: PlayerUiState): Map<String, AudioTrack> =
        buildMap {
            stateSnap.tracks.forEach { put(it.id, it) }
            stateSnap.queueTracks.forEach { putIfAbsent(it.id, it) }
            unshuffledQueue.forEach { putIfAbsent(it.id, it) }
            stateSnap.currentTrack?.let { putIfAbsent(it.id, it) }
        }

    private fun replaceUpcomingInController(ctrl: MediaController, newUpcoming: List<AudioTrack>) {
        val currentIdx = ctrl.currentMediaItemIndex
        if (currentIdx < 0 || currentIdx >= ctrl.mediaItemCount) return
        val startRemove = currentIdx + 1
        if (startRemove < ctrl.mediaItemCount) {
            ctrl.removeMediaItems(startRemove, ctrl.mediaItemCount)
        }
        if (newUpcoming.isNotEmpty()) {
            ctrl.addMediaItems(startRemove, newUpcoming.map { buildMediaItem(it) })
        }
        syncQueueFromController()
    }

    private fun reconcileActiveQueueWithCouplings(couplings: Map<String, String>) {
        val ctrl = controller ?: return
        val stateSnap = _uiState.value
        val currentTrack = stateSnap.currentTrack ?: return
        if (ctrl.mediaItemCount == 0) return

        syncQueueFromController()
        val refreshed = _uiState.value
        val currentIdx = refreshed.currentQueueIndex
        val upcoming = if (currentIdx + 1 < refreshed.queueTracks.size) {
            refreshed.queueTracks.drop(currentIdx + 1)
        } else {
            emptyList()
        }
        val reconciledUpcoming = CoupledSongsEngine.buildReconciledUpcoming(
            currentTrack = currentTrack,
            upcomingTracks = upcoming,
            couplings = couplings,
            allTracksById = buildTrackLookup(refreshed)
        )
        replaceUpcomingInController(ctrl, reconciledUpcoming)
    }

    // --- Playlists ---

    fun createPlaylist(name: String, initialTrackId: String? = null) {
        val trimmed = name.trim()
        if (trimmed.isEmpty()) return
        hapticEngine.playTransportTap()
        val newPlaylist = Playlist(
            id = UUID.randomUUID().toString(),
            name = trimmed,
            trackIds = listOfNotNull(initialTrackId),
            createdAtMs = System.currentTimeMillis()
        )
        val updated = _uiState.value.playlists + newPlaylist
        _uiState.update { it.copy(playlists = updated) }
        preferences.savePlaylists(updated)
    }

    fun renamePlaylist(playlistId: String, newName: String) {
        val trimmed = newName.trim()
        if (trimmed.isEmpty()) return
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId) pl.copy(name = trimmed) else pl
        }
        _uiState.update { it.copy(playlists = updated) }
        preferences.savePlaylists(updated)
    }

    fun deletePlaylist(playlistId: String) {
        hapticEngine.playTransportTap()
        val updated = _uiState.value.playlists.filterNot { it.id == playlistId }
        _uiState.update { it.copy(playlists = updated) }
        preferences.savePlaylists(updated)
    }

    fun addTrackToPlaylist(playlistId: String, trackId: String) {
        hapticEngine.playTransportTap()
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId && trackId !in pl.trackIds) {
                pl.copy(trackIds = pl.trackIds + trackId)
            } else {
                pl
            }
        }
        _uiState.update { it.copy(playlists = updated) }
        preferences.savePlaylists(updated)
    }

    fun removeTrackFromPlaylist(playlistId: String, trackId: String) {
        hapticEngine.playTransportTap()
        val updated = _uiState.value.playlists.map { pl ->
            if (pl.id == playlistId) {
                pl.copy(trackIds = pl.trackIds.filterNot { it == trackId })
            } else {
                pl
            }
        }
        _uiState.update { it.copy(playlists = updated) }
        preferences.savePlaylists(updated)
    }

    // --- Playback & Vinyl Turntable Controls ---

    private fun buildMediaItem(item: AudioTrack): MediaItem =
        MediaItem.Builder()
            .setMediaId(item.id)
            .setUri(item.uri)
            .setRequestMetadata(
                MediaItem.RequestMetadata.Builder()
                    .setMediaUri(item.uri)
                    .build()
            )
            .setMediaMetadata(
                MediaMetadata.Builder()
                    .setTitle(item.title)
                    .setArtist(item.artist)
                    .setAlbumTitle(item.album)
                    .build()
            )
            .build()

    fun selectTrack(
        track: AudioTrack,
        queue: List<AudioTrack> = _uiState.value.tracks,
        autoPlay: Boolean = true,
        initialPositionMs: Long = 0L
    ) {
        val ctrl = controller
        val stateSnap = _uiState.value
        val baseQueue = queue.ifEmpty { listOf(track) }
        unshuffledQueue = baseQueue
        val (playlist, startIndex) = CoupledSongsEngine.buildQueue(
            sourceTracks = baseQueue,
            startTrack = track,
            shuffle = stateSnap.shuffleEnabled,
            couplings = stateSnap.coupledSongs,
            allTracksById = buildTrackLookup(stateSnap)
        )
        val safeStartPos = sanitizeInitialPosition(track, initialPositionMs)

        _uiState.update {
            it.copy(
                trackChangeDirection = 1,
                queueTracks = playlist,
                currentQueueIndex = startIndex
            )
        }
        loadTrackMetadataAndLyrics(track, initialPositionMs = safeStartPos)
        preferences.saveLastPlayed(track, positionMs = safeStartPos)

        if (ctrl != null) {
            pendingTrack = null
            pendingQueue = null
            val mediaItems = playlist.map { buildMediaItem(it) }
            inertiaJob?.cancel()
            ctrl.shuffleModeEnabled = false
            ctrl.setMediaItems(mediaItems, startIndex, safeStartPos)
            applySpeedAndLinkedPitch(_uiState.value.speed)
            ctrl.prepare()
            if (autoPlay) {
                if (_uiState.value.motorInertiaEnabled) {
                    spinUpAndPlay(ctrl)
                } else {
                    ctrl.play()
                }
            }
            syncQueueFromController()
        } else {
            pendingTrack = track
            pendingQueue = baseQueue
            pendingPositionMs = safeStartPos
            pendingAutoPlay = autoPlay
        }
    }

    fun togglePlayPause() {
        val ctrl = controller ?: return
        if (_uiState.value.currentTrack == null) return

        inertiaJob?.cancel()
        if (ctrl.isPlaying) {
            if (_uiState.value.motorInertiaEnabled) {
                spinDownAndPause(ctrl)
            } else {
                hapticEngine.playTransportTap()
                ctrl.pause()
            }
        } else {
            if (ctrl.playbackState == Player.STATE_ENDED) {
                ctrl.seekTo(0L)
            }
            if (_uiState.value.motorInertiaEnabled) {
                spinUpAndPlay(ctrl)
            } else {
                hapticEngine.playTransportTap()
                applySpeedAndLinkedPitch(_uiState.value.speed)
                ctrl.play()
            }
        }
    }

    fun skipNext() {
        val ctrl = controller ?: return
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(trackChangeDirection = 1) }
        if (ctrl.hasNextMediaItem()) {
            ctrl.seekToNextMediaItem()
        } else if (ctrl.mediaItemCount > 0) {
            ctrl.seekTo(0, 0L)
        }
    }

    fun skipPrevious() {
        val ctrl = controller ?: return
        hapticEngine.playTransportTap()
        if (ctrl.currentPosition > 3_000L) {
            ctrl.seekTo(0L)
        } else if (ctrl.hasPreviousMediaItem()) {
            _uiState.update { it.copy(trackChangeDirection = -1) }
            ctrl.seekToPreviousMediaItem()
        } else {
            ctrl.seekTo(0L)
        }
    }

    fun seekTo(positionMs: Long) {
        val ctrl = controller ?: return
        val clamped = positionMs.coerceIn(0L, _uiState.value.durationMs.coerceAtLeast(0L))
        ctrl.seekTo(clamped)
        lastTimelinePosMs = -1L
        _uiState.update { it.copy(positionMs = clamped) }
        _uiState.value.currentTrack?.let { current ->
            preferences.saveLastPlayed(current, positionMs = clamped)
        }
        hapticEngine.playTransportTap()
    }

    fun setSpeed(newSpeed: Float) {
        val clamped = newSpeed.coerceIn(VinylPitchMath.MIN_SPEED, VinylPitchMath.MAX_SPEED)
        _uiState.update { it.copy(speed = clamped) }
        inertiaJob?.cancel()
        applySpeedAndLinkedPitch(clamped)
    }

    fun onQuartzLockSnapped() {
        hapticEngine.playQuartzLockSnap()
    }

    fun toggleMotorInertia() {
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(motorInertiaEnabled = !it.motorInertiaEnabled) }
    }

    fun toggleLyrics() {
        hapticEngine.playTransportTap()
        _uiState.update { it.copy(showLyrics = !it.showLyrics) }
    }

    fun onPlatterScrubStart() {
        val ctrl = controller ?: return
        inertiaJob?.cancel()
        wasPlayingBeforeScrub = ctrl.isPlaying
        if (wasPlayingBeforeScrub) {
            ctrl.pause()
        }
        hapticEngine.resetScrubAccumulator()
    }

    fun onPlatterScrubDelta(deltaDegrees: Float) {
        val ctrl = controller ?: return
        val duration = _uiState.value.durationMs
        if (duration <= 0L) return

        val deltaMs = (deltaDegrees * 18f).toLong()
        val targetPos = (_uiState.value.positionMs + deltaMs).coerceIn(0L, duration)
        _uiState.update { it.copy(positionMs = targetPos) }
        ctrl.seekTo(targetPos)
        hapticEngine.onPlatterScrubDelta(deltaDegrees)
    }

    fun onPlatterScrubEnd() {
        val ctrl = controller ?: return
        savePlaybackSnapshot()
        if (wasPlayingBeforeScrub) {
            wasPlayingBeforeScrub = false
            applySpeedAndLinkedPitch(_uiState.value.speed)
            ctrl.play()
        }
    }

    fun onPlatterBrakeChanged(braking: Boolean) {
        val ctrl = controller ?: return
        inertiaJob?.cancel()
        if (braking) {
            if (ctrl.isPlaying) {
                wasPlayingBeforeBrake = true
                spinDownAndPause(ctrl, durationMs = 170L)
            }
        } else if (wasPlayingBeforeBrake) {
            wasPlayingBeforeBrake = false
            spinUpAndPlay(ctrl, durationMs = 190L)
        }
    }

    // --- Haptics Settings ---

    fun setHapticMotorMode(mode: HapticMotorMode) {
        hapticEngine.updateSettings { it.copy(motorMode = mode) }
        hapticEngine.playTestPulse()
    }

    fun setMediaHapticsEnabled(enabled: Boolean) {
        hapticEngine.updateSettings { it.copy(mediaHapticsEnabled = enabled) }
    }

    fun setToneAdaptiveHapticsEnabled(enabled: Boolean) {
        hapticEngine.updateSettings { it.copy(toneAdaptiveHapticsEnabled = enabled) }
    }

    fun setPlatterHapticsEnabled(enabled: Boolean) {
        hapticEngine.updateSettings { it.copy(uiPlatterHapticsEnabled = enabled) }
    }

    fun setHapticIntensity(intensity: Float) {
        hapticEngine.updateSettings { it.copy(intensity = intensity.coerceIn(0.15f, 1f)) }
    }

    fun setHapticSensitivity(sensitivity: Float) {
        hapticEngine.updateSettings { it.copy(sensitivity = sensitivity.coerceIn(0f, 1f)) }
    }

    fun testHapticPulse() {
        hapticEngine.playTestPulse()
    }

    private fun persistCurrentConfig() {
        val state = _uiState.value
        val eq = eqState.value
        preferences.saveConfig(
            SavedLibraryConfig(
                hasCompletedSetup = state.hasCompletedSetup,
                musicFolderUri = state.musicFolderUri,
                musicFolderName = state.musicFolderName,
                scanSubfolders = state.scanSubfolders,
                sortOption = state.sortOption,
                sortAscending = state.sortAscending,
                hideCompatibilityWarningPermanently = state.hideCompatibilityWarningPermanently,
                preAnalyzeHapticsEnabled = state.preAnalyzeHapticsEnabled,
                betterVisualsEnabled = state.betterVisualsEnabled,
                showTechnicalDetails = state.showTechnicalDetails,
                lastSeenVersionCode = state.lastSeenVersionCode,
                showVinylPlatter = state.showVinylPlatter,
                eqEnabled = eq.enabled,
                eqPresetName = eq.presetName,
                eqBandLevelsMb = eq.bands.map { it.levelMb },
                eqBassBoostStrength = eq.bassBoostStrength,
                crossfadeDurationSec = state.crossfadeDurationSec,
                autoMixEnabled = state.autoMixEnabled
            )
        )
    }

    private fun applySpeedAndLinkedPitch(speed: Float) {
        val pitch = VinylPitchMath.pitchForSpeed(speed)
        controller?.setPlaybackParameters(PlaybackParameters(speed, pitch))
    }

    private fun spinUpAndPlay(ctrl: MediaController, durationMs: Long = 220L) {
        val targetSpeed = _uiState.value.speed
        hapticEngine.playVinylMotorRamp(spinningUp = true)
        inertiaJob = viewModelScope.launch {
            val steps = 8
            val startSpeed = (targetSpeed * 0.52f).coerceAtLeast(0.35f)
            ctrl.setPlaybackParameters(PlaybackParameters(startSpeed, startSpeed))
            ctrl.play()
            for (i in 1..steps) {
                delay(durationMs / steps)
                val fraction = i / steps.toFloat()
                val current = startSpeed + (targetSpeed - startSpeed) * fraction
                ctrl.setPlaybackParameters(PlaybackParameters(current, current))
            }
            applySpeedAndLinkedPitch(targetSpeed)
        }
    }

    private fun spinDownAndPause(ctrl: MediaController, durationMs: Long = 240L) {
        val targetSpeed = _uiState.value.speed
        hapticEngine.playVinylMotorRamp(spinningUp = false)
        inertiaJob = viewModelScope.launch {
            val steps = 8
            val endSpeed = (targetSpeed * 0.36f).coerceAtLeast(0.28f)
            for (i in 1..steps) {
                val fraction = i / steps.toFloat()
                val current = targetSpeed + (endSpeed - targetSpeed) * fraction
                ctrl.setPlaybackParameters(PlaybackParameters(current, current))
                delay(durationMs / steps)
            }
            ctrl.pause()
            applySpeedAndLinkedPitch(targetSpeed)
        }
    }

    private fun loadTrackMetadataAndLyrics(track: AudioTrack, initialPositionMs: Long = 0L) {
        val isSameTrack = track.id == lastLoadedTrackId && _uiState.value.currentTrack?.id == track.id
        lastLoadedTrackId = track.id
        if (isSameTrack) {
            _uiState.update {
                it.copy(positionMs = initialPositionMs.coerceAtLeast(0L))
            }
            return
        }
        _uiState.update {
            it.copy(
                currentTrack = track,
                artwork = null,
                lyrics = null,
                positionMs = initialPositionMs.coerceAtLeast(0L),
                durationMs = track.durationMs
            )
        }

        loadPreAnalyzedTimelineForTrack(track.id)

        metadataJob?.cancel()
        metadataJob = viewModelScope.launch {
            val details = repository.loadTrackDetails(track)
            val enrichedTrack = track.copy(
                title = details.title?.takeIf { it.isNotBlank() } ?: track.title,
                artist = details.artist?.takeIf { it.isNotBlank() } ?: track.artist,
                album = details.album?.takeIf { it.isNotBlank() } ?: track.album,
                isFlac = track.isFlac || details.isFlacStream,
                sampleRateHz = details.technicalInfo?.sampleRateHz ?: track.sampleRateHz,
                bitDepth = details.technicalInfo?.bitDepth ?: track.bitDepth,
                channels = details.technicalInfo?.channels ?: track.channels,
                bitrateKbps = details.bitrateKbps ?: details.technicalInfo?.bitrateKbps ?: track.bitrateKbps,
                trackNumber = details.trackNumber ?: track.trackNumber,
                discNumber = details.discNumber ?: track.discNumber,
                durationMs = details.technicalInfo?.durationMs?.takeIf { it > 0L } ?: track.durationMs
            )

            var updatedTracksForCache: List<AudioTrack>? = null
            _uiState.update { state ->
                if (state.currentTrack?.id != track.id) return@update state
                val newTracks = state.tracks.map { if (it.id == enrichedTrack.id) enrichedTrack else it }
                if (enrichedTrack != track && newTracks.isNotEmpty()) {
                    updatedTracksForCache = newTracks
                }
                state.copy(
                    currentTrack = enrichedTrack,
                    artwork = details.artworkBitmap,
                    lyrics = details.lyrics,
                    durationMs = enrichedTrack.durationMs.takeIf { it > 0L } ?: state.durationMs,
                    tracks = newTracks,
                    queueTracks = state.queueTracks.map { if (it.id == enrichedTrack.id) enrichedTrack else it }
                )
            }
            if (enrichedTrack != track) {
                val pos = controller?.currentPosition?.coerceAtLeast(0L) ?: _uiState.value.positionMs
                preferences.saveLastPlayed(enrichedTrack, positionMs = pos)
                updatedTracksForCache?.let { cachedTracks ->
                    val snapState = _uiState.value
                    val sourceKey = LibraryIndexCache.sourceKeyFor(
                        snapState.musicFolderUri,
                        snapState.scanSubfolders
                    )
                    withContext(Dispatchers.IO) {
                        libraryIndexCache.save(sourceKey = sourceKey, tracks = cachedTracks)
                    }
                }
            }
        }
    }

    private fun syncQueueFromController() {
        val ctrl = controller ?: return
        val count = ctrl.mediaItemCount
        if (count <= 0) {
            _uiState.update { it.copy(queueTracks = emptyList(), currentQueueIndex = 0) }
            return
        }
        val stateSnap = _uiState.value
        val byId = buildMap {
            stateSnap.queueTracks.forEach { put(it.id, it) }
            stateSnap.tracks.forEach { put(it.id, it) }
            stateSnap.currentTrack?.let { put(it.id, it) }
        }
        val tracks = buildList(count) {
            for (i in 0 until count) {
                val item = ctrl.getMediaItemAt(i)
                val existing = byId[item.mediaId]
                if (existing != null) {
                    add(existing)
                } else {
                    val uri = item.localConfiguration?.uri?.toString().orEmpty()
                    add(
                        AudioTrack(
                            id = item.mediaId.ifBlank { "queue_$i" },
                            uriString = uri,
                            title = item.mediaMetadata.title?.toString().orEmpty().ifBlank { "Track ${i + 1}" },
                            artist = item.mediaMetadata.artist?.toString().orEmpty().ifBlank { "Unknown Artist" },
                            album = item.mediaMetadata.albumTitle?.toString().orEmpty().ifBlank { "Unknown Album" },
                            durationMs = 0L,
                            mimeType = "audio/*",
                            displayName = item.mediaMetadata.title?.toString().orEmpty(),
                            isFlac = false
                        )
                    )
                }
            }
        }
        val currentIdx = ctrl.currentMediaItemIndex.coerceIn(0, (tracks.size - 1).coerceAtLeast(0))
        _uiState.update {
            it.copy(
                queueTracks = tracks,
                currentQueueIndex = currentIdx
            )
        }
    }

    private fun syncProgressFromController() {
        val ctrl = controller ?: return
        val duration = ctrl.duration.takeIf { it > 0L }
            ?: _uiState.value.currentTrack?.durationMs
            ?: 0L
        val ctrlPos = ctrl.currentPosition.coerceAtLeast(0L)
        _uiState.update { state ->
            val keepRestoredPos = ctrlPos == 0L &&
                state.positionMs > 0L &&
                !ctrl.isPlaying &&
                ctrl.playbackState != Player.STATE_READY
            state.copy(
                isPlaying = ctrl.isPlaying,
                positionMs = if (keepRestoredPos) state.positionMs else ctrlPos,
                durationMs = duration
            )
        }
    }

    override fun onCleared() {
        savePlaybackSnapshot(commitImmediately = true)
        if (mediaStoreObserverRegistered) {
            try {
                appContext.contentResolver.unregisterContentObserver(mediaStoreObserver)
            } catch (_: Exception) {
            }
            mediaStoreObserverRegistered = false
        }
        autoRefreshDebounceJob?.cancel()
        scanJob?.cancel()
        inertiaJob?.cancel()
        metadataJob?.cancel()
        preAnalysisJob?.cancel()
        timelineLoadJob?.cancel()
        sleepTimerJob?.cancel()
        PlaybackBridge.preAnalyzedActiveForCurrentTrack = false
        controller?.removeListener(playerListener)
        controllerFuture?.let { MediaController.releaseFuture(it) }
        controller = null
        super.onCleared()
    }

    companion object {
        private const val AUTO_REINDEX_MIN_INTERVAL_MS = 30_000L
    }
}
