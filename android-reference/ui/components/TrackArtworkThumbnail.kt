package com.example.myapplication.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.media.MediaMetadataRetriever
import android.util.LruCache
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
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.FlacMetadataParser
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.max

/**
 * Low-memory, throttled, disk-backed thumbnail cache shared across Library Songs, Albums, Artists,
 * Queue, Coupled Songs, and Mini-Player.
 *
 * Key optimizations for low-end devices:
 * - Bounded decode concurrency (`limitedParallelism(2)`) prevents thread/IO starvation while flinging.
 * - In-flight request deduplication prevents decoding the same album art multiple times in parallel.
 * - Shared album cache keys reuse a single decoded thumbnail across every track in the same album.
 * - Uses [FlacMetadataParser.extractArtworkOnly] (skips lyrics/Vorbis/file-size queries & stops at cover).
 * - Decodes in RGB_565 (50% less RAM & GPU upload bandwidth) and caches pre-wrapped [ImageBitmap]s.
 * - Persists tiny compressed JPEG thumbnails in `cacheDir/hummer_art_cache` for instant repeat loads.
 */
object LibraryArtworkCache {

    private const val MAX_CACHE_KB = 12 * 1024 // 12 MB budget holds ~300–400 RGB_565 thumbnails
    private const val DISK_CACHE_DIR = "hummer_art_cache"
    private const val MAX_DISK_CACHE_FILES = 600

    private data class CachedThumb(
        val imageBitmap: ImageBitmap,
        val sizeKb: Int
    )

