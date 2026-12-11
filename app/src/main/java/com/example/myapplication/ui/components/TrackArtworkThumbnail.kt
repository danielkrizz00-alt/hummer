package com.example.myapplication.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.FlacMetadataParser
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

/**
 * In-memory LRU thumbnail cache shared across Library Songs, Albums, Artists, and Mini-Player.
 * Extracts downsampled cover art from embedded FLAC PICTURE blocks, MediaMetadataRetriever,
 * or MediaStore album art URIs without blocking the main thread.
 */
object LibraryArtworkCache {

    private const val MAX_CACHE_KB = 16 * 1024 // 16 MB thumbnail budget

    private val bitmapCache = object : LruCache<String, Bitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: Bitmap): Int {
            return (value.byteCount / 1024).coerceAtLeast(1)
        }
    }

    private val missKeys = ConcurrentHashMap.newKeySet<String>()

    fun getCached(key: String): Bitmap? = bitmapCache.get(key)

    fun isKnownMiss(key: String): Boolean = missKeys.contains(key)

    suspend fun loadForTracks(
        context: Context,
        cacheKey: String,
        candidateTracks: List<AudioTrack>,
        maxDimPx: Int = 280
    ): Bitmap? {
        bitmapCache.get(cacheKey)?.let { return it }
        if (missKeys.contains(cacheKey)) return null

        val loaded = withContext(Dispatchers.IO) {
            // Try up to 3 representative tracks for an album/artist group
            for (track in candidateTracks.take(3)) {
                val trackKey = track.uriString
                bitmapCache.get(trackKey)?.let { return@withContext it }
                if (missKeys.contains(trackKey)) continue

                val bmp = decodeTrackThumbnail(context, track, maxDimPx)
                if (bmp != null) {
                    bitmapCache.put(trackKey, bmp)
                    return@withContext bmp
                } else {
                    missKeys.add(trackKey)
                }
            }
            null
        }

        if (loaded != null) {
            bitmapCache.put(cacheKey, loaded)
        } else {
            missKeys.add(cacheKey)
        }
        return loaded
    }

    private fun decodeTrackThumbnail(
        context: Context,
        track: AudioTrack,
        maxDimPx: Int
    ): Bitmap? {
        // 1. Direct FLAC PICTURE block extraction (works seamlessly for SAF folder URIs too)
        if (track.isFlac) {
            val flacArt = try {
                FlacMetadataParser.parse(
                    contentResolver = context.contentResolver,
                    uri = track.uri,
                    maxArtworkPx = maxDimPx,
                    includeArtwork = true
                ).artworkBitmap
            } catch (_: Exception) {
                null
            }
            if (flacArt != null) return flacArt
        }

        // 2. Embedded picture via MediaMetadataRetriever (MP3, M4A, OGG, FLAC fallback)
        val retriever = MediaMetadataRetriever()
        try {
            retriever.setDataSource(context, track.uri)
            val embedded = retriever.embeddedPicture
            if (embedded != null) {
                decodeSampledBytes(embedded, maxDimPx)?.let { return it }
            }
        } catch (_: Exception) {
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }

        // 3. MediaStore album art content URI fallback
        val artUri = track.albumArtUri ?: return null
        return try {
            context.contentResolver.openInputStream(artUri)?.use { stream ->
                val bytes = stream.readBytes()
                decodeSampledBytes(bytes, maxDimPx)
            }
        } catch (_: Exception) {
            null
        }
    }

    private fun decodeSampledBytes(bytes: ByteArray, maxDimPx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val longest = max(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return null
            var sampleSize = 1
            while (longest / sampleSize > maxDimPx * 2) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply { inSampleSize = sampleSize }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }
}

/**
 * Reusable async artwork container with crisp Material 3 icon fallback and smooth fade-in.
 */
@Composable
fun TrackArtworkThumbnail(
    cacheKey: String,
    candidateTracks: List<AudioTrack>,
    fallbackIcon: ImageVector,
    contentDescription: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    iconSize: Dp = 24.dp,
    maxDimPx: Int = 280,
    overlayContent: (@Composable () -> Unit)? = null
) {
    val context = LocalContext.current
    var bitmap by remember(cacheKey) { mutableStateOf(LibraryArtworkCache.getCached(cacheKey)) }

    LaunchedEffect(cacheKey) {
        if (bitmap == null && !LibraryArtworkCache.isKnownMiss(cacheKey) && candidateTracks.isNotEmpty()) {
            bitmap = LibraryArtworkCache.loadForTracks(
                context = context,
                cacheKey = cacheKey,
                candidateTracks = candidateTracks,
                maxDimPx = maxDimPx
            )
        }
    }

    val imageBitmap = remember(bitmap) { bitmap?.asImageBitmap() }

    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = fallbackIcon,
            contentDescription = if (imageBitmap == null) contentDescription else null,
            tint = iconTint,
            modifier = Modifier.size(iconSize)
        )

        AnimatedVisibility(
            visible = imageBitmap != null,
            enter = fadeIn(tween(200)),
            modifier = Modifier.fillMaxSize()
        ) {
            imageBitmap?.let { bmp ->
                Image(
                    bitmap = bmp,
                    contentDescription = contentDescription,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            }
        }

        overlayContent?.invoke()
    }
}
