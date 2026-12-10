package com.highfest.music.widget

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionToken
import com.google.common.util.concurrent.ListenableFuture
import com.highfest.music.MainActivity
import com.highfest.music.data.LibraryPreferencesRepository
import com.highfest.music.data.LocalMusicScanner
import com.highfest.music.playback.AutoPlayNextResolver
import com.highfest.music.playback.HighFestPlaybackService
import com.highfest.music.playback.TrackMediaItemCodec
import com.highfest.music.playback.toTrackOrNull
import java.util.concurrent.Executor
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull

object HighFestWidgetActionHandler {
  private const val CONTROLLER_CONNECT_TIMEOUT_MS = 8_000L
  private const val PREVIOUS_RESTART_THRESHOLD_MS = 3_000L

  suspend fun handleAction(context: Context, action: String?) {
    if (action.isNullOrBlank()) return
    val appContext = context.applicationContext ?: context
    val prefsRepo = LibraryPreferencesRepository(appContext)

    if (action == HighFestWidgetProvider.ACTION_TOGGLE_FAVORITE) {
      val trackId = LivePlaybackBridge.currentTrack?.id
        ?: withContext(Dispatchers.IO) {
          prefsRepo.getCurrentRecentTrackIds().firstOrNull()
            ?: if (HighFestWidgetUpdater.hasAudioReadPermission(appContext)) {
              LocalMusicScanner(appContext).scanLocalAudio().firstOrNull()?.id
            } else {
              null
            }
        }
      if (trackId != null) {
        withContext(Dispatchers.IO) {
          prefsRepo.toggleFavorite(trackId)
        }
      } else {
        launchMainActivity(appContext)
      }
      return
    }

    if (action !in PLAYBACK_ACTIONS) return

    val sessionToken = SessionToken(
      appContext,
      ComponentName(appContext, HighFestPlaybackService::class.java)
    )
    var controllerFuture: ListenableFuture<MediaController>? = null
    try {
      val future = withContext(Dispatchers.Main.immediate) {
        MediaController.Builder(appContext, sessionToken).buildAsync()
      }
      controllerFuture = future
      val mainExecutor = ContextCompat.getMainExecutor(appContext)
      val controller = withTimeoutOrNull(CONTROLLER_CONNECT_TIMEOUT_MS) {
        awaitController(future, mainExecutor)
      } ?: return

      withContext(Dispatchers.Main.immediate) {
        if (controller.mediaItemCount == 0) {
          handleColdStart(appContext, controller, prefsRepo, action)
        } else {
          handleWarmAction(appContext, controller, action)
        }
        LivePlaybackBridge.updateFromPlayer(controller)
      }
      HighFestWidgetUpdater.requestUpdate(appContext)
    } catch (_: Exception) {
      // Avoid crashing widget receiver if service connection is interrupted.
    } finally {
      controllerFuture?.let { future ->
        withContext(NonCancellable + Dispatchers.Main.immediate) {
          MediaController.releaseFuture(future)
        }
      }
    }
  }

  private suspend fun handleColdStart(
    appContext: Context,
    controller: MediaController,
    prefsRepo: LibraryPreferencesRepository,
    action: String
  ) {
    if (!HighFestWidgetUpdater.hasAudioReadPermission(appContext)) {
      launchMainActivity(appContext)
      return
    }

    val scanned = withContext(Dispatchers.IO) {
      LocalMusicScanner(appContext).scanLocalAudio()
    }
    if (scanned.isEmpty()) {
      launchMainActivity(appContext)
      return
    }

    val recentIds = withContext(Dispatchers.IO) {
      prefsRepo.getCurrentRecentTrackIds()
    }
    val recentIdx = recentIds.firstNotNullOfOrNull { recentId ->
      scanned.indexOfFirst { it.id == recentId }.takeIf { it >= 0 }
    } ?: 0

    when (action) {
      HighFestWidgetProvider.ACTION_TOGGLE_SHUFFLE -> {
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
      }
      HighFestWidgetProvider.ACTION_CYCLE_REPEAT -> {
        controller.repeatMode = nextRepeatMode(controller.repeatMode)
      }
    }

    val startIdx = when (action) {
      HighFestWidgetProvider.ACTION_NEXT -> (recentIdx + 1) % scanned.size
      HighFestWidgetProvider.ACTION_PREV -> if (recentIdx > 0) recentIdx - 1 else scanned.lastIndex
      else -> recentIdx
    }.coerceIn(0, scanned.lastIndex)

    val items = scanned.map { TrackMediaItemCodec.toMediaItem(it) }
    controller.setMediaItems(items, startIdx, 0L)
    controller.prepare()
    val shouldStartPlayback = action == HighFestWidgetProvider.ACTION_PLAY_PAUSE ||
      action == HighFestWidgetProvider.ACTION_NEXT ||
      action == HighFestWidgetProvider.ACTION_PREV
    if (shouldStartPlayback) {
      controller.play()
    }
  }

