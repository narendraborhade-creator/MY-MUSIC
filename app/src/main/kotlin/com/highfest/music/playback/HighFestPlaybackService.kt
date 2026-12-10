package com.highfest.music.playback

import android.content.Intent
import androidx.annotation.OptIn
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import com.highfest.music.data.LibraryPreferencesRepository
import com.highfest.music.data.LocalMusicScanner
import com.highfest.music.widget.HighFestWidgetUpdater
import com.highfest.music.widget.LivePlaybackBridge
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

class HighFestPlaybackService : MediaSessionService() {

  companion object {
    private const val WIDGET_TICK_INTERVAL_MS = 4_000L
    private val _activeAudioSessionId = MutableStateFlow(0)
    val activeAudioSessionId: StateFlow<Int> = _activeAudioSessionId.asStateFlow()
  }

  private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
  private lateinit var prefsRepo: LibraryPreferencesRepository
  private var mediaSession: MediaSession? = null
  private var progressTickerJob: Job? = null
  private var canAutoAdvanceOnEnd: Boolean = false
  private var lastRecordedMediaId: String? = null

  @OptIn(UnstableApi::class)
  override fun onCreate() {
    super.onCreate()
    prefsRepo = LibraryPreferencesRepository(applicationContext)
    LibraryPreferencesRepository.onWidgetSyncRequested = { ctx ->
      HighFestWidgetUpdater.requestUpdate(ctx)
    }

    val audioAttributes = AudioAttributes.Builder()
      .setUsage(C.USAGE_MEDIA)
      .setContentType(C.AUDIO_CONTENT_TYPE_MUSIC)
      .build()

    val player = ExoPlayer.Builder(this)
      .setAudioAttributes(audioAttributes, true)
      .setHandleAudioBecomingNoisy(true)
      .build()

    if (player.audioSessionId != C.AUDIO_SESSION_ID_UNSET && player.audioSessionId > 0) {
      _activeAudioSessionId.value = player.audioSessionId
    }

    player.addListener(object : Player.Listener {
      override fun onAudioSessionIdChanged(audioSessionId: Int) {
        if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
          _activeAudioSessionId.value = audioSessionId
        }
      }

      override fun onIsPlayingChanged(isPlaying: Boolean) {
        syncBridgeAndWidget(player)
        updateProgressTicker(player)
      }

      override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_READY) {
          canAutoAdvanceOnEnd = true
        }
        syncBridgeAndWidget(player)
        updateProgressTicker(player)
        if (playbackState == Player.STATE_ENDED && !LivePlaybackBridge.isUiControllerAttached) {
          handlePlaybackEnded(player)
        }
      }

      override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
        syncBridgeAndWidget(player)
        if (!LivePlaybackBridge.isUiControllerAttached) {
          val track = mediaItem?.toTrackOrNull()
          val mediaId = mediaItem?.mediaId
          if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO && player.playWhenReady) {
            serviceScope.launch {
              val autoPlayEnabled = withContext(Dispatchers.IO) { prefsRepo.getCurrentAutoPlayNext() }
              if (!autoPlayEnabled && player.playWhenReady) {
                player.pause()
              }
            }
          }
          if (track != null && mediaId != null && mediaId != lastRecordedMediaId) {
            lastRecordedMediaId = mediaId
            serviceScope.launch(Dispatchers.IO) {
              prefsRepo.recordTrackPlayed(track.id)
            }
          }
        }
      }

      override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
        syncBridgeAndWidget(player)
      }

      override fun onRepeatModeChanged(repeatMode: Int) {
        syncBridgeAndWidget(player)
      }

      override fun onTimelineChanged(timeline: Timeline, reason: Int) {
        syncBridgeAndWidget(player)
      }

      override fun onPositionDiscontinuity(
        oldPosition: Player.PositionInfo,
        newPosition: Player.PositionInfo,
        reason: Int
      ) {
        syncBridgeAndWidget(player)
      }
    })

    mediaSession = MediaSession.Builder(this, player).build()
  }

  private fun syncBridgeAndWidget(player: Player) {
    LivePlaybackBridge.updateFromPlayer(player)
    HighFestWidgetUpdater.requestUpdate(this)
  }

  private fun updateProgressTicker(player: Player) {
    if (!player.isPlaying || !HighFestWidgetUpdater.hasActiveWidgets(this)) {
      progressTickerJob?.cancel()
      progressTickerJob = null
      return
    }
    if (progressTickerJob?.isActive == true) return
    progressTickerJob = serviceScope.launch {
      while (isActive) {
        delay(WIDGET_TICK_INTERVAL_MS)
        if (!player.isPlaying || !HighFestWidgetUpdater.hasActiveWidgets(this@HighFestPlaybackService)) {
          break
        }
        LivePlaybackBridge.updateFromPlayer(player)
        HighFestWidgetUpdater.requestUpdate(this@HighFestPlaybackService)
      }
      progressTickerJob = null
    }
  }

  private fun handlePlaybackEnded(player: Player) {
    if (!canAutoAdvanceOnEnd || !player.playWhenReady) return
    if (player.repeatMode == Player.REPEAT_MODE_ONE) return

    canAutoAdvanceOnEnd = false
    serviceScope.launch {
      val autoPlayEnabled = withContext(Dispatchers.IO) { prefsRepo.getCurrentAutoPlayNext() }
      if (!autoPlayEnabled) return@launch

      if (player.hasNextMediaItem()) {
        player.seekToNextMediaItem()
        player.play()
        return@launch
      }

      val currentQueue = (0 until player.mediaItemCount).mapNotNull { index ->
        player.getMediaItemAt(index).toTrackOrNull()
      }
      val currentIndex = player.currentMediaItemIndex
      val currentTrack = player.currentMediaItem?.toTrackOrNull()
        ?: currentQueue.getOrNull(currentIndex)
      val libraryTracks = withContext(Dispatchers.IO) {
        LocalMusicScanner(this@HighFestPlaybackService).scanLocalAudio()
      }
      val resolution = AutoPlayNextResolver.resolveNext(
        currentTrack = currentTrack,
        currentQueue = currentQueue,
        libraryTracks = libraryTracks,
        currentIndex = currentIndex,
        shuffleEnabled = player.shuffleModeEnabled
      ) ?: return@launch

      val items = resolution.tracks.map { TrackMediaItemCodec.toMediaItem(it) }
      player.setMediaItems(items, resolution.startIndex, 0L)
      player.prepare()
      player.play()
    }
  }

  override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession? = mediaSession

  override fun onTaskRemoved(rootIntent: Intent?) {
    val player = mediaSession?.player
    if (player == null || !player.playWhenReady || player.mediaItemCount == 0 ||
      player.playbackState == Player.STATE_ENDED
    ) {
      stopSelf()
    }
  }

  override fun onDestroy() {
    progressTickerJob?.cancel()
    progressTickerJob = null
    serviceScope.cancel()
    LivePlaybackBridge.clearSession()
    mediaSession?.run {
      player.release()
      release()
      mediaSession = null
    }
    _activeAudioSessionId.value = 0
    super.onDestroy()
  }
}
