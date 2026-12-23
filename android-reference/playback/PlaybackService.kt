package com.example.myapplication.playback

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.audio.AudioSink
import androidx.media3.exoplayer.audio.DefaultAudioSink
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.example.myapplication.MainActivity
import com.example.myapplication.data.AudioTrack
import com.example.myapplication.data.LibraryPreferences

@OptIn(UnstableApi::class)
class PlaybackService : MediaSessionService() {

    private var mediaSession: MediaSession? = null
    private var crossfadeAutoMixEngine: CrossfadeAutoMixEngine? = null
    private lateinit var preferences: LibraryPreferences

    override fun onCreate() {
        super.onCreate()
        preferences = LibraryPreferences(applicationContext)
        val savedConfig = preferences.loadConfig()
        PlaybackBridge.updateTransitionConfig(
            crossfadeDurationSec = savedConfig.crossfadeDurationSec,
            autoMixEnabled = savedConfig.autoMixEnabled
        )

        val hapticProcessor = MediaHapticAudioProcessor { metrics ->
            PlaybackBridge.onPcmMetrics(applicationContext, metrics)
        }

        val renderersFactory = object : DefaultRenderersFactory(this) {
            override fun buildAudioSink(
                context: Context,
                enableFloatOutput: Boolean,
                enableAudioOutputPlaybackParams: Boolean
            ): AudioSink {
                return DefaultAudioSink.Builder(context)
                    .setEnableFloatOutput(enableFloatOutput)
                    .setAudioProcessors(arrayOf(hapticProcessor))
                    .build()
            }
        }

        val audioAttributes = AudioAttributes.Builder()
            .setUsage(C.USAGE_MEDIA)
            .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
            .build()

        val player = ExoPlayer.Builder(this, renderersFactory)
            .setAudioAttributes(audioAttributes, true)
            .setHandleAudioBecomingNoisy(true)
            .build()

        player.addListener(object : Player.Listener {
            override fun onIsPlayingChanged(isPlaying: Boolean) {
                if (!isPlaying) {
                    PlaybackBridge.resetPulse()
                    persistCurrentPlayback(player, commitImmediately = false)
                }
            }

            override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                if (mediaItem != null) {
                    val pos = player.currentPosition.coerceAtLeast(0L)
                    if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED &&
                        !player.playWhenReady &&
                        pos == 0L
                    ) {
                        val existing = preferences.loadLastPlayed()
                        if (existing.trackId == mediaItem.mediaId && existing.positionMs > 0L) {
                            return
                        }
                    }
                    persistMediaItem(
                        mediaItem = mediaItem,
                        positionMs = pos,
                        durationMs = player.duration.takeIf { it > 0L } ?: 0L,
                        commitImmediately = false
                    )
                }
            }

            override fun onAudioSessionIdChanged(audioSessionId: Int) {
                PlaybackBridge.onAudioSessionIdChanged(audioSessionId)
            }
        })
        if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET) {
            PlaybackBridge.onAudioSessionIdChanged(player.audioSessionId)
        }

        val launchIntent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingFlags = PendingIntent.FLAG_UPDATE_CURRENT or
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) PendingIntent.FLAG_IMMUTABLE else 0
        val sessionActivityPendingIntent = PendingIntent.getActivity(this, 0, launchIntent, pendingFlags)

        mediaSession = MediaSession.Builder(this, player)
            .setSessionActivity(sessionActivityPendingIntent)
            .build()

        crossfadeAutoMixEngine = CrossfadeAutoMixEngine(
            context = applicationContext,
            mainPlayer = player,
            audioAttributes = audioAttributes
        )
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? {
        return mediaSession
    }

    override fun onTaskRemoved(rootIntent: Intent?) {
        crossfadeAutoMixEngine?.release()
        crossfadeAutoMixEngine = null
        val player = mediaSession?.player
        if (player != null) {
            persistCurrentPlayback(player, commitImmediately = true)
            player.playWhenReady = false
            player.pause()
            player.stop()
            player.clearMediaItems()
        }
        PlaybackBridge.resetPulse()
        stopSelf()
    }

    override fun onDestroy() {
        crossfadeAutoMixEngine?.release()
        crossfadeAutoMixEngine = null
        mediaSession?.player?.let { player ->
            persistCurrentPlayback(player, commitImmediately = true)
        }
        PlaybackBridge.resetPulse()
        PlaybackBridge.equalizerController.release()
        mediaSession?.run {
            player.release()
            release()
        }
        mediaSession = null
        super.onDestroy()
    }

    private fun persistCurrentPlayback(player: Player, commitImmediately: Boolean) {
        val currentItem = player.currentMediaItem ?: return
        persistMediaItem(
            mediaItem = currentItem,
            positionMs = player.currentPosition.coerceAtLeast(0L),
            durationMs = player.duration.takeIf { it > 0L } ?: 0L,
            commitImmediately = commitImmediately
        )
    }

    private fun persistMediaItem(
        mediaItem: MediaItem,
        positionMs: Long,
        durationMs: Long,
        commitImmediately: Boolean
    ) {
        val trackId = mediaItem.mediaId.takeIf { it.isNotBlank() }
        val trackUri = mediaItem.localConfiguration?.uri?.toString()
            ?: mediaItem.requestMetadata.mediaUri?.toString()
        if (trackId == null && trackUri == null) return

        // Preserve richer trackSnapshot when the same track is already saved;
        // otherwise build a fallback snapshot from MediaMetadata so notification skips persist cleanly.
        val existing = preferences.loadLastPlayed()
        val sameTrack = existing.trackId != null && existing.trackId == trackId
        val fallbackSnapshot = if (!sameTrack && !trackId.isNullOrBlank() && !trackUri.isNullOrBlank()) {
            val title = mediaItem.mediaMetadata.title?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Track"
            val artist = mediaItem.mediaMetadata.artist?.toString()?.takeIf { it.isNotBlank() } ?: "Unknown Artist"
            val album = mediaItem.mediaMetadata.albumTitle?.toString()?.takeIf { it.isNotBlank() } ?: "Local Library"
            AudioTrack(
                id = trackId,
                uriString = trackUri,
                title = title,
                artist = artist,
                album = album,
                durationMs = durationMs,
                mimeType = mediaItem.localConfiguration?.mimeType ?: "audio/*",
                displayName = title,
                isFlac = mediaItem.localConfiguration?.mimeType?.contains("flac", ignoreCase = true) == true ||
                    trackUri.endsWith(".flac", ignoreCase = true)
            )
        } else {
            null
        }

        preferences.saveLastPlayed(
            trackId = trackId,
            trackUri = trackUri,
            positionMs = positionMs,
            trackSnapshot = fallbackSnapshot,
            commitImmediately = commitImmediately
        )
    }
}
