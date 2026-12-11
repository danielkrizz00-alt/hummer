package com.example.myapplication.ui

import android.content.res.Configuration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.sizeIn
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.LibraryMusic
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.SkipPrevious
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalIconToggleButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.ArtistParser
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.LyricLine
import com.example.myapplication.data.TrackLyrics
import com.example.myapplication.data.TrackSortOption
import com.example.myapplication.haptics.AudioToneMetrics
import com.example.myapplication.haptics.HapticHardwareCapabilities
import com.example.myapplication.haptics.HapticMotorMode
import com.example.myapplication.haptics.HapticSettings
import com.example.myapplication.playback.EqPreset
import com.example.myapplication.playback.EqState
import com.example.myapplication.playback.TransitionStatus
import com.example.myapplication.ui.components.AppTourDialog
import com.example.myapplication.ui.components.CrossfadeSheet
import com.example.myapplication.ui.components.EqualizerSheet
import com.example.myapplication.ui.components.FlacLyricsView
import com.example.myapplication.ui.components.FullScreenLyricsOverlay
import com.example.myapplication.ui.components.HapticSettingsSheet
import com.example.myapplication.ui.components.LabsSheet
import com.example.myapplication.ui.components.PlayerHamburgerMenu
import com.example.myapplication.ui.components.QueueSheet
import com.example.myapplication.ui.components.SleepTimerSheet
import com.example.myapplication.ui.components.TrackArtworkCard
import com.example.myapplication.ui.components.VinylPlatter
import com.example.myapplication.ui.components.VinylSpeedDeck
import com.example.myapplication.ui.components.WalkmanLandscapePlayer
import com.example.myapplication.ui.components.WavyPlaybackBar
import com.example.myapplication.ui.components.formatSleepCountdown
import com.example.myapplication.ui.theme.MyApplicationTheme

