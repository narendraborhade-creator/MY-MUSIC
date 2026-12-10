package com.highfest.music.widget

import androidx.media3.common.C
import androidx.media3.common.Player
import com.highfest.music.data.Track
import com.highfest.music.playback.RepeatModeOption
import com.highfest.music.playback.toTrackOrNull

object LivePlaybackBridge {
  private val lock = Any()

  @Volatile
  var currentTrack: Track? = null
    private set

  @Volatile
  var isPlaying: Boolean = false
    private set

  @Volatile
  var positionMs: Long = 0L
    private set

  @Volatile
  var durationMs: Long = 0L
    private set

  @Volatile
  var shuffleEnabled: Boolean = false
    private set

  @Volatile
  var repeatMode: RepeatModeOption = RepeatModeOption.OFF
    private set

  @Volatile
  var queueSize: Int = 0
    private set

  @Volatile
  var hasActiveSession: Boolean = false
    private set

  @Volatile
  var isUiControllerAttached: Boolean = false
    private set

  fun updateFromPlayer(player: Player) {
    val track = player.currentMediaItem?.toTrackOrNull()
    val rawDuration = player.duration
    val resolvedDuration = when {
      rawDuration != C.TIME_UNSET && rawDuration > 0L -> rawDuration
      track != null && track.durationMs > 0L -> track.durationMs
      else -> 0L
    }
    val resolvedPosition = player.currentPosition.coerceAtLeast(0L)
    val mappedRepeat = when (player.repeatMode) {
      Player.REPEAT_MODE_ALL -> RepeatModeOption.ALL
      Player.REPEAT_MODE_ONE -> RepeatModeOption.ONE
      else -> RepeatModeOption.OFF
    }
    val itemCount = player.mediaItemCount.coerceAtLeast(0)
    val playing = player.isPlaying
    val sessionActive = itemCount > 0 || track != null || playing

    updateFromPlayer(
      currentTrack = track,
      isPlaying = playing,
      positionMs = resolvedPosition,
      durationMs = resolvedDuration,
      shuffleEnabled = player.shuffleModeEnabled,
      repeatMode = mappedRepeat,
      queueSize = itemCount,
      hasActiveSession = sessionActive
    )
  }

  fun updateFromPlayer(
    currentTrack: Track?,
    isPlaying: Boolean,
    positionMs: Long,
    durationMs: Long,
    shuffleEnabled: Boolean,
    repeatMode: RepeatModeOption,
    queueSize: Int,
    hasActiveSession: Boolean = queueSize > 0 || currentTrack != null || isPlaying
  ) {
    synchronized(lock) {
      this.currentTrack = currentTrack
      this.isPlaying = isPlaying
      this.positionMs = positionMs.coerceAtLeast(0L)
      this.durationMs = durationMs.coerceAtLeast(0L)
      this.shuffleEnabled = shuffleEnabled
      this.repeatMode = repeatMode
      this.queueSize = queueSize.coerceAtLeast(0)
      this.hasActiveSession = hasActiveSession
    }
  }

  fun clearSession() {
    synchronized(lock) {
      currentTrack = null
      isPlaying = false
      positionMs = 0L
      durationMs = 0L
      shuffleEnabled = false
      repeatMode = RepeatModeOption.OFF
      queueSize = 0
      hasActiveSession = false
    }
  }

  fun setUiControllerAttached(attached: Boolean) {
    isUiControllerAttached = attached
  }
}
