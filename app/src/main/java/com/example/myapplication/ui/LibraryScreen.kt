package com.example.myapplication.ui

import android.content.Context
import androidx.activity.compose.BackHandler
import androidx.compose.ui.platform.LocalContext
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.automirrored.rounded.PlaylistAdd
import androidx.compose.material.icons.automirrored.rounded.PlaylistPlay
import androidx.compose.material.icons.automirrored.rounded.QueueMusic
import androidx.compose.material.icons.automirrored.rounded.Sort
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Album
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.ArrowUpward
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderOpen
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Groups
import androidx.compose.material.icons.rounded.Link
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.MusicNote
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.Person
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.QueuePlayNext
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shuffle
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.ArtistParser
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.Playlist
import com.example.myapplication.data.TrackSortOption
import com.example.myapplication.data.TrackSorting
import com.example.myapplication.ui.components.AlphabetFastScroller
import com.example.myapplication.ui.components.TrackArtworkThumbnail
import com.example.myapplication.ui.components.alphabeticalLetterFor
import com.example.myapplication.ui.components.formatDurationMs
import kotlinx.coroutines.launch

/**
 * Target destination when opening [LibraryScreen] from player metadata links.
 */
sealed interface LibraryDestination {
    data object Root : LibraryDestination
    data class Album(val name: String) : LibraryDestination
    data class Artist(val name: String) : LibraryDestination
}

enum class LibraryTab(
    val label: String,
    val icon: ImageVector
) {
    SONGS("Songs", Icons.Rounded.MusicNote),
    ALBUMS("Albums", Icons.Rounded.Album),
    ARTISTS("Artists", Icons.Rounded.Person),
    PLAYLISTS("Playlists", Icons.AutoMirrored.Rounded.QueueMusic)
}

private enum class ArtistFilter(val label: String) {
    ALL("All"),
    SOLO("Solo"),
    COLLABS("Collabs")
}

private data class AlbumGroup(
    val name: String,
    val artist: String,
    val tracks: List<AudioTrack>,
    val hasFlac: Boolean
)

private data class ArtistGroup(
    val name: String,
    val albumCount: Int,
    val soloTracks: List<AudioTrack>,
    val collabTracks: List<AudioTrack>,
    val tracks: List<AudioTrack>,
    val hasFlac: Boolean
)

/**
 * Dedicated full-screen Library view with icon-driven switching between
 * Songs, Albums, Artists (with Solo vs Collaboration differentiation), and Playlists,
 * plus folder controls, queue actions, deep-link routing, and mini-player bar.
 */
private val TrackRowShape = RoundedCornerShape(16.dp)
private val TrackThumbShape = RoundedCornerShape(10.dp)
private val BadgeCollabShape = RoundedCornerShape(7.dp)
private val BadgeFlacShape = RoundedCornerShape(8.dp)
private val AlbumCardShape = RoundedCornerShape(22.dp)
private val AlbumArtShape = RoundedCornerShape(16.dp)
private val ArtistCardShape = RoundedCornerShape(20.dp)
private val ArtistTagShape = RoundedCornerShape(6.dp)
private val PlaylistCardShape = RoundedCornerShape(18.dp)