@Composable
fun PlayerScreen(
    uiState: PlayerUiState,
    audioPulse: Float,
    toneMetrics: AudioToneMetrics,
    eqState: EqState = EqState(),
    transitionStatus: TransitionStatus = TransitionStatus(),
    hapticSettings: HapticSettings,
    hapticCapabilities: HapticHardwareCapabilities,
    effectiveHapticMode: HapticMotorMode,
    onPlayPause: () -> Unit,
    onPrevious: () -> Unit,
    onNext: () -> Unit,
    onToggleShuffle: () -> Unit,
    onSeekTo: (Long) -> Unit,
    onSpeedChanged: (Float) -> Unit,
    onQuartzLockSnapped: () -> Unit,
    onToggleMotorInertia: () -> Unit,
    onToggleLyrics: () -> Unit,
    onSetLyricsFullScreen: (Boolean) -> Unit = {},
    onToggleVinylPlatter: (Boolean) -> Unit = {},
    onPlatterScrubStart: () -> Unit,
    onPlatterScrubDelta: (Float) -> Unit,
    onPlatterScrubEnd: () -> Unit,
    onPlatterBrakeChanged: (Boolean) -> Unit,
    onSelectTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onPlayNext: (AudioTrack) -> Unit = {},
    onAddToQueue: (AudioTrack) -> Unit = {},
    onJumpToQueueIndex: (Int) -> Unit = {},
    onRemoveFromQueueAt: (Int) -> Unit = {},
    onClearUpcomingQueue: () -> Unit = {},
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSelectSortOption: (TrackSortOption) -> Unit,
    onToggleSortDirection: () -> Unit,
    onChangeMusicFolder: () -> Unit,
    onUseEntireDeviceLibrary: () -> Unit,
    onToggleScanSubfolders: (Boolean) -> Unit,
    onOpenFilePicker: () -> Unit,
    onRequestPermission: () -> Unit,
    onRescanLibrary: () -> Unit,
    onCreatePlaylist: (name: String, initialTrackId: String?) -> Unit,
    onRenamePlaylist: (playlistId: String, newName: String) -> Unit,
    onDeletePlaylist: (playlistId: String) -> Unit,
    onAddTrackToPlaylist: (playlistId: String, trackId: String) -> Unit,
    onRemoveTrackFromPlaylist: (playlistId: String, trackId: String) -> Unit,
    onToggleEqEnabled: (Boolean) -> Unit = {},
    onSelectEqPreset: (EqPreset) -> Unit = {},
    onEqBandLevelChanged: (Int, Int) -> Unit = { _, _ -> },
    onEqBassBoostChanged: (Int) -> Unit = {},
    onResetEqFlat: () -> Unit = {},
    onSetSleepTimerMinutes: (Int) -> Unit = {},
    onSetSleepTimerEndOfTrack: () -> Unit = {},
    onCancelSleepTimer: () -> Unit = {},
    onSetCrossfadeDurationSec: (Int) -> Unit = {},
    onToggleAutoMix: (Boolean) -> Unit = {},
    onClearSnackbarMessage: () -> Unit = {},
    onSelectHapticMode: (HapticMotorMode) -> Unit,
    onToggleMediaHaptics: (Boolean) -> Unit,
    onToggleToneAdaptiveHaptics: (Boolean) -> Unit,
    onTogglePlatterHaptics: (Boolean) -> Unit,
    onHapticIntensityChanged: (Float) -> Unit,
    onHapticSensitivityChanged: (Float) -> Unit,
    onTestHapticPulse: () -> Unit,
    onToggleBetterVisuals: (Boolean) -> Unit,
    onToggleShowTechnicalDetails: (Boolean) -> Unit = {},
    onEnablePreAnalysis: () -> Unit,
    onOptOutPreAnalysis: () -> Unit,
    onRunPreAnalysisNow: () -> Unit,
    onCancelPreAnalysis: () -> Unit,
    onDeletePreAnalyzedData: () -> Unit,
    onResetCompatibilityWarning: () -> Unit,
    onOpenChangelog: () -> Unit = {}
) {
    var showLibraryScreen by rememberSaveable { mutableStateOf(false) }
    var libraryDestination by remember { mutableStateOf<LibraryDestination>(LibraryDestination.Root) }
    var stageSwipeDirection by remember { mutableIntStateOf(1) } // +1 swiped up, -1 swiped down
    var showHapticSheet by remember { mutableStateOf(false) }
    var showLabsSheet by remember { mutableStateOf(false) }
    var showEqualizerSheet by remember { mutableStateOf(false) }
    var showCrossfadeSheet by remember { mutableStateOf(false) }
    var showSleepTimerSheet by remember { mutableStateOf(false) }
    var showQueueSheet by remember { mutableStateOf(false) }
    var showAppTourDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }
    LaunchedEffect(uiState.snackbarMessage) {
        val msg = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(msg)
        onClearSnackbarMessage()
    }

    val openArtistInLibrary: (String) -> Unit = { artistName ->
        libraryDestination = LibraryDestination.Artist(artistName)
        showLibraryScreen = true
    }
    val openAlbumInLibrary: (String) -> Unit = { albumName ->
        libraryDestination = LibraryDestination.Album(albumName)
        showLibraryScreen = true
    }

    val sleepTimerBadge = when {
        uiState.sleepTimerEndOfTrack -> "END"
        uiState.sleepTimerRemainingMs != null -> formatSleepCountdown(uiState.sleepTimerRemainingMs)
        else -> null
    }

    val isLandscape = LocalConfiguration.current.orientation == Configuration.ORIENTATION_LANDSCAPE

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
    ) {
        AnimatedContent(
            targetState = showLibraryScreen,
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background),
            transitionSpec = {
                if (targetState) {
                    (slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetX = { it / 3 }
                    ) + fadeIn(tween(220))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(200),
                        targetOffsetX = { -it / 5 }
                    ) + fadeOut(tween(180)))
                } else {
                    (slideInHorizontally(
                        animationSpec = spring(
                            dampingRatio = Spring.DampingRatioNoBouncy,
                            stiffness = Spring.StiffnessMediumLow
                        ),
                        initialOffsetX = { -it / 4 }
                    ) + fadeIn(tween(220))) togetherWith (slideOutHorizontally(
                        animationSpec = tween(200),
                        targetOffsetX = { it / 3 }
                    ) + fadeOut(tween(180)))
                }
            },
            label = "playerLibraryNavigation"
        ) { libraryOpen ->
            if (libraryOpen) {
                LibraryScreen(
                    tracks = uiState.tracks,
                    playlists = uiState.playlists,
                    currentTrack = uiState.currentTrack,
                    isPlaying = uiState.isPlaying,
                    musicFolderName = uiState.musicFolderName,
                    scanSubfolders = uiState.scanSubfolders,
                    sortOption = uiState.sortOption,
                    sortAscending = uiState.sortAscending,
                    searchQuery = uiState.searchQuery,
                    hasAudioPermission = uiState.hasAudioPermission,
                    isScanning = uiState.isScanning,
                    initialDestination = libraryDestination,
                    onConsumedInitialDestination = { libraryDestination = LibraryDestination.Root },
                    onBack = { showLibraryScreen = false },
                    onPlayPause = onPlayPause,
                    onSelectTrack = onSelectTrack,
                    onPlayNext = onPlayNext,
                    onAddToQueue = onAddToQueue,
                    onOpenQueue = { showQueueSheet = true },
                    onShufflePlay = onShufflePlay,
                    onSearchQueryChanged = onSearchQueryChanged,
                    onSelectSortOption = onSelectSortOption,
                    onToggleSortDirection = onToggleSortDirection,
                    onChangeMusicFolder = onChangeMusicFolder,
                    onUseEntireDeviceLibrary = onUseEntireDeviceLibrary,
                    onToggleScanSubfolders = onToggleScanSubfolders,
                    onRequestPermission = onRequestPermission,
                    onOpenFilePicker = onOpenFilePicker,
                    onRescan = onRescanLibrary,
                    onCreatePlaylist = onCreatePlaylist,
                    onRenamePlaylist = onRenamePlaylist,
                    onDeletePlaylist = onDeletePlaylist,
                    onAddTrackToPlaylist = onAddTrackToPlaylist,
                    onRemoveTrackFromPlaylist = onRemoveTrackFromPlaylist
                )
            } else if (isLandscape) {
                WalkmanLandscapePlayer(
                    uiState = uiState,
                    audioPulse = audioPulse,
                    toneMetrics = toneMetrics,
                    eqState = eqState,
                    effectiveHapticMode = effectiveHapticMode,
                    sleepTimerBadge = sleepTimerBadge,
                    onPlayPause = onPlayPause,
                    onPrevious = onPrevious,
                    onNext = onNext,
                    onToggleShuffle = onToggleShuffle,
                    onSeekTo = onSeekTo,
                    onSpeedChanged = onSpeedChanged,
                    onQuartzLockSnapped = onQuartzLockSnapped,
                    onToggleLyrics = onToggleLyrics,
                    onOpenFullScreenLyrics = { onSetLyricsFullScreen(true) },
                    onToggleVinylPlatter = { onToggleVinylPlatter(!uiState.showVinylPlatter) },
                    onOpenLibrary = {
                        libraryDestination = LibraryDestination.Root
                        showLibraryScreen = true
                    },
                    onOpenArtist = openArtistInLibrary,
                    onOpenAlbum = openAlbumInLibrary,
                    onOpenQueue = { showQueueSheet = true },
                    onOpenEqualizer = { showEqualizerSheet = true },
                    onOpenCrossfade = { showCrossfadeSheet = true },
                    onOpenSleepTimer = { showSleepTimerSheet = true },
                    onOpenHaptics = { showHapticSheet = true },
                    onOpenLabs = { showLabsSheet = true },
                    onOpenChangelog = onOpenChangelog,
                    onOpenAppTour = { showAppTourDialog = true },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                Scaffold(
                    containerColor = MaterialTheme.colorScheme.background,
                    snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
                ) { innerPadding ->
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(innerPadding)
                            .padding(horizontal = 22.dp, vertical = 10.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        // Minimalist top bar with clean hamburger menu & live status pills
                        TopActionBar(
                            showLyrics = uiState.showLyrics,
                            hasLyrics = uiState.lyrics != null && uiState.lyrics.lines.isNotEmpty(),
                            showVinylPlatter = uiState.showVinylPlatter,
                            effectiveHapticMode = effectiveHapticMode,
                            isCurrentTrackPreAnalyzed = uiState.isCurrentTrackPreAnalyzed,
                            showTechnicalDetails = uiState.showTechnicalDetails,
                            queueCount = uiState.queueTracks.size,
                            eqState = eqState,
                            crossfadeDurationSec = uiState.crossfadeDurationSec,
                            autoMixEnabled = uiState.autoMixEnabled,
                            transitionStatus = transitionStatus,
                            sleepTimerBadge = sleepTimerBadge,
                            onOpenLibrary = {
                                libraryDestination = LibraryDestination.Root
                                showLibraryScreen = true
                            },
                            onOpenQueue = { showQueueSheet = true },
                            onToggleLyrics = onToggleLyrics,
                            onToggleVinylPlatter = { onToggleVinylPlatter(!uiState.showVinylPlatter) },
                            onOpenEqualizer = { showEqualizerSheet = true },
                            onOpenCrossfade = { showCrossfadeSheet = true },
                            onOpenSleepTimer = { showSleepTimerSheet = true },
                            onOpenHaptics = { showHapticSheet = true },
                            onOpenLabs = { showLabsSheet = true },
                            onOpenChangelog = onOpenChangelog,
                            onOpenAppTour = { showAppTourDialog = true }
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Central hero stage: smoothly slides vertically between Artwork/Vinyl and Lyrics
                        Box(
                            modifier = Modifier
                                .weight(1f)
                                .fillMaxWidth(),
                            contentAlignment = Alignment.Center
                        ) {
                            AnimatedContent(
                                targetState = uiState.showLyrics to uiState.showVinylPlatter,
                                transitionSpec = {
                                    val lyricsChanged = initialState.first != targetState.first
                                    if (lyricsChanged) {
                                        val dir = if (stageSwipeDirection >= 0) 1 else -1
                                        (slideInVertically(tween(260)) { h -> dir * (h / 5) } + fadeIn(tween(220))) togetherWith
                                            (slideOutVertically(tween(210)) { h -> -dir * (h / 5) } + fadeOut(tween(170)))
                                    } else {
                                        fadeIn(tween(240)) togetherWith fadeOut(tween(180))
                                    }
                                },
                                label = "stageCrossfade"
                            ) { (lyricsVisible, vinylEnabled) ->
                                if (lyricsVisible) {
                                    FlacLyricsView(
                                        lyrics = uiState.lyrics,
                                        positionMs = uiState.positionMs,
                                        isFlacTrack = uiState.currentTrack?.isFlac == true,
                                        onSeekToLine = onSeekTo,
                                        showTechnicalDetails = uiState.showTechnicalDetails,
                                        onToggleFullScreen = { onSetLyricsFullScreen(true) },
                                        onSwipeNext = onNext,
                                        onSwipePrevious = onPrevious,
                                        onSwipeToggleArtwork = { dir ->
                                            stageSwipeDirection = dir
                                            onToggleLyrics()
                                        },
                                        modifier = Modifier.fillMaxSize()
                                    )
                                } else if (vinylEnabled) {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        VinylPlatter(
                                            trackKey = uiState.currentTrack?.id,
                                            trackChangeDirection = uiState.trackChangeDirection,
                                            betterVisualsEnabled = uiState.betterVisualsEnabled,
                                            isPlaying = uiState.isPlaying,
                                            speed = uiState.speed,
                                            audioPulse = audioPulse,
                                            artwork = uiState.artwork,
                                            hasTrack = uiState.currentTrack != null,
                                            onScrubStart = onPlatterScrubStart,
                                            onScrubDeltaDegrees = onPlatterScrubDelta,
                                            onScrubEnd = onPlatterScrubEnd,
                                            onBrakeChanged = onPlatterBrakeChanged,
                                            modifier = Modifier
                                                .sizeIn(maxWidth = 310.dp, maxHeight = 310.dp)
                                                .fillMaxSize(0.92f)
                                        )
                                    }
                                } else {
                                    Box(
                                        modifier = Modifier.fillMaxSize(),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        TrackArtworkCard(
                                            trackId = uiState.currentTrack?.id,
                                            trackChangeDirection = uiState.trackChangeDirection,
                                            betterVisualsEnabled = uiState.betterVisualsEnabled,
                                            artwork = uiState.artwork,
                                            title = uiState.currentTrack?.title ?: "No Track Selected",
                                            isPlaying = uiState.isPlaying,
                                            audioPulse = audioPulse,
                                            onSwipeNext = onNext,
                                            onSwipePrevious = onPrevious,
                                            onSwipeToggleLyrics = { dir ->
                                                stageSwipeDirection = dir
                                                onToggleLyrics()
                                            },
                                            modifier = Modifier
                                                .sizeIn(maxWidth = 310.dp, maxHeight = 310.dp)
                                                .fillMaxSize(0.92f)
                                        )
                                    }
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(14.dp))

                        // Track title, clickable Artist(s) & Album links, and quality pill
                        TrackMetadataBlock(
                            track = uiState.currentTrack,
                            showTechnicalDetails = uiState.showTechnicalDetails,
                            showVinylPlatter = uiState.showVinylPlatter,
                            onOpenLibrary = {
                                libraryDestination = LibraryDestination.Root
                                showLibraryScreen = true
                            },
                            onOpenFilePicker = onOpenFilePicker,
                            onArtistClick = openArtistInLibrary,
                            onAlbumClick = openAlbumInLibrary
                        )

                        Spacer(modifier = Modifier.height(8.dp))

                        // Expressive Material You wavy playback scrubber
                        WavyPlaybackBar(
                            positionMs = uiState.positionMs,
                            durationMs = uiState.durationMs,
                            isPlaying = uiState.isPlaying,
                            speed = uiState.speed,
                            audioPulse = audioPulse,
                            enabled = uiState.currentTrack != null && uiState.durationMs > 0L,
                            onSeekTo = onSeekTo
                        )

                        Spacer(modifier = Modifier.height(6.dp))

                        // Morphing Material You transport row
                        TransportControls(
                            isPlaying = uiState.isPlaying,
                            shuffleEnabled = uiState.shuffleEnabled,
                            enabled = uiState.currentTrack != null,
                            onToggleShuffle = onToggleShuffle,
                            onPrevious = onPrevious,
                            onPlayPause = onPlayPause,
                            onNext = onNext,
                            onOpenLibrary = {
                                libraryDestination = LibraryDestination.Root
                                showLibraryScreen = true
                            }
                        )

                        Spacer(modifier = Modifier.height(14.dp))

                        // Speed + linked pitch deck
                        VinylSpeedDeck(
                            speed = uiState.speed,
                            motorInertiaEnabled = uiState.motorInertiaEnabled,
                            showTechnicalDetails = uiState.showTechnicalDetails,
                            onSpeedChanged = onSpeedChanged,
                            onQuartzLockSnapped = onQuartzLockSnapped,
                            onToggleMotorInertia = onToggleMotorInertia
                        )
                    }
                }
            }
        }

        // Full-Screen Immersive Lyrics Overlay
        AnimatedVisibility(
            visible = uiState.isLyricsFullScreen && !showLibraryScreen,
            enter = slideInVertically(tween(260)) { it / 6 } + fadeIn(tween(220)),
            exit = slideOutVertically(tween(220)) { it / 6 } + fadeOut(tween(180))
        ) {
            FullScreenLyricsOverlay(
                track = uiState.currentTrack,
                lyrics = uiState.lyrics,
                positionMs = uiState.positionMs,
                durationMs = uiState.durationMs,
                isPlaying = uiState.isPlaying,
                speed = uiState.speed,
                audioPulse = audioPulse,
                showTechnicalDetails = uiState.showTechnicalDetails,
                onSeekTo = onSeekTo,
                onPrevious = onPrevious,
                onPlayPause = onPlayPause,
                onNext = onNext,
                onExitFullScreen = { onSetLyricsFullScreen(false) }
            )
        }
    }

    if (showEqualizerSheet) {
        EqualizerSheet(
            eqState = eqState,
            onToggleEnabled = onToggleEqEnabled,
            onSelectPreset = onSelectEqPreset,
            onBandLevelChanged = onEqBandLevelChanged,
            onBassBoostChanged = onEqBassBoostChanged,
            onResetFlat = onResetEqFlat,
            onDismiss = { showEqualizerSheet = false }
        )
    }

    if (showSleepTimerSheet) {
        SleepTimerSheet(
            remainingMs = uiState.sleepTimerRemainingMs,
            stopAtEndOfTrack = uiState.sleepTimerEndOfTrack,
            onSetDurationMinutes = onSetSleepTimerMinutes,
            onSetEndOfTrack = onSetSleepTimerEndOfTrack,
            onCancelTimer = onCancelSleepTimer,
            onDismiss = { showSleepTimerSheet = false }
        )
    }

    if (showQueueSheet) {
        QueueSheet(
            queueTracks = uiState.queueTracks,
            currentIndex = uiState.currentQueueIndex,
            onJumpToIndex = onJumpToQueueIndex,
            onRemoveAtIndex = onRemoveFromQueueAt,
            onClearUpcoming = onClearUpcomingQueue,
            onDismiss = { showQueueSheet = false }
        )
    }

    if (showHapticSheet) {
        HapticSettingsSheet(
            settings = hapticSettings,
            capabilities = hapticCapabilities,
            effectiveMode = effectiveHapticMode,
            isCurrentTrackPreAnalyzed = uiState.isCurrentTrackPreAnalyzed,
            showTechnicalDetails = uiState.showTechnicalDetails,
            onSelectMotorMode = onSelectHapticMode,
            onToggleMediaHaptics = onToggleMediaHaptics,
            onToggleToneAdaptiveHaptics = onToggleToneAdaptiveHaptics,
            onTogglePlatterHaptics = onTogglePlatterHaptics,
            onIntensityChanged = onHapticIntensityChanged,
            onSensitivityChanged = onHapticSensitivityChanged,
            onTestPulse = onTestHapticPulse,
            onOpenLabs = { showLabsSheet = true },
            onDismiss = { showHapticSheet = false }
        )
    }

    if (showCrossfadeSheet) {
        CrossfadeSheet(
            crossfadeDurationSec = uiState.crossfadeDurationSec,
            autoMixEnabled = uiState.autoMixEnabled,
            transitionStatus = transitionStatus,
            onCrossfadeDurationChanged = onSetCrossfadeDurationSec,
            onToggleAutoMix = onToggleAutoMix,
            onDismiss = { showCrossfadeSheet = false }
        )
    }

    if (showLabsSheet) {
        LabsSheet(
            crossfadeDurationSec = uiState.crossfadeDurationSec,
            autoMixEnabled = uiState.autoMixEnabled,
            betterVisualsEnabled = uiState.betterVisualsEnabled,
            showTechnicalDetails = uiState.showTechnicalDetails,
            preAnalyzeHapticsEnabled = uiState.preAnalyzeHapticsEnabled,
            preAnalysisStatus = uiState.preAnalysisStatus,
            deviceReport = uiState.deviceReport,
            hideCompatibilityWarningPermanently = uiState.hideCompatibilityWarningPermanently,
            onCrossfadeDurationChanged = onSetCrossfadeDurationSec,
            onToggleAutoMix = onToggleAutoMix,
            onToggleBetterVisuals = onToggleBetterVisuals,
            onToggleShowTechnicalDetails = onToggleShowTechnicalDetails,
            onEnablePreAnalysis = onEnablePreAnalysis,
            onOptOutPreAnalysis = onOptOutPreAnalysis,
            onRunPreAnalysisNow = onRunPreAnalysisNow,
            onCancelPreAnalysis = onCancelPreAnalysis,
            onDeletePreAnalyzedData = onDeletePreAnalyzedData,
            onResetCompatibilityWarning = onResetCompatibilityWarning,
            onDismiss = { showLabsSheet = false }
        )
    }

    if (showAppTourDialog) {
        AppTourDialog(
            onDismiss = { showAppTourDialog = false }
        )
    }
}

@Composable
private fun TopActionBar(
    showLyrics: Boolean,
    hasLyrics: Boolean,
    showVinylPlatter: Boolean,
    effectiveHapticMode: HapticMotorMode,
    isCurrentTrackPreAnalyzed: Boolean,
    showTechnicalDetails: Boolean,
    queueCount: Int,
    eqState: EqState,
    crossfadeDurationSec: Int,
    autoMixEnabled: Boolean,
    transitionStatus: TransitionStatus,
    sleepTimerBadge: String?,
    onOpenLibrary: () -> Unit,
    onOpenQueue: () -> Unit,
    onToggleLyrics: () -> Unit,
    onToggleVinylPlatter: () -> Unit,
    onOpenEqualizer: () -> Unit,
    onOpenCrossfade: () -> Unit,
    onOpenSleepTimer: () -> Unit,
    onOpenHaptics: () -> Unit,
    onOpenLabs: () -> Unit,
    onOpenChangelog: () -> Unit,
    onOpenAppTour: () -> Unit
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.weight(1f, fill = false)
        ) {
            Text(
                text = "Hummer",
                style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            if (transitionStatus.isMixing) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenCrossfade)
                ) {
                    Text(
                        text = transitionStatus.label ?: "Mixing",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            } else if (effectiveHapticMode != HapticMotorMode.OFF) {
                Spacer(modifier = Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh
                ) {
                    Text(
                        text = if (showTechnicalDetails) {
                            buildString {
                                append(if (effectiveHapticMode == HapticMotorMode.LRA_HD) "LRA" else "ERM")
                                if (isCurrentTrackPreAnalyzed) append(" · PRE")
                            }
                        } else {
                            if (effectiveHapticMode == HapticMotorMode.LRA_HD) "HD Feel" else "Feel"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp)
                    )
                }
            }
            if (sleepTimerBadge != null) {
                Spacer(modifier = Modifier.width(6.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = MaterialTheme.colorScheme.tertiaryContainer,
                    modifier = Modifier
                        .clip(RoundedCornerShape(999.dp))
                        .clickable(onClick = onOpenSleepTimer)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Bedtime,
                            contentDescription = "Sleep timer active",
                            tint = MaterialTheme.colorScheme.onTertiaryContainer,
                            modifier = Modifier.size(12.dp)
                        )
                        Spacer(modifier = Modifier.width(4.dp))
                        Text(
                            text = sleepTimerBadge,
                            style = MaterialTheme.typography.labelSmall.copy(
                                fontWeight = FontWeight.SemiBold,
                                fontFeatureSettings = "tnum"
                            ),
                            color = MaterialTheme.colorScheme.onTertiaryContainer
                        )
                    }
                }
            }
        }

        PlayerHamburgerMenu(
            showLyrics = showLyrics,
            hasLyrics = hasLyrics,
            showVinylPlatter = showVinylPlatter,
            isLandscapeDeck = false,
            effectiveHapticMode = effectiveHapticMode,
            isCurrentTrackPreAnalyzed = isCurrentTrackPreAnalyzed,
            showTechnicalDetails = showTechnicalDetails,
            queueCount = queueCount,
            eqEnabled = eqState.enabled,
            eqPresetName = eqState.presetName,
            crossfadeDurationSec = crossfadeDurationSec,
            autoMixEnabled = autoMixEnabled,
            sleepTimerBadge = sleepTimerBadge,
            onOpenLibrary = onOpenLibrary,
            onOpenQueue = onOpenQueue,
            onToggleLyrics = onToggleLyrics,
            onToggleVinylPlatter = onToggleVinylPlatter,
            onOpenEqualizer = onOpenEqualizer,
            onOpenCrossfade = onOpenCrossfade,
            onOpenSleepTimer = onOpenSleepTimer,
            onOpenHaptics = onOpenHaptics,
            onOpenLabs = onOpenLabs,
            onOpenChangelog = onOpenChangelog,
            onOpenAppTour = onOpenAppTour
        )
    }
}