    private val imageCache = object : LruCache<String, CachedThumb>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: CachedThumb): Int = value.sizeKb
    }

    private val missKeys = ConcurrentHashMap.newKeySet<String>()
    private val inFlight = ConcurrentHashMap<String, CompletableDeferred<ImageBitmap?>>()

    @OptIn(ExperimentalCoroutinesApi::class)
    private val decodeDispatcher = Dispatchers.IO.limitedParallelism(2)

    /**
     * Shares a single cached thumbnail across all songs belonging to the same album so a 15-track
     * album is decoded once instead of 15 times.
     */
    fun trackCacheKey(track: AudioTrack): String {
        val album = track.album.trim()
        if (album.isNotEmpty() && !album.equals("Unknown Album", ignoreCase = true)) {
            val albumArtId = track.albumArtUri?.toString()
            return if (!albumArtId.isNullOrBlank()) {
                "alb_uri:$albumArtId"
            } else {
                "alb:${album.lowercase()}|${track.artist.trim().lowercase()}"
            }
        }
        return "trk:${track.uriString}"
    }

    fun getCached(key: String): ImageBitmap? = imageCache.get(key)?.imageBitmap

    fun isKnownMiss(key: String): Boolean = missKeys.contains(key)

    suspend fun loadForTrack(
        context: Context,
        cacheKey: String,
        track: AudioTrack,
        maxDimPx: Int = 160
    ): ImageBitmap? {
        imageCache.get(cacheKey)?.let { return it.imageBitmap }
        if (missKeys.contains(cacheKey)) return null
        return loadDeduplicated(cacheKey) {
            loadSingleTrackBitmap(context, cacheKey, track, maxDimPx)
        }
    }

    suspend fun loadForTracks(
        context: Context,
        cacheKey: String,
        candidateTracks: List<AudioTrack>,
        maxDimPx: Int = 220
    ): ImageBitmap? {
        imageCache.get(cacheKey)?.let { return it.imageBitmap }
        if (missKeys.contains(cacheKey)) return null
        if (candidateTracks.isEmpty()) return null

        // Fast-path check if any representative track is already in memory cache
        val limit = candidateTracks.size.coerceAtMost(3)
        for (i in 0 until limit) {
            val sharedKey = trackCacheKey(candidateTracks[i])
            imageCache.get(sharedKey)?.let { existing ->
                imageCache.put(cacheKey, existing)
                return existing.imageBitmap
            }
        }

        return loadDeduplicated(cacheKey) {
            // Check disk cache for the group key first
            readDiskCache(context, cacheKey, maxDimPx)?.let { return@loadDeduplicated it }

            for (i in 0 until limit) {
                val track = candidateTracks[i]
                val sharedKey = trackCacheKey(track)
                val cachedShared = imageCache.get(sharedKey)
                if (cachedShared != null) {
                    imageCache.put(cacheKey, cachedShared)
                    return@loadDeduplicated null
                }
                if (missKeys.contains(sharedKey)) continue

                val bmp = readDiskCache(context, sharedKey, maxDimPx)
                    ?: decodeTrackThumbnail(context, track, maxDimPx)?.also { decoded ->
                        writeDiskCache(context, sharedKey, decoded)
                    }
                if (bmp != null) {
                    val wrapped = wrapBitmap(bmp)
                    imageCache.put(sharedKey, wrapped)
                    if (sharedKey != cacheKey) {
                        writeDiskCache(context, cacheKey, bmp)
                    }
                    return@loadDeduplicated bmp
                } else {
                    missKeys.add(sharedKey)
                }
            }
            null
        }
    }

    private suspend fun loadDeduplicated(
        cacheKey: String,
        loader: () -> Bitmap?
    ): ImageBitmap? {
        imageCache.get(cacheKey)?.let { return it.imageBitmap }
        if (missKeys.contains(cacheKey)) return null

        val newDeferred = CompletableDeferred<ImageBitmap?>()
        val existing = inFlight.putIfAbsent(cacheKey, newDeferred)
        if (existing != null) {
            return existing.await()
        }

        return try {
            val result = withContext(decodeDispatcher) {
                imageCache.get(cacheKey)?.imageBitmap ?: run {
                    val bmp = loader()
                    if (bmp != null) {
                        val wrapped = wrapBitmap(bmp)
                        imageCache.put(cacheKey, wrapped)
                        wrapped.imageBitmap
                    } else {
                        // In case an inner sharedKey already populated cache
                        imageCache.get(cacheKey)?.imageBitmap ?: run {
                            missKeys.add(cacheKey)
                            null
                        }
                    }
                }
            }
            newDeferred.complete(result)
            result
        } catch (ce: CancellationException) {
            newDeferred.cancel(ce)
            throw ce
        } catch (_: Throwable) {
            newDeferred.complete(null)
            null
        } finally {
            inFlight.remove(cacheKey, newDeferred)
        }
    }

    private fun loadSingleTrackBitmap(
        context: Context,
        cacheKey: String,
        track: AudioTrack,
        maxDimPx: Int
    ): Bitmap? {
        readDiskCache(context, cacheKey, maxDimPx)?.let { return it }
        val decoded = decodeTrackThumbnail(context, track, maxDimPx)
        if (decoded != null) {
            writeDiskCache(context, cacheKey, decoded)
        }
        return decoded
    }

    private fun wrapBitmap(bitmap: Bitmap): CachedThumb {
        val sizeKb = (bitmap.byteCount / 1024).coerceAtLeast(1)
        return CachedThumb(bitmap.asImageBitmap(), sizeKb)
    }

    private fun decodeTrackThumbnail(
        context: Context,
        track: AudioTrack,
        maxDimPx: Int
    ): Bitmap? {
        // 1. Fast artwork-only FLAC PICTURE extraction (skips Vorbis lyrics & file-size queries)
        if (track.isFlac) {
            val flacArt = FlacMetadataParser.extractArtworkOnly(
                contentResolver = context.contentResolver,
                uri = track.uri,
                maxArtworkPx = maxDimPx
            )
            if (flacArt != null) return flacArt
        }

        // 2. MediaStore album art content URI (faster & lighter than spawning MediaMetadataRetriever)
        val artUri = track.albumArtUri
        if (artUri != null) {
            val uriBitmap = try {
                context.contentResolver.openInputStream(artUri)?.use { stream ->
                    val bytes = stream.readBytes()
                    decodeSampledBytes(bytes, maxDimPx)
                }
            } catch (_: Exception) {
                null
            }
            if (uriBitmap != null) return uriBitmap
        }

        // 3. Embedded picture via MediaMetadataRetriever (MP3, M4A, OGG, or SAF fallback)
        val retriever = MediaMetadataRetriever()
        return try {
            retriever.setDataSource(context, track.uri)
            val embedded = retriever.embeddedPicture
            if (embedded != null) decodeSampledBytes(embedded, maxDimPx) else null
        } catch (_: Exception) {
            null
        } finally {
            try {
                retriever.release()
            } catch (_: Exception) {
            }
        }
    }

    private fun decodeSampledBytes(bytes: ByteArray, maxDimPx: Int): Bitmap? {
        return try {
            val bounds = BitmapFactory.Options().apply { inJustDecodeBounds = true }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, bounds)
            val longest = max(bounds.outWidth, bounds.outHeight)
            if (longest <= 0) return null
            var sampleSize = 1
            while (longest / (sampleSize * 2) >= maxDimPx) {
                sampleSize *= 2
            }
            val opts = BitmapFactory.Options().apply {
                inSampleSize = sampleSize
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            BitmapFactory.decodeByteArray(bytes, 0, bytes.size, opts)
        } catch (_: OutOfMemoryError) {
            null
        } catch (_: Exception) {
            null
        }
    }

    private fun diskFileFor(context: Context, key: String): File {
        val dir = File(context.cacheDir, DISK_CACHE_DIR)
        if (!dir.exists()) dir.mkdirs()
        return File(dir, "${hashKey(key)}.jpg")
    }

    private fun readDiskCache(context: Context, key: String, maxDimPx: Int): Bitmap? {
        return try {
            val file = diskFileFor(context, key)
            if (!file.isFile || file.length() <= 0L) return null
            val opts = BitmapFactory.Options().apply {
                inPreferredConfig = Bitmap.Config.RGB_565
            }
            val bmp = BitmapFactory.decodeFile(file.absolutePath, opts) ?: return null
            // If a much larger resolution is requested (e.g. album card vs tiny row), still usable;
            // only ignore if wildly tiny (< 48px)
            if (max(bmp.width, bmp.height) < (maxDimPx / 3).coerceAtLeast(48)) null else bmp
        } catch (_: Exception) {
            null
        }
    }

    private fun writeDiskCache(context: Context, key: String, bitmap: Bitmap) {
        try {
            val dir = File(context.cacheDir, DISK_CACHE_DIR)
            if (!dir.exists()) dir.mkdirs()
            val files = dir.listFiles()
            if (files != null && files.size > MAX_DISK_CACHE_FILES) {
                // Trim oldest ~150 thumbnails to keep disk cache compact
                files.sortedBy { it.lastModified() }.take(150).forEach { it.delete() }
            }
            val file = File(dir, "${hashKey(key)}.jpg")
            FileOutputStream(file).use { out ->
                bitmap.compress(Bitmap.CompressFormat.JPEG, 82, out)
            }
        } catch (_: Exception) {
        }
    }

    private fun hashKey(key: String): String {
        val digest = MessageDigest.getInstance("MD5").digest(key.toByteArray())
        val sb = StringBuilder(digest.size * 2)
        for (b in digest) {
            val v = b.toInt() and 0xFF
            sb.append(HEX_CHARS[v ushr 4])
            sb.append(HEX_CHARS[v and 0x0F])
        }
        return sb.toString()
    }

    private val HEX_CHARS = charArrayOf(
        '0', '1', '2', '3', '4', '5', '6', '7',
        '8', '9', 'a', 'b', 'c', 'd', 'e', 'f'
    )
}

