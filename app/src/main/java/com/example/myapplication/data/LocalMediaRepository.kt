package com.example.myapplication.data

import android.content.ContentUris
import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import android.provider.MediaStore
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.ArrayDeque

class LocalMediaRepository(private val context: Context) {

    private val audioExtensions = setOf(
        "flac", "mp3", "m4a", "wav", "ogg", "opus", "aac", "alac", "aiff", "aif", "wma"
    )

    suspend fun scanDocumentTree(
        treeUri: Uri,
        includeSubfolders: Boolean,
        existingById: Map<String, AudioTrack> = emptyMap(),
        forceRefreshMetadata: Boolean = false
    ): List<AudioTrack> = withContext(Dispatchers.IO) {
        val resolver = context.contentResolver
        val tracks = mutableListOf<AudioTrack>()

        val rootDocId = try {
            DocumentsContract.getTreeDocumentId(treeUri)
        } catch (_: Exception) {
            return@withContext emptyList()
        }

        val queue = ArrayDeque<String>()
        val visitedDirs = hashSetOf<String>()
        queue.add(rootDocId)
        visitedDirs.add(rootDocId)

        val projection = arrayOf(
            DocumentsContract.Document.COLUMN_DOCUMENT_ID,
            DocumentsContract.Document.COLUMN_DISPLAY_NAME,
            DocumentsContract.Document.COLUMN_MIME_TYPE,
            DocumentsContract.Document.COLUMN_LAST_MODIFIED,
            DocumentsContract.Document.COLUMN_SIZE
        )

        while (queue.isNotEmpty()) {
            val currentDirId = queue.removeFirst()
            val childrenUri = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, currentDirId)

            try {
                resolver.query(childrenUri, projection, null, null, null)?.use { cursor ->
                    val idCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DOCUMENT_ID)
                    val nameCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_DISPLAY_NAME)
                    val mimeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_MIME_TYPE)
                    val modifiedCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_LAST_MODIFIED)
                    val sizeCol = cursor.getColumnIndex(DocumentsContract.Document.COLUMN_SIZE)

                    while (cursor.moveToNext()) {
                        if (idCol < 0) continue
                        val docId = cursor.getString(idCol) ?: continue
                        val displayName = if (nameCol >= 0) cursor.getString(nameCol) ?: "Unknown" else "Unknown"
                        val mimeType = if (mimeCol >= 0) cursor.getString(mimeCol) ?: "" else ""
                        val lastModifiedMs = if (modifiedCol >= 0) cursor.getLong(modifiedCol) else 0L
                        val fileSizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L

                        if (mimeType == DocumentsContract.Document.MIME_TYPE_DIR) {
                            if (includeSubfolders && !displayName.startsWith(".") && visitedDirs.add(docId)) {
                                queue.add(docId)
                            }
                            continue
                        }

                        if (!isSupportedAudio(displayName, mimeType)) continue

                        val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                        val docUriString = docUri.toString()
                        val modifiedSec = lastModifiedMs / 1000L
                        val cached = existingById[docUriString]
                        val canReuseCached = !forceRefreshMetadata &&
                            cached != null &&
                            cached.displayName == displayName &&
                            cached.durationMs > 0L &&
                            (modifiedSec <= 0L || cached.dateAddedSec == modifiedSec)

                        if (canReuseCached) {
                            val resolvedBitrate = cached.bitrateKbps ?: estimateBitrateKbps(fileSizeBytes, cached.durationMs)
                            tracks.add(
                                if (resolvedBitrate != cached.bitrateKbps) {
                                    cached.copy(bitrateKbps = resolvedBitrate)
                                } else {
                                    cached
                                }
                            )
                        } else {
                            tracks.add(
                                buildTrackFromUri(
                                    uri = docUri,
                                    displayName = displayName,
                                    mimeType = mimeType,
                                    dateAddedSec = modifiedSec,
                                    fileSizeBytes = fileSizeBytes
                                )
                            )
                        }
                    }
                }
            } catch (_: SecurityException) {
                break
            } catch (_: Exception) {
                // Skip unreadable child folder and continue scanning remaining folders
            }
        }

        tracks
    }

    fun resolveFolderDisplayName(treeUri: Uri): String {
        return try {
            val docId = DocumentsContract.getTreeDocumentId(treeUri)
            val cleaned = docId.substringAfter(':', docId).trim('/')
            if (cleaned.isNotBlank()) {
                cleaned
            } else {
                val docUri = DocumentsContract.buildDocumentUriUsingTree(treeUri, docId)
                context.contentResolver.query(
                    docUri,
                    arrayOf(DocumentsContract.Document.COLUMN_DISPLAY_NAME),
                    null,
                    null,
                    null
                )?.use { c ->
                    if (c.moveToFirst()) c.getString(0) else null
                } ?: "Selected Folder"
            }
        } catch (_: Exception) {
            "Selected Folder"
        }
    }

    suspend fun scanLocalAudio(
        existingById: Map<String, AudioTrack> = emptyMap()
    ): List<AudioTrack> = withContext(Dispatchers.IO) {
        val tracks = mutableListOf<AudioTrack>()
        val collection = MediaStore.Audio.Media.EXTERNAL_CONTENT_URI
        val projection = buildList {
            add(MediaStore.Audio.Media._ID)
            add(MediaStore.Audio.Media.TITLE)
            add(MediaStore.Audio.Media.ARTIST)
            add(MediaStore.Audio.Media.ALBUM)
            add(MediaStore.Audio.Media.ALBUM_ID)
            add(MediaStore.Audio.Media.DURATION)
            add(MediaStore.Audio.Media.MIME_TYPE)
            add(MediaStore.Audio.Media.DISPLAY_NAME)
            add(MediaStore.Audio.Media.DATE_ADDED)
            add(MediaStore.Audio.Media.SIZE)
            add(MediaStore.Audio.Media.TRACK)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                add(MediaStore.Audio.Media.BITRATE)
                add(MediaStore.Audio.Media.CD_TRACK_NUMBER)
                add(MediaStore.Audio.Media.DISC_NUMBER)
            }
        }.toTypedArray()

        val selection = "${MediaStore.Audio.Media.DURATION} > 0"
        val sortOrder = "${MediaStore.Audio.Media.TITLE} ASC"

        try {
            context.contentResolver.query(
                collection,
                projection,
                selection,
                null,
                sortOrder
            )?.use { cursor ->
                val idCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media._ID)
                val titleCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.TITLE)
                val artistCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ARTIST)
                val albumCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM)
                val albumIdCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.ALBUM_ID)
                val durationCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DURATION)
                val mimeCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.MIME_TYPE)
                val displayNameCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DISPLAY_NAME)
                val dateAddedCol = cursor.getColumnIndexOrThrow(MediaStore.Audio.Media.DATE_ADDED)
                val sizeCol = cursor.getColumnIndex(MediaStore.Audio.Media.SIZE)
                val trackCol = cursor.getColumnIndex(MediaStore.Audio.Media.TRACK)
                val bitrateCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.BITRATE)
                } else {
                    -1
                }
                val cdTrackCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.CD_TRACK_NUMBER)
                } else {
                    -1
                }
                val discCol = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
                    cursor.getColumnIndex(MediaStore.Audio.Media.DISC_NUMBER)
                } else {
                    -1
                }

                val albumArtBase = Uri.parse("content://media/external/audio/albumart")

                while (cursor.moveToNext()) {
                    val id = cursor.getLong(idCol)
                    val idStr = id.toString()
                    val contentUri = ContentUris.withAppendedId(collection, id)
                    val displayName = cursor.getString(displayNameCol) ?: "Unknown"
                    val mimeType = cursor.getString(mimeCol) ?: ""
                    val isFlac = mimeType.contains("flac", ignoreCase = true) ||
                        displayName.endsWith(".flac", ignoreCase = true)

                    val title = cursor.getString(titleCol)?.takeIf { it.isNotBlank() }
                        ?: displayName.substringBeforeLast('.')
                    val artist = cursor.getString(artistCol)?.takeIf {
                        it.isNotBlank() && it != "<unknown>"
                    } ?: "Unknown Artist"
                    val album = cursor.getString(albumCol)?.takeIf {
                        it.isNotBlank() && it != "<unknown>"
                    } ?: "Local Library"
                    val durationMs = cursor.getLong(durationCol)
                    val albumId = cursor.getLong(albumIdCol)
                    val dateAddedSec = cursor.getLong(dateAddedCol)
                    val fileSizeBytes = if (sizeCol >= 0 && !cursor.isNull(sizeCol)) cursor.getLong(sizeCol) else 0L
                    val rawBitrateBps = if (bitrateCol >= 0 && !cursor.isNull(bitrateCol)) cursor.getInt(bitrateCol) else 0
                    val mediaStoreBitrateKbps = (rawBitrateBps / 1000).takeIf { it > 0 }
                    val rawTrackInt = if (trackCol >= 0 && !cursor.isNull(trackCol)) cursor.getInt(trackCol) else 0
                    val (decodedDisc, decodedTrack) = TrackSorting.decodeMediaStoreTrackField(rawTrackInt)
                    val cdTrackTag = if (cdTrackCol >= 0 && !cursor.isNull(cdTrackCol)) {
                        TrackSorting.parseTrackOrDiscTag(cursor.getString(cdTrackCol))
                    } else null
                    val discTag = if (discCol >= 0 && !cursor.isNull(discCol)) {
                        TrackSorting.parseTrackOrDiscTag(cursor.getString(discCol))
                    } else null
                    val albumArtUri = if (albumId > 0) ContentUris.withAppendedId(albumArtBase, albumId) else null
                    val cached = existingById[idStr]
                    val keepTechMeta = cached != null &&
                        cached.displayName == displayName &&
                        cached.durationMs == durationMs

                    val resolvedBitrateKbps = (if (keepTechMeta) cached.bitrateKbps else null)
                        ?: mediaStoreBitrateKbps
                        ?: estimateBitrateKbps(fileSizeBytes, durationMs)
                    val resolvedTrackNum = cdTrackTag ?: decodedTrack ?: (if (keepTechMeta) cached.trackNumber else null)
                    val resolvedDiscNum = discTag ?: decodedDisc ?: (if (keepTechMeta) cached.discNumber else null)

                    tracks.add(
                        AudioTrack(
                            id = idStr,
                            uriString = contentUri.toString(),
                            title = title,
                            artist = artist,
                            album = album,
                            durationMs = durationMs,
                            mimeType = mimeType,
                            displayName = displayName,
                            isFlac = isFlac || (keepTechMeta && cached.isFlac),
                            sampleRateHz = if (keepTechMeta) cached.sampleRateHz else null,
                            bitDepth = if (keepTechMeta) cached.bitDepth else null,
                            channels = if (keepTechMeta) cached.channels else null,
                            bitrateKbps = resolvedBitrateKbps,
                            trackNumber = resolvedTrackNum,
                            discNumber = resolvedDiscNum,
                            albumArtUri = albumArtUri,
                            dateAddedSec = dateAddedSec
                        )
                    )
                }
            }
        } catch (_: SecurityException) {
            // Permission not granted; user can use SAF folder or document picker
        }

        tracks
    }

    suspend fun resolvePickedUris(uris: List<Uri>): List<AudioTrack> = withContext(Dispatchers.IO) {
        uris.map { uri ->
            val resolver = context.contentResolver
            var displayName = uri.lastPathSegment?.substringAfterLast('/') ?: "Audio File"
            var fileSizeBytes = 0L
            try {
                resolver.query(
                    uri,
                    arrayOf(OpenableColumns.DISPLAY_NAME, OpenableColumns.SIZE),
                    null,
                    null,
                    null
                )?.use { c ->
                    if (c.moveToFirst()) {
                        val nameIdx = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                        if (nameIdx >= 0) {
                            c.getString(nameIdx)?.let { displayName = it }
                        }
                        val sizeIdx = c.getColumnIndex(OpenableColumns.SIZE)
                        if (sizeIdx >= 0 && !c.isNull(sizeIdx)) {
                            fileSizeBytes = c.getLong(sizeIdx)
                        }
                    }
                }
            } catch (_: Exception) {
            }

            val mimeType = resolver.getType(uri)
                ?: if (displayName.endsWith(".flac", true)) "audio/flac" else "audio/*"
            buildTrackFromUri(
                uri = uri,
                displayName = displayName,
                mimeType = mimeType,
                dateAddedSec = System.currentTimeMillis() / 1000L,
                fileSizeBytes = fileSizeBytes
            )
        }
    }

    private fun buildTrackFromUri(
        uri: Uri,
        displayName: String,
        mimeType: String,
        dateAddedSec: Long,
        fileSizeBytes: Long = 0L
    ): AudioTrack {
        val resolver = context.contentResolver
        val looksLikeFlac = mimeType.contains("flac", ignoreCase = true) ||
            displayName.endsWith(".flac", ignoreCase = true)

        val flacMeta = if (looksLikeFlac) {
            FlacMetadataParser.parse(
                contentResolver = resolver,
                uri = uri,
                includeArtwork = false,
                knownFileSizeBytes = fileSizeBytes.takeIf { it > 0L }
            )
        } else {
            FlacMetadataResult()
        }

        val isFlac = flacMeta.isFlacStream || looksLikeFlac
        var title = flacMeta.title
        var artist = flacMeta.artist
        var album = flacMeta.album
        var trackNumber = flacMeta.trackNumber
        var discNumber = flacMeta.discNumber
        var durationMs = flacMeta.technicalInfo?.durationMs ?: 0L
        var bitrateKbps = flacMeta.bitrateKbps ?: flacMeta.technicalInfo?.bitrateKbps

        if (title == null || artist == null || durationMs <= 0L || bitrateKbps == null || trackNumber == null) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, uri)
                if (title.isNullOrBlank()) {
                    title = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_TITLE)
                }
                if (artist.isNullOrBlank()) {
                    artist = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ARTIST)
                }
                if (album.isNullOrBlank()) {
                    album = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_ALBUM)
                }
                if (trackNumber == null) {
                    trackNumber = TrackSorting.parseTrackOrDiscTag(
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_CD_TRACK_NUMBER)
                    )
                }
                if (discNumber == null) {
                    discNumber = TrackSorting.parseTrackOrDiscTag(
                        retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DISC_NUMBER)
                    )
                }
                if (durationMs <= 0L) {
                    durationMs = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_DURATION)
                        ?.toLongOrNull() ?: 0L
                }
                if (bitrateKbps == null) {
                    bitrateKbps = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        ?.toIntOrNull()
                        ?.let { it / 1000 }
                        ?.takeIf { it > 0 }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

        if (bitrateKbps == null) {
            bitrateKbps = estimateBitrateKbps(fileSizeBytes, durationMs)
        }

        return AudioTrack(
            id = uri.toString(),
            uriString = uri.toString(),
            title = title?.takeIf { it.isNotBlank() } ?: displayName.substringBeforeLast('.'),
            artist = artist?.takeIf { it.isNotBlank() } ?: "Unknown Artist",
            album = album?.takeIf { it.isNotBlank() } ?: "Local Folder",
            durationMs = durationMs,
            mimeType = mimeType,
            displayName = displayName,
            isFlac = isFlac,
            sampleRateHz = flacMeta.technicalInfo?.sampleRateHz,
            bitDepth = flacMeta.technicalInfo?.bitDepth,
            channels = flacMeta.technicalInfo?.channels,
            bitrateKbps = bitrateKbps,
            trackNumber = trackNumber,
            discNumber = discNumber,
            dateAddedSec = dateAddedSec
        )
    }

    private fun estimateBitrateKbps(fileSizeBytes: Long, durationMs: Long): Int? {
        if (fileSizeBytes <= 0L || durationMs <= 0L) return null
        return ((fileSizeBytes * 8L) / durationMs).toInt().takeIf { it > 0 }
    }

    private fun isSupportedAudio(displayName: String, mimeType: String): Boolean {
        if (displayName.startsWith(".")) return false
        if (mimeType.startsWith("audio/", ignoreCase = true)) return true
        val ext = displayName.substringAfterLast('.', "").lowercase()
        return ext in audioExtensions
    }

    suspend fun loadTrackDetails(track: AudioTrack): FlacMetadataResult = withContext(Dispatchers.IO) {
        val flacMeta = FlacMetadataParser.parse(context.contentResolver, track.uri, maxArtworkPx = 720, includeArtwork = true)
        var resolvedBitrate = flacMeta.bitrateKbps ?: flacMeta.technicalInfo?.bitrateKbps ?: track.bitrateKbps

        var fallbackBitmap: Bitmap? = flacMeta.artworkBitmap
        if (fallbackBitmap == null || resolvedBitrate == null) {
            val retriever = MediaMetadataRetriever()
            try {
                retriever.setDataSource(context, track.uri)
                if (fallbackBitmap == null) {
                    val embedded = retriever.embeddedPicture
                    if (embedded != null) {
                        fallbackBitmap = BitmapFactory.decodeByteArray(embedded, 0, embedded.size)
                    }
                }
                if (resolvedBitrate == null) {
                    resolvedBitrate = retriever.extractMetadata(MediaMetadataRetriever.METADATA_KEY_BITRATE)
                        ?.toIntOrNull()
                        ?.let { it / 1000 }
                        ?.takeIf { it > 0 }
                }
            } catch (_: Exception) {
            } finally {
                try {
                    retriever.release()
                } catch (_: Exception) {
                }
            }
        }

        if (fallbackBitmap == null) {
            val artUri = track.albumArtUri
            if (artUri != null) {
                fallbackBitmap = try {
                    context.contentResolver.openInputStream(artUri)?.use { stream ->
                        BitmapFactory.decodeStream(stream)
                    }
                } catch (_: Exception) {
                    null
                }
            }
        }

        flacMeta.copy(
            artworkBitmap = fallbackBitmap,
            bitrateKbps = resolvedBitrate
        )
    }
}