@Composable
private fun TrackMetadataBlock(
    track: AudioTrack?,
    showTechnicalDetails: Boolean,
    showVinylPlatter: Boolean,
    onOpenLibrary: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onArtistClick: (String) -> Unit,
    onAlbumClick: (String) -> Unit
) {
    if (track == null) {
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = if (showVinylPlatter) "No record on platter" else "No song selected",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                TextButton(
                    onClick = onOpenFilePicker,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderOpen,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(if (showTechnicalDetails) "Open FLAC" else "Open File")
                }
                TextButton(
                    onClick = onOpenLibrary,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.LibraryMusic,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Browse Library")
                }
            }
        }
        return
    }

    AnimatedContent(
        targetState = track,
        transitionSpec = { fadeIn(tween(220)) togetherWith fadeOut(tween(150)) },
        label = "trackMetaCrossfade",
        modifier = Modifier.fillMaxWidth()
    ) { activeTrack ->
        val parsedArtists = remember(activeTrack.artist) { ArtistParser.extract(activeTrack.artist) }
        val isLosslessHighlight = activeTrack.isFlac || activeTrack.qualityTier.isLosslessTier
        Column(
            modifier = Modifier.fillMaxWidth(),
            horizontalAlignment = Alignment.Start
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = activeTrack.title,
                    style = MaterialTheme.typography.headlineSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(10.dp))
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = if (isLosslessHighlight) {
                        MaterialTheme.colorScheme.primaryContainer
                    } else {
                        MaterialTheme.colorScheme.surfaceContainerHigh
                    }
                ) {
                    Text(
                        text = activeTrack.displayQualityBadge(showTechnicalDetails),
                        style = MaterialTheme.typography.labelSmall.copy(
                            fontWeight = FontWeight.SemiBold,
                            fontFeatureSettings = "tnum"
                        ),
                        color = if (isLosslessHighlight) {
                            MaterialTheme.colorScheme.onPrimaryContainer
                        } else {
                            MaterialTheme.colorScheme.onSurfaceVariant
                        },
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
            }

            Spacer(modifier = Modifier.height(6.dp))

            // Clickable Artist(s) & Album chips that jump directly to that Artist or Album in Library
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .horizontalScroll(rememberScrollState()),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                parsedArtists.allArtists.forEachIndexed { idx, artistName ->
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = if (idx == 0) {
                            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.72f)
                        } else {
                            MaterialTheme.colorScheme.tertiaryContainer.copy(alpha = 0.72f)
                        },
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onArtistClick(artistName) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Person,
                                contentDescription = null,
                                tint = if (idx == 0) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = artistName,
                                style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.Medium),
                                color = if (idx == 0) {
                                    MaterialTheme.colorScheme.onSecondaryContainer
                                } else {
                                    MaterialTheme.colorScheme.onTertiaryContainer
                                },
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (activeTrack.album.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .clickable { onAlbumClick(activeTrack.album) }
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Album,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(13.dp)
                            )
                            Spacer(modifier = Modifier.width(4.dp))
                            Text(
                                text = activeTrack.album,
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TransportControls(
    isPlaying: Boolean,
    shuffleEnabled: Boolean,
    enabled: Boolean,
    onToggleShuffle: () -> Unit,
    onPrevious: () -> Unit,
    onPlayPause: () -> Unit,
    onNext: () -> Unit,
    onOpenLibrary: () -> Unit
) {
    val playCornerRadius by animateDpAsState(
        targetValue = if (isPlaying) 20.dp else 34.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "playButtonMorph"
    )
    val playWidth by animateDpAsState(
        targetValue = if (isPlaying) 74.dp else 64.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMediumLow
        ),
        label = "playButtonWidth"
    )
    val shuffleCorner by animateDpAsState(
        targetValue = if (shuffleEnabled) 14.dp else 22.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "shuffleCorner"
    )

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceEvenly
    ) {
        FilledTonalIconToggleButton(
            checked = shuffleEnabled,
            onCheckedChange = { onToggleShuffle() },
            shape = RoundedCornerShape(shuffleCorner),
            colors = IconButtonDefaults.filledTonalIconToggleButtonColors(
                containerColor = MaterialTheme.colorScheme.background,
                checkedContainerColor = MaterialTheme.colorScheme.secondaryContainer,
                checkedContentColor = MaterialTheme.colorScheme.onSecondaryContainer
            ),
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = if (shuffleEnabled) "Shuffle on" else "Shuffle off",
                modifier = Modifier.size(21.dp)
            )
        }

        IconButton(
            onClick = onPrevious,
            enabled = enabled,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipPrevious,
                contentDescription = "Previous track",
                modifier = Modifier.size(30.dp)
            )
        }

        FilledIconButton(
            onClick = onPlayPause,
            enabled = enabled,
            shape = RoundedCornerShape(playCornerRadius),
            colors = IconButtonDefaults.filledIconButtonColors(
                containerColor = MaterialTheme.colorScheme.primary,
                contentColor = MaterialTheme.colorScheme.onPrimary
            ),
            modifier = Modifier
                .width(playWidth)
                .height(64.dp)
        ) {
            AnimatedContent(
                targetState = isPlaying,
                transitionSpec = {
                    (scaleIn(spring(stiffness = Spring.StiffnessMedium)) + fadeIn(tween(150))) togetherWith
                        (scaleOut(tween(120)) + fadeOut(tween(120)))
                },
                label = "playPauseIcon"
            ) { playing ->
                Icon(
                    imageVector = if (playing) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (playing) "Pause" else "Play",
                    modifier = Modifier.size(32.dp)
                )
            }
        }

        IconButton(
            onClick = onNext,
            enabled = enabled,
            modifier = Modifier.size(48.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.SkipNext,
                contentDescription = "Next track",
                modifier = Modifier.size(30.dp)
            )
        }

        IconButton(
            onClick = onOpenLibrary,
            modifier = Modifier.size(44.dp)
        ) {
            Icon(
                imageVector = Icons.Rounded.LibraryMusic,
                contentDescription = "Library and playlists",
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.78f),
                modifier = Modifier.size(22.dp)
            )
        }
    }
}