/**
 * Lightweight single-track async artwork thumbnail (avoids per-row `listOf(track)` allocation
 * and shares cached thumbnails across songs in the same album).
 */
@Composable
fun TrackArtworkThumbnail(
    track: AudioTrack,
    fallbackIcon: ImageVector,
    contentDescription: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
    context: Context? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    iconSize: Dp = 24.dp,
    maxDimPx: Int = 160,
    overlayContent: (@Composable () -> Unit)? = null
) {
    val resolvedContext = context ?: LocalContext.current
    val cacheKey = remember(track.id, track.album, track.artist, track.albumArtUri) {
        LibraryArtworkCache.trackCacheKey(track)
    }
    var imageBitmap by remember(cacheKey) { mutableStateOf(LibraryArtworkCache.getCached(cacheKey)) }

    if (imageBitmap == null && !LibraryArtworkCache.isKnownMiss(cacheKey)) {
        LaunchedEffect(cacheKey) {
            imageBitmap = LibraryArtworkCache.loadForTrack(
                context = resolvedContext,
                cacheKey = cacheKey,
                track = track,
                maxDimPx = maxDimPx
            )
        }
    }

    ThumbnailSurfaceBox(
        imageBitmap = imageBitmap,
        fallbackIcon = fallbackIcon,
        contentDescription = contentDescription,
        shape = shape,
        containerColor = containerColor,
        iconTint = iconTint,
        iconSize = iconSize,
        overlayContent = overlayContent,
        modifier = modifier
    )
}

