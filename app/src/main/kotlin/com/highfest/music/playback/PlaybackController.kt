package com.highfest.music.playback

import android.content.ComponentName
import android.content.Context
import android.os.SystemClock
import androidx.core.content.ContextCompat
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.Timeline
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.highfest.music.data.Track
import com.highfest.music.widget.HighFestWidgetUpdater
import com.highfest.music.widget.LivePlaybackBridge
import kotlin.math.PI
import kotlin.math.abs
import kotlin.math.sin
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class PlaybackController(
  private val context: Context,
  private val scope: CoroutineScope,
  private val audioEffectsManager: AudioEffectsManager
) {

  private val _playbackState = MutableStateFlow(PlaybackUiState())
  val playbackState: StateFlow<PlaybackUiState> = _playbackState.asStateFlow()

  var onTrackStarted: ((Track) -> Unit)? = null
  var fallbackTracksProvider: (() -> List<Track>)? = null

  private var controllerFuture: ListenableFuture<MediaController>? = null
  private var controller: MediaController? = null
  private var pendingAction: ((MediaController) -> Unit)? = null
  private var tickerJob: Job? = null
  private var sleepTimerDeadlineElapsedMs: Long? = null
  private var lastStartedMediaId: String? = null
  private var canAutoAdvanceOnEnd: Boolean = false
  private var spectrumPhase = 0f

  private val playerListener = object : Player.Listener {
    override fun onIsPlayingChanged(isPlaying: Boolean) {
      syncFromController()
    }

    override fun onPlaybackStateChanged(playbackState: Int) {
      if (playbackState == Player.STATE_READY) {
        canAutoAdvanceOnEnd = true
      }
      syncFromController()
      if (playbackState == Player.STATE_ENDED) {
        handlePlaybackEnded()
      }
    }

    override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
      val player = controller
      if (player != null && player.playbackState == Player.STATE_READY) {
        canAutoAdvanceOnEnd = true
      }
      if (reason == Player.MEDIA_ITEM_TRANSITION_REASON_AUTO &&
        !_playbackState.value.autoPlayNext &&
        player != null &&
        player.playWhenReady
      ) {
        player.pause()
      }
      syncFromController()
      notifyTrackStartedIfNeeded()
    }

    override fun onShuffleModeEnabledChanged(shuffleModeEnabled: Boolean) {
      _playbackState.value = _playbackState.value.copy(shuffleEnabled = shuffleModeEnabled)
    }

    override fun onRepeatModeChanged(repeatMode: Int) {
      _playbackState.value = _playbackState.value.copy(repeatMode = mapRepeatMode(repeatMode))
    }

    override fun onPlaybackParametersChanged(playbackParameters: PlaybackParameters) {
      _playbackState.value = _playbackState.value.copy(playbackSpeed = playbackParameters.speed)
    }

    override fun onTimelineChanged(timeline: Timeline, reason: Int) {
      syncFromController()
    }

    override fun onAudioSessionIdChanged(audioSessionId: Int) {
      if (audioSessionId != C.AUDIO_SESSION_ID_UNSET && audioSessionId > 0) {
        audioEffectsManager.attachToSession(audioSessionId)
        _playbackState.value = _playbackState.value.copy(audioSessionId = audioSessionId)
      }
    }
  }

  fun connect() {
    if (controller != null || controllerFuture != null) return

    val sessionToken = SessionToken(
      context,
      ComponentName(context, HighFestPlaybackService::class.java)
    )
    val future = MediaController.Builder(context, sessionToken).buildAsync()
    controllerFuture = future
    future.addListener(
      {
        try {
          val mediaController = future.get()
          controller = mediaController
          LivePlaybackBridge.setUiControllerAttached(true)
          mediaController.addListener(playerListener)
          if (mediaController.playbackState == Player.STATE_READY) {
            canAutoAdvanceOnEnd = true
          }
          syncFromController()
          pendingAction?.let { action ->
            pendingAction = null
            action(mediaController)
          }
          startTickerIfNeeded()
        } catch (_: Exception) {
          controllerFuture = null
        }
      },
      ContextCompat.getMainExecutor(context)
    )
  }

  fun release() {
    tickerJob?.cancel()
    tickerJob = null
    pendingAction = null
    sleepTimerDeadlineElapsedMs = null
    LivePlaybackBridge.setUiControllerAttached(false)

    controller?.removeListener(playerListener)
    controller = null

    controllerFuture?.let { future ->
      MediaController.releaseFuture(future)
    }
    controllerFuture = null
  }

  fun playTracks(tracks: List<Track>, startIndex: Int = 0) {
    if (tracks.isEmpty()) return
    val safeIndex = startIndex.coerceIn(0, tracks.lastIndex)
    val selectedTrack = tracks[safeIndex]
    lastStartedMediaId = null
    canAutoAdvanceOnEnd = false

    _playbackState.value = _playbackState.value.copy(
      queue = tracks,
      currentIndex = safeIndex,
      currentTrack = selectedTrack,
      positionMs = 0L,
      durationMs = selectedTrack.durationMs.coerceAtLeast(0L)
    )

    withController { player ->
      val items = tracks.map { TrackMediaItemCodec.toMediaItem(it) }
      player.setMediaItems(items, safeIndex, 0L)
      player.prepare()
      player.play()
      notifyTrackStartedIfNeeded()
    }
  }

  fun playNextInQueue(track: Track) {
    val currentState = _playbackState.value
    if (currentState.queue.isEmpty()) {
      playTracks(listOf(track), 0)
      return
    }
    val insertIndex = (currentState.currentIndex + 1).coerceIn(0, currentState.queue.size)
    val updatedQueue = currentState.queue.toMutableList().apply {
      add(insertIndex, track)
    }
    _playbackState.value = currentState.copy(queue = updatedQueue)

    withController { player ->
      val safeIdx = insertIndex.coerceIn(0, player.mediaItemCount)
      player.addMediaItem(safeIdx, TrackMediaItemCodec.toMediaItem(track))
    }
  }

  fun addToQueue(track: Track) {
    val currentState = _playbackState.value
    if (currentState.queue.isEmpty()) {
      playTracks(listOf(track), 0)
      return
    }
    _playbackState.value = currentState.copy(queue = currentState.queue + track)

    withController { player ->
      player.addMediaItem(TrackMediaItemCodec.toMediaItem(track))
    }
  }

  fun jumpToQueueIndex(index: Int) {
    val currentState = _playbackState.value
    if (index !in currentState.queue.indices) return

    val target = currentState.queue[index]
    _playbackState.value = currentState.copy(
      currentIndex = index,
      currentTrack = target,
      positionMs = 0L,
      durationMs = target.durationMs.coerceAtLeast(0L)
    )

    withController { player ->
      if (index < player.mediaItemCount) {
        player.seekToDefaultPosition(index)
        player.play()
      }
    }
  }

  fun removeFromQueue(index: Int) {
    val currentState = _playbackState.value
    if (index !in currentState.queue.indices) return

    val updatedQueue = currentState.queue.toMutableList().apply { removeAt(index) }
    val newIndex = when {
      updatedQueue.isEmpty() -> -1
      index < currentState.currentIndex -> currentState.currentIndex - 1
      index == currentState.currentIndex -> currentState.currentIndex.coerceAtMost(updatedQueue.lastIndex)
      else -> currentState.currentIndex
    }
    val newTrack = updatedQueue.getOrNull(newIndex)
    _playbackState.value = currentState.copy(
      queue = updatedQueue,
      currentIndex = newIndex,
      currentTrack = newTrack,
      durationMs = newTrack?.durationMs ?: 0L,
      positionMs = if (index == currentState.currentIndex) 0L else currentState.positionMs
    )

    withController { player ->
      if (index < player.mediaItemCount) {
        player.removeMediaItem(index)
      }
      if (updatedQueue.isEmpty()) {
        player.stop()
      }
    }
  }

  fun togglePlayPause() {
    withController { player ->
      if (player.isPlaying) {
        player.pause()
      } else {
        if (player.playbackState == Player.STATE_IDLE && player.mediaItemCount > 0) {
          player.prepare()
        }
        player.play()
      }
    }
  }

  fun skipNext() {
    withController { player ->
      if (player.hasNextMediaItem()) {
        player.seekToNextMediaItem()
        player.play()
      } else if (player.mediaItemCount > 0 && _playbackState.value.repeatMode == RepeatModeOption.ALL) {
        player.seekToDefaultPosition(0)
        player.play()
      }
    }
  }

  fun skipPrevious() {
    withController { player ->
      if (player.currentPosition > 3_000L) {
        player.seekTo(0L)
      } else if (player.hasPreviousMediaItem()) {
        player.seekToPreviousMediaItem()
        player.play()
      } else {
        player.seekTo(0L)
      }
    }
  }

  fun seekTo(positionMs: Long) {
    val current = _playbackState.value
    val playerDuration = controller?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
    val effectiveDuration = current.durationMs.coerceAtLeast(playerDuration)
    val clamped = if (effectiveDuration > 0L) {
      positionMs.coerceIn(0L, effectiveDuration)
    } else {
      positionMs.coerceAtLeast(0L)
    }
    val updatedState = current.copy(positionMs = clamped)
    _playbackState.value = updatedState
    LivePlaybackBridge.updateFromPlayer(
      currentTrack = updatedState.currentTrack,
      isPlaying = updatedState.isPlaying,
      positionMs = clamped,
      durationMs = effectiveDuration,
      shuffleEnabled = updatedState.shuffleEnabled,
      repeatMode = updatedState.repeatMode,
      queueSize = updatedState.queue.size,
      hasActiveSession = updatedState.queue.isNotEmpty() || updatedState.currentTrack != null || updatedState.isPlaying
    )
    HighFestWidgetUpdater.requestUpdate(context)
    withController { player ->
      player.seekTo(clamped)
    }
  }

  fun seekByMs(deltaMs: Long) {
    val current = _playbackState.value
    val playerDuration = controller?.duration?.takeIf { it != C.TIME_UNSET && it > 0L } ?: 0L
    val effectiveDuration = current.durationMs.coerceAtLeast(playerDuration)
    val basePos = controller?.currentPosition?.coerceAtLeast(0L) ?: current.positionMs
    val targetMs = if (effectiveDuration > 0L) {
      (basePos + deltaMs).coerceIn(0L, effectiveDuration)
    } else {
      0L
    }
    seekTo(targetMs)
  }

  fun seekByFraction(fraction: Float) {
    val duration = _playbackState.value.durationMs
    if (duration <= 0L) return
    val targetMs = (duration * fraction.coerceIn(0f, 1f)).toLong()
    seekTo(targetMs)
  }

  fun toggleShuffle() {
    val nextShuffle = !_playbackState.value.shuffleEnabled
    _playbackState.value = _playbackState.value.copy(shuffleEnabled = nextShuffle)
    withController { player ->
      player.shuffleModeEnabled = nextShuffle
    }
  }

  fun cycleRepeatMode() {
    val nextMode = when (_playbackState.value.repeatMode) {
      RepeatModeOption.OFF -> RepeatModeOption.ALL
      RepeatModeOption.ALL -> RepeatModeOption.ONE
      RepeatModeOption.ONE -> RepeatModeOption.OFF
    }
    _playbackState.value = _playbackState.value.copy(repeatMode = nextMode)
    withController { player ->
      player.repeatMode = when (nextMode) {
        RepeatModeOption.OFF -> Player.REPEAT_MODE_OFF
        RepeatModeOption.ALL -> Player.REPEAT_MODE_ALL
        RepeatModeOption.ONE -> Player.REPEAT_MODE_ONE
      }
    }
  }

  fun setAutoPlayNext(enabled: Boolean) {
    if (_playbackState.value.autoPlayNext == enabled) return
    _playbackState.value = _playbackState.value.copy(autoPlayNext = enabled)
  }

  fun toggleAutoPlayNext() {
    setAutoPlayNext(!_playbackState.value.autoPlayNext)
  }

  /**
   * Automatically starts playing the next track after the current track finishes.
   */
  fun playNextAutomatically() {
    val state = _playbackState.value
    val player = controller

    if (state.repeatMode == RepeatModeOption.ONE && state.currentTrack != null) {
      withController { p ->
        p.seekTo(0L)
        p.play()
      }
      return
    }

    if (player != null && player.hasNextMediaItem()) {
      player.seekToNextMediaItem()
      player.play()
      return
    }

    val libraryTracks = fallbackTracksProvider?.invoke().orEmpty()
    val resolution = AutoPlayNextResolver.resolveNext(
      currentTrack = state.currentTrack,
      currentQueue = state.queue,
      libraryTracks = libraryTracks,
      currentIndex = state.currentIndex,
      shuffleEnabled = state.shuffleEnabled
    ) ?: return

    playTracks(resolution.tracks, resolution.startIndex)
  }

  private fun handlePlaybackEnded() {
    val player = controller ?: return
    val state = _playbackState.value
    if (!canAutoAdvanceOnEnd || !state.autoPlayNext || !player.playWhenReady) return
    if (state.repeatMode == RepeatModeOption.ONE) return

    canAutoAdvanceOnEnd = false
    playNextAutomatically()
  }

  fun setPlaybackSpeed(speed: Float) {
    val clamped = speed.coerceIn(0.5f, 2.0f)
    _playbackState.value = _playbackState.value.copy(playbackSpeed = clamped)
    withController { player ->
      player.setPlaybackSpeed(clamped)
    }
  }

  fun setSleepTimerMinutes(minutes: Int?) {
    if (minutes == null || minutes <= 0) {
      sleepTimerDeadlineElapsedMs = null
      _playbackState.value = _playbackState.value.copy(sleepTimerRemainingMs = null)
    } else {
      val durationMs = minutes * 60_000L
      sleepTimerDeadlineElapsedMs = SystemClock.elapsedRealtime() + durationMs
      _playbackState.value = _playbackState.value.copy(sleepTimerRemainingMs = durationMs)
      startTickerIfNeeded()
    }
  }

  private fun withController(block: (MediaController) -> Unit) {
    val current = controller
    if (current != null) {
      scope.launch(Dispatchers.Main.immediate) {
        controller?.let(block)
      }
    } else {
      pendingAction = block
      connect()
    }
  }

  private fun syncFromController() {
    val player = controller ?: return
    val currentState = _playbackState.value
    val mediaIndex = player.currentMediaItemIndex
    val existingQueue = currentState.queue
    val needsQueueRebuild = player.mediaItemCount > 0 && (
      existingQueue.size != player.mediaItemCount ||
        existingQueue.getOrNull(mediaIndex)?.id?.toString() != player.currentMediaItem?.mediaId
      )
    val resolvedQueue = if (needsQueueRebuild) {
      (0 until player.mediaItemCount)
        .mapNotNull { index -> player.getMediaItemAt(index).toTrackOrNull() }
        .ifEmpty { existingQueue }
    } else {
      existingQueue
    }
    val resolvedIndex = if (mediaIndex in resolvedQueue.indices) mediaIndex else currentState.currentIndex
    val resolvedTrack = resolvedQueue.getOrNull(resolvedIndex)
      ?: player.currentMediaItem?.toTrackOrNull()
      ?: currentState.currentTrack

    val rawDuration = player.duration
    val durationMs = when {
      rawDuration != C.TIME_UNSET && rawDuration > 0L -> rawDuration
      resolvedTrack != null && resolvedTrack.durationMs > 0L -> resolvedTrack.durationMs
      else -> currentState.durationMs
    }
    val positionMs = player.currentPosition.coerceAtLeast(0L)

    _playbackState.value = currentState.copy(
      queue = resolvedQueue,
      currentIndex = resolvedIndex,
      currentTrack = resolvedTrack,
      isPlaying = player.isPlaying,
      positionMs = positionMs,
      durationMs = durationMs,
      shuffleEnabled = player.shuffleModeEnabled,
      repeatMode = mapRepeatMode(player.repeatMode),
      playbackSpeed = player.playbackParameters.speed
    )

    if (player.isPlaying) {
      startTickerIfNeeded()
    }
  }

  private fun notifyTrackStartedIfNeeded() {
    val player = controller ?: return
    val mediaId = player.currentMediaItem?.mediaId ?: return
    val track = _playbackState.value.currentTrack ?: return
    if (track.id.toString() == mediaId && lastStartedMediaId != mediaId) {
      lastStartedMediaId = mediaId
      onTrackStarted?.invoke(track)
    }
  }

  private fun startTickerIfNeeded() {
    if (tickerJob?.isActive == true) return
    tickerJob = scope.launch(Dispatchers.Main.immediate) {
      while (isActive) {
        val player = controller
        val current = _playbackState.value
        val isPlaying = player?.isPlaying == true

        val nowElapsed = SystemClock.elapsedRealtime()
        val deadline = sleepTimerDeadlineElapsedMs
        var remainingSleepMs: Long? = null
        if (deadline != null) {
          val diff = deadline - nowElapsed
          if (diff <= 0L) {
            sleepTimerDeadlineElapsedMs = null
            player?.pause()
            remainingSleepMs = null
          } else {
            remainingSleepMs = diff
          }
        }

        val updatedPosition = player?.currentPosition?.coerceAtLeast(0L) ?: current.positionMs
        val rawDuration = player?.duration ?: C.TIME_UNSET
        val updatedDuration = if (rawDuration != C.TIME_UNSET && rawDuration > 0L) {
          rawDuration
        } else {
          current.durationMs
        }

        val nextSpectrum = computeNextSpectrumLevels(
          previous = current.spectrumLevels,
          isPlaying = isPlaying,
          positionMs = updatedPosition,
          trackSeed = current.currentTrack?.id ?: 0L
        )

        _playbackState.value = current.copy(
          isPlaying = isPlaying,
          positionMs = updatedPosition,
          durationMs = updatedDuration,
          sleepTimerRemainingMs = remainingSleepMs,
          spectrumLevels = nextSpectrum
        )

        delay(if (isPlaying) ACTIVE_TICK_MS else IDLE_TICK_MS)
      }
    }
  }

  private fun computeNextSpectrumLevels(
    previous: List<Float>,
    isPlaying: Boolean,
    positionMs: Long,
    trackSeed: Long
  ): List<Float> {
    if (!isPlaying) {
      return previous.map { level ->
        (level * 0.80f + IDLE_SPECTRUM_LEVEL * 0.20f).coerceIn(0.05f, 1.0f)
      }
    }

    spectrumPhase += 0.26f
    val seedOffset = (abs(trackSeed % 97L) / 97f) * 2f * PI.toFloat()
    val timeSec = positionMs / 1000f

    return List(SPECTRUM_BAND_COUNT) { index ->
      val prev = previous.getOrElse(index) { IDLE_SPECTRUM_LEVEL }
      val norm = index.toFloat() / (SPECTRUM_BAND_COUNT - 1).coerceAtLeast(1)
      val bassBias = 1.0f - norm * 0.35f
      val waveA = sin(spectrumPhase * (1.1f + norm * 1.8f) + index * 0.48f + seedOffset)
      val waveB = sin(timeSec * 3.4f - index * 0.31f + seedOffset * 0.5f)
      val waveC = sin(spectrumPhase * 0.55f + norm * 4.2f)
      val rawTarget = (0.44f + 0.26f * waveA + 0.16f * waveB + 0.12f * waveC) * bassBias
      val target = rawTarget.coerceIn(0.10f, 0.98f)
      (prev * 0.52f + target * 0.48f).coerceIn(0.08f, 1.0f)
    }
  }

  private fun mapRepeatMode(repeatMode: Int): RepeatModeOption = when (repeatMode) {
    Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
    Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
    else -> RepeatModeOption.OFF
  }

  companion object {
    private const val ACTIVE_TICK_MS = 75L
    private const val IDLE_TICK_MS = 250L
    private const val SPECTRUM_BAND_COUNT = 24
    private const val IDLE_SPECTRUM_LEVEL = 0.12f
  }
}