private val PreviewTrack = AudioTrack(
    id = "preview-1",
    uriString = "content://preview/1",
    title = "Midnight Analog Drift",
    artist = "K. Takahashi feat. M. Sato",
    album = "Late Pressings",
    durationMs = 248_000L,
    mimeType = "audio/flac",
    displayName = "midnight_analog_drift.flac",
    isFlac = true,
    sampleRateHz = 96_000,
    bitDepth = 24,
    channels = 2
)

private val PreviewCapabilities = HapticHardwareCapabilities(
    hasVibrator = true,
    hasAmplitudeControl = true,
    supportsLraPrimitives = true,
    supportsThudPrimitive = true,
    supportsRampPrimitives = true,
    recommendedMode = HapticMotorMode.LRA_HD,
    summaryLabel = "HD LRA Motor · Full Tone Primitives & Amplitude"
)

@Preview(name = "Hummer Light", showSystemUi = true)
@Composable
private fun PlayerScreenLightPreview() {
    MyApplicationTheme(darkTheme = false, dynamicColor = false) {
        PlayerScreen(
            uiState = PlayerUiState(
                hasCompletedSetup = true,
                tracks = listOf(PreviewTrack),
                currentTrack = PreviewTrack,
                isPlaying = true,
                shuffleEnabled = true,
                positionMs = 84_000L,
                durationMs = 248_000L,
                speed = 1.06f,
                hasAudioPermission = true
            ),
            audioPulse = 0.42f,
            toneMetrics = AudioToneMetrics(bassEnergy = 0.55f, midEnergy = 0.42f, highEnergy = 0.25f),
            hapticSettings = HapticSettings(),
            hapticCapabilities = PreviewCapabilities,
            effectiveHapticMode = HapticMotorMode.LRA_HD,
            onPlayPause = {},
            onPrevious = {},
            onNext = {},
            onToggleShuffle = {},
            onSeekTo = {},
            onSpeedChanged = {},
            onQuartzLockSnapped = {},
            onToggleMotorInertia = {},
            onToggleLyrics = {},
            onPlatterScrubStart = {},
            onPlatterScrubDelta = {},
            onPlatterScrubEnd = {},
            onPlatterBrakeChanged = {},
            onSelectTrack = { _, _ -> },
            onShufflePlay = {},
            onSearchQueryChanged = {},
            onSelectSortOption = {},
            onToggleSortDirection = {},
            onChangeMusicFolder = {},
            onUseEntireDeviceLibrary = {},
            onToggleScanSubfolders = {},
            onOpenFilePicker = {},
            onRequestPermission = {},
            onRescanLibrary = {},
            onCreatePlaylist = { _, _ -> },
            onRenamePlaylist = { _, _ -> },
            onDeletePlaylist = {},
            onAddTrackToPlaylist = { _, _ -> },
            onRemoveTrackFromPlaylist = { _, _ -> },
            onSelectHapticMode = {},
            onToggleMediaHaptics = {},
            onToggleToneAdaptiveHaptics = {},
            onTogglePlatterHaptics = {},
            onHapticIntensityChanged = {},
            onHapticSensitivityChanged = {},
            onTestHapticPulse = {},
            onToggleBetterVisuals = {},
            onEnablePreAnalysis = {},
            onOptOutPreAnalysis = {},
            onRunPreAnalysisNow = {},
            onCancelPreAnalysis = {},
            onDeletePreAnalyzedData = {},
            onResetCompatibilityWarning = {}
        )
    }
}