  private suspend fun handleWarmAction(
    appContext: Context,
    controller: MediaController,
    action: String
  ) {
    when (action) {
      HighFestWidgetProvider.ACTION_PLAY_PAUSE -> {
        if (controller.isPlaying) {
          controller.pause()
        } else {
          if (controller.playbackState == Player.STATE_IDLE && controller.mediaItemCount > 0) {
            controller.prepare()
          }
          controller.play()
        }
      }

      HighFestWidgetProvider.ACTION_PREV -> {
        if (controller.currentPosition > PREVIOUS_RESTART_THRESHOLD_MS) {
          controller.seekTo(0L)
        } else if (controller.hasPreviousMediaItem()) {
          controller.seekToPreviousMediaItem()
          controller.play()
        } else if (controller.repeatMode == Player.REPEAT_MODE_ALL && controller.mediaItemCount > 0) {
          controller.seekToDefaultPosition(controller.mediaItemCount - 1)
          controller.play()
        } else {
          controller.seekTo(0L)
        }
      }

      HighFestWidgetProvider.ACTION_NEXT -> {
        if (controller.hasNextMediaItem()) {
          controller.seekToNextMediaItem()
          controller.play()
        } else if (controller.repeatMode == Player.REPEAT_MODE_ALL && controller.mediaItemCount > 0) {
          controller.seekToDefaultPosition(0)
          controller.play()
        } else {
          val currentQueue = (0 until controller.mediaItemCount).mapNotNull { index ->
            controller.getMediaItemAt(index).toTrackOrNull()
          }
          val currentIndex = controller.currentMediaItemIndex
          val currentTrack = controller.currentMediaItem?.toTrackOrNull()
            ?: currentQueue.getOrNull(currentIndex)
          val libraryTracks = if (HighFestWidgetUpdater.hasAudioReadPermission(appContext)) {
            withContext(Dispatchers.IO) { LocalMusicScanner(appContext).scanLocalAudio() }
          } else {
            emptyList()
          }
          val resolution = AutoPlayNextResolver.resolveNext(
            currentTrack = currentTrack,
            currentQueue = currentQueue,
            libraryTracks = libraryTracks,
            currentIndex = currentIndex,
            shuffleEnabled = controller.shuffleModeEnabled
          )
          if (resolution != null) {
            val items = resolution.tracks.map { TrackMediaItemCodec.toMediaItem(it) }
            controller.setMediaItems(items, resolution.startIndex, 0L)
            controller.prepare()
            controller.play()
          }
        }
      }

      HighFestWidgetProvider.ACTION_TOGGLE_SHUFFLE -> {
        controller.shuffleModeEnabled = !controller.shuffleModeEnabled
      }

      HighFestWidgetProvider.ACTION_CYCLE_REPEAT -> {
        controller.repeatMode = nextRepeatMode(controller.repeatMode)
      }
    }
  }

  private fun nextRepeatMode(currentMode: Int): Int = when (currentMode) {
    Player.REPEAT_MODE_OFF -> Player.REPEAT_MODE_ALL
    Player.REPEAT_MODE_ALL -> Player.REPEAT_MODE_ONE
    Player.REPEAT_MODE_ONE -> Player.REPEAT_MODE_OFF
    else -> Player.REPEAT_MODE_OFF
  }

  private fun launchMainActivity(context: Context) {
    val intent = Intent(context, MainActivity::class.java).apply {
      flags = Intent.FLAG_ACTIVITY_NEW_TASK or
        Intent.FLAG_ACTIVITY_SINGLE_TOP or
        Intent.FLAG_ACTIVITY_CLEAR_TOP
    }
    context.startActivity(intent)
  }

  private suspend fun awaitController(
    future: ListenableFuture<MediaController>,
    executor: Executor
  ): MediaController = suspendCancellableCoroutine { cont ->
    future.addListener(
      {
        try {
          if (cont.isActive) {
            cont.resume(future.get())
          }
        } catch (t: Throwable) {
          if (cont.isActive) {
            cont.resumeWithException(t)
          }
        }
      },
      executor
    )
  }

  private val PLAYBACK_ACTIONS = setOf(
    HighFestWidgetProvider.ACTION_PLAY_PAUSE,
    HighFestWidgetProvider.ACTION_NEXT,
    HighFestWidgetProvider.ACTION_PREV,
    HighFestWidgetProvider.ACTION_TOGGLE_SHUFFLE,
    HighFestWidgetProvider.ACTION_CYCLE_REPEAT
  )
}