@Composable
fun LibraryScreen(
    tracks: List<AudioTrack>,
    playlists: List<Playlist>,
    likedTrackIds: List<String> = emptyList(),
    coupledSongs: Map<String, String> = emptyMap(),
    currentTrack: AudioTrack?,
    isPlaying: Boolean,
    musicFolderName: String?,
    scanSubfolders: Boolean,
    sortOption: TrackSortOption,
    sortAscending: Boolean,
    searchQuery: String,
    hasAudioPermission: Boolean,
    isScanning: Boolean,
    initialDestination: LibraryDestination = LibraryDestination.Root,
    onConsumedInitialDestination: () -> Unit = {},
    onBack: () -> Unit,
    onPlayPause: () -> Unit,
    onSelectTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onPlayNext: (AudioTrack) -> Unit = {},
    onAddToQueue: (AudioTrack) -> Unit = {},
    onOpenQueue: () -> Unit = {},
    onShufflePlay: (List<AudioTrack>) -> Unit,
    onSearchQueryChanged: (String) -> Unit,
    onSelectSortOption: (TrackSortOption) -> Unit,
    onToggleSortDirection: () -> Unit,
    onChangeMusicFolder: () -> Unit,
    onUseEntireDeviceLibrary: () -> Unit,
    onToggleScanSubfolders: (Boolean) -> Unit,
    onRequestPermission: () -> Unit,
    onOpenFilePicker: () -> Unit,
    onRescan: () -> Unit,
    onCreatePlaylist: (name: String, initialTrackId: String?) -> Unit,
    onRenamePlaylist: (playlistId: String, newName: String) -> Unit,
    onDeletePlaylist: (playlistId: String) -> Unit,
    onAddTrackToPlaylist: (playlistId: String, trackId: String) -> Unit,
    onRemoveTrackFromPlaylist: (playlistId: String, trackId: String) -> Unit,
    onToggleLikeTrack: (trackId: String) -> Unit = {},
    onOpenCoupledSongs: (AudioTrack?) -> Unit = {},
    embeddedInTablet: Boolean = false,
    externalTab: LibraryTab? = null,
    externalTabResetKey: Int = 0,
    onExternalTabChanged: ((LibraryTab) -> Unit)? = null
) {
    var selectedTab by rememberSaveable { mutableStateOf(externalTab ?: LibraryTab.SONGS) }
    var flacOnly by rememberSaveable { mutableStateOf(false) }
    var likedOnly by rememberSaveable { mutableStateOf(false) }
    var artistFilter by rememberSaveable { mutableStateOf(ArtistFilter.ALL) }
    var showSortMenu by remember { mutableStateOf(false) }
    var showFolderControls by rememberSaveable { mutableStateOf(false) }

    // Detail drill-down states
    var openedAlbumName by rememberSaveable { mutableStateOf<String?>(null) }
    var openedArtistName by rememberSaveable { mutableStateOf<String?>(null) }
    var openedPlaylistId by rememberSaveable { mutableStateOf<String?>(null) }
    var openedLikedSongs by rememberSaveable { mutableStateOf(false) }

    LaunchedEffect(externalTab, externalTabResetKey) {
        if (externalTab != null) {
            selectedTab = externalTab
            if (initialDestination == LibraryDestination.Root) {
                openedAlbumName = null
                openedArtistName = null
                openedPlaylistId = null
                openedLikedSongs = false
            }
        }
    }

    val closeLibraryAfterPlay: () -> Unit = {
        if (!embeddedInTablet) {
            onBack()
        }
    }

    // Playlist dialog states
    var trackForPlaylistPicker by remember { mutableStateOf<AudioTrack?>(null) }
    var showCreatePlaylistDialog by remember { mutableStateOf(false) }
    var playlistToRename by remember { mutableStateOf<Playlist?>(null) }
    var playlistForAddingTracks by remember { mutableStateOf<Playlist?>(null) }

    val context = LocalContext.current

    val likedSet = remember(likedTrackIds) { likedTrackIds.toSet() }
    val tracksById = remember(tracks) { tracks.associateBy { it.id } }
    val likedTracks = remember(likedTrackIds, tracksById) {
        likedTrackIds.mapNotNull { tracksById[it] }
    }

    val filteredTracks = remember(tracks, flacOnly, likedOnly, likedSet, searchQuery) {
        val afterFlac = if (flacOnly) tracks.filter { it.isFlac } else tracks
        val afterLiked = if (likedOnly) afterFlac.filter { it.id in likedSet } else afterFlac
        TrackSorting.filterByQuery(afterLiked, searchQuery)
    }

    // Lazily group Albums & Artists only when those tabs (or deep-link details) are active so
    // opening the Library or typing in Search on the Songs tab does zero extra grouping work.
    val needAlbumGroups = selectedTab == LibraryTab.ALBUMS || openedAlbumName != null
    val albumGroups = remember(filteredTracks, needAlbumGroups) {
        if (!needAlbumGroups) {
            emptyList()
        } else {
            filteredTracks
                .groupBy { it.album.ifBlank { "Unknown Album" } }
                .map { (albumName, albumTracks) ->
                    val orderedTracks = TrackSorting.sortAlbumTracks(albumTracks)
                    val primaryArtist = orderedTracks.groupingBy { ArtistParser.extract(it.artist).primaryArtist }
                        .eachCount()
                        .maxByOrNull { it.value }?.key ?: "Unknown Artist"
                    AlbumGroup(
                        name = albumName,
                        artist = primaryArtist,
                        tracks = orderedTracks,
                        hasFlac = orderedTracks.any { it.isFlac }
                    )
                }
                .sortedBy { it.name.lowercase() }
        }
    }

    // Parse collaborations so each individual artist gets credited under their canonical name
    // instead of creating brand-new duplicate "Artist A feat. Artist B" entries.
    val needArtistGroups = selectedTab == LibraryTab.ARTISTS || openedArtistName != null
    val allArtistGroups = remember(filteredTracks, needArtistGroups) {
        if (!needArtistGroups) {
            emptyList()
        } else {
            val canonicalNames = linkedMapOf<String, String>()
            val soloMap = linkedMapOf<String, MutableList<AudioTrack>>()
            val collabMap = linkedMapOf<String, MutableList<AudioTrack>>()

            for (i in filteredTracks.indices) {
                val track = filteredTracks[i]
                val parsed = ArtistParser.extract(track.artist)
                for (j in parsed.allArtists.indices) {
                    val artistName = parsed.allArtists[j]
                    val key = artistName.lowercase()
                    canonicalNames.putIfAbsent(key, artistName)
                    if (parsed.isCollaboration) {
                        collabMap.getOrPut(key) { mutableListOf() }.add(track)
                    } else {
                        soloMap.getOrPut(key) { mutableListOf() }.add(track)
                    }
                }
            }

            canonicalNames.map { (key, displayName) ->
                val solo = soloMap[key]?.distinctBy { it.id }.orEmpty()
                val collab = collabMap[key]?.distinctBy { it.id }.orEmpty()
                val combined = (solo + collab).distinctBy { it.id }
                ArtistGroup(
                    name = displayName,
                    albumCount = combined.map { it.album.ifBlank { "Unknown Album" } }.distinct().size,
                    soloTracks = solo,
                    collabTracks = collab,
                    tracks = combined,
                    hasFlac = combined.any { it.isFlac }
                )
            }.sortedBy { it.name.lowercase() }
        }
    }

    val soloArtistCount = remember(allArtistGroups) { allArtistGroups.count { it.soloTracks.isNotEmpty() } }
    val collabArtistCount = remember(allArtistGroups) { allArtistGroups.count { it.collabTracks.isNotEmpty() } }

    val visibleArtistGroups = remember(allArtistGroups, artistFilter) {
        when (artistFilter) {
            ArtistFilter.ALL -> allArtistGroups
            ArtistFilter.SOLO -> allArtistGroups.filter { it.soloTracks.isNotEmpty() }
            ArtistFilter.COLLABS -> allArtistGroups.filter { it.collabTracks.isNotEmpty() }
        }
    }

    // Handle deep links from PlayerScreen (click Artist / click Album)
    LaunchedEffect(initialDestination, tracks) {
        when (initialDestination) {
            is LibraryDestination.Album -> {
                if (searchQuery.isNotEmpty()) onSearchQueryChanged("")
                flacOnly = false
                selectedTab = LibraryTab.ALBUMS
                onExternalTabChanged?.invoke(LibraryTab.ALBUMS)
                val matched = tracks
                    .map { it.album.ifBlank { "Unknown Album" } }
                    .firstOrNull { it.equals(initialDestination.name, ignoreCase = true) }
                    ?: initialDestination.name
                openedAlbumName = matched
                openedArtistName = null
                openedPlaylistId = null
                onConsumedInitialDestination()
            }

            is LibraryDestination.Artist -> {
                if (searchQuery.isNotEmpty()) onSearchQueryChanged("")
                flacOnly = false
                artistFilter = ArtistFilter.ALL
                selectedTab = LibraryTab.ARTISTS
                onExternalTabChanged?.invoke(LibraryTab.ARTISTS)
                val targetName = ArtistParser.extract(initialDestination.name).primaryArtist
                openedArtistName = targetName
                openedAlbumName = null
                openedPlaylistId = null
                onConsumedInitialDestination()
            }

            LibraryDestination.Root -> Unit
        }
    }

    BackHandler {
        when {
            openedAlbumName != null -> openedAlbumName = null
            openedArtistName != null -> openedArtistName = null
            openedPlaylistId != null -> openedPlaylistId = null
            openedLikedSongs -> openedLikedSongs = false
            else -> onBack()
        }
    }

    val openedAlbum = remember(albumGroups, openedAlbumName) {
        openedAlbumName?.let { name -> albumGroups.firstOrNull { it.name.equals(name, ignoreCase = true) } }
    }
    val openedArtist = remember(allArtistGroups, openedArtistName) {
        openedArtistName?.let { name -> allArtistGroups.firstOrNull { it.name.equals(name, ignoreCase = true) } }
    }
    val openedPlaylist = remember(playlists, openedPlaylistId) {
        openedPlaylistId?.let { id -> playlists.firstOrNull { it.id == id } }
    }

    val navigateToArtist: (String) -> Unit = { artistName ->
        if (searchQuery.isNotEmpty()) onSearchQueryChanged("")
        artistFilter = ArtistFilter.ALL
        selectedTab = LibraryTab.ARTISTS
        onExternalTabChanged?.invoke(LibraryTab.ARTISTS)
        openedAlbumName = null
        openedPlaylistId = null
        openedArtistName = artistName
    }
    val navigateToAlbum: (String) -> Unit = { albumName ->
        if (searchQuery.isNotEmpty()) onSearchQueryChanged("")
        selectedTab = LibraryTab.ALBUMS
        onExternalTabChanged?.invoke(LibraryTab.ALBUMS)
        openedArtistName = null
        openedPlaylistId = null
        openedAlbumName = albumName
    }

    Scaffold(
        containerColor = MaterialTheme.colorScheme.background,
        contentWindowInsets = if (embeddedInTablet) WindowInsets(0, 0, 0, 0) else androidx.compose.material3.ScaffoldDefaults.contentWindowInsets,
        bottomBar = {
            if (!embeddedInTablet && currentTrack != null) {
                LibraryMiniPlayerBar(
                    track = currentTrack,
                    isPlaying = isPlaying,
                    context = context,
                    onPlayPause = onPlayPause,
                    onOpenQueue = onOpenQueue,
                    onOpenPlayer = onBack
                )
            }
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .padding(horizontal = if (embeddedInTablet) 24.dp else 18.dp, vertical = if (embeddedInTablet) 14.dp else 8.dp)
        ) {
            // Top bar
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (!embeddedInTablet) {
                        IconButton(onClick = onBack) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to player"
                            )
                        }
                        Spacer(modifier = Modifier.width(2.dp))
                    }
                    Column {
                        Text(
                            text = if (embeddedInTablet) selectedTab.label else "Library",
                            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = musicFolderName ?: "All Device Audio",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            strokeWidth = 2.dp,
                            modifier = Modifier
                                .padding(end = 6.dp)
                                .size(18.dp)
                        )
                    }
                    IconButton(onClick = { showFolderControls = !showFolderControls }) {
                        Icon(
                            imageVector = Icons.Rounded.Folder,
                            contentDescription = "Folder source settings",
                            tint = if (showFolderControls) {
                                MaterialTheme.colorScheme.primary
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            }
                        )
                    }
                    IconButton(onClick = onRescan, enabled = !isScanning) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = "Rescan library"
                        )
                    }
                    FilledTonalButton(
                        onClick = onOpenFilePicker,
                        shape = RoundedCornerShape(14.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.FolderOpen,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(modifier = Modifier.width(5.dp))
                        Text("Open", style = MaterialTheme.typography.labelLarge)
                    }
                }
            }

            // Collapsible folder source bar
            if (showFolderControls) {
                Spacer(modifier = Modifier.height(8.dp))
                LibraryFolderSourceCard(
                    musicFolderName = musicFolderName,
                    scanSubfolders = scanSubfolders,
                    onChangeFolder = onChangeMusicFolder,
                    onUseAllDevice = onUseEntireDeviceLibrary,
                    onToggleSubfolders = onToggleScanSubfolders
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Material You Icon-Driven Category Switcher (hidden on tablet since sidebar drives section switching)
            if (!embeddedInTablet) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    LibraryTab.entries.forEach { tab ->
                        val isSelected = selectedTab == tab
                        val cornerRadius by animateDpAsState(
                            targetValue = if (isSelected) 16.dp else 24.dp,
                            animationSpec = spring(
                                dampingRatio = Spring.DampingRatioMediumBouncy,
                                stiffness = Spring.StiffnessMedium
                            ),
                            label = "tabShape"
                        )
                        val containerColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.primaryContainer
                            } else {
                                MaterialTheme.colorScheme.surfaceContainerLow
                            },
                            animationSpec = tween(220),
                            label = "tabBg"
                        )
                        val contentColor by animateColorAsState(
                            targetValue = if (isSelected) {
                                MaterialTheme.colorScheme.onPrimaryContainer
                            } else {
                                MaterialTheme.colorScheme.onSurfaceVariant
                            },
                            animationSpec = tween(220),
                            label = "tabFg"
                        )

                        Surface(
                            shape = RoundedCornerShape(cornerRadius),
                            color = containerColor,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(cornerRadius))
                                .clickable {
                                    selectedTab = tab
                                    onExternalTabChanged?.invoke(tab)
                                    openedAlbumName = null
                                    openedArtistName = null
                                    openedPlaylistId = null
                                }
                        ) {
                            Column(
                                modifier = Modifier.padding(vertical = 10.dp, horizontal = 4.dp),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.Center
                            ) {
                                Icon(
                                    imageVector = tab.icon,
                                    contentDescription = tab.label,
                                    tint = contentColor,
                                    modifier = Modifier.size(20.dp)
                                )
                                Spacer(modifier = Modifier.height(3.dp))
                                Text(
                                    text = tab.label,
                                    style = MaterialTheme.typography.labelSmall.copy(
                                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium
                                    ),
                                    color = contentColor,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
            }

            // Search bar (for Songs, Albums, Artists)
            if (selectedTab != LibraryTab.PLAYLISTS && openedAlbum == null && openedArtist == null) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = onSearchQueryChanged,
                    placeholder = {
                        Text(
                            text = when (selectedTab) {
                                LibraryTab.SONGS -> "Search songs, artists, albums..."
                                LibraryTab.ALBUMS -> "Filter albums..."
                                LibraryTab.ARTISTS -> "Filter artists..."
                                LibraryTab.PLAYLISTS -> "Search..."
                            },
                            style = MaterialTheme.typography.bodyMedium
                        )
                    },
                    leadingIcon = {
                        Icon(
                            imageVector = Icons.Rounded.Search,
                            contentDescription = null,
                            modifier = Modifier.size(20.dp)
                        )
                    },
                    trailingIcon = {
                        if (searchQuery.isNotEmpty()) {
                            IconButton(onClick = { onSearchQueryChanged("") }) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = "Clear search",
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(18.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        unfocusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        focusedContainerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                        unfocusedBorderColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                        focusedBorderColor = MaterialTheme.colorScheme.primary
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
            }

            if (musicFolderName == null && !hasAudioPermission) {
                LibraryPermissionBanner(onRequestPermission = onRequestPermission)
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Tab Content with smooth Material You crossfade
            AnimatedContent(
                targetState = Triple(
                    selectedTab,
                    openedAlbum?.name ?: openedArtist?.name ?: openedPlaylist?.id ?: if (openedLikedSongs) "__liked__" else null,
                    flacOnly to likedOnly
                ),
                transitionSpec = {
                    fadeIn(tween(200)) togetherWith fadeOut(tween(160))
                },
                label = "libraryTabContent",
                modifier = Modifier.weight(1f)
            ) { (tab, _, _) ->
                when (tab) {
                    LibraryTab.SONGS -> {
                        Column(modifier = Modifier.fillMaxSize()) {
                            // Controls strip: Shuffle, Sort, Direction, FLAC Only
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                FilledTonalButton(
                                    onClick = {
                                        onShufflePlay(filteredTracks)
                                        closeLibraryAfterPlay()
                                    },
                                    enabled = filteredTracks.isNotEmpty(),
                                    shape = RoundedCornerShape(14.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.height(36.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Shuffle,
                                        contentDescription = null,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Shuffle (${filteredTracks.size})", style = MaterialTheme.typography.labelMedium)
                                }

                                Box {
                                    FilterChip(
                                        selected = true,
                                        onClick = { showSortMenu = true },
                                        leadingIcon = {
                                            Icon(
                                                imageVector = Icons.AutoMirrored.Rounded.Sort,
                                                contentDescription = null,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        },
                                        label = { Text(sortOption.label) },
                                        border = null,
                                        shape = RoundedCornerShape(12.dp),
                                        colors = FilterChipDefaults.filterChipColors(
                                            selectedContainerColor = MaterialTheme.colorScheme.surfaceContainerHigh,
                                            selectedLabelColor = MaterialTheme.colorScheme.onSurface,
                                            selectedLeadingIconColor = MaterialTheme.colorScheme.primary
                                        )
                                    )

                                    DropdownMenu(
                                        expanded = showSortMenu,
                                        onDismissRequest = { showSortMenu = false }
                                    ) {
                                        TrackSortOption.entries.forEach { option ->
                                            DropdownMenuItem(
                                                text = { Text(option.label) },
                                                trailingIcon = if (option == sortOption) {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Check,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(18.dp)
                                                        )
                                                    }
                                                } else {
                                                    null
                                                },
                                                onClick = {
                                                    onSelectSortOption(option)
                                                    showSortMenu = false
                                                }
                                            )
                                        }
                                    }
                                }

                                FilterChip(
                                    selected = false,
                                    onClick = onToggleSortDirection,
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (sortAscending) Icons.Rounded.ArrowUpward else Icons.Rounded.ArrowDownward,
                                            contentDescription = if (sortAscending) "Ascending" else "Descending",
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = { Text(if (sortAscending) "Asc" else "Desc") },
                                    border = null,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow
                                    )
                                )

                                FilterChip(
                                    selected = likedOnly,
                                    onClick = { likedOnly = !likedOnly },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (likedOnly) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                            contentDescription = null,
                                            modifier = Modifier.size(15.dp)
                                        )
                                    },
                                    label = { Text("Liked (${likedTracks.size})") },
                                    border = null,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )

                                FilterChip(
                                    selected = flacOnly,
                                    onClick = { flacOnly = !flacOnly },
                                    label = { Text("FLAC Only") },
                                    border = null,
                                    shape = RoundedCornerShape(12.dp),
                                    colors = FilterChipDefaults.filterChipColors(
                                        containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                        selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                    )
                                )
                            }

                            Spacer(modifier = Modifier.height(8.dp))

                            if (filteredTracks.isEmpty()) {
                                LibraryEmptyPlaceholder(
                                    icon = if (likedOnly) Icons.Rounded.FavoriteBorder else Icons.Rounded.MusicNote,
                                    title = when {
                                        searchQuery.isNotBlank() -> "No matching songs"
                                        likedOnly -> "No liked songs yet"
                                        else -> "No songs found"
                                    },
                                    subtitle = when {
                                        likedOnly -> "Tap the heart icon on any song to save it to Liked Songs."
                                        flacOnly -> "Disable FLAC filter or open a folder with FLAC files."
                                        else -> "Pick a music folder or tap Open above."
                                    }
                                )
                            } else {
                                val songsListState = rememberLazyListState()
                                val coroutineScope = rememberCoroutineScope()
                                val hasFastScroll = filteredTracks.size > 1

                                Box(modifier = Modifier.fillMaxSize()) {
                                    LazyColumn(
                                        state = songsListState,
                                        modifier = Modifier.fillMaxSize(),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                        contentPadding = PaddingValues(
                                            end = if (hasFastScroll) 22.dp else 0.dp,
                                            bottom = 12.dp
                                        )
                                    ) {
                                        items(
                                            items = filteredTracks,
                                            key = { it.id },
                                            contentType = { "song_row" }
                                        ) { track ->
                                            LibraryTrackRow(
                                                track = track,
                                                isCurrent = track.id == currentTrack?.id,
                                                isLiked = track.id in likedSet,
                                                isCoupled = track.id in coupledSongs,
                                                context = context,
                                                onClick = {
                                                    onSelectTrack(track, filteredTracks)
                                                    closeLibraryAfterPlay()
                                                },
                                                onToggleLike = { onToggleLikeTrack(track.id) },
                                                onCoupleTrack = { onOpenCoupledSongs(track) },
                                                onPlayNext = { onPlayNext(track) },
                                                onAddToQueue = { onAddToQueue(track) },
                                                onAddToPlaylist = { trackForPlaylistPicker = track },
                                                onGoToArtist = navigateToArtist,
                                                onGoToAlbum = navigateToAlbum
                                            )
                                        }
                                    }

                                    if (hasFastScroll) {
                                        AlphabetFastScroller(
                                            itemCount = filteredTracks.size,
                                            firstVisibleIndexProvider = { songsListState.firstVisibleItemIndex },
                                            letterForIndex = { idx ->
                                                val item = filteredTracks[idx]
                                                val label = when (sortOption) {
                                                    TrackSortOption.ARTIST -> item.artist
                                                    TrackSortOption.ALBUM -> item.album
                                                    else -> item.title
                                                }
                                                alphabeticalLetterFor(label)
                                            },
                                            onScrollToIndex = { idx ->
                                                coroutineScope.launch {
                                                    songsListState.scrollToItem(idx)
                                                }
                                            },
                                            modifier = Modifier.align(Alignment.CenterEnd)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    LibraryTab.ALBUMS -> {
                        if (openedAlbum != null) {
                            GroupDetailView(
                                icon = Icons.Rounded.Album,
                                title = openedAlbum.name,
                                subtitle = "${openedAlbum.artist} · ${openedAlbum.tracks.size} ${if (openedAlbum.tracks.size == 1) "song" else "songs"}",
                                tracks = openedAlbum.tracks,
                                currentTrackId = currentTrack?.id,
                                likedTrackIds = likedSet,
                                coupledSongs = coupledSongs,
                                context = context,
                                isCircularArt = false,
                                onBack = { openedAlbumName = null },
                                onPlayAll = {
                                    if (openedAlbum.tracks.isNotEmpty()) {
                                        onSelectTrack(openedAlbum.tracks.first(), openedAlbum.tracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onShuffle = {
                                    if (openedAlbum.tracks.isNotEmpty()) {
                                        onShufflePlay(openedAlbum.tracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onSelectTrack = { track ->
                                    onSelectTrack(track, openedAlbum.tracks)
                                    closeLibraryAfterPlay()
                                },
                                onToggleLike = onToggleLikeTrack,
                                onCoupleTrack = { onOpenCoupledSongs(it) },
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                onAddToPlaylist = { trackForPlaylistPicker = it },
                                onGoToArtist = navigateToArtist,
                                onGoToAlbum = navigateToAlbum
                            )
                        } else if (albumGroups.isEmpty()) {
                            LibraryEmptyPlaceholder(
                                icon = Icons.Rounded.Album,
                                title = "No albums yet",
                                subtitle = "Scan your music folder to organize albums automatically."
                            )
                        } else {
                            val albumsGridState = rememberLazyGridState()
                            val coroutineScope = rememberCoroutineScope()
                            val hasFastScroll = albumGroups.size > 1

                            Box(modifier = Modifier.fillMaxSize()) {
                                LazyVerticalGrid(
                                    state = albumsGridState,
                                    columns = GridCells.Adaptive(minSize = 152.dp),
                                    verticalArrangement = Arrangement.spacedBy(10.dp),
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                    contentPadding = PaddingValues(
                                        end = if (hasFastScroll) 22.dp else 0.dp,
                                        bottom = 14.dp
                                    ),
                                    modifier = Modifier.fillMaxSize()
                                ) {
                                    items(
                                        items = albumGroups,
                                        key = { it.name },
                                        contentType = { "album_card" }
                                    ) { album ->
                                        AlbumGridCard(
                                            album = album,
                                            context = context,
                                            onClick = { openedAlbumName = album.name }
                                        )
                                    }
                                }

                                if (hasFastScroll) {
                                    AlphabetFastScroller(
                                        itemCount = albumGroups.size,
                                        firstVisibleIndexProvider = { albumsGridState.firstVisibleItemIndex },
                                        letterForIndex = { idx -> alphabeticalLetterFor(albumGroups[idx].name) },
                                        onScrollToIndex = { idx ->
                                            coroutineScope.launch {
                                                albumsGridState.scrollToItem(idx)
                                            }
                                        },
                                        modifier = Modifier.align(Alignment.CenterEnd)
                                    )
                                }
                            }
                        }
                    }

                    LibraryTab.ARTISTS -> {
                        if (openedArtist != null) {
                            ArtistDetailView(
                                artist = openedArtist,
                                currentTrackId = currentTrack?.id,
                                likedTrackIds = likedSet,
                                coupledSongs = coupledSongs,
                                context = context,
                                onBack = { openedArtistName = null },
                                onPlayAll = {
                                    if (openedArtist.tracks.isNotEmpty()) {
                                        onSelectTrack(openedArtist.tracks.first(), openedArtist.tracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onShuffle = {
                                    if (openedArtist.tracks.isNotEmpty()) {
                                        onShufflePlay(openedArtist.tracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onSelectTrack = { track, queue ->
                                    onSelectTrack(track, queue)
                                    closeLibraryAfterPlay()
                                },
                                onToggleLike = onToggleLikeTrack,
                                onCoupleTrack = { onOpenCoupledSongs(it) },
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                onAddToPlaylist = { trackForPlaylistPicker = it },
                                onGoToArtist = navigateToArtist,
                                onGoToAlbum = navigateToAlbum
                            )
                        } else {
                            Column(modifier = Modifier.fillMaxSize()) {
                                // Solo vs Collaborations filter strip
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    ArtistFilter.entries.forEach { filter ->
                                        val count = when (filter) {
                                            ArtistFilter.ALL -> allArtistGroups.size
                                            ArtistFilter.SOLO -> soloArtistCount
                                            ArtistFilter.COLLABS -> collabArtistCount
                                        }
                                        FilterChip(
                                            selected = artistFilter == filter,
                                            onClick = { artistFilter = filter },
                                            leadingIcon = when (filter) {
                                                ArtistFilter.SOLO -> {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Person,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                                ArtistFilter.COLLABS -> {
                                                    {
                                                        Icon(
                                                            imageVector = Icons.Rounded.Groups,
                                                            contentDescription = null,
                                                            modifier = Modifier.size(16.dp)
                                                        )
                                                    }
                                                }
                                                ArtistFilter.ALL -> null
                                            },
                                            label = { Text("${filter.label} ($count)") },
                                            border = null,
                                            shape = RoundedCornerShape(12.dp),
                                            colors = FilterChipDefaults.filterChipColors(
                                                containerColor = MaterialTheme.colorScheme.surfaceContainerLow,
                                                selectedContainerColor = MaterialTheme.colorScheme.primaryContainer
                                            )
                                        )
                                    }
                                }

                                Spacer(modifier = Modifier.height(6.dp))

                                if (visibleArtistGroups.isEmpty()) {
                                    LibraryEmptyPlaceholder(
                                        icon = Icons.Rounded.Person,
                                        title = "No artists match",
                                        subtitle = "Try switching the Solo / Collabs filter or scanning your folder."
                                    )
                                } else {
                                    val artistsListState = rememberLazyListState()
                                    val coroutineScope = rememberCoroutineScope()
                                    val hasFastScroll = visibleArtistGroups.size > 1

                                    Box(modifier = Modifier.fillMaxSize()) {
                                        LazyColumn(
                                            state = artistsListState,
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            contentPadding = PaddingValues(
                                                end = if (hasFastScroll) 22.dp else 0.dp,
                                                bottom = 14.dp
                                            ),
                                            modifier = Modifier.fillMaxSize()
                                        ) {
                                            items(
                                                items = visibleArtistGroups,
                                                key = { it.name },
                                                contentType = { "artist_card" }
                                            ) { artist ->
                                                ArtistListCard(
                                                    artist = artist,
                                                    context = context,
                                                    onClick = { openedArtistName = artist.name },
                                                    onShuffle = {
                                                        onShufflePlay(artist.tracks)
                                                        closeLibraryAfterPlay()
                                                    }
                                                )
                                            }
                                        }

                                        if (hasFastScroll) {
                                            AlphabetFastScroller(
                                                itemCount = visibleArtistGroups.size,
                                                firstVisibleIndexProvider = { artistsListState.firstVisibleItemIndex },
                                                letterForIndex = { idx -> alphabeticalLetterFor(visibleArtistGroups[idx].name) },
                                                onScrollToIndex = { idx ->
                                                    coroutineScope.launch {
                                                        artistsListState.scrollToItem(idx)
                                                    }
                                                },
                                                modifier = Modifier.align(Alignment.CenterEnd)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }

                    LibraryTab.PLAYLISTS -> {
                        if (openedLikedSongs) {
                            GroupDetailView(
                                icon = Icons.Rounded.Favorite,
                                title = "Liked Songs",
                                subtitle = "${likedTracks.size} ${if (likedTracks.size == 1) "song" else "songs"}",
                                tracks = likedTracks,
                                currentTrackId = currentTrack?.id,
                                likedTrackIds = likedSet,
                                coupledSongs = coupledSongs,
                                context = context,
                                isCircularArt = false,
                                showTrackNumbers = false,
                                onBack = { openedLikedSongs = false },
                                onPlayAll = {
                                    if (likedTracks.isNotEmpty()) {
                                        onSelectTrack(likedTracks.first(), likedTracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onShuffle = {
                                    if (likedTracks.isNotEmpty()) {
                                        onShufflePlay(likedTracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onSelectTrack = { track ->
                                    onSelectTrack(track, likedTracks)
                                    closeLibraryAfterPlay()
                                },
                                onToggleLike = onToggleLikeTrack,
                                onCoupleTrack = { onOpenCoupledSongs(it) },
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue,
                                onAddToPlaylist = { trackForPlaylistPicker = it },
                                onGoToArtist = navigateToArtist,
                                onGoToAlbum = navigateToAlbum
                            )
                        } else if (openedPlaylist != null) {
                            val playlistTracks = remember(openedPlaylist, tracksById) {
                                openedPlaylist.trackIds.mapNotNull { tracksById[it] }
                            }
                            LibraryPlaylistDetail(
                                playlist = openedPlaylist,
                                playlistTracks = playlistTracks,
                                currentTrackId = currentTrack?.id,
                                context = context,
                                onBack = { openedPlaylistId = null },
                                onPlayAll = {
                                    if (playlistTracks.isNotEmpty()) {
                                        onSelectTrack(playlistTracks.first(), playlistTracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onShufflePlay = {
                                    if (playlistTracks.isNotEmpty()) {
                                        onShufflePlay(playlistTracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onAddTracksClick = { playlistForAddingTracks = openedPlaylist },
                                onRenameClick = { playlistToRename = openedPlaylist },
                                onSelectTrack = { track ->
                                    onSelectTrack(track, playlistTracks)
                                    closeLibraryAfterPlay()
                                },
                                onRemoveTrack = { track ->
                                    onRemoveTrackFromPlaylist(openedPlaylist.id, track.id)
                                },
                                onPlayNext = onPlayNext,
                                onAddToQueue = onAddToQueue
                            )
                        } else {
                            LibraryPlaylistsOverview(
                                playlists = playlists,
                                likedTracks = likedTracks,
                                coupledCount = coupledSongs.size,
                                tracksById = tracksById,
                                onOpenLikedSongs = { openedLikedSongs = true },
                                onShuffleLikedSongs = {
                                    if (likedTracks.isNotEmpty()) {
                                        onShufflePlay(likedTracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onOpenCoupledSongs = { onOpenCoupledSongs(currentTrack) },
                                onCreateNewClick = { showCreatePlaylistDialog = true },
                                onOpenPlaylist = { openedPlaylistId = it.id },
                                onShufflePlaylist = { pl ->
                                    val plTracks = pl.trackIds.mapNotNull { tracksById[it] }
                                    if (plTracks.isNotEmpty()) {
                                        onShufflePlay(plTracks)
                                        closeLibraryAfterPlay()
                                    }
                                },
                                onDeletePlaylist = onDeletePlaylist
                            )
                        }
                    }
                }
            }
        }
    }

    // Playlist dialogs
    if (showCreatePlaylistDialog) {
        LibPlaylistNameDialog(
            title = "New Playlist",
            confirmLabel = "Create",
            initialName = "",
            onConfirm = { name ->
                onCreatePlaylist(name, null)
                showCreatePlaylistDialog = false
            },
            onDismiss = { showCreatePlaylistDialog = false }
        )
    }

    playlistToRename?.let { target ->
        LibPlaylistNameDialog(
            title = "Rename Playlist",
            confirmLabel = "Save",
            initialName = target.name,
            onConfirm = { newName ->
                onRenamePlaylist(target.id, newName)
                playlistToRename = null
            },
            onDismiss = { playlistToRename = null }
        )
    }

    trackForPlaylistPicker?.let { track ->
        LibAddTrackToPlaylistDialog(
            track = track,
            playlists = playlists,
            onSelectPlaylist = { playlist ->
                onAddTrackToPlaylist(playlist.id, track.id)
                trackForPlaylistPicker = null
            },
            onCreateAndAdd = { name ->
                onCreatePlaylist(name, track.id)
                trackForPlaylistPicker = null
            },
            onDismiss = { trackForPlaylistPicker = null }
        )
    }

    playlistForAddingTracks?.let { playlist ->
        LibAddMultipleTracksDialog(
            playlist = playlist,
            allTracks = tracks,
            onToggleTrack = { trackId, currentlyInPlaylist ->
                if (currentlyInPlaylist) {
                    onRemoveTrackFromPlaylist(playlist.id, trackId)
                } else {
                    onAddTrackToPlaylist(playlist.id, trackId)
                }
            },
            onDismiss = { playlistForAddingTracks = null }
        )
    }
}

@Composable
private fun AlbumGridCard(
    album: AlbumGroup,
    context: Context,
    onClick: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .clip(AlbumCardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(12.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(116.dp)
        ) {
            TrackArtworkThumbnail(
                cacheKey = "album:${album.name}:${album.artist}",
                candidateTracks = album.tracks,
                fallbackIcon = Icons.Rounded.Album,
                contentDescription = "${album.name} album artwork",
                shape = AlbumArtShape,
                context = context,
                containerColor = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                iconSize = 44.dp,
                maxDimPx = 240,
                modifier = Modifier.fillMaxSize()
            )
            if (album.hasFlac) {
                Text(
                    text = "FLAC",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .background(MaterialTheme.colorScheme.surface.copy(alpha = 0.88f), BadgeFlacShape)
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                )
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = album.name,
            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = album.artist,
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(modifier = Modifier.height(4.dp))
        Text(
            text = "${album.tracks.size} ${if (album.tracks.size == 1) "song" else "songs"}",
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.primary
        )
    }
}

@Composable
private fun ArtistListCard(
    artist: ArtistGroup,
    context: Context,
    onClick: () -> Unit,
    onShuffle: () -> Unit
) {
    val hasSolo = artist.soloTracks.isNotEmpty()
    val hasCollab = artist.collabTracks.isNotEmpty()
    val roleLabel = when {
        hasSolo && hasCollab -> "${artist.soloTracks.size} solo · ${artist.collabTracks.size} collab"
        hasCollab -> "${artist.collabTracks.size} collab ${if (artist.collabTracks.size == 1) "track" else "tracks"}"
        else -> "${artist.soloTracks.size} solo ${if (artist.soloTracks.size == 1) "track" else "tracks"}"
    }

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(ArtistCardShape)
            .background(MaterialTheme.colorScheme.surfaceContainerLow)
            .clickable(onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(modifier = Modifier.size(50.dp)) {
            TrackArtworkThumbnail(
                cacheKey = "artist:${artist.name}",
                candidateTracks = artist.tracks,
                fallbackIcon = if (!hasSolo && hasCollab) Icons.Rounded.Groups else Icons.Rounded.Person,
                contentDescription = "${artist.name} artwork",
                shape = CircleShape,
                context = context,
                containerColor = if (!hasSolo && hasCollab) {
                    MaterialTheme.colorScheme.tertiaryContainer
                } else {
                    MaterialTheme.colorScheme.secondaryContainer
                },
                iconTint = if (!hasSolo && hasCollab) {
                    MaterialTheme.colorScheme.onTertiaryContainer
                } else {
                    MaterialTheme.colorScheme.onSecondaryContainer
                },
                iconSize = 26.dp,
                maxDimPx = 160,
                modifier = Modifier.fillMaxSize()
            )
            // Crisp artist / collab badge anchored to the avatar corner
            Box(
                contentAlignment = Alignment.Center,
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .size(19.dp)
                    .background(
                        color = if (hasCollab && !hasSolo) {
                            MaterialTheme.colorScheme.tertiary
                        } else {
                            MaterialTheme.colorScheme.primary
                        },
                        shape = CircleShape
                    )
            ) {
                Icon(
                    imageVector = if (hasCollab && !hasSolo) Icons.Rounded.Groups else Icons.Rounded.Person,
                    contentDescription = null,
                    tint = if (hasCollab && !hasSolo) {
                        MaterialTheme.colorScheme.onTertiary
                    } else {
                        MaterialTheme.colorScheme.onPrimary
                    },
                    modifier = Modifier.size(12.dp)
                )
            }
        }
        Spacer(modifier = Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = artist.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f, fill = false)
                )
                if (hasCollab) {
                    Text(
                        text = if (hasSolo) "SOLO + COLLAB" else "COLLAB",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MaterialTheme.colorScheme.onTertiaryContainer,
                        modifier = Modifier
                            .background(MaterialTheme.colorScheme.tertiaryContainer, ArtistTagShape)
                            .padding(horizontal = 5.dp, vertical = 1.dp)
                    )
                }
            }
            Text(
                text = "${artist.albumCount} ${if (artist.albumCount == 1) "album" else "albums"} · $roleLabel",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (artist.hasFlac) {
            Text(
                text = "FLAC",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                modifier = Modifier
                    .background(MaterialTheme.colorScheme.primaryContainer, BadgeFlacShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        IconButton(onClick = onShuffle) {
            Icon(
                imageVector = Icons.Rounded.Shuffle,
                contentDescription = "Shuffle ${artist.name}",
                tint = MaterialTheme.colorScheme.primary
            )
        }
    }
}

@Composable
private fun ArtistDetailView(
    artist: ArtistGroup,
    currentTrackId: String?,
    likedTrackIds: Set<String> = emptySet(),
    coupledSongs: Map<String, String> = emptyMap(),
    context: Context,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onSelectTrack: (AudioTrack, List<AudioTrack>) -> Unit,
    onToggleLike: (String) -> Unit = {},
    onCoupleTrack: (AudioTrack) -> Unit = {},
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onGoToArtist: (String) -> Unit,
    onGoToAlbum: (String) -> Unit
) {
    val summaryParts = buildList {
        add("${artist.albumCount} ${if (artist.albumCount == 1) "album" else "albums"}")
        if (artist.soloTracks.isNotEmpty()) add("${artist.soloTracks.size} solo")
        if (artist.collabTracks.isNotEmpty()) add("${artist.collabTracks.size} collabs")
    }.joinToString(" · ")

    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    TrackArtworkThumbnail(
                        cacheKey = "detail:artist:${artist.name}",
                        candidateTracks = artist.tracks,
                        fallbackIcon = Icons.Rounded.Person,
                        contentDescription = "${artist.name} artwork",
                        shape = CircleShape,
                        context = context,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        iconSize = 26.dp,
                        maxDimPx = 200,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = artist.name,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = summaryParts,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onPlayAll,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play All")
                    }
                    OutlinedButton(
                        onClick = onShuffle,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 14.dp)
        ) {
            if (artist.soloTracks.isNotEmpty()) {
                item(key = "section_solo", contentType = "section_header") {
                    ArtistSectionHeader(
                        icon = Icons.Rounded.Person,
                        title = "Solo Tracks",
                        count = artist.soloTracks.size,
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
                items(
                    items = artist.soloTracks,
                    key = { "solo_${it.id}" },
                    contentType = { "song_row" }
                ) { track ->
                    LibraryTrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isLiked = track.id in likedTrackIds,
                        isCoupled = track.id in coupledSongs,
                        context = context,
                        onClick = { onSelectTrack(track, artist.soloTracks) },
                        onToggleLike = { onToggleLike(track.id) },
                        onCoupleTrack = { onCoupleTrack(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onGoToArtist = onGoToArtist,
                        onGoToAlbum = onGoToAlbum
                    )
                }
            }

            if (artist.collabTracks.isNotEmpty()) {
                item(key = "section_collab", contentType = "section_header") {
                    Spacer(modifier = Modifier.height(if (artist.soloTracks.isNotEmpty()) 10.dp else 0.dp))
                    ArtistSectionHeader(
                        icon = Icons.Rounded.Groups,
                        title = "Collaborations & Features",
                        count = artist.collabTracks.size,
                        tint = MaterialTheme.colorScheme.tertiary
                    )
                }
                items(
                    items = artist.collabTracks,
                    key = { "collab_${it.id}" },
                    contentType = { "song_row" }
                ) { track ->
                    LibraryTrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        isLiked = track.id in likedTrackIds,
                        isCoupled = track.id in coupledSongs,
                        showCollabBadge = true,
                        context = context,
                        onClick = { onSelectTrack(track, artist.collabTracks) },
                        onToggleLike = { onToggleLike(track.id) },
                        onCoupleTrack = { onCoupleTrack(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) },
                        onAddToPlaylist = { onAddToPlaylist(track) },
                        onGoToArtist = onGoToArtist,
                        onGoToAlbum = onGoToAlbum
                    )
                }
            }
        }
    }
}

@Composable
private fun ArtistSectionHeader(
    icon: ImageVector,
    title: String,
    count: Int,
    tint: Color
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 4.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = tint,
            modifier = Modifier.size(18.dp)
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(modifier = Modifier.width(6.dp))
        Text(
            text = "($count)",
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun GroupDetailView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    tracks: List<AudioTrack>,
    currentTrackId: String?,
    likedTrackIds: Set<String> = emptySet(),
    coupledSongs: Map<String, String> = emptyMap(),
    context: Context,
    isCircularArt: Boolean,
    showTrackNumbers: Boolean = !isCircularArt,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShuffle: () -> Unit,
    onSelectTrack: (AudioTrack) -> Unit,
    onToggleLike: (String) -> Unit = {},
    onCoupleTrack: (AudioTrack) -> Unit = {},
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit,
    onAddToPlaylist: (AudioTrack) -> Unit,
    onGoToArtist: (String) -> Unit,
    onGoToAlbum: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = MaterialTheme.colorScheme.surfaceContainerLow,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(onClick = onBack) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                    TrackArtworkThumbnail(
                        cacheKey = "detail:${if (isCircularArt) "artist" else "album"}:$title",
                        candidateTracks = tracks,
                        fallbackIcon = icon,
                        contentDescription = "$title artwork",
                        shape = if (isCircularArt) CircleShape else RoundedCornerShape(14.dp),
                        context = context,
                        containerColor = MaterialTheme.colorScheme.primaryContainer,
                        iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                        iconSize = 26.dp,
                        maxDimPx = 200,
                        modifier = Modifier.size(54.dp)
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.labelMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Spacer(modifier = Modifier.height(10.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilledTonalButton(
                        onClick = onPlayAll,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Play All")
                    }
                    OutlinedButton(
                        onClick = onShuffle,
                        shape = RoundedCornerShape(14.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Shuffle")
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(4.dp),
            contentPadding = PaddingValues(bottom = 14.dp)
        ) {
            items(
                items = tracks,
                key = { it.id },
                contentType = { "song_row" }
            ) { track ->
                LibraryTrackRow(
                    track = track,
                    isCurrent = track.id == currentTrackId,
                    isLiked = track.id in likedTrackIds,
                    isCoupled = track.id in coupledSongs,
                    trackNumberBadge = if (showTrackNumbers) {
                        track.trackNumber ?: TrackSorting.parseFilenameTrackOrder(track.displayName).second
                    } else {
                        null
                    },
                    context = context,
                    onClick = { onSelectTrack(track) },
                    onToggleLike = { onToggleLike(track.id) },
                    onCoupleTrack = { onCoupleTrack(track) },
                    onPlayNext = { onPlayNext(track) },
                    onAddToQueue = { onAddToQueue(track) },
                    onAddToPlaylist = { onAddToPlaylist(track) },
                    onGoToArtist = onGoToArtist,
                    onGoToAlbum = onGoToAlbum
                )
            }
        }
    }
}

@Composable
private fun LibraryMiniPlayerBar(
    track: AudioTrack,
    isPlaying: Boolean,
    context: Context,
    onPlayPause: () -> Unit,
    onOpenQueue: () -> Unit,
    onOpenPlayer: () -> Unit
) {
    val playCorner by animateDpAsState(
        targetValue = if (isPlaying) 14.dp else 22.dp,
        animationSpec = spring(
            dampingRatio = Spring.DampingRatioMediumBouncy,
            stiffness = Spring.StiffnessMedium
        ),
        label = "miniPlayCorner"
    )

    Surface(
        shape = RoundedCornerShape(topStart = 24.dp, topEnd = 24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        tonalElevation = 4.dp,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpenPlayer)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 18.dp, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            TrackArtworkThumbnail(
                track = track,
                context = context,
                fallbackIcon = Icons.Rounded.Album,
                contentDescription = "${track.title} artwork",
                shape = CircleShape,
                containerColor = MaterialTheme.colorScheme.primaryContainer,
                iconTint = MaterialTheme.colorScheme.onPrimaryContainer,
                iconSize = 22.dp,
                maxDimPx = 140,
                modifier = Modifier.size(42.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${track.artist} · ${track.formatBadge}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onOpenQueue) {
                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.QueueMusic,
                    contentDescription = "Open Up Next Queue",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Spacer(modifier = Modifier.width(4.dp))
            FilledIconButton(
                onClick = onPlayPause,
                shape = RoundedCornerShape(playCorner),
                colors = IconButtonDefaults.filledIconButtonColors(
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier.size(42.dp)
            ) {
                Icon(
                    imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                    contentDescription = if (isPlaying) "Pause" else "Play"
                )
            }
        }
    }
}

@Composable
private fun LibraryFolderSourceCard(
    musicFolderName: String?,
    scanSubfolders: Boolean,
    onChangeFolder: () -> Unit,
    onUseAllDevice: () -> Unit,
    onToggleSubfolders: (Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(18.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f).padding(end = 8.dp)) {
                    Text(
                        text = musicFolderName ?: "All Device Audio",
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = if (musicFolderName != null) {
                            if (scanSubfolders) "Scanning folder & subfolders" else "Top-level folder only"
                        } else {
                            "MediaStore library"
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Row {
                    if (musicFolderName != null) {
                        TextButton(onClick = onUseAllDevice) { Text("All") }
                    }
                    TextButton(onClick = onChangeFolder) {
                        Text(if (musicFolderName != null) "Change" else "Pick Folder")
                    }
                }
            }
            if (musicFolderName != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = "Include subfolders",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Switch(checked = scanSubfolders, onCheckedChange = onToggleSubfolders)
                }
            }
        }
    }
}

@Composable
private fun LibraryPermissionBanner(onRequestPermission: () -> Unit) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(modifier = Modifier.weight(1f).padding(end = 10.dp)) {
                Text(
                    text = "Audio access needed",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Allow audio access or pick a music folder.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(onClick = onRequestPermission, shape = RoundedCornerShape(12.dp)) {
                Text("Allow")
            }
        }
    }
}

@Composable
private fun LibraryEmptyPlaceholder(
    icon: ImageVector,
    title: String,
    subtitle: String
) {
    Box(
        modifier = Modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            modifier = Modifier.padding(24.dp)
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.45f),
                modifier = Modifier.size(42.dp)
            )
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun LibraryTrackRow(
    track: AudioTrack,
    isCurrent: Boolean,
    isLiked: Boolean = false,
    isCoupled: Boolean = false,
    showCollabBadge: Boolean = false,
    trackNumberBadge: Int? = null,
    context: Context? = null,
    removeAction: (() -> Unit)? = null,
    onClick: () -> Unit,
    onToggleLike: (() -> Unit)? = null,
    onCoupleTrack: (() -> Unit)? = null,
    onPlayNext: () -> Unit = {},
    onAddToQueue: () -> Unit = {},
    onAddToPlaylist: (() -> Unit)? = null,
    onGoToArtist: ((String) -> Unit)? = null,
    onGoToAlbum: ((String) -> Unit)? = null
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val parsedArtists = remember(track.artist) { ArtistParser.extract(track.artist) }
    val subtitleText = remember(track.artist, track.durationMs) {
        "${track.artist} · ${formatDurationMs(track.durationMs)}"
    }
    val colorScheme = MaterialTheme.colorScheme

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(TrackRowShape)
            .background(
                if (isCurrent) colorScheme.primaryContainer.copy(alpha = 0.55f) else colorScheme.surface
            )
            .clickable(onClick = onClick)
            .padding(start = 10.dp, end = 4.dp, top = 8.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (trackNumberBadge != null) {
            Text(
                text = trackNumberBadge.toString(),
                style = MaterialTheme.typography.labelLarge.copy(
                    fontWeight = if (isCurrent) FontWeight.Bold else FontWeight.Medium,
                    fontFeatureSettings = "tnum"
                ),
                color = if (isCurrent) colorScheme.primary else colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.width(26.dp)
            )
            Spacer(modifier = Modifier.width(6.dp))
        }
        TrackArtworkThumbnail(
            track = track,
            context = context,
            fallbackIcon = if (isCurrent) Icons.Rounded.GraphicEq else Icons.Rounded.MusicNote,
            contentDescription = "${track.title} album art",
            shape = TrackThumbShape,
            containerColor = if (isCurrent) colorScheme.primaryContainer else colorScheme.surfaceContainerHigh,
            iconTint = if (isCurrent) colorScheme.primary else colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
            iconSize = 20.dp,
            maxDimPx = 128,
            modifier = Modifier.size(44.dp),
            overlayContent = if (isCurrent) {
                {
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .background(Color.Black.copy(alpha = 0.42f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.GraphicEq,
                            contentDescription = "Currently playing",
                            tint = Color.White,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            } else {
                null
            }
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = track.title,
                style = MaterialTheme.typography.bodyLarge.copy(
                    fontWeight = if (isCurrent) FontWeight.SemiBold else FontWeight.Normal
                ),
                color = colorScheme.onSurface,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = subtitleText,
                style = MaterialTheme.typography.bodyMedium.copy(fontFeatureSettings = "tnum"),
                color = colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(modifier = Modifier.width(6.dp))
        if (isCoupled) {
            Icon(
                imageVector = Icons.Rounded.Link,
                contentDescription = "Coupled song",
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        if (isLiked) {
            Icon(
                imageVector = Icons.Rounded.Favorite,
                contentDescription = "Liked song",
                tint = colorScheme.primary,
                modifier = Modifier.size(16.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        if (showCollabBadge || parsedArtists.isCollaboration) {
            Text(
                text = "Collab",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Medium),
                color = colorScheme.onTertiaryContainer,
                modifier = Modifier
                    .background(colorScheme.tertiaryContainer.copy(alpha = 0.85f), BadgeCollabShape)
                    .padding(horizontal = 5.dp, vertical = 2.dp)
            )
            Spacer(modifier = Modifier.width(4.dp))
        }
        if (track.isFlac) {
            Text(
                text = "FLAC",
                style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                color = colorScheme.onSecondaryContainer,
                modifier = Modifier
                    .background(colorScheme.secondaryContainer, BadgeFlacShape)
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            )
        }
        if (removeAction != null) {
            IconButton(onClick = removeAction) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Remove from playlist",
                    tint = colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
        } else {
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Track options",
                        tint = colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp)
                    )
                }
                // Compose DropdownMenu only when opened to avoid Popup/transition overhead on every row
                if (menuExpanded) {
                    DropdownMenu(
                        expanded = true,
                        onDismissRequest = { menuExpanded = false },
                        shape = TrackRowShape,
                        containerColor = colorScheme.surfaceContainerHigh
                    ) {
                        if (onToggleLike != null) {
                            DropdownMenuItem(
                                text = { Text(if (isLiked) "Remove from Liked" else "Like Song") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                                        contentDescription = null,
                                        tint = if (isLiked) colorScheme.primary else colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onToggleLike()
                                }
                            )
                        }
                        if (onCoupleTrack != null) {
                            DropdownMenuItem(
                                text = { Text(if (isCoupled) "Edit Coupled Song" else "Couple Next Song") },
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Link,
                                        contentDescription = null,
                                        tint = if (isCoupled) colorScheme.primary else colorScheme.onSurfaceVariant
                                    )
                                },
                                onClick = {
                                    menuExpanded = false
                                    onCoupleTrack()
                                }
                            )
                        }
                        if (onToggleLike != null || onCoupleTrack != null) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                        DropdownMenuItem(
                            text = { Text("Play Next") },
                            leadingIcon = { Icon(Icons.Rounded.QueuePlayNext, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onPlayNext()
                            }
                        )
                        DropdownMenuItem(
                            text = { Text("Add to Queue") },
                            leadingIcon = { Icon(Icons.AutoMirrored.Rounded.QueueMusic, contentDescription = null) },
                            onClick = {
                                menuExpanded = false
                                onAddToQueue()
                            }
                        )
                        if (onAddToPlaylist != null) {
                            DropdownMenuItem(
                                text = { Text("Add to Playlist") },
                                leadingIcon = { Icon(Icons.AutoMirrored.Rounded.PlaylistAdd, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onAddToPlaylist()
                                }
                            )
                        }
                        if (onGoToArtist != null || onGoToAlbum != null) {
                            HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                        }
                        if (onGoToArtist != null) {
                            parsedArtists.allArtists.forEach { artistName ->
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            text = if (parsedArtists.isCollaboration) {
                                                "Artist: $artistName"
                                            } else {
                                                "Go to Artist"
                                            },
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    },
                                    leadingIcon = { Icon(Icons.Rounded.Person, contentDescription = null) },
                                    onClick = {
                                        menuExpanded = false
                                        onGoToArtist(artistName)
                                    }
                                )
                            }
                        }
                        if (onGoToAlbum != null && track.album.isNotBlank()) {
                            DropdownMenuItem(
                                text = { Text("Go to Album") },
                                leadingIcon = { Icon(Icons.Rounded.Album, contentDescription = null) },
                                onClick = {
                                    menuExpanded = false
                                    onGoToAlbum(track.album)
                                }
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryPlaylistsOverview(
    playlists: List<Playlist>,
    likedTracks: List<AudioTrack>,
    coupledCount: Int,
    tracksById: Map<String, AudioTrack>,
    onOpenLikedSongs: () -> Unit,
    onShuffleLikedSongs: () -> Unit,
    onOpenCoupledSongs: () -> Unit,
    onCreateNewClick: () -> Unit,
    onOpenPlaylist: (Playlist) -> Unit,
    onShufflePlaylist: (Playlist) -> Unit,
    onDeletePlaylist: (String) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        FilledTonalButton(
            onClick = onCreateNewClick,
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(18.dp))
            Spacer(modifier = Modifier.width(6.dp))
            Text("New Playlist", style = MaterialTheme.typography.labelLarge)
        }
        Spacer(modifier = Modifier.height(10.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            verticalArrangement = Arrangement.spacedBy(8.dp),
            contentPadding = PaddingValues(bottom = 14.dp)
        ) {
            // Pinned Smart Playlist: Liked Songs
            item(key = "smart_liked_songs", contentType = "smart_card") {
                Surface(
                    shape = PlaylistCardShape,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.6f),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PlaylistCardShape)
                        .clickable(onClick = onOpenLikedSongs)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Liked Songs",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer
                            )
                            Text(
                                text = "${likedTracks.size} ${if (likedTracks.size == 1) "song" else "songs"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f)
                            )
                        }
                        if (likedTracks.isNotEmpty()) {
                            IconButton(onClick = onShuffleLikedSongs) {
                                Icon(
                                    imageVector = Icons.Rounded.Shuffle,
                                    contentDescription = "Shuffle liked songs",
                                    tint = MaterialTheme.colorScheme.onPrimaryContainer,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Coupled Songs quick manager card
            item(key = "smart_coupled_songs", contentType = "smart_card") {
                Surface(
                    shape = PlaylistCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PlaylistCardShape)
                        .clickable(onClick = onOpenCoupledSongs)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Link,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Coupled Songs",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = if (coupledCount == 0) {
                                    "Link two songs so one always follows the other"
                                } else {
                                    "$coupledCount active ${if (coupledCount == 1) "pair" else "pairs"} · works on Shuffle"
                                },
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            items(
                items = playlists,
                key = { it.id },
                contentType = { "playlist_row" }
            ) { playlist ->
                val availableCount = playlist.trackIds.count { it in tracksById }
                Surface(
                    shape = PlaylistCardShape,
                    color = MaterialTheme.colorScheme.surfaceContainerLow,
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(PlaylistCardShape)
                        .clickable { onOpenPlaylist(playlist) }
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.PlaylistPlay,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = playlist.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = "$availableCount ${if (availableCount == 1) "song" else "songs"}",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (availableCount > 0) {
                            IconButton(onClick = { onShufflePlaylist(playlist) }) {
                                Icon(Icons.Rounded.Shuffle, contentDescription = "Shuffle playlist", modifier = Modifier.size(20.dp))
                            }
                        }
                        IconButton(onClick = { onDeletePlaylist(playlist.id) }) {
                            Icon(
                                Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete playlist",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(20.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun LibraryPlaylistDetail(
    playlist: Playlist,
    playlistTracks: List<AudioTrack>,
    currentTrackId: String?,
    context: Context,
    onBack: () -> Unit,
    onPlayAll: () -> Unit,
    onShufflePlay: () -> Unit,
    onAddTracksClick: () -> Unit,
    onRenameClick: () -> Unit,
    onSelectTrack: (AudioTrack) -> Unit,
    onRemoveTrack: (AudioTrack) -> Unit,
    onPlayNext: (AudioTrack) -> Unit,
    onAddToQueue: (AudioTrack) -> Unit
) {
    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Rounded.ArrowBack, contentDescription = "Back to playlists")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = playlist.name,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.SemiBold),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${playlistTracks.size} ${if (playlistTracks.size == 1) "song" else "songs"}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            IconButton(onClick = onRenameClick) {
                Icon(Icons.Rounded.Edit, contentDescription = "Rename playlist", modifier = Modifier.size(20.dp))
            }
        }
        Spacer(modifier = Modifier.height(8.dp))
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            FilledTonalButton(
                onClick = onPlayAll,
                enabled = playlistTracks.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.PlayArrow, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Play")
            }
            FilledTonalButton(
                onClick = onShufflePlay,
                enabled = playlistTracks.isNotEmpty(),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.weight(1f)
            ) {
                Icon(Icons.Rounded.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Shuffle")
            }
            OutlinedButton(onClick = onAddTracksClick, shape = RoundedCornerShape(12.dp)) {
                Icon(Icons.Rounded.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(modifier = Modifier.width(4.dp))
                Text("Songs")
            }
        }
        Spacer(modifier = Modifier.height(10.dp))
        if (playlistTracks.isEmpty()) {
            LibraryEmptyPlaceholder(
                icon = Icons.AutoMirrored.Rounded.QueueMusic,
                title = "Empty playlist",
                subtitle = "Tap + Songs to add tracks."
            )
        } else {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(4.dp),
                contentPadding = PaddingValues(bottom = 14.dp)
            ) {
                items(
                    items = playlistTracks,
                    key = { it.id },
                    contentType = { "song_row" }
                ) { track ->
                    LibraryTrackRow(
                        track = track,
                        isCurrent = track.id == currentTrackId,
                        context = context,
                        removeAction = { onRemoveTrack(track) },
                        onClick = { onSelectTrack(track) },
                        onPlayNext = { onPlayNext(track) },
                        onAddToQueue = { onAddToQueue(track) }
                    )
                }
            }
        }
    }
}

@Composable
private fun LibPlaylistNameDialog(
    title: String,
    confirmLabel: String,
    initialName: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var name by remember(initialName) { mutableStateOf(initialName) }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            OutlinedTextField(
                value = name,
                onValueChange = { name = it },
                placeholder = { Text("Playlist name") },
                singleLine = true,
                shape = RoundedCornerShape(14.dp),
                modifier = Modifier.fillMaxWidth()
            )
        },
        confirmButton = {
            TextButton(onClick = { onConfirm(name) }, enabled = name.isNotBlank()) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun LibAddTrackToPlaylistDialog(
    track: AudioTrack,
    playlists: List<Playlist>,
    onSelectPlaylist: (Playlist) -> Unit,
    onCreateAndAdd: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var newName by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Add to Playlist", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = track.title,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(modifier = Modifier.height(12.dp))
                if (playlists.isNotEmpty()) {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 200.dp),
                        verticalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        items(
                            items = playlists,
                            key = { it.id },
                            contentType = { "playlist_picker_row" }
                        ) { pl ->
                            val alreadyIn = track.id in pl.trackIds
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerLow,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(RoundedCornerShape(12.dp))
                                    .clickable { onSelectPlaylist(pl) }
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = pl.name,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                        modifier = Modifier.weight(1f)
                                    )
                                    if (alreadyIn) {
                                        Icon(
                                            imageVector = Icons.Rounded.Check,
                                            contentDescription = "Already added",
                                            tint = MaterialTheme.colorScheme.primary,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    placeholder = { Text("Or create new playlist...") },
                    singleLine = true,
                    shape = RoundedCornerShape(14.dp),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            if (newName.isNotBlank()) {
                TextButton(onClick = { onCreateAndAdd(newName) }) { Text("Create & Add") }
            } else {
                TextButton(onClick = onDismiss) { Text("Done") }
            }
        },
        dismissButton = {
            if (newName.isNotBlank()) {
                TextButton(onClick = onDismiss) { Text("Cancel") }
            }
        }
    )
}

@Composable
private fun LibAddMultipleTracksDialog(
    playlist: Playlist,
    allTracks: List<AudioTrack>,
    onToggleTrack: (trackId: String, currentlyInPlaylist: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val playlistTrackSet = remember(playlist.trackIds) { playlist.trackIds.toSet() }
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Edit \"${playlist.name}\"", maxLines = 1, overflow = TextOverflow.Ellipsis) },
        text = {
            if (allTracks.isEmpty()) {
                Text("No songs in your library yet.", style = MaterialTheme.typography.bodyMedium)
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    items(
                        items = allTracks,
                        key = { it.id },
                        contentType = { "track_check_row" }
                    ) { track ->
                        val checked = track.id in playlistTrackSet
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onToggleTrack(track.id, checked) }
                                .padding(vertical = 6.dp, horizontal = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Checkbox(
                                checked = checked,
                                onCheckedChange = { onToggleTrack(track.id, checked) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = track.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = track.artist,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Done") }
        }
    )
}