@Preview(
    name = "Walkman Landscape",
    device = "spec:width=891dp,height=411dp,orientation=landscape",
    showSystemUi = true
)
@Composable
private fun PlayerScreenWalkmanPreview() {
    MyApplicationTheme(darkTheme = true, dynamicColor = false) {
        PlayerScreen(
            uiState = PlayerUiState(
                hasCompletedSetup = true,
                tracks = listOf(PreviewTrack),
                currentTrack = PreviewTrack,
                lyrics = TrackLyrics(
                    lines = listOf(
                        LyricLine(12_000L, "Needle drops into the quiet room"),
                        LyricLine(24_000L, "Warm tape hiss beneath the glass")
                    ),
                    isSynced = true,
                    sourceTag = "LYRICS"
                ),
                isPlaying = true,
                positionMs = 92_000L,
                durationMs = 248_000L,
                speed = 1.00f,
                hasAudioPermission = true
            ),
            audioPulse = 0.55f,
            toneMetrics = AudioToneMetrics(bassEnergy = 0.72f, midEnergy = 0.58f, highEnergy = 0.35f),
            hapticSettings = HapticSettings(),
            hapticCapabilities = PreviewCapabilities,
            effectiveHapticMode = HapticMotorMode.LRA_HD,
            onPlayPause = {},
            onPrevious = {},
            onNext = {},
            onToggleShuffle = {},
            onSeekTo = {},
            onSpeedChanged = {},
            onQuartzLockSnapped = {},
            onToggleMotorInertia = {},
            onToggleLyrics = {},
            onPlatterScrubStart = {},
            onPlatterScrubDelta = {},
            onPlatterScrubEnd = {},
            onPlatterBrakeChanged = {},
            onSelectTrack = { _, _ -> },
            onShufflePlay = {},
            onSearchQueryChanged = {},
            onSelectSortOption = {},
            onToggleSortDirection = {},
            onChangeMusicFolder = {},
            onUseEntireDeviceLibrary = {},
            onToggleScanSubfolders = {},
            onOpenFilePicker = {},
            onRequestPermission = {},
            onRescanLibrary = {},
            onCreatePlaylist = { _, _ -> },
            onRenamePlaylist = { _, _ -> },
            onDeletePlaylist = {},
            onAddTrackToPlaylist = { _, _ -> },
            onRemoveTrackFromPlaylist = { _, _ -> },
            onSelectHapticMode = {},
            onToggleMediaHaptics = {},
            onToggleToneAdaptiveHaptics = {},
            onTogglePlatterHaptics = {},
            onHapticIntensityChanged = {},
            onHapticSensitivityChanged = {},
            onTestHapticPulse = {},
            onToggleBetterVisuals = {},
            onEnablePreAnalysis = {},
            onOptOutPreAnalysis = {},
            onRunPreAnalysisNow = {},
            onCancelPreAnalysis = {},
            onDeletePreAnalyzedData = {},
            onResetCompatibilityWarning = {}
        )
    }
}