/**
 * Reusable async artwork container for album/artist groups with crisp Material 3 icon fallback.
 */
@Composable
fun TrackArtworkThumbnail(
    cacheKey: String,
    candidateTracks: List<AudioTrack>,
    fallbackIcon: ImageVector,
    contentDescription: String?,
    shape: Shape,
    modifier: Modifier = Modifier,
    context: Context? = null,
    containerColor: Color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
    iconTint: Color = MaterialTheme.colorScheme.onPrimaryContainer,
    iconSize: Dp = 24.dp,
    maxDimPx: Int = 220,
    overlayContent: (@Composable () -> Unit)? = null
) {
    val resolvedContext = context ?: LocalContext.current
    var imageBitmap by remember(cacheKey) { mutableStateOf(LibraryArtworkCache.getCached(cacheKey)) }

    if (imageBitmap == null && !LibraryArtworkCache.isKnownMiss(cacheKey) && candidateTracks.isNotEmpty()) {
        LaunchedEffect(cacheKey) {
            imageBitmap = LibraryArtworkCache.loadForTracks(
                context = resolvedContext,
                cacheKey = cacheKey,
                candidateTracks = candidateTracks,
                maxDimPx = maxDimPx
            )
        }
    }

    ThumbnailSurfaceBox(
        imageBitmap = imageBitmap,
        fallbackIcon = fallbackIcon,
        contentDescription = contentDescription,
        shape = shape,
        containerColor = containerColor,
        iconTint = iconTint,
        iconSize = iconSize,
        overlayContent = overlayContent,
        modifier = modifier
    )
}

@Composable
private fun ThumbnailSurfaceBox(
    imageBitmap: ImageBitmap?,
    fallbackIcon: ImageVector,
    contentDescription: String?,
    shape: Shape,
    containerColor: Color,
    iconTint: Color,
    iconSize: Dp,
    overlayContent: (@Composable () -> Unit)?,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .clip(shape)
            .background(containerColor),
        contentAlignment = Alignment.Center
    ) {
        if (imageBitmap != null) {
            Image(
                bitmap = imageBitmap,
                contentDescription = contentDescription,
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Icon(
                imageVector = fallbackIcon,
                contentDescription = contentDescription,
                tint = iconTint,
                modifier = Modifier.size(iconSize)
            )
        }

        overlayContent?.invoke()
    }
}
